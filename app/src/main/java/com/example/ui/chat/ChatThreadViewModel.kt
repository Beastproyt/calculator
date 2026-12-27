package com.example.ui.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.media.ImageCompressor
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatThreadViewModel(
    private val chatId: String,
    private val currentUserId: String,
    private val repository: ChatRepository
) : ViewModel() {

    val chatState: StateFlow<UiState<ChatThread?>> =
        repository.observeChat(chatId, currentUserId)
            .map<ChatThread?, UiState<ChatThread?>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load conversation.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(chatId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load messages.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val otherUserState: StateFlow<UserProfile?> =
        chatState
            .map { (it as? UiState.Success)?.data?.otherUid(currentUserId) }
            .filterNotNull()
            .distinctUntilChanged()
            .flatMapLatest { otherUid ->
                repository.observeUserProfile(otherUid)
                    .catch { emit(null) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _isSendingPhoto = MutableStateFlow(false)
    val isSendingPhoto: StateFlow<Boolean> = _isSendingPhoto.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private var typingTimeoutJob: Job? = null
    private var isCurrentlyTyping: Boolean = false

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun startReply(message: ChatMessage) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun startEdit(message: ChatMessage) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun cancelComposeMode() {
        _replyingTo.value = null
        _editingMessage.value = null
    }

    fun markRead(chat: ChatThread) {
        if (chat.unreadCountFor(currentUserId) > 0 || !chat.readBy.containsKey(currentUserId)) {
            viewModelScope.launch {
                repository.markChatRead(chat)
            }
        }
    }

    fun onComposerTextChanged(chat: ChatThread?, text: String) {
        if (chat == null) return
        val shouldType = text.isNotBlank()
        if (shouldType && !isCurrentlyTyping) {
            isCurrentlyTyping = true
            viewModelScope.launch {
                repository.setTyping(chat, true)
            }
        } else if (!shouldType && isCurrentlyTyping) {
            isCurrentlyTyping = false
            typingTimeoutJob?.cancel()
            viewModelScope.launch {
                repository.setTyping(chat, false)
            }
        }
        typingTimeoutJob?.cancel()
        if (shouldType) {
            typingTimeoutJob = viewModelScope.launch {
                delay(3500L)
                if (isCurrentlyTyping) {
                    isCurrentlyTyping = false
                    repository.setTyping(chat, false)
                }
            }
        }
    }

    fun stopTyping(chat: ChatThread?) {
        typingTimeoutJob?.cancel()
        val wasTyping = isCurrentlyTyping || (chat != null && currentUserId in chat.typingUids)
        isCurrentlyTyping = false
        if (chat != null && wasTyping) {
            viewModelScope.launch {
                repository.setTyping(chat, false)
            }
        }
    }

    fun sendTextOrEdit(chat: ChatThread, text: String, myDisplayName: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        stopTyping(chat)
        val editing = _editingMessage.value
        val replying = _replyingTo.value
        if (editing != null) {
            _editingMessage.value = null
            viewModelScope.launch {
                repository.editMessage(chat.id, editing.id, cleaned)
                    .onFailure { err ->
                        _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not edit message.")
                    }
            }
        } else {
            _replyingTo.value = null
            val replyAuthor = replying?.let {
                if (it.senderUid == currentUserId) myDisplayName
                else chat.otherName(currentUserId)
            }
            viewModelScope.launch {
                repository.sendMessage(
                    chat = chat,
                    text = cleaned,
                    replyTo = replying,
                    replySenderName = replyAuthor
                ).onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Message could not be sent.")
                }
            }
        }
    }

    fun sendPickedPhoto(context: Context, chat: ChatThread, uri: Uri, caption: String, myDisplayName: String) {
        if (_isSendingPhoto.value) return
        stopTyping(chat)
        val replying = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            _isSendingPhoto.value = true
            val compressed = ImageCompressor.compressUriToBase64(context, uri)
            compressed.onSuccess { b64 ->
                val replyAuthor = replying?.let {
                    if (it.senderUid == currentUserId) myDisplayName
                    else chat.otherName(currentUserId)
                }
                repository.sendMessage(
                    chat = chat,
                    text = caption.trim(),
                    imageBase64 = b64,
                    replyTo = replying,
                    replySenderName = replyAuthor
                ).onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Photo could not be sent.")
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not process selected photo."
            }
            _isSendingPhoto.value = false
        }
    }

    fun toggleReaction(chat: ChatThread, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(chat, message, emoji)
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not add reaction.")
                }
        }
    }

    fun unsendMessage(message: ChatMessage) {
        viewModelScope.launch {
            repository.unsendMessage(chatId, message.id)
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not unsend message.")
                }
        }
    }

    fun toggleMute(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatListFlag(chat, "mutedBy")
                .onSuccess {
                    val nowMuted = currentUserId !in chat.mutedBy
                    _feedbackMessage.value = if (nowMuted) "Notifications muted" else "Notifications unmuted"
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update mute setting.")
                }
        }
    }

    fun togglePin(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatListFlag(chat, "pinnedBy")
                .onSuccess {
                    val nowPinned = currentUserId !in chat.pinnedBy
                    _feedbackMessage.value = if (nowPinned) "Chat pinned to top" else "Chat unpinned"
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update pin setting.")
                }
        }
    }

    fun toggleBlock(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatListFlag(chat, "blockedBy")
                .onSuccess {
                    val nowBlocked = currentUserId !in chat.blockedBy
                    _feedbackMessage.value = if (nowBlocked) "User blocked" else "User unblocked"
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update block status.")
                }
        }
    }

    fun toggleVanishMode(chat: ChatThread, currentMessages: List<ChatMessage>) {
        val nextEnabled = !chat.vanishMode
        viewModelScope.launch {
            repository.setVanishMode(chat, nextEnabled, currentMessages)
                .onSuccess {
                    _feedbackMessage.value = if (nextEnabled) {
                        "Vanish mode enabled"
                    } else {
                        "Vanish mode off — vanish messages cleared"
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not toggle Vanish Mode.")
                }
        }
    }

    fun clearChatForMe(chat: ChatThread) {
        viewModelScope.launch {
            repository.clearChatForMe(chat)
                .onSuccess { _feedbackMessage.value = "Chat cleared on your side" }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not clear chat.")
                }
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitUnwrappedError(
        error: Throwable,
        fallback: String
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error, fallback)))
    }
}
