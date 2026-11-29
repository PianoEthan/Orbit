package com.qx.orbit.bili.data.api

import com.qx.orbit.bili.data.model.*
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.data.remote.HttpClient
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.google.protobuf.CodedInputStream
import com.google.protobuf.WireFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import java.io.EOFException
import java.io.InputStream

object DanmakuApi {

    internal data class SendDanmakuData(
        @SerializedName("dmid") val dmid: Long = 0
    )

    suspend fun sendDanmaku(
        cid: Long,
        msg: String,
        bvid: String,
        progress: Int,
        color: Int,
        mode: Int
    ): Int = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("oid", cid.toString())
            .add("type", "1")
            .add("msg", msg)
            .add("bvid", bvid)
            .add("progress", progress.toString())
            .add("color", color.toString())
            .add("mode", mode.toString())
            .add("csrf", CookieManager.getCsrf())
            .build()
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/v2/dm/post")
            .post(body)
            .addHeader("Cookie", CookieManager.getCookie())
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://www.bilibili.com/")
            .build()
        val json = HttpClient.client.newCall(request).execute().body?.string() ?: ""
        val type = object : TypeToken<ApiResponse<SendDanmakuData>>() {}.type
        val resp: ApiResponse<SendDanmakuData>? = GsonConfig.gson.fromJson(json, type)
        resp?.code ?: -1
    }

    suspend fun likeDanmaku(dmid: Long, cid: Long, op: Int): Int = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("dmid", dmid.toString())
            .add("oid", cid.toString())
            .add("op", op.toString())
            .add("csrf", CookieManager.getCsrf())
            .build()
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/v2/dm/thumbup/add")
            .post(body)
            .addHeader("Cookie", CookieManager.getCookie())
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://www.bilibili.com/")
            .build()
        val json = HttpClient.client.newCall(request).execute().body?.string() ?: ""
        val type = object : TypeToken<ApiResponse<*>>() {}.type
        val resp: ApiResponse<*>? = GsonConfig.gson.fromJson(json, type)
        resp?.code ?: -1
    }

    suspend fun recallDanmaku(dmid: Long, cid: Long): Int = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("dmid", dmid.toString())
            .add("oid", cid.toString())
            .add("csrf", CookieManager.getCsrf())
            .build()
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/dm/recall")
            .post(body)
            .addHeader("Cookie", CookieManager.getCookie())
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://www.bilibili.com/")
            .build()
        val json = HttpClient.client.newCall(request).execute().body?.string() ?: ""
        val type = object : TypeToken<ApiResponse<*>>() {}.type
        val resp: ApiResponse<*>? = GsonConfig.gson.fromJson(json, type)
        resp?.code ?: -1
    }

    suspend fun getVideoDanmakuSegments(
        aid: Long,
        cid: Long,
        requireComplete: Boolean = false
    ): List<DmSegMobileReply> {
        val segments = mutableListOf<DmSegMobileReply>()
        val complete = forEachVideoDanmakuSegment(aid, cid, requireComplete) { segments.add(it) }
        return if (complete) segments else emptyList()
    }

    internal suspend fun forEachVideoDanmakuSegment(
        aid: Long,
        cid: Long,
        requireComplete: Boolean,
        onSegment: (DmSegMobileReply) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val count = try {
            getVideoDanmakuSegmentCount(aid, cid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: if (requireComplete) return@withContext false else 1

        for (first in 1..count step MAX_CONCURRENT_SEGMENT_REQUESTS) {
            val last = first + minOf(count - first, MAX_CONCURRENT_SEGMENT_REQUESTS - 1)
            val batch = coroutineScope {
                (first..last).map { index ->
                    async {
                        try {
                            getVideoDanmakuSegment(aid, cid, index)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll()
            }
            for (segment in batch) {
                if (segment != null) onSegment(segment)
                else if (requireComplete) return@withContext false
            }
        }
        true
    }

    suspend fun getVideoDanmakuSegment(aid: Long, cid: Long, segmentIndex: Int): DmSegMobileReply? = withContext(Dispatchers.IO) {
        val baseUrl = "https://api.bilibili.com/x/v2/dm/wbi/web/seg.so?type=1&oid=$cid&pid=$aid&segment_index=$segmentIndex"
        val url = ConfInfoApi.signWBI(baseUrl)
        val request = Request.Builder().url(url)
            .addHeader("Cookie", CookieManager.getCookie())
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://www.bilibili.com/")
            .build()
        HttpClient.client.newCall(request).execute().use { response ->
            if (response.isSuccessful) parseDmSegMobileReply(response.body.byteStream()) else null
        }
    }

    private suspend fun getVideoDanmakuSegmentCount(aid: Long, cid: Long): Int? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/v2/dm/web/view?type=1&oid=$cid&pid=$aid")
            .addHeader("Cookie", CookieManager.getCookie())
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://www.bilibili.com/")
            .build()
        HttpClient.client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                parseDanmakuSegmentCount(CodedInputStream.newInstance(response.body.byteStream())).takeIf { it > 0 }
            } else null
        }
    }

    private fun parseDanmakuSegmentCount(input: CodedInputStream): Int {
        while (!input.isAtEnd) {
            val tag = input.readTag()
            if (tag == 0) break
            if (WireFormat.getTagFieldNumber(tag) == DM_SEGMENT_CONFIG_FIELD_NUMBER) {
                val length = input.readRawVarint32()
                val oldLimit = input.pushLimit(length)
                while (!input.isAtEnd) {
                    val configTag = input.readTag()
                    if (configTag == 0) break
                    if (WireFormat.getTagFieldNumber(configTag) == DM_SEGMENT_TOTAL_FIELD_NUMBER) {
                        val total = input.readInt64().toInt()
                        input.popLimit(oldLimit)
                        return total
                    }
                    input.skipField(configTag)
                }
                input.popLimit(oldLimit)
            } else {
                input.skipField(tag)
            }
        }
        return 0
    }

    internal fun parseDmSegMobileReply(stream: InputStream): DmSegMobileReply {
        val input = CodedInputStream.newInstance(stream)
        val elems = mutableListOf<DanmakuElem>()
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            if (WireFormat.getTagFieldNumber(tag) == 1 &&
                WireFormat.getTagWireType(tag) == WireFormat.WIRETYPE_LENGTH_DELIMITED
            ) {
                val oldLimit = input.pushLimit(input.readRawVarint32())
                elems.add(parseDanmakuElem(input))
                if (input.bytesUntilLimit != 0) throw EOFException("Incomplete danmaku entry")
                input.popLimit(oldLimit)
            } else {
                input.skipField(tag)
            }
        }
        return DmSegMobileReply(elems)
    }

    private fun parseDanmakuElem(input: CodedInputStream): DanmakuElem {
        var id = 0L
        var progress = 0
        var mode = 1
        var fontsize = 25
        var color = 0
        var midHash = ""
        var content = ""
        var ctime = 0L
        var weight = 0
        var action = ""
        var pool = 0
        var idStr = ""
        var attr = 0
        var animation = ""
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> id = input.readInt64()
                2 -> progress = input.readInt32()
                3 -> mode = input.readInt32()
                4 -> fontsize = input.readInt32()
                5 -> color = input.readUInt32()
                6 -> midHash = input.readString()
                7 -> content = input.readString()
                8 -> ctime = input.readInt64()
                9 -> weight = input.readInt32()
                10 -> action = input.readString()
                11 -> pool = input.readInt32()
                12 -> idStr = input.readString()
                13 -> attr = input.readInt32()
                22 -> animation = input.readString()
                else -> input.skipField(tag)
            }
        }
        return DanmakuElem(
            id = id, progress = progress, mode = mode, fontsize = fontsize,
            color = color, midHash = midHash, content = content, ctime = ctime,
            weight = weight, action = action, pool = pool, idStr = idStr,
            attr = attr, animation = animation
        )
    }

    private const val MAX_CONCURRENT_SEGMENT_REQUESTS = 4
    private const val DM_SEGMENT_CONFIG_FIELD_NUMBER = 4
    private const val DM_SEGMENT_TOTAL_FIELD_NUMBER = 2
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36"
}
