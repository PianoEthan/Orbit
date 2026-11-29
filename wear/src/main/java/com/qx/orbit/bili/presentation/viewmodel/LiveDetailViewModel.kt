package com.qx.orbit.bili.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.EmoteApi
import com.qx.orbit.bili.data.api.LiveApi
import com.qx.orbit.bili.data.model.LivePlayInfo
import com.qx.orbit.bili.data.model.LiveRoom
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.presentation.player.LiveDanmakuItem
import com.qx.orbit.bili.presentation.player.LiveDanmakuEmote
import com.qx.orbit.bili.presentation.player.PlayerCallback
import com.qx.orbit.bili.presentation.player.PlayerDanmuClientListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

import java.util.ArrayDeque
import java.util.UUID
import com.qx.orbit.bili.data.api.BiliApiService
import com.qx.orbit.bili.data.remote.Result
import com.qx.orbit.bili.util.SharedPreferencesUtil

data class EmoteInline(
    val url: String,
    val width: Int,
    val height: Int
)

data class DanmakuMessage(
    val id: String,
    val text: String,
    val color: Int = 0xFFFFFF,
    val isSystem: Boolean = false,
    val emotes: Map<String, EmoteInline>? = null,
    val singleEmote: EmoteInline? = null
)

class LiveDetailViewModel : ViewModel() {
    private val _room = MutableStateFlow<LiveRoom?>(null)
    val room: StateFlow<LiveRoom?> = _room.asStateFlow()

    private val _playInfo = MutableStateFlow<LivePlayInfo?>(null)
    val playInfo: StateFlow<LivePlayInfo?> = _playInfo.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _recommended = MutableStateFlow<List<LiveRoom>>(emptyList())
    val recommended: StateFlow<List<LiveRoom>> = _recommended.asStateFlow()

    private val _isRecommendedLoading = MutableStateFlow(false)
    private var recommendPage = 1

    private val _danmakuList = MutableStateFlow<List<DanmakuMessage>>(emptyList())
    val danmakuList: StateFlow<List<DanmakuMessage>> = _danmakuList.asStateFlow()

    private val _danmakuCount = MutableStateFlow(0)
    val danmakuCount: StateFlow<Int> = _danmakuCount.asStateFlow()

    private val _emotes = MutableStateFlow<List<EmoteApi.EmotePackage>?>(null)
    val emotes: StateFlow<List<EmoteApi.EmotePackage>?> = _emotes.asStateFlow()

    private var webSocket: okhttp3.WebSocket? = null
    private var danmuListener: PlayerDanmuClientListener? = null
    private var connectJob: kotlinx.coroutines.Job? = null
    private var danmuHostIndex = 0
    private val danmakuBuffer = ArrayDeque<DanmakuMessage>(200)
    private val danmakuIds = HashSet<String>(200)
    private var emoteIndex: Map<String, EmoteInline> = emptyMap()
    private var emotePattern = Regex("\\[[^\\]]+\\]")
    private var roomGeneration = 0
    private var danmakuActive = true

    fun setDanmakuActive(active: Boolean) {
        if (danmakuActive == active) return
        danmakuActive = active
        if (active) _room.value?.roomid?.let(::connectDanmaku)
        else closeDanmaku()
    }

    private fun closeDanmaku() {
        connectJob?.cancel()
        connectJob = null
        try {
            danmuListener?.close()
            webSocket?.close(1000, "pause")
        } catch (_: Exception) {}
        danmuListener = null
        webSocket = null
    }

