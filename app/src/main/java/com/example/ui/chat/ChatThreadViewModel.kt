package com.example.ui.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.crypto.E2eeCryptoManager
import com.example.data.crypto.E2eeManager
import com.example.data.crypto.E2eeVaultState
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.media.ImageCompressor
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class ChatThreadViewModel(
    private val chatId: String,
    private val currentUserId: String,
    private val repository: ChatRepository,
    private val e2eeManager: E2eeManager
) : ViewModel() {

    val chatState: StateFlow<UiState<ChatThread?>> =
        repository.observeChat(chatId, currentUserId)
            .map<ChatThread?, UiState<ChatThread?>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load conversation.") }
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

    private val rawMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(chatId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load messages.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    // Decrypt messages, replies, and photos off the main thread whenever keys or messages update
    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(rawMessagesState, otherUserState, e2eeManager.state) { rawState, otherUser, e2eeState ->
            if (rawState !is UiState.Success) return@combine rawState
            val partnerPub = otherUser?.e2eePublicKey
            val partnerUid = otherUser?.uid.orEmpty()
            if (!partnerPub.isNullOrBlank() && partnerUid.isNotBlank()) {
                e2eeManager.cachePartnerPublicKey(partnerUid, partnerPub)
            }
            if (e2eeState !is E2eeVaultState.Ready) return@combine rawState

            val decrypted = rawState.data.map { msg ->
                if (msg.unsent) return@map msg
                val hasEnc = msg.encrypted ||
                    E2eeCryptoManager.isEncryptedPayload(msg.text) ||
                    E2eeCryptoManager.isEncryptedPayload(msg.replyToText) ||
                    E2eeCryptoManager.isEncryptedPayload(msg.imageBase64)
                if (!hasEnc) return@map msg

                val plainText = e2eeManager.decryptPayload(chatId, partnerUid, partnerPub, msg.text)
                    ?: "🔒 Encrypted message"
                val plainReply = msg.replyToText?.let { r ->
                    e2eeManager.decryptPayload(chatId, partnerUid, partnerPub, r) ?: "🔒 Encrypted reply"
                }
                val plainImg = msg.imageBase64?.let { img ->
                    e2eeManager.decryptPayload(chatId, partnerUid, partnerPub, img)
                }
                msg.copy(
                    text = plainText,
                    replyToText = plainReply,
                    imageBase64 = plainImg
                )
            }
            UiState.Success(decrypted)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val safetyFingerprint: StateFlow<String?> =
        combine(otherUserState, e2eeManager.state) { otherUser, e2eeState ->
            val myPub = (e2eeState as? E2eeVaultState.Ready)?.publicKeyBase64 ?: return@combine null
            val partnerPub = otherUser?.e2eePublicKey?.takeIf { it.isNotBlank() } ?: return@combine null
            E2eeCryptoManager.computeSafetyFingerprint(myPub, partnerPub)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isE2eeReadyForSend: StateFlow<Boolean> =
        combine(otherUserState, e2eeManager.state) { otherUser, e2eeState ->
            e2eeState is E2eeVaultState.Ready && !otherUser?.e2eePublicKey.isNullOrBlank()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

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
        val partnerUid = chat.otherUid(currentUserId)
        val partnerPub = otherUserState.value?.e2eePublicKey
        if (!e2eeManager.isReady() || partnerPub.isNullOrBlank()) {
            _feedbackMessage.value = "Waiting for partner to enable end-to-end encryption."
            return
        }

        stopTyping(chat)
        val editing = _editingMessage.value
        val replying = _replyingTo.value
        if (editing != null) {
            _editingMessage.value = null
            viewModelScope.launch {
                val encText = withContext(Dispatchers.Default) {
                    e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, cleaned)
                }
                if (encText == null) {
                    _feedbackMessage.value = "Encryption failed. Please try again."
                    return@launch
                }
                repository.editMessage(chat.id, editing.id, encText, encrypted = true)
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
            val plainReply = replying?.let {
                if (it.unsent) "Message unsent"
                else if (it.messageType == "image" && it.text.isBlank()) "Photo"
                else it.text.take(120)
            }
            val plainPreview = if (chat.vanishMode) "Vanish message" else cleaned.take(100)

            viewModelScope.launch {
                val encryptedTriple = withContext(Dispatchers.Default) {
                    val encText = e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, cleaned)
                    val encReply = plainReply?.let {
                        e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, it)
                    }
                    val encPreview = e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, plainPreview)
                    Triple(encText, encReply, encPreview)
                }
                val encText = encryptedTriple.first
                if (encText == null) {
                    _feedbackMessage.value = "Encryption failed. Please try again."
                    return@launch
                }
                repository.sendMessage(
                    chat = chat,
                    text = encText,
                    replyTo = replying,
                    replySenderName = replyAuthor,
                    replyToTextOverride = encryptedTriple.second,
                    encrypted = true,
                    encryptedPreview = encryptedTriple.third
                ).onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Message could not be sent.")
                }
            }
        }
    }

    fun sendPickedPhoto(context: Context, chat: ChatThread, uri: Uri, caption: String, myDisplayName: String) {
        if (_isSendingPhoto.value) return
        val partnerUid = chat.otherUid(currentUserId)
        val partnerPub = otherUserState.value?.e2eePublicKey
        if (!e2eeManager.isReady() || partnerPub.isNullOrBlank()) {
            _feedbackMessage.value = "Waiting for partner to enable end-to-end encryption."
            return
        }

        stopTyping(chat)
        val replying = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            _isSendingPhoto.value = true
            val compressed = ImageCompressor.compressUriToBase64(context, uri)
            compressed.onSuccess { b64 ->
                val cleanCaption = caption.trim()
                val replyAuthor = replying?.let {
                    if (it.senderUid == currentUserId) myDisplayName
                    else chat.otherName(currentUserId)
                }
                val plainReply = replying?.let {
                    if (it.unsent) "Message unsent"
                    else if (it.messageType == "image" && it.text.isBlank()) "Photo"
                    else it.text.take(120)
                }
                val plainPreview = when {
                    chat.vanishMode -> "Vanish message"
                    cleanCaption.isBlank() -> "Sent a photo"
                    else -> "Photo: ${cleanCaption.take(80)}"
                }

                val encResults = withContext(Dispatchers.Default) {
                    val encImg = e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, b64)
                    val encCap = if (cleanCaption.isNotEmpty()) {
                        e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, cleanCaption).orEmpty()
                    } else ""
                    val encReply = plainReply?.let {
                        e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, it)
                    }
                    val encPreview = e2eeManager.encryptForChat(chat.id, partnerUid, partnerPub, plainPreview)
                    arrayOf(encImg, encCap, encReply, encPreview)
                }

                val encImg = encResults[0]
                if (encImg == null) {
                    _feedbackMessage.value = "Photo encryption failed."
                } else {
                    repository.sendMessage(
                        chat = chat,
                        text = encResults[1].orEmpty(),
                        imageBase64 = encImg,
                        replyTo = replying,
                        replySenderName = replyAuthor,
                        replyToTextOverride = encResults[2],
                        encrypted = true,
                        encryptedPreview = encResults[3]
                    ).onFailure { err ->
                        _feedbackMessage.value = friendlyFirestoreMessage(err, "Photo could not be sent.")
                    }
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
