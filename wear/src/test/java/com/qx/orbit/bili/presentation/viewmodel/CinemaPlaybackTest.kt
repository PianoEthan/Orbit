package com.qx.orbit.bili.presentation.viewmodel

import com.google.gson.Gson
import com.qx.orbit.bili.data.model.Bangumi
import com.qx.orbit.bili.data.model.PlayerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CinemaPlaybackTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun teardown() { Dispatchers.resetMain() }

    @Test fun nextEpisodeKeepsCinemaTypeAndSeasonIdentity() = runTest(dispatcher) {
        val model = PlayerViewModel(reportPlayback = { _, _, _, _ -> })
        model.setData(PlayerData(
            type = PlayerData.TYPE_BANGUMI, seasonType = 5, sid = 42,
            aid = 10, cid = 100, epid = 1000,
            aids = listOf(10, 11), cids = listOf(100, 101), epids = listOf(1000, 1001),
            pagenames = listOf("第一集", "第二集")
        ))
        model.switchToNextEpisode()
        assertEquals(5, model.playerData.value.seasonType)
        assertEquals(42L, model.playerData.value.sid)
        assertEquals(1001L, model.playerData.value.epid)
        assertEquals(101L, model.playerData.value.cid)
        assertEquals(11L, model.playerData.value.aid)
        model.release()
    }

    @Test fun playerRouteJsonPreservesCinemaTypeAndOldRoutesDefaultToBangumi() {
        val gson = Gson()
        val cinema = PlayerData(type = PlayerData.TYPE_BANGUMI, seasonType = 7, sid = 42, epid = 1001)
        assertEquals(7, gson.fromJson(gson.toJson(cinema), PlayerData::class.java).seasonType)
        assertEquals(1, gson.fromJson("{\"type\":1,\"epid\":10}", PlayerData::class.java).seasonType)
        for (type in listOf(2, 3, 5, 7)) {
            assertTrue(Bangumi.Info(type = type).isCinema)
            assertEquals("追剧", Bangumi.Info(type = type).followLabel)
        }
        assertFalse(Bangumi.Info(type = 4).isCinema)
        assertEquals("追番", Bangumi.Info(type = 1).followLabel)
    }

    @Test fun cinemaDetailRetainsEveryEpisodeSectionAndResumesItsProgress() = runTest(dispatcher) {
        val season = Bangumi(
            info = Bangumi.Info(type = 2, season_id = 42),
            sectionList = listOf(
                Bangumi.Section(title = "正片", episodes = listOf(Bangumi.Episode(id = 1, aid = 10, title = "正片"))),
                Bangumi.Section(title = "花絮", episodes = listOf(Bangumi.Episode(id = 2, aid = 11, title = "幕后")))
            )
        )
        val model = BangumiDetailViewModel(
            loadBangumi = { season },
            loadReplyPage = { _, _ -> com.qx.orbit.bili.data.api.ReplyApi.ReplyPage(emptyList(), false) },
            loadReplyCount = { 0L }, contentLabel = "影视"
        )
        model.loadData(42)
        runCurrent()
        model.updateProgress(2, 91)
        assertEquals(2, model.bangumiInfo.value!!.sectionList.size)
        assertEquals("幕后", model.bangumiInfo.value!!.info!!.user_status!!.progress!!.last_ep_index)
        assertEquals(91L, model.bangumiInfo.value!!.info!!.user_status!!.progress!!.last_time)
    }
}
