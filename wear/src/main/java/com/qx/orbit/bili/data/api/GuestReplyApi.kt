package com.qx.orbit.bili.data.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.qx.orbit.bili.data.model.ApiResponse
import com.qx.orbit.bili.data.remote.BilibiliApiException
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.data.remote.Result
import com.qx.orbit.bili.data.remote.ResultCallAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.QueryMap

/** 游客主评论读取端点。评论子楼仍由 ReplyApi 的已登录/原端点路径处理。 */
internal object GuestReplyApi {
    private val service by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://api.bilibili.com/")
            .client(HttpClient.client)
            .addCallAdapterFactory(ResultCallAdapterFactory())
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create(GsonConfig.gson))
            .build()
            .create(GuestReplyService::class.java)
    }

    internal suspend fun getRepliesPage(
        oid: Long,
        type: Int = ReplyApi.REPLY_TYPE_VIDEO,
        sort: Int = 1,
        nextOffset: String? = null,
        request: suspend (Map<String, String>, String) -> Result<JsonElement> = { params, cookie ->
            service.getReplies(params, cookie)
        }
    ): ReplyApi.ReplyPage = withContext(Dispatchers.IO) {
        require(oid > 0L) { "评论主体 ID 无效" }
        val params = buildParams(oid, type, sort, nextOffset)
        // 显式空 Cookie，阻止 HttpClient 的拦截器补入当前会话 Cookie。
        val jsonElement = when (val result = request(params, "")) {
            is Result.Success -> result.data
            is Result.Error -> throw result.exception
        }
        parsePage(jsonElement, oid, type)
    }

    internal fun buildParams(oid: Long, type: Int, sort: Int, nextOffset: String?): Map<String, String> {
        val params = linkedMapOf(
            "oid" to oid.toString(),
            "type" to type.toString(),
            "mode" to (sort + 2).toString()
        )
        if (nextOffset != null) {
            params["pagination_str"] = JsonObject().apply {
                addProperty("offset", nextOffset)
            }.toString()
        }
        return params
    }

    private fun parsePage(jsonElement: JsonElement, oid: Long, type: Int): ReplyApi.ReplyPage {
        val typeToken = object : TypeToken<ApiResponse<ReplyApi.ReplyLazyData>>() {}.type
        val response: ApiResponse<ReplyApi.ReplyLazyData>? = GsonConfig.gson.fromJson(jsonElement, typeToken)
        val data = response?.data?.takeIf { response.isSuccess }
            ?: throw BilibiliApiException(
                code = response?.code ?: -1,
                message = response?.message ?: "加载评论失败"
            )
        val isDynamic = type == ReplyApi.REPLY_TYPE_DYNAMIC || type == ReplyApi.REPLY_TYPE_DYNAMIC_CHILD
        val upMid = data.upper?.mid ?: 0L
        val top = data.top_replies.orEmpty().filterNotNull()
            .map { ReplyApi.parseReply(it, isDynamic, oid, upMid, currentMid = 0L).copy(isTop = true) }
            .distinctBy { it.rpid }
        val topIds = top.mapTo(HashSet()) { it.rpid }
        val normal = data.replies.orEmpty().filterNotNull()
            .filter { it.rpid !in topIds }
            .map { ReplyApi.parseReply(it, isDynamic, oid, upMid, currentMid = 0L) }
            .distinctBy { it.rpid }
        val cursor = data.cursor
        val nextOffset = cursor?.takeUnless { it.is_end }?.pagination_reply?.next_offset
            ?.takeIf { it.isNotBlank() }
        val hasMore = if (cursor == null) normal.isNotEmpty() else !cursor.is_end && nextOffset != null
        return ReplyApi.ReplyPage(
            replies = top + normal,
            hasMore = hasMore,
            nextOffset = nextOffset
        )
    }

    private interface GuestReplyService {
        @GET("https://api.bilibili.com/x/v2/reply/main")
        suspend fun getReplies(
            @QueryMap params: Map<String, String>,
            @Header("Cookie") cookie: String
        ): Result<JsonElement>
    }
}
