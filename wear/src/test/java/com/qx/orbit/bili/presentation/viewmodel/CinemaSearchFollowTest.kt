package com.qx.orbit.bili.presentation.viewmodel

import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.api.SearchPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CinemaSearchFollowTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun cinemaSearchRetriesTheFailedPageWithoutSkippingResults() = runTest(dispatcher) {
        val requestedPages = mutableListOf<Int>()
        var fail = true
        val model = SearchViewModel { _, page, tab ->
            assertEquals(SearchTab.CINEMA, tab)
            requestedPages += page
            if (page == 2 && fail) error("网络错误")
            SearchPage(if (page <= 2) listOf(VideoCard(seasonId = page.toLong(), type = "cinema")) else emptyList(), page <= 2)
        }
        model.switchTab(SearchTab.CINEMA)
        model.performSearch("电影")
        advanceUntilIdle()
        model.loadMore(SearchTab.CINEMA)
        advanceUntilIdle()
        assertEquals("网络错误", model.errorMessage.value[SearchTab.CINEMA])
        fail = false
        model.retry(SearchTab.CINEMA)
        advanceUntilIdle()
        model.loadMore(SearchTab.CINEMA)
        advanceUntilIdle()
        model.loadMore(SearchTab.CINEMA)
        advanceUntilIdle()
        assertEquals(listOf(1, 2, 2, 3), requestedPages)
        assertEquals(listOf(1L, 2L), model.results.value[SearchTab.CINEMA]?.map { (it as VideoCard).seasonId })
        assertNull(model.errorMessage.value[SearchTab.CINEMA])
    }

    @Test fun oldSearchResponseDoesNotReplaceNewKeywordResults() = runTest(dispatcher) {
        val oldResponse = CompletableDeferred<Unit>()
        val model = SearchViewModel { keyword, _, _ ->
            if (keyword == "旧关键词") withContext(NonCancellable) { oldResponse.await() }
            SearchPage(listOf(keyword), false)
        }
        model.switchTab(SearchTab.CINEMA)
        model.performSearch("旧关键词")
        runCurrent()
        model.performSearch("新关键词")
        runCurrent()
        oldResponse.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("新关键词"), model.results.value[SearchTab.CINEMA])
        assertEquals(false, model.isLoading.value[SearchTab.CINEMA])
    }

    @Test fun cinemaSearchStopsAfterReportedLastPageWithoutRequestingAnotherPage() = runTest(dispatcher) {
        val pages = mutableListOf<Int>()
        val model = SearchViewModel { _, page, _ ->
            pages += page
            SearchPage(listOf(VideoCard(seasonId = 42, type = "cinema")), false)
        }
        model.switchTab(SearchTab.CINEMA)
        model.performSearch("EVA")
        advanceUntilIdle()
        repeat(3) { model.loadMore(SearchTab.CINEMA); advanceUntilIdle() }
        assertEquals(listOf(1), pages)
        assertEquals(1, model.results.value[SearchTab.CINEMA]?.size)
        assertNull(model.errorMessage.value[SearchTab.CINEMA])
    }

    @Test fun cinemaFollowingSendsTypeTwoAndRetriesWithoutSkippingPage() = runTest(dispatcher) {
        val requested = mutableListOf<Triple<Long, Int, Int>>()
        var fail = true
        val model = FollowListViewModel(
            followType = 2,
            currentUserId = { 42L },
            loadFollowingPage = { mid, page, type ->
                requested += Triple(mid, page, type)
                if (page == 2 && fail) -1 to emptyList()
                else if (page <= 2) 0 to listOf(VideoCard(seasonId = page.toLong()))
                else 1 to emptyList()
            },
            removeFollow = { it == 1L }
        )
        advanceUntilIdle()
        model.loadMore()
        advanceUntilIdle()
        assertNotNull(model.errorMessage.value)
        fail = false
        model.loadMore()
        advanceUntilIdle()
        assertNull(model.errorMessage.value)
        model.unfollowBangumi(1) { assertTrue(it) }
        advanceUntilIdle()
        assertEquals(listOf(2L), model.videoList.value.map { it.seasonId })
        assertEquals(listOf(Triple(42L, 1, 2), Triple(42L, 2, 2), Triple(42L, 2, 2)), requested)
        assertEquals("追剧", model.followLabel)
    }

    @Test fun signedOutFollowingCanRetryAfterLogin() = runTest(dispatcher) {
        var mid: Long? = null
        var requests = 0
        val model = FollowListViewModel(
            followType = 2,
            currentUserId = { mid },
            loadFollowingPage = { _, _, _ -> requests++; 1 to emptyList() }
        )
        assertEquals("未登录，无法获取追剧列表", model.errorMessage.value)
        mid = 42
        model.loadMore()
        advanceUntilIdle()
        assertEquals(1, requests)
        assertNull(model.errorMessage.value)
    }

    @Test fun followingRefreshDiscardsStalePageAndCanShowAnEmptyUpdatedList() = runTest(dispatcher) {
        val oldPage = CompletableDeferred<Pair<Int, List<VideoCard>>>()
        var requests = 0
        val model = FollowListViewModel(
            followType = 2,
            currentUserId = { 42L },
            loadFollowingPage = { _, _, _ ->
                when (++requests) {
                    1 -> 0 to listOf(VideoCard(seasonId = 1))
                    2 -> withContext(NonCancellable) { oldPage.await() }
                    else -> 1 to emptyList()
                }
            }
        )
        runCurrent()
        model.loadMore()
        runCurrent()
        model.refresh()
        runCurrent()
        oldPage.complete(0 to listOf(VideoCard(seasonId = 2)))
        advanceUntilIdle()
        assertTrue(model.videoList.value.isEmpty())
        assertFalse(model.isLoading.value)
        assertNull(model.errorMessage.value)
    }
}
