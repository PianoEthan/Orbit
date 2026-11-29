package com.qx.orbit.bili.presentation.player

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.qx.orbit.bili.presentation.viewmodel.EmoteInline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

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
        id: String = "",
    )

    fun addDanmakuBatch(items: List<LiveDanmakuItem>) {
        for (item in items) {
            addDanmaku(
                item.text, item.color, item.textSize, item.type, item.borderColor, item.senderName,
                item.emotes?.mapValues { (_, emote) -> EmoteInline(emote.url, emote.width, emote.height) },
                item.singleEmote?.let { EmoteInline(it.url, it.width, it.height) },
                item.id,
            )
        }
    }

    var onlineNumber: String
    fun updateTitle(title: String)
}

class PlayerDanmuClientListener(
    private val roomId: Long,
    private val uid: Long,
    private val buvid: String,
    private val key: String,
    private val callback: PlayerCallback,
    private val onReconnectRequest: ((Long) -> Unit)? = null,
    private val onAuthenticated: (() -> Unit)? = null,
    private val advancedEnabled: Boolean = true,
    private val lowPriorityEnabled: Boolean = true,
) : WebSocketListener() {
    companion object {
        private const val TAG = "BiliApi"
        private const val HEARTBEAT_INTERVAL = 25L
    }

    @Volatile
    private var isClosed = false
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var heartbeatFuture: ScheduledFuture<*>? = null
    @Volatile
    private var webSocket: WebSocket? = null
    private var reconnectRequested = false
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var authenticatedNotificationPending = false
    private val pipelineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val reconnectPolicy = LiveReconnectPolicy()
    private var stableAuthJob: Job? = null
    private val pipeline = LiveDanmakuPipeline(
        scope = pipelineScope,
        onBatch = { items -> mainHandler.post { if (!isClosed) callback.addDanmakuBatch(items) } },
        onOnline = { value -> mainHandler.post { if (!isClosed) callback.onlineNumber = value } },
        onTitle = { title -> mainHandler.post { if (!isClosed) callback.updateTitle(title) } },
        onAuthenticated = {
            startHeartbeat()
            stableAuthJob?.cancel()
            stableAuthJob = pipelineScope.launch {
                delay(30_000)
                reconnectPolicy.onAuthenticated()
            }
            reconnectPolicy.onAuthenticated()
            notifyAuthenticated()
        },
    )

    init {
        pipeline.setAdvancedEnabled(advancedEnabled)
        pipeline.setLowPriorityEnabled(lowPriorityEnabled)
    }

    private fun notifyAuthenticated() {
        if (authenticatedNotificationPending || isClosed) return
        authenticatedNotificationPending = true
        mainHandler.post {
            authenticatedNotificationPending = false
            if (!isClosed) onAuthenticated?.invoke()
        }
    }

    fun updateSettings(advancedEnabled: Boolean, lowPriorityEnabled: Boolean) {
        pipeline.setAdvancedEnabled(advancedEnabled)
        pipeline.setLowPriorityEnabled(lowPriorityEnabled)
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (isClosed) {
            webSocket.cancel()
            return
        }
        this.webSocket = webSocket
        reconnectRequested = false
        sendAuthPacket(webSocket)
    }

    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        if (!isClosed) pipeline.submit(bytes)
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        stopHeartbeat()
        try {
            webSocket.close(code, reason)
        } catch (_: Exception) {}
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        stopHeartbeat()
        if (!isClosed && code != 1000) requestReconnect()
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        stopHeartbeat()
        if (!isClosed) requestReconnect()
    }

    @Synchronized
    private fun requestReconnect() {
        if (isClosed || reconnectRequested) return
        reconnectRequested = true
        stableAuthJob?.cancel()
        val delayMillis = reconnectPolicy.onFailure()
        onReconnectRequest?.invoke(delayMillis)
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

    @Synchronized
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

    @Synchronized
    private fun stopHeartbeat() {
        heartbeatFuture?.cancel(false)
        heartbeatFuture = null
    }

    fun close() {
        if (isClosed) return
        isClosed = true
        stopHeartbeat()
        pipeline.close()
        pipelineScope.cancel()
        stableAuthJob?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        try {
            webSocket?.cancel()
        } catch (_: Exception) {}
        webSocket = null
        scheduler.shutdownNow()
    }

    private class MessageData(
        private val data: ByteArray,
        private val headerSize: Short = 16,
        private val protocolVersion: Short = 1,
        private val actionCode: Int,
        private val sequence: Int = 1,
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
