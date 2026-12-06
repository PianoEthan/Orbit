package com.qx.orbit.bili.data.api

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.qx.orbit.bili.data.model.ApiResponse
import com.qx.orbit.bili.data.model.CinemaCategory
import com.qx.orbit.bili.data.model.CinemaPage
import com.qx.orbit.bili.data.model.CinemaSort
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.util.fixCoverUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.Request
import java.io.IOException

object CinemaApi {
    suspend fun getCatalog(
        category: CinemaCategory,
        page: Int,
        sort: CinemaSort = CinemaSort.PLAY
    ): CinemaPage = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(catalogUrl(category, page, sort)).build()
        HttpClient.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("影视加载失败（HTTP ${response.code}）")
            parseCatalog(response.body.string())
        }
    }

    internal fun catalogUrl(category: CinemaCategory, page: Int, sort: CinemaSort): HttpUrl =
        HttpUrl.Builder()
            .scheme("https")
            .host("api.bilibili.com")
            .addPathSegments("pgc/season/index/result")
            .addQueryParameter("type", "1")
            .addQueryParameter("season_type", category.seasonType.toString())
            .addQueryParameter("st", category.seasonType.toString())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("pagesize", "15")
            .addQueryParameter("order", sort.order.toString())
            .addQueryParameter("sort", "0")
            .build()

    internal fun parseCatalog(json: String): CinemaPage {
        val response: ApiResponse<IndexData> = GsonConfig.gson.fromJson(
            json, object : TypeToken<ApiResponse<IndexData>>() {}.type
        )
        if (!response.isSuccess) throw IOException(response.message?.takeIf { it.isNotBlank() } ?: "影视加载失败（${response.code}）")
        val data = response.data ?: throw IOException("影视响应缺少数据")
        val cards = data.list.orEmpty().filter { it.seasonId > 0 }.map { item ->
            VideoCard(
                title = item.title.orEmpty(),
                cover = item.cover.orEmpty().fixCoverUrl(),
                type = "cinema",
                aid = item.seasonId,
                seasonId = item.seasonId,
                upName = item.indexShow?.takeIf { it.isNotBlank() } ?: item.subtitle.orEmpty(),
                view = item.order?.takeIf { it.isNotBlank() }
                    ?: item.score?.takeIf { it.toFloatOrNull()?.let { score -> score > 0f } == true }
                        ?.let { "${it}分" } ?: item.badge.orEmpty()
            )
        }
        return CinemaPage(cards, data.hasNext == 1)
    }

    private data class IndexData(
        @SerializedName("has_next") val hasNext: Int = 0,
        val list: List<IndexItem>? = null
    )

    private data class IndexItem(
        @SerializedName("season_id") val seasonId: Long = 0,
        val title: String? = null,
        val cover: String? = null,
        @SerializedName("index_show") val indexShow: String? = null,
        @SerializedName("subTitle") val subtitle: String? = null,
        val score: String? = null,
        val order: String? = null,
        val badge: String? = null
    )
}
