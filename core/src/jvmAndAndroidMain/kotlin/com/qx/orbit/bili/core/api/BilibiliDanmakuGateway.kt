package com.qx.orbit.bili.core.api

import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

interface StreamingDanmakuGateway {
    suspend fun <T> withXmlDanmaku(cid: Long, consume: suspend (InputStream) -> T): T?
}

class BilibiliDanmakuGateway(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .build(),
    private val cookieProvider: () -> String = { "" },
    private val maxCompressedBytes: Long = 8L * 1024 * 1024,
    private val maxDecompressedBytes: Long = 32L * 1024 * 1024,
) : DanmakuGateway, StreamingDanmakuGateway {
    init {
        require(maxCompressedBytes > 0 && maxDecompressedBytes > 0)
    }

    override suspend fun loadXmlDanmaku(cid: Long): ByteArray? = withContext(Dispatchers.IO) {
        if (cid <= 0L) return@withContext null
        val request = danmakuRequest(cid)
        try {
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val bytes = response.use { if (it.isSuccessful) it.body.bytes() else null }
                            if (continuation.isActive) continuation.resume(bytes)
                        } catch (e: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(e)
                        }
                    }
                })
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun <T> withXmlDanmaku(cid: Long, consume: suspend (InputStream) -> T): T? = withContext(Dispatchers.IO) {
        if (cid <= 0L) return@withContext null
        val call = client.newCall(danmakuRequest(cid))
        val responseRef = AtomicReference<Response?>()
        try {
            val response = suspendCancellableCoroutine<Response?> { continuation ->
                continuation.invokeOnCancellation {
                    call.cancel()
                    responseRef.getAndSet(null)?.close()
                }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (!continuation.isActive) {
                            response.close()
                            return
                        }
                        if (!response.isSuccessful) {
                            response.close()
                            if (continuation.isActive) continuation.resume(null)
                            return
                        }
                        responseRef.set(response)
                        if (!continuation.isActive) {
                            responseRef.compareAndSet(response, null)
                            response.close()
                        } else {
                            continuation.resume(response)
                        }
                    }
                })
            }
            response?.use { active ->
                val body = active.body
                if (body.contentLength() > maxCompressedBytes) return@use null
                val compressed = BoundedInputStream(body.byteStream(), maxCompressedBytes)
                decodeBilibiliDanmakuStream(compressed, maxDecompressedBytes).use { decoded ->
                    consume(decoded)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun sendDanmaku(cid: Long, bvid: String, msg: String, progressMs: Long, color: Int, mode: Int, cookie: String, csrf: String): Boolean {
        require(cid > 0 && msg.isNotBlank() && msg.codePointCount(0, msg.length) <= CoreDanmaku.MAX_LENGTH) { "弹幕需为 1–${CoreDanmaku.MAX_LENGTH} 字" }
        require(cookie.isNotBlank() && csrf.isNotBlank()) { "请先登录" }
        val json = client.postBilibiliForm(
            "https://api.bilibili.com/x/v2/dm/post", cookie,
            mapOf(
                "oid" to cid.toString(), "type" to "1", "msg" to msg, "bvid" to bvid,
                "progress" to progressMs.toString(), "color" to color.toString(), "mode" to mode.toString(), "csrf" to csrf,
            ),
        )
        return json.get("code")?.asInt == 0
    }

    private fun danmakuRequest(cid: Long): Request {
        val effectiveCookie = BilibiliDeviceFingerprint.attachIfMissing(cookieProvider())
        return Request.Builder()
            .url("https://api.bilibili.com/x/v1/dm/list.so?oid=$cid")
            .header("User-Agent", BILIBILI_USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .apply { if (effectiveCookie.isNotBlank()) header("Cookie", effectiveCookie) }
            .build()
    }
}
