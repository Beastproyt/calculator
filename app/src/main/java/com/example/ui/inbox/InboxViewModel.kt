package com.example.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.ChatThread
import com.example.data.model.FriendRequest
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoveryUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val results: List<UserProfile> = emptyList(),
    val error: String? = null
)

class InboxViewModel(
    private val currentUserId: String,
    private val repository: ChatRepository
) : ViewModel() {

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load profile.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId)
            .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load messages.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val requestsState: StateFlow<UiState<List<FriendRequest>>> =
        repository.observeFriendRequests(currentUserId)
            .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Could not load requests.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _discoveryState = MutableStateFlow(DiscoveryUiState())
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private var searchJob: Job? = null

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun onDiscoveryQueryChange(query: String) {
        _discoveryState.update { it.copy(query = query, error = null) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(280L)
            val cleaned = query.trim().removePrefix("@")
            _discoveryState.update { it.copy(isLoading = true, error = null) }
            val result = if (cleaned.isEmpty()) {
                repository.fetchRecentProfiles(currentUserId)
            } else {
                repository.searchUsersByUsername(cleaned)
            }
            result.onSuccess { list ->
                _discoveryState.update { it.copy(isLoading = false, results = list) }
            }.onFailure { err ->
                _discoveryState.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyFirestoreMessage(err, "Search failed. Please try again.")
                    )
                }
            }
        }
    }

    fun loadSuggestedUsers() {
        if (_discoveryState.value.results.isNotEmpty() && _discoveryState.value.query.isBlank()) return
        onDiscoveryQueryChange("")
    }

    fun sendFriendRequest(me: UserProfile, target: UserProfile) {
        viewModelScope.launch {
            repository.sendFriendRequest(me, target)
                .onSuccess {
                    _feedbackMessage.value = "Request sent to @${target.username}"
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not send request.")
                }
        }
    }

    fun respondToRequest(request: FriendRequest, accept: Boolean, onAcceptedChat: (String) -> Unit) {
        viewModelScope.launch {
            repository.respondToFriendRequest(request, accept)
                .onSuccess { chatId ->
                    if (accept && chatId != null) {
                        _feedbackMessage.value = "Accepted @${request.fromUsername}"
                        onAcceptedChat(chatId)
                    } else {
                        _feedbackMessage.value = "Request declined"
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update request.")
                }
        }
    }

    fun openDirectChat(me: UserProfile, other: UserProfile, onReady: (String) -> Unit) {
        viewModelScope.launch {
            repository.ensureChatThread(me, other)
                .onSuccess { chatId -> onReady(chatId) }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not open chat.")
                }
        }
    }

    fun updateStatusNote(note: String) {
        viewModelScope.launch {
            repository.updateStatusNote(note)
                .onSuccess {
                    _feedbackMessage.value = if (note.isBlank()) "Note cleared" else "Note updated"
                }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update note.")
                }
        }
    }

    fun setOnlinePresence(online: Boolean) {
        viewModelScope.launch {
            repository.updatePresence(online)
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
