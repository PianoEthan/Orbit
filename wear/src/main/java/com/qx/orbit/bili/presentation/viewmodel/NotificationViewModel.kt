package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.MessageApi
import com.qx.orbit.bili.data.model.MessageCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class NotificationType(val routeValue: String, val title: String) {
    Reply("reply", "回复我的"),
    Like("like", "收到的赞"),
    At("at", "@我"),
    System("system", "系统通知");

    companion object {
        fun fromRoute(value: String): NotificationType =
            entries.firstOrNull { it.routeValue == value } ?: Reply
    }
}

data class NotificationUiState(
    val type: NotificationType = NotificationType.Reply,
    val items: List<MessageCard> = emptyList(),
    val cursor: MessageCard.Cursor? = null,
    val isLoading: Boolean = false,
    val isEnd: Boolean = false,
    val errorMessage: String? = null
)

class NotificationViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {
    private val _state = MutableStateFlow(NotificationUiState())
    val state: StateFlow<NotificationUiState> = _state.asStateFlow()

    val replyBatchId: Long = savedStateHandle["replyBatchId"] ?: 0L
    private var initialized = false

    fun load(type: NotificationType) {
        if (!initialized || _state.value.type != type) {
            initialized = true
            _state.value = NotificationUiState(type = type)
            loadMore()
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isEnd) return
        val cursor = current.cursor
        _state.value = current.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val type = current.type
                val result = when (type) {
                    NotificationType.Like -> MessageApi.getLikeMsg(cursor?.id ?: 0L, cursor?.time ?: 0L)
                    NotificationType.Reply -> if (replyBatchId > 0) {
                        MessageApi.getReplyBatch(replyBatchId, cursor?.id)
                    } else {
                        MessageApi.getReplyMsg(cursor?.id ?: 0L, cursor?.time ?: 0L)
                    }
                    NotificationType.At -> MessageApi.getAtMsg(cursor?.id ?: 0L, cursor?.time ?: 0L)
                    NotificationType.System -> null to MessageApi.getSystemMsg()
                }
                val newItems = if (type == NotificationType.System) {
                    result.second
                } else {
                    current.items + result.second
                }
                val items = if (replyBatchId > 0) {
                    newItems.distinctBy { it.id }
                } else {
                    newItems.distinctBy { message ->
                        listOf(message.id, message.timeStamp, message.content, message.targetId)
                    }
                }
                _state.value = current.copy(
                    items = items,
                    cursor = result.first,
                    errorMessage = null,
                    isLoading = false,
                    isEnd = type == NotificationType.System || result.first?.is_end != false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = error.message ?: "通知加载失败"
                )
            }
        }
    }
}
