package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String? = null,
    val avatarColorIndex: Int = 0,
    val online: Boolean = false,
    val lastSeenAt: Timestamp? = null,
    val statusNote: String = "",
    val statusNoteUpdatedAt: Timestamp? = null,
    val showActivityStatus: Boolean = true,
    val showReadReceipts: Boolean = true,
    val e2eePublicKey: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val memberUids: List<String> = emptyList(),
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromAvatarColorIndex: Int = 0,
    val toUsername: String = "",
    val toDisplayName: String = "",
    val toAvatarColorIndex: Int = 0,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberUsernames: Map<String, String> = emptyMap(),
    val memberColors: Map<String, Long> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = "system",
    val lastMessageSenderUid: String = "",
    val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val typingUids: List<String> = emptyList(),
    val readBy: Map<String, Timestamp> = emptyMap(),
    val mutedBy: List<String> = emptyList(),
    val pinnedBy: List<String> = emptyList(),
    val blockedBy: List<String> = emptyList(),
    val vanishMode: Boolean = false,
    val vanishModeUpdatedBy: String = "",
    val clearedAt: Map<String, Timestamp> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUid(myUid: String): String = memberUids.firstOrNull { it != myUid } ?: myUid
    fun otherName(myUid: String): String = memberNames[otherUid(myUid)] ?: "Friend"
    fun otherUsername(myUid: String): String = memberUsernames[otherUid(myUid)] ?: ""
    fun otherColorIndex(myUid: String): Int = (memberColors[otherUid(myUid)] ?: 0L).toInt().coerceIn(0, 7)
    fun unreadCountFor(uid: String): Int = (unreadCounts[uid] ?: 0L).toInt().coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = "text",
    val imageBase64: String? = null,
    val replyToMessageId: String? = null,
    val replyToText: String? = null,
    val replyToSenderName: String? = null,
    val encrypted: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val edited: Boolean = false,
    val unsent: Boolean = false,
    val vanish: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CalcHistoryEntry(
    val expression: String,
    val result: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

object ReactionOptions {
    val quickEmojis = listOf("❤️", "😂", "😮", "😢", "🔥", "👍")
    val composerEmojis = listOf(
        "❤️", "😘", "😍", "🥺", "😂", "😭", "🔥", "✨",
        "💕", "🥰", "🙈", "🤗", "😊", "🌙", "💫", "👍"
    )
}
