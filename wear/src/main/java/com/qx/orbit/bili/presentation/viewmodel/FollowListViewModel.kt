package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.BangumiApi
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.remote.CookieManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FollowListViewModel(
    val followType: Int = 1,
    private val currentUserId: () -> Long? = { CookieManager.getInfoFromCookie("DedeUserID").toLongOrNull() },
    private val loadFollowingPage: suspend (Long, Int, Int) -> Pair<Int, List<VideoCard>> = { mid, page, type ->
        BangumiApi.getFollowingList(mid, page, type)
    },
    private val removeFollow: suspend (Long) -> Boolean = { BangumiApi.unfollowBangumi(it) }
) : ViewModel() {
    val followLabel: String get() = if (followType == 2) "追剧" else "追番"

    private val _videoList = MutableStateFlow<List<VideoCard>>(emptyList())
    val videoList: StateFlow<List<VideoCard>> = _videoList.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var currentPage = 1
    private var hasMore = true
    private var loadJob: Job? = null
    private var generation = 0

    init {
        loadMore()
    }

    fun refresh() {
        generation++
        loadJob?.cancel()
        currentPage = 1
        hasMore = true
        _isLoading.value = false
        loadMore()
    }

    fun loadMore() {
        if (_isLoading.value || !hasMore) return
        val mid = currentUserId()
        if (mid == null || mid == 0L) {
            _errorMessage.value = "未登录，无法获取${followLabel}列表"
            return
        }
        _isLoading.value = true
        _errorMessage.value = null
        val requestGeneration = generation
        val page = currentPage
        loadJob = viewModelScope.launch {
            try {
                val (status, cards) = loadFollowingPage(mid, page, followType)
                if (requestGeneration != generation) return@launch
                when (status) {
                    0 -> {
                        val previous = if (page == 1) emptyList() else _videoList.value
                        _videoList.value = (previous + cards).distinctBy { it.seasonId }
                        currentPage++
                        hasMore = cards.isNotEmpty()
                    }
                    1 -> {
                        if (page == 1) _videoList.value = emptyList()
                        hasMore = false
                    }
                    else -> _errorMessage.value = "加载${followLabel}列表失败，请重试"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGeneration == generation) _errorMessage.value = e.message ?: "加载${followLabel}列表失败，请重试"
            } finally {
                if (requestGeneration == generation) _isLoading.value = false
            }
        }
    }

    fun unfollowBangumi(seasonId: Long, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val success = removeFollow(seasonId)
                if (success) _videoList.value = _videoList.value.filter { it.seasonId != seasonId }
                onResult(success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }
}
