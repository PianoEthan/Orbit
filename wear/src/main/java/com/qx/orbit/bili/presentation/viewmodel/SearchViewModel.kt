package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.SearchApi
import com.qx.orbit.bili.data.api.SearchPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SearchTab(val title: String, val type: String) {
    VIDEO("视频", "video"),
    LIVE("直播", "live"),
    USER("用户", "bili_user"),
    ARTICLE("图文", "article"),
    BANGUMI("番剧", "media_bangumi"),
    CINEMA("影视", "media_ft")
}

class SearchViewModel(
    private val loadResults: suspend (String, Int, SearchTab) -> SearchPage<List<Any>> = ::loadSearchResults
) : ViewModel() {
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _currentTab = MutableStateFlow(SearchTab.VIDEO)
    val currentTab: StateFlow<SearchTab> = _currentTab.asStateFlow()

    private val _results = MutableStateFlow<Map<SearchTab, List<Any>>>(emptyMap())
    val results: StateFlow<Map<SearchTab, List<Any>>> = _results.asStateFlow()

    private val _isLoading = MutableStateFlow<Map<SearchTab, Boolean>>(emptyMap())
    val isLoading: StateFlow<Map<SearchTab, Boolean>> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<Map<SearchTab, String?>>(emptyMap())
    val errorMessage: StateFlow<Map<SearchTab, String?>> = _errorMessage.asStateFlow()

    private val nextPages = mutableMapOf<SearchTab, Int>()
    private val isEnds = mutableMapOf<SearchTab, Boolean>()
    private val jobs = mutableMapOf<SearchTab, Job>()
    private var generation = 0

    fun performSearch(query: String) {
        if (_searchQuery.value == query && _results.value.isNotEmpty()) return
        generation++
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        _searchQuery.value = query
        nextPages.clear()
        isEnds.clear()
        _results.value = emptyMap()
        _isLoading.value = emptyMap()
        _errorMessage.value = emptyMap()
        fetchData(_currentTab.value)
    }

    fun switchTab(tab: SearchTab) {
        if (_currentTab.value == tab) return
        _currentTab.value = tab
        if (!_results.value.containsKey(tab)) loadMore(tab)
    }

    fun loadMore(tab: SearchTab) {
        if (_isLoading.value[tab] == true || isEnds[tab] == true || _errorMessage.value[tab] != null) return
        fetchData(tab)
    }

    fun retry(tab: SearchTab) {
        if (_isLoading.value[tab] == true) return
        fetchData(tab)
    }

    private fun fetchData(tab: SearchTab) {
        val query = _searchQuery.value
        if (query.isEmpty() || _isLoading.value[tab] == true) return
        val requestGeneration = generation
        val page = nextPages[tab] ?: 1
        _isLoading.value = _isLoading.value + (tab to true)
        _errorMessage.value = _errorMessage.value + (tab to null)
        jobs[tab] = viewModelScope.launch {
            try {
                val response = loadResults(query, page, tab)
                val items = response.result
                if (requestGeneration != generation) return@launch
                val currentList = _results.value[tab].orEmpty()
                _results.value = _results.value + (tab to (currentList + items))
                isEnds[tab] = !response.hasMore || items.isEmpty()
                nextPages[tab] = page + 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGeneration == generation) {
                    _errorMessage.value = _errorMessage.value + (tab to (e.message ?: "搜索失败，请重试"))
                }
            } finally {
                if (requestGeneration == generation) _isLoading.value = _isLoading.value + (tab to false)
            }
        }
    }
}

private suspend fun loadSearchResults(query: String, page: Int, tab: SearchTab): SearchPage<List<Any>> {
    if (tab == SearchTab.VIDEO) {
        val result = checkNotNull(SearchApi.search(query, page)) { "搜索失败，请重试" }
        val items = SearchApi.getVideosFromSearchResult(result, false).filter { it.bvid.isNotEmpty() || it.aid > 0 }
        return SearchPage(items, items.isNotEmpty())
    }
    val response = checkNotNull(SearchApi.searchType(query, page, tab.type)) { "搜索失败，请重试" }
    val result = response.result
    val array = if (tab == SearchTab.LIVE && result.isJsonObject) {
        result.asJsonObject.get("live_room")?.takeIf { it.isJsonArray }?.asJsonArray
    } else result.takeIf { it.isJsonArray }?.asJsonArray
    val items = array?.toList().orEmpty()
    val cards = when (tab) {
        SearchTab.LIVE -> SearchApi.getLiveFromSearchResult(items)
        SearchTab.USER -> SearchApi.getUsersFromSearchResult(items)
        SearchTab.ARTICLE -> SearchApi.getArticlesFromSearchResult(items)
        SearchTab.BANGUMI -> SearchApi.getBangumisFromSearchResult(items)
        SearchTab.CINEMA -> SearchApi.getBangumisFromSearchResult(items, cinema = true)
        SearchTab.VIDEO -> emptyList()
    }
    return SearchPage(cards, response.hasMore)
}
