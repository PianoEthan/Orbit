package com.qx.orbit.bili.presentation.player

import android.util.Log
import org.brotli.dec.BrotliInputStream
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.util.SharedPreferencesUtil
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.Buffer
import okio.BufferedSource
import okio.ByteString
import okio.InflaterSource
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater

import java.util.UUID
import com.qx.orbit.bili.presentation.viewmodel.EmoteInline

interface PlayerCallback {
    fun addDanmaku(
        text: String,
        color: Int,
        textSize: Int = 25,
        type: Int = 1,
        borderColor: Int = 0,
        senderName: String = "",
        emotes: Map<String, EmoteInline>? = null,
        singleEmote: EmoteInline? = null,
        id: String = ""
    )
    var onlineNumber: String
    fun updateTitle(title: String)
}

class PlayerDanmuClientListener(
    private val roomId: Long,
    private val uid: Long,
    private val buvid: String,
    private val key: String,
    private val callback: PlayerCallback,
    private val onReconnectRequest: (() -> Unit)? = null
) : WebSocketListener() {

    companion object {
        private const val TAG = "BiliApi"
        private const val HEARTBEAT_INTERVAL = 25L
    }

    @Volatile
    private var isClosed = false
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var heartbeatFuture: ScheduledFuture<*>? = null
    private var webSocket: WebSocket? = null

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (isClosed) {
            webSocket.cancel()
            return
        }
        Log.d(TAG, "Danmu WS onOpen: roomid=$roomId uid=$uid")
        this.webSocket = webSocket
        sendAuthPacket(webSocket)
    }

    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        if (isClosed) return
        try {
            parsePackage(bytes)
        } catch (e: Exception) {
            Log.e(TAG, "Danmu WS parse error: ${e.message}")
        }
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        Log.d(TAG, "Danmu WS onClosing: $code $reason")
        stopHeartbeat()
        try {
            webSocket.close(code, reason)
        } catch (_: Exception) {}
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        Log.d(TAG, "Danmu WS onClosed: $code $reason")
        stopHeartbeat()
        if (!isClosed && code != 1000) {
            onReconnectRequest?.invoke()
        }
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        Log.e(TAG, "Danmu WS onFailure: ${t.message}")
        stopHeartbeat()
        if (!isClosed) {
            onReconnectRequest?.invoke()
        }
    }

    private fun sendAuthPacket(ws: WebSocket) {
        val authJson = JSONObject().apply {
            put("uid", uid)
            put("roomid", roomId)
            put("protover", 3)
            put("platform", "web")
            put("buvid", buvid)
            put("type", 2)
            put("key", key)
        }
        val data = authJson.toString().toByteArray(StandardCharsets.UTF_8)
        ws.send(MessageData(data, actionCode = 7).toByteString())
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        if (isClosed) return
        heartbeatFuture = scheduler.scheduleWithFixedDelay({
            if (isClosed) return@scheduleWithFixedDelay
            try {
                val heartbeatData = "[object Object]".toByteArray(StandardCharsets.UTF_8)
                webSocket?.send(MessageData(heartbeatData, actionCode = 2).toByteString())
            } catch (e: Exception) {
                Log.e(TAG, "Heartbeat failed", e)
            }
        }, HEARTBEAT_INTERVAL, HEARTBEAT_INTERVAL, TimeUnit.SECONDS)
    }

    private fun stopHeartbeat() {
        heartbeatFuture?.cancel(false)
        heartbeatFuture = null
    }

    private fun parsePackage(bytes: ByteString) {
        if (bytes.size < 16) return
        val packet = Buffer().write(bytes)
        packet.skip(4) // Packet length
        val headerSize = packet.readShort().toInt() and 0xffff
        val version = packet.readShort().toInt() and 0xffff
        val action = packet.readInt()
        if (headerSize !in 16..bytes.size) return
        packet.skip((headerSize - 12).toLong()) // Sequence and any extended header

        when (action) {
            8 -> {
                Log.d(TAG, "Auth success")
                startHeartbeat()
            }
            5 -> when (version) {
                0, 1 -> handlePlainPackage(packet.readUtf8())
                2 -> InflaterSource(packet, Inflater()).buffer().use(::parseDecompressedStream)
                3 -> BrotliInputStream(packet.inputStream()).source().buffer().use(::parseDecompressedStream)
            }
            3 -> callback.onlineNumber = packet.readInt().toString()
        }
    }

    private fun parseDecompressedStream(source: BufferedSource) {
        while (!isClosed && source.request(16)) {
            val packetSize = source.readInt()
            val headerSize = source.readShort().toInt() and 0xffff
            source.skip(2) // Protocol version
            val action = source.readInt()
            if (headerSize !in 16..packetSize) return
            source.skip((headerSize - 12).toLong())
            val bodySize = (packetSize - headerSize).toLong()
            when {
                action == 5 && bodySize > 0 -> {
                    val text = source.readUtf8(bodySize)
                    try {
                        val obj = JSONObject(text)
                        handleCmd(obj.optString("cmd", ""), obj)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to parse JSON packet", e)
                    }
                }
                action == 3 && bodySize >= 4 -> {
                    callback.onlineNumber = source.readInt().toString()
                    source.skip(bodySize - 4)
                }
                else -> source.skip(bodySize)
            }
        }
    }

    private fun handlePlainPackage(text: String) {
        if (isClosed) return
        try {
            val obj = JSONObject(text)
            handleCmd(obj.optString("cmd", ""), obj)
        } catch (_: Exception) {
            try {
                var pos = 0
                while (pos < text.length) {
                    val jsonStart = text.indexOf('{', pos)
                    if (jsonStart < 0) break
                    var depth = 0
                    var inString = false
                    var escape = false
                    var jsonEnd = -1
                    for (i in jsonStart until text.length) {
                        val c = text[i]
                        if (escape) {
                            escape = false
                            continue
                        }
                        if (c == '\\' && inString) {
                            escape = true
                            continue
                        }
                        if (c == '"') {
                            inString = !inString
                            continue
                        }
                        if (inString) continue
                        if (c == '{') depth++
                        else if (c == '}') {
                            depth--
                            if (depth == 0) {
                                jsonEnd = i
                                break
                            }
                        }
                    }
                    if (jsonEnd < 0) break
                    try {
                        val obj = JSONObject(text.substring(jsonStart, jsonEnd + 1))
                        handleCmd(obj.optString("cmd", ""), obj)
                    } catch (_: Exception) {}
                    pos = jsonEnd + 1
                }
            } catch (_: Exception) {}
        }
    }

    private fun handleCmd(cmd: String, json: JSONObject) {
        when {
            cmd == "DANMU_MSG" -> {
                val info = json.optJSONArray("info") ?: return
                val message = info.optString(1, "")
                if (message.isEmpty()) return

                val first = info.optJSONArray(0)
                val extraJson = try {
                    first?.optJSONObject(15)?.optString("extra")
                } catch (_: Exception) { null }
                val extraObj = try {
                    extraJson?.let { JSONObject(it) }
                } catch (_: Exception) { null }

                val senderName = try {
                    first?.optJSONObject(15)
                        ?.optJSONObject("user")
                        ?.optJSONObject("base")
                        ?.optString("name", "") ?: ""
                } catch (_: Exception) { "" }

                val singleEmote = try {
                    first?.optJSONObject(13)?.let { emoteObj ->
                        val url = emoteObj.optString("url", "").replace("http://", "https://")
                        val width = emoteObj.optInt("width", 0)
                        val height = emoteObj.optInt("height", 0)
                        if (url.isNotBlank() && width > 0 && height > 0) {
                            EmoteInline(url, width, height)
                        } else null
                    }
                } catch (_: Exception) { null }

                val emotes = try {
                    extraObj?.optJSONObject("emots")?.let { emotsObj ->
                        val map = mutableMapOf<String, EmoteInline>()
                        emotsObj.keys().forEach { key ->
                            val emote = emotsObj.optJSONObject(key) ?: return@forEach
                            val url = emote.optString("url", "").replace("http://", "https://")
                            val width = emote.optInt("width", 0)
                            val height = emote.optInt("height", 0)
                            if (url.isNotBlank() && width > 0 && height > 0) {
                                map[key] = EmoteInline(url, width, height)
                            }
                        }
                        map.takeIf { it.isNotEmpty() }
                    }
                } catch (_: Exception) { null }

                val id = try { extraObj?.optString("id_str", "") ?: "" } catch (_: Exception) { "" }
                val displayText = if (senderName.isNotEmpty()) "$senderName：$message" else message
                var type = try { first?.optInt(1, 1) ?: 1 } catch (_: Exception) { 1 }
                val enableAdvanced = SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true)
                if (!enableAdvanced && (type == 7 || type == 8)) {
                    type = 1
                }
                
                val textSize = try { first?.optInt(2, 25) ?: 25 } catch (_: Exception) { 25 }
                val rawColor = try { first?.optInt(3, 0xFFFFFF) ?: 0xFFFFFF } catch (_: Exception) { 0xFFFFFF }
                val color = rawColor or 0xFF000000.toInt()
                
                callback.addDanmaku(displayText, color = color, textSize = textSize, type = type, senderName = senderName, emotes = emotes, singleEmote = singleEmote, id = id)
            }
            cmd == "WATCHED_CHANGE" -> {
                val data = json.optJSONObject("data")
                val num = data?.optString("num_small", "") ?: ""
                if (num.isNotEmpty()) {
                    callback.onlineNumber = num
                }
            }
            cmd == "INTERACT_WORD" -> {
                val data = json.optJSONObject("data")
                val uname = data?.optString("uname", "") ?: ""
                if (uname.isNotEmpty()) {
                    callback.addDanmaku("$uname 进入直播间", 0xAAAAAA, textSize = 18, type = 1, id = UUID.randomUUID().toString())
                }
            }
            cmd == "SEND_GIFT" -> {
                val data = json.optJSONObject("data")
                val uname = data?.optString("uname", "") ?: ""
                val action = data?.optString("action", "") ?: ""
                val giftName = data?.optString("giftName", "") ?: ""
                if (uname.isNotEmpty()) {
                    callback.addDanmaku("$uname $action $giftName", 0xFFAA00, textSize = 20, type = 1, id = UUID.randomUUID().toString())
                }
            }
            cmd == "ENTRY_EFFECT" -> {
                val data = json.optJSONObject("data")
                val rawCopy = data?.optString("copy_writing", "") ?: ""
                val copyWriting = rawCopy.replace("<%", "").replace("%>", "")
                if (copyWriting.isNotEmpty()) {
                    callback.addDanmaku(copyWriting, 0xFF6699, textSize = 20, type = 1, id = UUID.randomUUID().toString())
                }
            }
            cmd.startsWith("NOTICE_MSG") -> {
                val data = json.optJSONObject("data")
                val msg = data?.optString("msg_common", "") ?: ""
                if (msg.isNotEmpty()) {
                    callback.addDanmaku(msg, 0xFF6699, textSize = 18, type = 1, id = UUID.randomUUID().toString())
                }
            }
            cmd == "ROOM_CHANGE" -> {
                val data = json.optJSONObject("data")
                val title = data?.optString("title", "") ?: ""
                if (title.isNotEmpty()) {
                    callback.updateTitle(title)
                }
            }
        }
    }

    fun close() {
        isClosed = true
        stopHeartbeat()
        try {
            webSocket?.cancel()
        } catch (_: Exception) {}
        webSocket = null
        try {
            scheduler.shutdownNow()
        } catch (_: Exception) {}
    }

    private class MessageData(
        private val data: ByteArray,
        private val headerSize: Short = 16,
        private val protocolVersion: Short = 1,
        private val actionCode: Int,
        private val sequence: Int = 1
    ) {
        fun toByteString(): ByteString {
            val totalSize = headerSize + data.size
            val buffer = ByteBuffer.allocate(totalSize)
            buffer.putInt(totalSize)
            buffer.putShort(headerSize)
            buffer.putShort(protocolVersion)
            buffer.putInt(actionCode)
            buffer.putInt(sequence)
            buffer.put(data)
            return ByteString.of(*buffer.array())
        }
    }
}
