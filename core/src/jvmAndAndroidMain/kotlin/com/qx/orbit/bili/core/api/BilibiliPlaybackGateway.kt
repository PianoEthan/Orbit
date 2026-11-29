package com.qx.orbit.bili.core.api

import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

class BilibiliPlaybackGateway(
    private val client: OkHttpClient = OkHttpClient(),
    private val details: VideoGateway = BilibiliVideoGateway(client),
    private val cookieProvider: () -> String = { "" },
) : PlaybackGateway {
    override suspend fun resolve(video: CoreVideo): CorePlayback = resolveStream(video, 32, false)

    override suspend fun resolveQuality(video: CoreVideo, quality: Int): CorePlayback = resolveStream(video, quality, false)

    override suspend fun resolveStream(video: CoreVideo, quality: Int, preferProgressive: Boolean): CorePlayback {
        return resolveStreamForSession(video, quality, preferProgressive, cookieProvider())
    }

    private suspend fun resolveStreamForSession(
        video: CoreVideo,
        quality: Int,
        preferProgressive: Boolean,
        cookie: String,
        allowPgcDrmFallback: Boolean = true
    ): CorePlayback {
        require(quality > 0)
        val resolved = if (video.cid > 0) video else details.loadDetails(video).video
        require(resolved.cid > 0) { "缺少视频分集信息" }
        val params = mutableMapOf(
            "bvid" to resolved.bvid,
            "cid" to resolved.cid.toString(),
            "qn" to quality.toString(),
            "fnver" to "0",
            "fourk" to "1",
            "high_quality" to "1",
            "gaia_source" to "pre-load",
        )
        if (preferProgressive) {
            params["fnval"] = "1"
            params["platform"] = "html5"
        } else {
            params["fnval"] = "144"
        }
        if (cookie.isBlank()) params["try_look"] = "1"
        val data = if (resolved.episodeId > 0L) {
            params.remove("bvid")
            params["ep_id"] = resolved.episodeId.toString()
            params["avid"] = resolved.id.toString()
            params.remove("platform")
            fun playUrl(endpoint: String): String = endpoint.toHttpUrl().newBuilder()
                .apply { params.forEach { (key, value) -> addQueryParameter(key, value) } }
                .build().toString()

            val response = client.getBilibiliJson(playUrl("https://api.bilibili.com/pgc/player/web/playurl"), cookie)
            check(response.get("code")?.asInt == 0) { response.get("message")?.asString ?: "番剧播放解析失败" }
            val result = checkNotNull(response.obj("result") ?: response.obj("data")) { "番剧播放数据为空" }
            val videoInfo = result.obj("video_info")?.takeIf { it.hasPlayableStream() }
            if (allowPgcDrmFallback && videoInfo == null && result.obj("arc")?.isDrm() == true) {
                // 仅主端点明确标记 DRM 且没有可播放 video_info 时，允许一次 v2 回退。
                val fallback = client.getBilibiliJson(
                    playUrl("https://api.bilibili.com/pgc/player/web/v2/playurl"),
                    cookie
                )
                check(fallback.get("code")?.asInt == 0) { fallback.get("message")?.asString ?: "番剧播放解析失败" }
                val fallbackResult = checkNotNull(fallback.obj("result") ?: fallback.obj("data")) { "番剧播放数据为空" }
                fallbackResult.obj("video_info")?.takeIf { it.hasPlayableStream() } ?: fallbackResult
            } else {
                videoInfo ?: result
            }
        } else {
            // 未登录 try_look 可试看 1080p
            if (cookie.isBlank()) params["try_look"] = "1"
            val url = client.signedBilibiliUrl("https://api.bilibili.com/x/player/wbi/playurl", params, cookie)
            client.getBilibiliJson(url, cookie = cookie).requireBilibiliData()
        }
        val descriptions = data.get("accept_description")?.takeIf { it.isJsonArray }?.asJsonArray
        val qualities = data.get("accept_quality")?.takeIf { it.isJsonArray }?.asJsonArray?.mapIndexed { index, entry ->
            val id = entry.asInt
            val label = descriptions?.takeIf { index < it.size() }?.get(index)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
            CorePlaybackQuality(id, label.ifBlank { "画质 $id" })
        }.orEmpty().distinctBy { it.id }
        val dash = data.get("dash")?.takeIf { it.isJsonObject }?.asJsonObject
        val videoStreams = dash?.objects("video").orEmpty().filter {
            it.mediaUrl().isNotBlank() && (it.text("codecs").startsWith("avc") || it.get("codecid")?.asInt == 7)
        }
        val selectedId = videoStreams.mapNotNull { it.get("id")?.asInt }.let { ids ->
            ids.filter { it <= quality }.maxOrNull() ?: ids.minOrNull()
        }
        val selected = videoStreams.filter { it.get("id")?.asInt == selectedId }.maxByOrNull { it.bandwidth() }
        val audio = dash?.objects("audio").orEmpty().filter {
            it.mediaUrl().isNotBlank() && (it.text("codecs").startsWith("mp4a") || it.text("mimeType") == "audio/mp4" || it.text("mime_type") == "audio/mp4")
        }.maxByOrNull { it.bandwidth() }
        val urls: List<String>
        val videoBackups: List<String>
        val audioUrl: String?
        val audioBackups: List<String>
        val actualQuality: Int
        val segmentBackups: List<List<String>>
        if (selected != null) {
            check(audio != null) { "未获得兼容的音频流，暂不能播放该 DASH 视频" }
            urls = listOf(selected.mediaUrl())
            videoBackups = selected.backupUrls()
            segmentBackups = emptyList()
            audioUrl = audio.mediaUrl()
            audioBackups = audio.backupUrls()
            actualQuality = selectedId ?: quality
        } else {
            val progressive = data.objects("durl")
            urls = progressive.map { normalizeUrl(it.text("url")) }
            segmentBackups = progressive.map { item -> item.urls("backup_url", "backupUrl").map(::normalizeUrl).filter { it.startsWith("https://") }.distinct() }
            videoBackups = segmentBackups.firstOrNull().orEmpty()
            audioUrl = null
            audioBackups = emptyList()
            actualQuality = data.get("quality")?.takeUnless { it.isJsonNull }?.asInt ?: quality
        }
        check(urls.isNotEmpty() && urls.all { it.startsWith("https://") }) {
            "未获得兼容的播放流，该视频可能需要登录或设备暂不支持当前编码"
        }
        val available = if (qualities.any { it.id == actualQuality }) qualities
            else qualities + CorePlaybackQuality(actualQuality, "画质 $actualQuality")
        val durations = if (audioUrl == null) data.objects("durl").map { it.get("length")?.takeUnless { value -> value.isJsonNull }?.asLong ?: 0L } else emptyList()
        val playback = CorePlayback(resolved, urls, actualQuality, available, audioUrl, videoBackups, audioBackups, segmentBackups, durations)
        if (!preferProgressive || audioUrl != null) return playback
        val alternative = try {
            resolveStreamForSession(resolved, quality, false, cookie, allowPgcDrmFallback = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return playback
        }
        val mergedQualities = (alternative.qualities + playback.qualities).distinctBy { it.id }.sortedByDescending { it.id }
        return if (actualQuality < quality && alternative.quality > actualQuality) alternative.copy(qualities = mergedQualities)
            else playback.copy(qualities = mergedQualities)
    }

    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.objects(key: String): List<JsonObject> =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { item -> item.isJsonObject }?.asJsonObject }.orEmpty()

    private fun JsonObject.hasPlayableStream(): Boolean {
        if (objects("durl").any { normalizeUrl(it.text("url")).startsWith("https://") }) return true
        val dash = obj("dash") ?: return false
        val hasVideo = dash.objects("video").any {
            it.mediaUrl().isNotBlank() && (it.text("codecs").startsWith("avc") || it.get("codecid")?.asInt == 7)
        }
        val hasAudio = dash.objects("audio").any {
            it.mediaUrl().isNotBlank() &&
                (it.text("codecs").startsWith("mp4a") || it.text("mimeType") == "audio/mp4" || it.text("mime_type") == "audio/mp4")
        }
        return hasVideo && hasAudio
    }

    private fun JsonObject.isDrm(): Boolean =
        get("is_drm")?.takeUnless { it.isJsonNull }?.asBoolean == true

    private fun JsonObject.text(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    private fun JsonObject.bandwidth(): Long = get("bandwidth")?.takeUnless { it.isJsonNull }?.asLong ?: 0
    private fun JsonObject.mediaUrl(): String = normalizeUrl(text("baseUrl").ifBlank { text("base_url") }).takeIf { it.startsWith("https://") }.orEmpty()
    private fun JsonObject.urls(vararg names: String): List<String> = names.asSequence().flatMap { name ->
        get(name)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { value -> value.isJsonPrimitive }?.asString }.orEmpty().asSequence()
    }.toList()
    private fun JsonObject.backupUrls(): List<String> = urls("backup_url", "backupUrl").map(::normalizeUrl).filter { it.startsWith("https://") }
    private fun normalizeUrl(url: String): String = when {
        url.startsWith("http://") -> url.replaceFirst("http://", "https://")
        url.startsWith("//") -> "https:$url"
        else -> url
    }
}
