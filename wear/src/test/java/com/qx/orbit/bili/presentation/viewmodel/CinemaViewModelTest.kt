package com.qx.orbit.bili.presentation.viewmodel

import com.qx.orbit.bili.data.model.CinemaCategory
import com.qx.orbit.bili.data.model.CinemaPage
import com.qx.orbit.bili.data.model.CinemaSort
import com.qx.orbit.bili.data.model.VideoCard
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
class CinemaViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun paginationRetriesTheFailedPageAndKeepsOtherCategories() = runTest(dispatcher) {
        val calls = mutableListOf<Pair<CinemaCategory, Int>>()
        var failSecondPage = true
        val model = CinemaViewModel { category, page, _ ->
            calls += category to page
            if (category == CinemaCategory.MOVIE && page == 2 && failSecondPage) {
                failSecondPage = false
                error("网络中断")
            }
            CinemaPage(listOf(VideoCard(seasonId = category.seasonType * 100L + page)), page == 1)
        }
        advanceUntilIdle()
        model.loadMore()
        advanceUntilIdle()
        assertEquals("网络中断", model.categories.value.getValue(CinemaCategory.MOVIE).errorMessage)
        assertEquals(2, model.categories.value.getValue(CinemaCategory.MOVIE).nextPage)
        model.selectCategory(CinemaCategory.TV)
        advanceUntilIdle()
        model.retry(CinemaCategory.MOVIE)
        advanceUntilIdle()
        val movies = model.categories.value.getValue(CinemaCategory.MOVIE)
        assertEquals(listOf(201L, 202L), movies.items.map { it.seasonId })
        assertFalse(movies.hasMore)
        assertNull(movies.errorMessage)
        model.selectCategory(CinemaCategory.MOVIE)
        model.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1, 2, 2), calls.filter { it.first == CinemaCategory.MOVIE }.map { it.second })
        assertEquals(1, model.categories.value.getValue(CinemaCategory.TV).items.size)
    }

    @Test
    fun latePreviousSortDoesNotOverwriteNewSort() = runTest(dispatcher) {
        val stale = CompletableDeferred<CinemaPage>()
        val model = CinemaViewModel { _, _, sort ->
            if (sort == CinemaSort.PLAY) withContext(NonCancellable) { stale.await() }
            else CinemaPage(listOf(VideoCard(seasonId = 9)), false)
        }
        runCurrent()
        model.selectSort(CinemaCategory.MOVIE, CinemaSort.SCORE)
        runCurrent()
        stale.complete(CinemaPage(listOf(VideoCard(seasonId = 1)), true))
        advanceUntilIdle()
        val state = model.categories.value.getValue(CinemaCategory.MOVIE)
        assertEquals(CinemaSort.SCORE, state.sort)
        assertEquals(listOf(9L), state.items.map { it.seasonId })
        assertFalse(state.isLoading)
        assertFalse(state.hasMore)
    }
}
