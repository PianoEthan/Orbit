package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.CinemaApi
import com.qx.orbit.bili.data.model.CinemaCategory
import com.qx.orbit.bili.data.model.CinemaPage
import com.qx.orbit.bili.data.model.CinemaSort
import com.qx.orbit.bili.data.model.VideoCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CinemaCategoryState(
    val items: List<VideoCard> = emptyList(),
    val sort: CinemaSort = CinemaSort.PLAY,
    val nextPage: Int = 1,
    val isLoading: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null
)

class CinemaViewModel(
    private val loadPage: suspend (CinemaCategory, Int, CinemaSort) -> CinemaPage = { category, page, sort ->
        CinemaApi.getCatalog(category, page, sort)
    }
) : ViewModel() {
    private val _currentCategory = MutableStateFlow(CinemaCategory.MOVIE)
    val currentCategory: StateFlow<CinemaCategory> = _currentCategory.asStateFlow()
    private val _categories = MutableStateFlow(CinemaCategory.entries.associateWith { CinemaCategoryState() })
    val categories: StateFlow<Map<CinemaCategory, CinemaCategoryState>> = _categories.asStateFlow()
    private val jobs = mutableMapOf<CinemaCategory, Job>()
    private val generations = mutableMapOf<CinemaCategory, Int>()

    init { loadMore(CinemaCategory.MOVIE) }

    fun selectCategory(category: CinemaCategory) {
        _currentCategory.value = category
        val state = _categories.value.getValue(category)
        if (state.nextPage == 1 && state.errorMessage == null) loadMore(category)
    }

    fun selectSort(category: CinemaCategory, sort: CinemaSort) {
        if (_categories.value.getValue(category).sort == sort) return
        generations[category] = (generations[category] ?: 0) + 1
        jobs.remove(category)?.cancel()
        update(category) { CinemaCategoryState(sort = sort) }
        loadMore(category)
    }

    fun retry(category: CinemaCategory) = loadMore(category)

    fun loadMore(category: CinemaCategory = _currentCategory.value) {
        val state = _categories.value.getValue(category)
        if (state.isLoading || !state.hasMore) return
        val generation = generations[category] ?: 0
        update(category) { it.copy(isLoading = true, errorMessage = null) }
        jobs[category] = viewModelScope.launch {
            try {
                val page = loadPage(category, state.nextPage, state.sort)
                if ((generations[category] ?: 0) != generation) return@launch
                update(category) {
                    val items = (it.items + page.items).distinctBy(VideoCard::seasonId)
                    it.copy(items = items, nextPage = state.nextPage + 1, hasMore = page.hasMore, errorMessage = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if ((generations[category] ?: 0) == generation) {
                    update(category) { it.copy(errorMessage = e.localizedMessage ?: "加载影视失败") }
                }
            } finally {
                if ((generations[category] ?: 0) == generation) update(category) { it.copy(isLoading = false) }
            }
        }
    }

    private fun update(category: CinemaCategory, transform: (CinemaCategoryState) -> CinemaCategoryState) {
        _categories.value = _categories.value.toMutableMap().apply { put(category, transform(getValue(category))) }
    }
}