    fun loadRoom(roomId: Long) {
        val generation = ++roomGeneration
        viewModelScope.launch {
            _error.value = null
            try {
                closeDanmaku()
                danmuHostIndex = 0
                danmakuBuffer.clear()
                danmakuIds.clear()
                _danmakuList.value = emptyList()
                _danmakuCount.value = 0
                emoteIndex = emptyMap()
                _emotes.value = null

                val roomInfo = LiveApi.getRoomInfo(roomId)
                if (generation != roomGeneration) return@launch
                _room.value = roomInfo
                if (roomInfo != null) {
                    val play = LiveApi.getRoomPlayInfo(roomId, 250)
                    if (generation != roomGeneration) return@launch
                    _playInfo.value = play
                    loadRecommended()
                    if (danmakuActive) connectDanmaku(roomId)
                    // Fetch host user info for avatar
                    launch {
                        try {
                            val biliApi = BiliApiService.create()
                            when (val cardResult = biliApi.getUserCard(roomInfo.uid)) {
                                is Result.Success -> {
                                    if (generation != roomGeneration) return@launch
                                    val card = cardResult.data.asJsonObject
                                        .getAsJsonObject("data")
                                        ?.getAsJsonObject("card")
                                    if (card != null) {
                                        val name = card.get("name")?.asString
                                        val face = card.get("face")?.asString
                                        if (!name.isNullOrEmpty() || !face.isNullOrEmpty()) {
                                            _room.value = _room.value?.copy(
                                                uname = name?.takeIf { it.isNotEmpty() } ?: _room.value?.uname ?: "",
                                                face = face?.takeIf { it.isNotEmpty() } ?: _room.value?.face ?: ""
                                            )
                                        }
                                    }
                                }
                                else -> {}
                            }
                        } catch (_: Exception) {}
                    }
                } else {
                    _error.value = "直播间不存在"
                }
            } catch (e: Exception) {
                if (generation == roomGeneration) _error.value = e.message ?: "加载失败"
            }
        }
    }

    private fun connectDanmaku(roomId: Long) {
        if (!danmakuActive || webSocket != null || connectJob?.isActive == true) return
        connectJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val danmuInfo = LiveApi.getDanmuInfo(roomId) ?: return@launch
                val host = danmuInfo.host_list?.getOrNull(danmuHostIndex) ?: return@launch
                val token = danmuInfo.token ?: return@launch
                val wssPort = host.wss_port
                val hostName = host.host ?: return@launch

                val url = "wss://$hostName:$wssPort/sub"
                val buvid = CookieManager.getCookie().split("; ")
                    .find { it.startsWith("buvid3=") }?.substringAfter("=") ?: ""
                val mid = CookieManager.getMid()

                val callback = object : PlayerCallback {
                    override fun addDanmaku(text: String, color: Int, textSize: Int, type: Int, borderColor: Int, senderName: String, emotes: Map<String, EmoteInline>?, singleEmote: EmoteInline?, id: String) {
                        addDanmakuBatch(listOf(LiveDanmakuItem(
                            text, color, textSize, type, borderColor, senderName,
                            emotes?.mapValues { (_, emote) -> LiveDanmakuEmote(emote.url, emote.width, emote.height) },
                            singleEmote?.let { LiveDanmakuEmote(it.url, it.width, it.height) }, id,
                        )))
                    }

                    override fun addDanmakuBatch(items: List<LiveDanmakuItem>) {
                        var added = 0
                        for (item in items) {
                            if (item.text.isBlank() && item.singleEmote == null) continue
                            val id = item.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                            if (id in danmakuIds) continue
                            val resolvedEmotes = item.emotes?.mapValues { (_, emote) -> EmoteInline(emote.url, emote.width, emote.height) }
                                ?: emoteIndex.takeIf { it.isNotEmpty() && emotePattern.containsMatchIn(item.text) }?.let { index ->
                                    val matched = mutableMapOf<String, EmoteInline>()
                                    emotePattern.findAll(item.text).forEach { match -> index[match.value]?.let { matched[match.value] = it } }
                                    matched.takeIf { it.isNotEmpty() }
                                }
                            danmakuIds += id
                            danmakuBuffer.addLast(DanmakuMessage(
                                id = id,
                                text = item.text,
                                color = item.color,
                                emotes = resolvedEmotes,
                                singleEmote = item.singleEmote?.let { EmoteInline(it.url, it.width, it.height) },
                            ))
                            added++
                        }
                        while (danmakuBuffer.size > 200) {
                            danmakuIds -= danmakuBuffer.removeFirst().id
                        }
                        if (added > 0) {
                            _danmakuList.value = ArrayList(danmakuBuffer)
                            _danmakuCount.value += added
                        }
                    }

                    override var onlineNumber: String = ""

                    override fun updateTitle(title: String) {
                        _room.value = _room.value?.copy(title = title)
                    }
                }

                val listener = PlayerDanmuClientListener(
                    roomId = roomId,
                    uid = mid,
                    buvid = buvid,
                    key = token,
                    callback = callback,
                    onReconnectRequest = { delayMillis ->
                        connectJob = viewModelScope.launch {
                            delay(delayMillis)
                            val hostCount = danmuInfo.host_list?.size ?: 0
                            if (hostCount > 1) danmuHostIndex = (danmuHostIndex + 1) % hostCount
                            if (danmakuActive) connectDanmaku(roomId)
                        }
                    },
                    onAuthenticated = { danmuHostIndex = 0 },
                    advancedEnabled = SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true),
                )
                danmuListener = listener

