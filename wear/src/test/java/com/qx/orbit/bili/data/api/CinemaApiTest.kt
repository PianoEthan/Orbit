package com.qx.orbit.bili.data.api

import com.qx.orbit.bili.data.model.CinemaCategory
import com.qx.orbit.bili.data.model.CinemaSort
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class CinemaApiTest {
    @Test
    fun indexRequestUsesCinemaCategoryAndPagination() {
        val url = CinemaApi.catalogUrl(CinemaCategory.TV, 3, CinemaSort.SCORE)
        assertEquals("/pgc/season/index/result", url.encodedPath)
        assertEquals("5", url.queryParameter("season_type"))
        assertEquals("5", url.queryParameter("st"))
        assertEquals("3", url.queryParameter("page"))
        assertEquals("4", url.queryParameter("order"))
        assertEquals("0", url.queryParameter("sort"))
        assertEquals(listOf(2, 5, 3, 7), CinemaCategory.entries.map { it.seasonType })
    }

    @Test
    fun indexCardsNavigateBySeasonAndKeepAvailabilityAndScore() {
        val page = CinemaApi.parseCatalog("""{"code":0,"data":{"has_next":1,"list":[{"season_id":41937,"media_id":28338128,"title":"电影","cover":"//i0.hdslb.com/cover.jpg","index_show":"全1集","score":"9.8","badge":"大会员"},{"season_id":8,"title":"剧集","score":"","badge":"付费"}]}}""")
        assertTrue(page.hasMore)
        assertEquals(41937L, page.items[0].seasonId)
        assertEquals(41937L, page.items[0].aid)
        assertEquals("cinema", page.items[0].type)
        assertEquals("https://i0.hdslb.com/cover.jpg", page.items[0].cover)
        assertEquals("全1集", page.items[0].upName)
        assertEquals("9.8分", page.items[0].view)
        assertEquals("付费", page.items[1].view)
    }

    @Test
    fun emptyTerminalPageDoesNotBecomeAnError() {
        val page = CinemaApi.parseCatalog("""{"code":0,"data":{"has_next":0,"list":[]}}""")
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
    }

    @Test(expected = IOException::class)
    fun serverFailureRemainsRetryableFailure() {
        CinemaApi.parseCatalog("""{"code":-101,"message":"账号未登录"}""")
    }
}
