package com.qx.orbit.bili.presentation.player

import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.Inflater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okio.ByteString
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.InflaterSource
import okio.Source
import okio.buffer
import org.brotli.dec.BrotliInputStream
import org.json.JSONArray
import org.json.JSONObject
import okio.source

data class LiveDanmakuEmote(val url: String, val width: Int, val height: Int)

data class LiveDanmakuItem(
    val text: String,
    val color: Int,
    val textSize: Int,
    val type: Int,
    val borderColor: Int = 0,
    val senderName: String = "",
    val emotes: Map<String, LiveDanmakuEmote>? = null,
    val singleEmote: LiveDanmakuEmote? = null,
    val id: String = "",
    val lowPriority: Boolean = false,
)

internal sealed interface LiveDanmakuEvent {
    data class Message(val item: LiveDanmakuItem) : LiveDanmakuEvent
    data class Online(val value: String) : LiveDanmakuEvent
    data class Title(val value: String) : LiveDanmakuEvent
}

data class LiveDanmakuPipelineStats(
    val submitted: Long,
    val decoded: Long,
    val droppedPackets: Long,
    val droppedNormal: Long,
    val droppedLow: Long,
    val rawHighWater: Int,
    val normalHighWater: Int,
    val lowHighWater: Int,
)

internal class BoundedLiveQueue<T>(
    private val maxItems: Int,
    private val maxBytes: Long = Long.MAX_VALUE,
    private val dropOldest: Boolean = true,
    private val size: (T) -> Int = { 0 },
) {
    private data class Entry<T>(val value: T, val bytes: Int)

    private val lock = Any()
    private val entries = ArrayDeque<Entry<T>>()
    private val channel = Channel<Unit>(maxItems)
    private var bytes = 0L
    private var dropped = 0L
    private var highWater = 0

    val droppedCount: Long get() = synchronized(lock) { dropped }
    val highWaterCount: Int get() = synchronized(lock) { highWater }

    fun offer(value: T): Boolean {
        val itemBytes = size(value).coerceAtLeast(0)
        if (itemBytes > maxBytes) {
            synchronized(lock) { dropped++ }
            return false
        }
        synchronized(lock) {
            while (entries.isNotEmpty() && (entries.size >= maxItems || bytes + itemBytes > maxBytes)) {
                if (!dropOldest) {
                    dropped++
                    return false
                }
                val removed = entries.removeFirst()
                bytes -= removed.bytes
                dropped++
            }
            entries += Entry(value, itemBytes)
            bytes += itemBytes
            highWater = maxOf(highWater, entries.size)
            channel.trySend(Unit)
            return true
        }
    }

    suspend fun receive(): T? {
        channel.receive()
        synchronized(lock) {
            return if (entries.isEmpty()) null else entries.removeFirst().value
        }
    }

    fun drain(max: Int, output: MutableList<T>) {
        repeat(max) {
            if (channel.tryReceive().isFailure) return
            synchronized(lock) {
                if (entries.isNotEmpty()) output += entries.removeFirst().value
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            bytes = 0
        }
        while (true) {
            if (channel.tryReceive().isFailure) break
        }
    }
}

internal class LiveDanmakuBatchAssembler<T>(
    private val normal: BoundedLiveQueue<T>,
    private val low: BoundedLiveQueue<T>,
    private val intervalMs: Long,
    private val now: () -> Long,
    private val dispatch: (List<T>) -> Unit,
) {
    private var lastFlush = 0L

    fun flush(force: Boolean = false) {
        if (!force && now() - lastFlush < intervalMs) return
        lastFlush = now()
        val batch = ArrayList<T>(64)
        normal.drain(64, batch)
        if (batch.size < 64) low.drain(64 - batch.size, batch)
        if (batch.isNotEmpty()) dispatch(batch)
    }
}

internal class LiveDanmakuPipeline(
    private val scope: CoroutineScope,
    private val onBatch: (List<LiveDanmakuItem>) -> Unit,
    private val onOnline: (String) -> Unit,
    private val onTitle: (String) -> Unit,
    private val onAuthenticated: () -> Unit,
    private val jsonParser: (String, Boolean) -> List<LiveDanmakuEvent> = ::parseLiveDanmakuJson,
    private val decodeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Config(
        @Volatile var advancedEnabled: Boolean = true,
        @Volatile var lowPriorityEnabled: Boolean = true,
    )

    private val config = Config()
    private val closed = AtomicBoolean(false)
    private val pipelineJob = SupervisorJob(scope.coroutineContext[Job])
    private val pipelineScope = CoroutineScope(scope.coroutineContext + pipelineJob)
    private val raw = BoundedLiveQueue<ByteString>(128, 4L * 1024 * 1024, true) { it.size }
    private val normal = BoundedLiveQueue<LiveDanmakuItem>(512, dropOldest = true) { it.text.length * 2 + 64 }
    private val low = BoundedLiveQueue<LiveDanmakuItem>(128, dropOldest = false) { it.text.length * 2 + 64 }
    private val submitted = AtomicLong()
    private val decoded = AtomicLong()
    private val assembler = LiveDanmakuBatchAssembler(normal, low, 100, now, onBatch)
    private val controlSignal = Channel<Unit>(Channel.CONFLATED)
    private val authenticationPending = AtomicBoolean(false)
    @Volatile private var onlinePending: String? = null
    @Volatile private var titlePending: String? = null
    private var lastControlFlush = 0L

    init {
        pipelineScope.launch(decodeDispatcher) { consumeRaw() }
        pipelineScope.launch(decodeDispatcher) {
            while (pipelineScope.isActive) {
                delay(20)
                assembler.flush()
                val time = now()
                if (time - lastControlFlush >= 100) {
                    lastControlFlush = time
                    controlSignal.tryReceive()
                    val authenticated = authenticationPending.getAndSet(false)
                    val online = onlinePending.also { onlinePending = null }
                    val title = titlePending.also { titlePending = null }
                    if (authenticated) onAuthenticated()
                    online?.let(onOnline)
                    title?.let(onTitle)
                }
            }
        }
    }

    fun submit(packet: ByteString): Boolean {
        if (closed.get() || packet.size < 16 || packet.size > 512 * 1024) return false
        val packetLength = packet.intAt(0)
        val headerSize = packet.shortAt(4)
        val action = packet.intAt(8)
        if (packetLength != packet.size || headerSize !in 16..packet.size) return false
        submitted.incrementAndGet()
        when (action) {
            8 -> queueAuthentication()
            3 -> {
                if (packet.size - headerSize >= 4) {
                    onlinePending = packet.intAt(headerSize).toString()
                    controlSignal.trySend(Unit)
                }
            }
            5 -> raw.offer(packet)
            else -> Unit
        }
        return true
    }

    private fun queueAuthentication() {
        authenticationPending.set(true)
        controlSignal.trySend(Unit)
    }

    private fun queueOnline(value: String) {
        onlinePending = value
        controlSignal.trySend(Unit)
    }

    private fun queueTitle(value: String) {
        titlePending = value
        controlSignal.trySend(Unit)
    }

    fun setAdvancedEnabled(enabled: Boolean) {
        config.advancedEnabled = enabled
    }

    fun setLowPriorityEnabled(enabled: Boolean) {
        config.lowPriorityEnabled = enabled
    }

    fun stats(): LiveDanmakuPipelineStats = LiveDanmakuPipelineStats(
        submitted.get(), decoded.get(), raw.droppedCount, normal.droppedCount, low.droppedCount,
        raw.highWaterCount, normal.highWaterCount, low.highWaterCount,
    )

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        pipelineJob.cancel()
        raw.clear()
        normal.clear()
        low.clear()
    }

    private suspend fun consumeRaw() {
        while (pipelineScope.isActive) {
            val packet = raw.receive() ?: continue
            try {
                decodePacket(packet)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun decodePacket(packet: ByteString) {
        pipelineScope.ensureActive()
        val buffer = Buffer().write(packet)
        buffer.skip(4)
        val headerSize = buffer.readShort().toInt() and 0xffff
        val version = buffer.readShort().toInt() and 0xffff
        buffer.skip(8)
        buffer.skip((headerSize - 16).toLong())
        when (version) {
            0, 1 -> parseJson(buffer.readUtf8())
            2 -> boundedSource(InflaterSource(buffer, Inflater()), 4L * 1024 * 1024).buffer().use { parseCompressed(it) }
            3 -> boundedSource(BrotliInputStream(buffer.inputStream()).source(), 4L * 1024 * 1024).buffer().use { parseCompressed(it) }
        }
    }

    private suspend fun parseCompressed(source: BufferedSource) {
        var count = 0
        while (source.request(16)) {
            pipelineScope.ensureActive()
            if (++count > 512) return
            val packetSize = source.readInt()
            val headerSize = source.readShort().toInt() and 0xffff
            source.skip(2)
            val action = source.readInt()
            source.skip(4)
            if (headerSize !in 16..packetSize || packetSize - headerSize > 4L * 1024 * 1024) return
            source.skip((headerSize - 16).toLong())
            val bodySize = packetSize - headerSize
            when (action) {
                5 -> if (bodySize > 0) parseJson(source.readUtf8(bodySize.toLong()))
                3 -> if (bodySize >= 4) {
                    queueOnline(source.readInt().toString())
                    source.skip(bodySize - 4L)
                }
                else -> source.skip(bodySize.toLong())
            }
        }
    }

    private suspend fun parseJson(text: String) {
        pipelineScope.ensureActive()
        if (text.length > 256 * 1024) return
        val events = jsonParser(text, config.advancedEnabled)
        decoded.addAndGet(events.size.toLong())
        for (event in events) {
            pipelineScope.ensureActive()
            when (event) {
                is LiveDanmakuEvent.Online -> queueOnline(event.value)
                is LiveDanmakuEvent.Title -> queueTitle(event.value)
                is LiveDanmakuEvent.Message -> {
                    if (event.item.lowPriority && !config.lowPriorityEnabled) continue
                    if (event.item.lowPriority) low.offer(event.item) else normal.offer(event.item)
                }
            }
        }
    }

    private fun boundedSource(source: Source, maxBytes: Long): Source = object : ForwardingSource(source) {
        private var total = 0L
        override fun read(sink: Buffer, byteCount: Long): Long {
            if (total >= maxBytes && byteCount > 0) throw java.io.IOException("Live danmaku frame too large")
            val read = super.read(sink, minOf(byteCount, maxBytes - total))
            if (read > 0) total += read
            if (total > maxBytes) throw java.io.IOException("Live danmaku frame too large")
            return read
        }
    }
}

private fun ByteString.intAt(offset: Int): Int =
    ((this[offset].toInt() and 0xff) shl 24) or
        ((this[offset + 1].toInt() and 0xff) shl 16) or
        ((this[offset + 2].toInt() and 0xff) shl 8) or
        (this[offset + 3].toInt() and 0xff)

private fun ByteString.shortAt(offset: Int): Int =
    ((this[offset].toInt() and 0xff) shl 8) or (this[offset + 1].toInt() and 0xff)

internal fun parseLiveDanmakuJson(text: String, advancedEnabled: Boolean): List<LiveDanmakuEvent> {
    return try {
        val json = JSONObject(text)
        val event = parseLiveCommand(json.optString("cmd", ""), json, advancedEnabled)
        listOfNotNull(event)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parseLiveCommand(cmd: String, json: JSONObject, advancedEnabled: Boolean): LiveDanmakuEvent? {
    return when {
        cmd == "DANMU_MSG" -> {
            val info = json.optJSONArray("info") ?: return null
            val message = info.optString(1, "")
            if (message.isEmpty() || message.length > 4096) return null
            val first = info.optJSONArray(0)
            val senderName = try {
                first?.optJSONObject(15)?.optJSONObject("user")?.optJSONObject("base")?.optString("name", "").orEmpty()
            } catch (_: Exception) { "" }
            val extra = try { first?.optJSONObject(15)?.optString("extra") } catch (_: Exception) { null }
            val extraObj = try { extra?.let { JSONObject(it) } } catch (_: Exception) { null }
            val singleEmote = try {
                first?.optJSONObject(13)?.let { emote ->
                    val url = emote.optString("url").replace("http://", "https://")
                    val width = emote.optInt("width")
                    val height = emote.optInt("height")
                    if (url.isNotBlank() && width > 0 && height > 0) LiveDanmakuEmote(url, width, height) else null
                }
            } catch (_: Exception) { null }
            val emotes = try {
                extraObj?.optJSONObject("emots")?.let { source ->
                    val map = mutableMapOf<String, LiveDanmakuEmote>()
                    source.keys().forEach { key ->
                        val emote = source.optJSONObject(key) ?: return@forEach
                        val url = emote.optString("url").replace("http://", "https://")
                        val width = emote.optInt("width")
                        val height = emote.optInt("height")
                        if (url.isNotBlank() && width > 0 && height > 0) map[key] = LiveDanmakuEmote(url, width, height)
                    }
                    map.takeIf { it.isNotEmpty() }
                }
            } catch (_: Exception) { null }
            var type = try { first?.optInt(1, 1) ?: 1 } catch (_: Exception) { 1 }
            if (type == 8) return null
            if (!advancedEnabled && type == 7) type = 1
            val textSize = try { first?.optInt(2, 25) ?: 25 } catch (_: Exception) { 25 }
            val color = (try { first?.optInt(3, 0xFFFFFF) ?: 0xFFFFFF } catch (_: Exception) { 0xFFFFFF }) or 0xFF000000.toInt()
            LiveDanmakuEvent.Message(LiveDanmakuItem(
                text = if (senderName.isNotEmpty()) "$senderName：$message" else message,
                color = color,
                textSize = textSize,
                type = type,
                senderName = senderName,
                emotes = emotes,
                singleEmote = singleEmote,
                id = extraObj?.optString("id_str").orEmpty(),
            ))
        }
        cmd == "WATCHED_CHANGE" -> json.optJSONObject("data")?.optString("num_small")?.takeIf { it.isNotEmpty() }?.let(LiveDanmakuEvent::Online)
        cmd == "INTERACT_WORD" -> {
            val uname = json.optJSONObject("data")?.optString("uname").orEmpty()
            if (uname.isEmpty()) null else lowMessage(json, "$uname 进入直播间", 0xAAAAAA, 18)
        }
        cmd == "SEND_GIFT" -> {
            val data = json.optJSONObject("data")
            val uname = data?.optString("uname").orEmpty()
            val action = data?.optString("action").orEmpty()
            val giftName = data?.optString("giftName").orEmpty()
            if (uname.isEmpty()) null else lowMessage(json, "$uname $action $giftName", 0xFFAA00.toInt(), 20)
        }
        cmd == "ENTRY_EFFECT" -> lowMessage(json, json.optJSONObject("data")?.optString("copy_writing").orEmpty().replace("<%", "").replace("%>", ""), 0xFF6699.toInt(), 20)
        cmd.startsWith("NOTICE_MSG") -> lowMessage(json, json.optJSONObject("data")?.optString("msg_common").orEmpty(), 0xFF6699.toInt(), 18)
        cmd == "ROOM_CHANGE" -> json.optJSONObject("data")?.optString("title")?.takeIf { it.isNotEmpty() }?.let(LiveDanmakuEvent::Title)
        else -> null
    }
}

private fun lowMessage(json: JSONObject, text: String, color: Int, size: Int): LiveDanmakuEvent? {
    if (text.isBlank() || text.length > 4096) return null
    return LiveDanmakuEvent.Message(LiveDanmakuItem(text, color, size, 1, id = java.util.UUID.randomUUID().toString(), lowPriority = true))
}
