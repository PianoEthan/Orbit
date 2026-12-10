package com.qx.orbit.bili.core.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.winhttp.WinHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

class WindowsBilibiliCatalog : AutoCloseable {
    private val client = HttpClient(WinHttp) {
        expectSuccess = true
        install(HttpTimeout) {
            requestTimeoutMillis = 16_000
            connectTimeoutMillis = 8_000
        }
    }

    suspend fun loadPopular(page: Int): List<CoreVideo> {
        require(page > 0)
        val data = getData("web-interface/popular", "pn" to page.toString(), "ps" to "20")
        return data.entries("list").mapNotNull { it.toVideo() }
    }

    suspend fun loadDetails(video: CoreVideo): CoreVideoDetails {
        val data = getData("web-interface/view", "bvid" to video.bvid)
        val stats = data["stat"] as? JsonObject
        val owner = data["owner"] as? JsonObject
        return CoreVideoDetails(
            video = data.toVideo() ?: video,
            description = data.text("desc").orEmpty(),
            durationSeconds = data.number("duration").toInt(),
            viewCount = stats?.number("view") ?: 0,
            likeCount = stats?.number("like") ?: 0,
            replyCount = stats?.number("reply") ?: 0,
            pages = data.entries("pages").map { page ->
                CoreVideoPage(
                    page = page.number("page").toInt(),
                    part = page.text("part").orEmpty(),
                    cid = page.number("cid"),
                    durationSeconds = page.number("duration").toInt(),
                )
            },
            ownerMid = owner?.number("mid") ?: 0,
            ownerAvatar = owner?.text("face").orEmpty(),
        )
    }

    suspend fun loadPlaybackUrls(bvid: String, cid: Long): List<String> {
        require(cid > 0)
        val data = getData(
            "player/playurl",
            "bvid" to bvid,
            "cid" to cid.toString(),
            "qn" to "32",
            "fnval" to "1",
        )
        val urls = data.entries("durl").mapNotNull { it.text("url") }
        check(urls.isNotEmpty() && urls.all { it.startsWith("https://") }) { "当前视频没有可用的播放地址" }
        return urls
    }

    override fun close() = client.close()

    private suspend fun getData(endpoint: String, vararg parameters: Pair<String, String>): JsonObject {
        val body = try {
            client.get("https://api.bilibili.com/x/$endpoint") {
                header("Referer", "https://www.bilibili.com/")
                header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                for ((name, value) in parameters) parameter(name, value)
            }.bodyAsText()
        } catch (error: ClientRequestException) {
            val message = when (error.response.status.value) {
                412 -> "请求被风控拦截，请稍后重试"
                429 -> "请求过于频繁，请稍后重试"
                else -> throw error
            }
            throw IllegalStateException(message, error)
        }
        val envelope = Json.parseToJsonElement(body) as? JsonObject ?: error("响应格式错误")
        val code = envelope.text("code")?.toIntOrNull() ?: error("响应缺少状态码")
        check(code == 0) { envelope.text("message")?.takeIf(String::isNotBlank) ?: "请求失败（$code）" }
        return envelope["data"] as? JsonObject ?: error("响应缺少数据")
    }

    private fun JsonObject.toVideo(): CoreVideo? {
        val id = number("aid").takeIf { it > 0 } ?: return null
        val bvid = text("bvid")?.takeIf(String::isNotBlank) ?: return null
        val title = text("title")?.takeIf(String::isNotBlank) ?: return null
        val cover = text("pic").orEmpty()
        val duration = number("duration")
        return CoreVideo(
            id = id,
            bvid = bvid,
            title = title,
            cover = when {
                cover.startsWith("//") -> "https:$cover"
                cover.startsWith("http://") -> cover.replaceFirst("http://", "https://")
                else -> cover
            },
            author = (get("owner") as? JsonObject)?.text("name").orEmpty(),
            cid = number("cid"),
            durationText = if (duration > 0) "${duration / 60}:${(duration % 60).toString().padStart(2, '0')}" else "",
            viewText = (get("stat") as? JsonObject)?.number("view")?.takeIf { it > 0 }?.toString().orEmpty(),
        )
    }

    private fun JsonObject.entries(name: String): List<JsonObject> =
        (get(name) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

    private fun JsonObject.text(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.number(name: String): Long = text(name)?.toLongOrNull() ?: 0
}
