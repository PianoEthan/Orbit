package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.BangumiApi
import com.qx.orbit.bili.data.api.EmoteApi
import com.qx.orbit.bili.data.api.ReplyApi
import com.qx.orbit.bili.data.model.Bangumi
import com.qx.orbit.bili.data.model.Reply
import com.qx.orbit.bili.data.model.withReplyTopState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BangumiDetailViewModel(
    private val loadBangumi: suspend (Long) -> Bangumi? = { BangumiApi.getBangumi(it) },
    private val loadReplyPage: suspend (Long, Int) -> ReplyApi.ReplyPage = { oid, page -> ReplyApi.getRepliesPage(oid = oid, pageNumber = page) },
    private val loadReplyCount: suspend (Long) -> Long = { ReplyApi.getReplyCount(oid = it) },
    private val contentLabel: String = "番剧"
) : ViewModel() {
    private val _bangumiInfo = MutableStateFlow<Bangumi?>(null)
    val bangumiInfo: StateFlow<Bangumi?> = _bangumiInfo.asStateFlow()

    private val _replies = MutableStateFlow<List<Reply>>(emptyList())
    val replies: StateFlow<List<Reply>> = _replies.asStateFlow()

    private val _replyCount = MutableStateFlow(0)
    val replyCount: StateFlow<Int> = _replyCount.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isReplyLoading = MutableStateFlow(false)
    val isReplyLoading: StateFlow<Boolean> = _isReplyLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _replyErrorMessage = MutableStateFlow<String?>(null)
    val replyErrorMessage: StateFlow<String?> = _replyErrorMessage.asStateFlow()

    private val _emotes = MutableStateFlow<List<EmoteApi.EmotePackage>?>(null)
    val emotes: StateFlow<List<EmoteApi.EmotePackage>?> = _emotes.asStateFlow()

    private val _isEmoteLoading = MutableStateFlow(false)
    val isEmoteLoading: StateFlow<Boolean> = _isEmoteLoading.asStateFlow()

    private val _isFollowLoading = MutableStateFlow(false)
    val isFollowLoading: StateFlow<Boolean> = _isFollowLoading.asStateFlow()

    var mediaId: Long = 0
    private var replyPage = 1
    private var commentAid: Long = 0
    private var replyJob: Job? = null
    private var replyGeneration = 0
    private val _hasMoreReplies = MutableStateFlow(true)
    val hasMoreReplies: StateFlow<Boolean> = _hasMoreReplies.asStateFlow()

    fun loadData(mediaId: Long) {
        if (_isLoading.value) return
        this.mediaId = mediaId
        _isLoading.value = true
        _errorMessage.value = null
        replyGeneration++
        replyJob?.cancel()
        _isReplyLoading.value = false
        commentAid = 0L
        viewModelScope.launch {
            try {
                val info = loadBangumi(mediaId)
                if (info != null) {
                    _bangumiInfo.value = info
                    val firstEpAid = info.sectionList.firstOrNull()?.episodes?.firstOrNull()?.aid ?: 0L
                    if (firstEpAid > 0) {
                        commentAid = firstEpAid
                        loadReplies(reset = true)
                    }
                } else {
                    _errorMessage.value = "无法获取${contentLabel}信息"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "加载${contentLabel}详情失败"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadReplies(reset: Boolean = false) {
        if (commentAid <= 0 || (!reset && (_isReplyLoading.value || !_hasMoreReplies.value))) return
        if (reset) {
            replyJob?.cancel()
            replyPage = 1
            _hasMoreReplies.value = true
        }
        val requestGeneration = ++replyGeneration
        val requestAid = commentAid
        val requestPage = replyPage
        _isReplyLoading.value = true
        _replyErrorMessage.value = null
        replyJob = viewModelScope.launch {
            try {
                val result = loadReplyPage(requestAid, requestPage)
                val count = if (requestPage == 1) loadReplyCount(requestAid).toInt() else _replyCount.value
                if (requestGeneration != replyGeneration) return@launch
                val previous = if (requestPage == 1) emptyList() else _replies.value
                val merged = (previous + result.replies).distinctBy { it.rpid }
                _replies.value = merged
                _replyCount.value = count
                _hasMoreReplies.value = result.hasMore && (requestPage == 1 || merged.size > previous.size)
                _replyErrorMessage.value = null
                replyPage = requestPage + 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGeneration == replyGeneration) _replyErrorMessage.value = e.message ?: "加载评论失败"
            } finally {
                if (requestGeneration == replyGeneration) _isReplyLoading.value = false
            }
        }
    }

    fun likeReply(rpid: Long, isLiked: Boolean) {
        if (commentAid <= 0) return
        viewModelScope.launch {
            val action = if (isLiked) 0 else 1 // 1 for like, 0 for cancel
            // Optimistic update
            _replies.value = _replies.value.map { reply ->
                if (reply.rpid == rpid) {
                    reply.copy(
                        liked = !isLiked,
                        likeCount = reply.likeCount + (if (isLiked) -1 else 1)
                    )
                } else {
                    reply
                }
            }
            try {
                val result = ReplyApi.likeReply(commentAid, rpid, action)
                if (result != 0) {
                    // Revert if failed
                    _replies.value = _replies.value.map { reply ->
                        if (reply.rpid == rpid) {
                            reply.copy(
                                liked = isLiked,
                                likeCount = reply.likeCount + (if (isLiked) 1 else -1)
                            )
                        } else {
                            reply
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Revert on exception
                _replies.value = _replies.value.map { reply ->
                    if (reply.rpid == rpid) {
                        reply.copy(
                            liked = isLiked,
                            likeCount = reply.likeCount + (if (isLiked) 1 else -1)
                        )
                    } else {
                        reply
                    }
                }
            }
        }
    }

    fun loadEmotes() {
        if (_emotes.value != null) return
        _isEmoteLoading.value = true
        viewModelScope.launch {
            try {
                val result = EmoteApi.getEmotes(EmoteApi.BUSINESS_REPLY)
                _emotes.value = result
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isEmoteLoading.value = false
            }
        }
    }

    fun sendReply(text: String, root: Long, parent: Long, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (commentAid <= 0) {
            onError("无法获取评论区信息")
            return
        }
        viewModelScope.launch {
            try {
                val (code, reply) = ReplyApi.sendReply(
                    oid = commentAid,
                    root = root,
                    parent = parent,
                    text = text,
                    type = ReplyApi.REPLY_TYPE_VIDEO
                )
                if (code == 0) {
                    if (reply != null) {
                        _replies.value = listOf(reply) + _replies.value
                    } else {
                        loadReplies(reset = true)
                    }
                    onSuccess()
                } else {
                    onError("发送失败 (错误码: $code)")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onError(e.localizedMessage ?: "网络异常，发送失败")
            }
        }
    }

    fun removeReplyLocally(reply: Reply) {
        _replies.value = _replies.value.filter { it.rpid != reply.rpid }
    }

    fun updateReplyTop(reply: Reply, isTop: Boolean) {
        _replies.value = _replies.value.withReplyTopState(reply.rpid, isTop)
    }

    fun updateProgress(epid: Long, progress: Long) {
        val currentBangumi = _bangumiInfo.value ?: return
        val currentStatus = currentBangumi.info?.user_status ?: Bangumi.UserStatus(Bangumi.Progress(0, "", 0))
        val episodes = currentBangumi.sectionList.flatMap { it.episodes }
        val ep = episodes.find { it.id == epid }
        
        val updatedStatus = currentStatus.copy(
            progress = Bangumi.Progress(
                last_ep_id = epid,
                last_ep_index = ep?.title ?: currentStatus.progress?.last_ep_index ?: "",
                last_time = progress
            )
        )
        
        val updatedInfo = currentBangumi.info?.copy(user_status = updatedStatus)
        _bangumiInfo.value = currentBangumi.copy(info = updatedInfo)
    }

    fun toggleFollow(onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (_isFollowLoading.value) return
        val currentBangumi = _bangumiInfo.value ?: return
        val isFollowed = (currentBangumi.info?.user_status?.follow ?: 0) > 0
        val seasonId = currentBangumi.info?.season_id ?: return
        if (seasonId <= 0) return

        _isFollowLoading.value = true
        viewModelScope.launch {
            try {
                val success = if (isFollowed) {
                    BangumiApi.unfollowBangumi(seasonId)
                } else {
                    BangumiApi.followBangumi(seasonId)
                }
                if (success) {
                    val updatedUserStatus = currentBangumi.info.user_status?.copy(
                        follow = if (isFollowed) 0 else 1
                    ) ?: Bangumi.UserStatus(follow = if (isFollowed) 0 else 1)
                    
                    _bangumiInfo.value = currentBangumi.copy(
                        info = currentBangumi.info.copy(user_status = updatedUserStatus)
                    )
                    onSuccess()
                } else {
                    onError("${if (isFollowed) "取消" else "添加"}${currentBangumi.info.followLabel}失败，请确认已登录后重试")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "操作失败，请重试")
            } finally {
                _isFollowLoading.value = false
            }
        }
    }
}