                val request = Request.Builder()
                    .url(url)
                    .header("Cookie", CookieManager.getCookie())
                    .header("Origin", "https://live.bilibili.com")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36")
                    .build()
                webSocket = HttpClient.client.newWebSocket(request, listener)
                Log.d("BiliApi", "LiveDetail danmaku WS connecting to $url, uid=$mid, roomid=$roomId")
            } catch (e: Exception) {
                Log.e("LiveDetail", "Danmaku connect error: ${e.message}")
            }
        }
    }

    fun sendDanmaku(text: String, roomId: Long, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = LiveApi.sendDanmaku(text, roomId)
            if (!result.ok) Log.e("LiveDetail", "Send danmaku failed: ${result.message}")
            withContext(Dispatchers.Main) { onResult(result.ok, result.message) }
        }
    }

    fun sendLiveEmote(emoticonUnique: String, roomId: Long, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = LiveApi.sendLiveEmote(emoticonUnique, roomId)
            withContext(Dispatchers.Main) { onResult(result.ok, result.message) }
        }
    }

    fun loadEmotes(roomId: Long) {
        if (_emotes.value != null) return
        val generation = roomGeneration
        viewModelScope.launch {
            try {
                val pkgs = LiveApi.getLiveEmoticons(roomId = roomId)
                if (generation != roomGeneration || _room.value?.roomid != roomId) return@launch
                val packages = pkgs.map { pkg ->
                    EmoteApi.EmotePackage(
                        id = pkg.pkgId,
                        text = pkg.pkgName,
                        url = pkg.currentCover,
                        type = pkg.pkgType,
                        attr = pkg.pkgPerm,
                        emotes = pkg.emoticons.map { e ->
                            EmoteApi.Emote(
                                id = e.emoticonId.toInt(),
                                packageId = pkg.pkgId,
                                name = e.emoji.let { if (it.startsWith("[") && it.endsWith("]")) it else "[$it]" },
                                url = e.url.replace("http://", "https://"),
                                emoticonUnique = e.emoticonUnique,
                                meta = EmoteApi.Emote.EmoteMeta(
                                    size = if (e.width > 0) e.height / e.width else 1
                                )
                            )
                        }
                    )
                }
                emoteIndex = buildMap {
                    pkgs.forEach { pkg ->
                        pkg.emoticons.forEach { emote ->
                            val name = emote.emoji.let { if (it.startsWith("[") && it.endsWith("]")) it else "[$it]" }
                            put(name, EmoteInline(emote.url.replace("http://", "https://"), emote.width, emote.height))
                        }
                    }
                }
                _emotes.value = packages
            } catch (_: Exception) {}
        }
    }

    fun loadRecommended() {
        if (_isRecommendedLoading.value) return
        _isRecommendedLoading.value = true
        viewModelScope.launch {
            try {
                val list = LiveApi.getRecommend(recommendPage)
                if (!list.isNullOrEmpty()) {
                    _recommended.value = _recommended.value + list
                    recommendPage++
                }
            } catch (_: Exception) {} finally {
                _isRecommendedLoading.value = false
            }
        }
    }

    fun getStreamUrl(): String? {
        val play = _playInfo.value ?: return null
        val codec = play.playurl_info?.playurl?.stream
            ?.firstOrNull()?.format?.firstOrNull()?.codec?.firstOrNull() ?: return null
        val urlInfo = codec.urlInfo.firstOrNull() ?: return null
        return urlInfo.host + codec.base_url + urlInfo.extra
    }

    fun getLiveStartTime(): Long {
        return _playInfo.value?.live_time ?: 0L
    }

    override fun onCleared() {
        roomGeneration++
        danmakuActive = false
        closeDanmaku()
        super.onCleared()
    }
}
