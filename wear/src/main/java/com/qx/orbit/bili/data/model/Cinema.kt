package com.qx.orbit.bili.data.model

enum class CinemaCategory(val title: String, val seasonType: Int) {
    MOVIE("电影", 2),
    TV("电视剧", 5),
    DOCUMENTARY("纪录片", 3),
    VARIETY("综艺", 7)
}

enum class CinemaSort(val title: String, val order: Int) {
    PLAY("最多播放", 2),
    UPDATE("最近更新", 0),
    FOLLOW("最多追剧", 3),
    SCORE("最高评分", 4),
    RELEASE("最新上映", 6)
}

data class CinemaPage(
    val items: List<VideoCard> = emptyList(),
    val hasMore: Boolean = false
)

internal fun Bangumi.Progress?.cinemaProgressText(): String {
    if (this == null || last_ep_index.isBlank()) return "从未看过"
    val episode = if (last_ep_index.toIntOrNull() != null) "第${last_ep_index}集" else last_ep_index
    val progress = if (last_time < 0) "已看完" else StringUtil.toTime(last_time.toInt())
    return "看到 $episode $progress"
}
