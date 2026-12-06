package com.qx.orbit.bili.data.api

import com.google.gson.JsonParser
import com.qx.orbit.bili.data.model.Bangumi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CinemaSearchFollowApiTest {
    @Test fun cinemaSearchPreservesLastPageMetadataAndAcceptsMissingResultsAtEnd() {
        val lastPage = SearchApi.parseSearchTypePage(JsonParser.parseString("""{"code":0,"data":{"page":1,"pagesize":20,"numPages":1,"numResults":7,"result":[{"season_id":42}]}}"""))!!
        assertFalse(lastPage.hasMore)
        assertEquals(1, lastPage.result.asJsonArray.size())
        for (resultField in listOf("", ",\"result\":null")) {
            val beyondEnd = SearchApi.parseSearchTypePage(JsonParser.parseString("""{"code":0,"data":{"page":2,"pagesize":20,"numPages":1,"numResults":7$resultField}}"""))!!
            assertFalse(beyondEnd.hasMore)
            assertEquals(0, beyondEnd.result.asJsonArray.size())
        }
        assertNull(SearchApi.parseSearchTypePage(JsonParser.parseString("""{"code":-412,"message":"请求被拦截"}""")))
        assertNull(SearchApi.parseSearchTypePage(JsonParser.parseString("""{"code":0,"data":{"v_voucher":"verification","result":[]}}""")))
    }

    @Test fun cinemaSearchUsesSeasonIdentityAndKeepsProgressAndHighlightedTitle() = runTest {
        val json = JsonParser.parseString("""[{"media_id":999,"season_id":42,"title":"<em class=\"keyword\">电影</em>","cover":"//img.test/cover","index_show":"全12集"}]""").asJsonArray.toList()
        val cards = SearchApi.getBangumisFromSearchResult(json, cinema = true) { id ->
            assertEquals(42L, id)
            Bangumi.Info(count = 12, user_status = Bangumi.UserStatus(progress = Bangumi.Progress(last_ep_index = "3", last_time = 754)))
        }
        assertEquals(1, cards.size)
        assertEquals(42L, cards.single().aid)
        assertEquals(42L, cards.single().seasonId)
        assertEquals("cinema", cards.single().type)
        assertEquals("看到 第3集 12:34", cards.single().view)
        assertEquals("https://img.test/cover", cards.single().cover)
        assertTrue(cards.single().title.contains("<em"))
    }

    @Test fun cinemaFollowingUsesSeasonIdentityAndDetectsEndSeparatelyFromApiFailure() = runTest {
        val json = """{"code":0,"data":{"list":[{"media_id":999,"season_id":42,"title":"电影","cover":"//img.test/cover","total_count":1}]}}"""
        val (status, cards) = BangumiApi.parseFollowingList(json, 2) { id ->
            assertEquals(42L, id)
            Bangumi.Info(count = 1, user_status = Bangumi.UserStatus(progress = Bangumi.Progress(last_ep_index = "全片", last_time = 754)))
        }
        assertEquals(0, status)
        assertEquals("cinema", cards.single().type)
        assertEquals(42L, cards.single().aid)
        assertEquals("全1集", cards.single().upName)
        assertEquals("看到 全片 12:34", cards.single().view)
        assertEquals(1, BangumiApi.parseFollowingList("""{"code":0,"data":{"list":[]}}""", 2) { null }.first)
        assertEquals(-1, BangumiApi.parseFollowingList("""{"code":-101,"message":"未登录"}""", 2) { null }.first)
    }

    @Test fun cinemaSearchDoesNotSwallowCancellation() = runTest {
        val input = JsonParser.parseString("""[{"season_id":42}]""").asJsonArray.toList()
        try {
            SearchApi.getBangumisFromSearchResult(input, cinema = true) { throw CancellationException("取消搜索") }
            fail("Search should propagate cancellation")
        } catch (expected: CancellationException) {
            assertEquals("取消搜索", expected.message)
        }
    }

    @Test fun cinemaSearchAndFollowingUseTheSameEpisodeAndTimeProgress() = runTest {
        val search = JsonParser.parseString("""[{"season_id":42}]""").asJsonArray.toList()
        val following = """{"code":0,"data":{"list":[{"season_id":42,"total_count":1}]}}"""
        val cases = listOf(
            Bangumi.Progress(last_ep_index = "全片", last_time = 754) to "看到 全片 12:34",
            Bangumi.Progress(last_ep_index = "全片", last_time = 3674) to "看到 全片 1:01:14",
            Bangumi.Progress(last_ep_index = "全片", last_time = 0) to "看到 全片 00:00",
            Bangumi.Progress(last_ep_index = "全片", last_time = -1) to "看到 全片 已看完",
            Bangumi.Progress(last_ep_index = "1", last_time = 754) to "看到 第1集 12:34",
            Bangumi.Progress() to "从未看过"
        )
        for ((progress, expected) in cases) {
            val info = Bangumi.Info(count = 1, user_status = Bangumi.UserStatus(progress = progress))
            assertEquals(expected, SearchApi.getBangumisFromSearchResult(search, cinema = true) { info }.single().view)
            assertEquals(expected, BangumiApi.parseFollowingList(following, 2) { info }.second.single().view)
        }
        assertEquals("从未看过", SearchApi.getBangumisFromSearchResult(search, cinema = true) { null }.single().view)
        assertEquals("从未看过", BangumiApi.parseFollowingList(following, 2) { null }.second.single().view)
    }

    @Test fun bangumiSearchAndFollowingRetainTheirExistingProgressLabels() = runTest {
        val search = JsonParser.parseString("""[{"season_id":42}]""").asJsonArray.toList()
        val following = """{"code":0,"data":{"list":[{"season_id":42}]}}"""
        for ((index, expected) in listOf("3" to "看到第3话", "12" to "已看完")) {
            val info = Bangumi.Info(count = 12, user_status = Bangumi.UserStatus(progress = Bangumi.Progress(last_ep_index = index, last_time = 754)))
            assertEquals(expected, SearchApi.getBangumisFromSearchResult(search) { info }.single().view)
            assertEquals(expected, BangumiApi.parseFollowingList(following, 1) { info }.second.single().view)
        }
    }
}
