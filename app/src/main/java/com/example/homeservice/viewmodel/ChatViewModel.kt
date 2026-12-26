package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.Conversation
import com.example.homeservice.data.model.Message
import com.example.homeservice.data.repository.ChatRepository
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChatViewModel(
    private val repository: ChatRepository = ChatRepository()
) : ViewModel() {

    private val _conversationsState = MutableStateFlow<UiState<List<Conversation>>>(UiState.Idle)
    val conversationsState: StateFlow<UiState<List<Conversation>>> = _conversationsState.asStateFlow()

    private val _messagesState = MutableStateFlow<UiState<List<Message>>>(UiState.Idle)
    val messagesState: StateFlow<UiState<List<Message>>> = _messagesState.asStateFlow()

    private val _sendState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val sendState: StateFlow<UiState<Unit>> = _sendState.asStateFlow()

    fun currentUid(): String? = repository.currentUid()

    fun loadConversations() {
        viewModelScope.launch {
            _conversationsState.value = UiState.Loading
            repository.getMyConversations()
                .onSuccess { list ->
                    _conversationsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _conversationsState.value = UiState.Error(it.message ?: "Lỗi tải hội thoại.") }
        }
    }

    fun observeMessages(conversationId: String) {
        viewModelScope.launch {
            _messagesState.value = UiState.Loading
            repository.observeMessages(conversationId).collect { result ->
                result.onSuccess { list ->
                    _messagesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }.onFailure {
                    _messagesState.value = UiState.Error(it.message ?: "Không thể tải tin nhắn.")
                }
            }
        }
    }

    fun sendMessage(conversationId: String, text: String) {
        viewModelScope.launch {
            _sendState.value = UiState.Loading
            repository.sendMessage(conversationId, text)
                .onSuccess { _sendState.value = UiState.Success(Unit) }
                .onFailure { _sendState.value = UiState.Error(it.message ?: "Gửi tin nhắn thất bại.") }
        }
    }

    fun resetSendState() {
        _sendState.value = UiState.Idle
    }
}
