package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.FriendRequest
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google first.")
        }
        return uid
    }

    fun deterministicChatId(uidA: String, uidB: String): String {
        return listOf(uidA, uidB).sorted().joinToString("_")
    }

    private fun requestDocId(fromUid: String, toUid: String): String = "${fromUid}_${toUid}"

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(targetUid: String): Flow<UserProfile?> = flow {
        val myUid = requireUserId()
        if (targetUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$targetUid"
        emitAll(
            db.collection("users").document(targetUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == myUid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProfileWithUsername(
        username: String,
        displayName: String,
        bio: String,
        avatarColorIndex: Int
    ): Result<UserProfile> {
        val cleanedUser = username.trim().removePrefix("@")
        val lower = cleanedUser.lowercase()
        val cleanedName = displayName.trim().take(40)
        val cleanedBio = bio.trim().take(150)
        val colorIdx = avatarColorIndex.coerceIn(0, 7)

        if (!USERNAME_REGEX.matches(cleanedUser)) {
            return Result.failure(IllegalArgumentException("Username must be 3–20 letters, numbers, or underscore."))
        }
        if (cleanedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a display name."))
        }

        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "usernames/$lower"
            val existingClaim = db.collection("usernames").document(lower).get().await()
            if (existingClaim.exists() && existingClaim.getString("uid") != uid) {
                return Result.failure(IllegalStateException("@$cleanedUser is already taken. Try another one."))
            }

            val batch = db.batch()
            if (!existingClaim.exists()) {
                val claimRef = db.collection("usernames").document(lower)
                batch.set(
                    claimRef,
                    mapOf(
                        "uid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val profileRef = db.collection("users").document(uid)
            path = profileRef.path
            val payload = mapOf(
                "uid" to uid,
                "username" to cleanedUser,
                "usernameLower" to lower,
                "displayName" to cleanedName,
                "bio" to cleanedBio,
                "avatarColorIndex" to colorIdx,
                "online" to true,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "statusNote" to "",
                "showActivityStatus" to true,
                "showReadReceipts" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(profileRef, payload)
            batch.commit().await()

            Result.success(
                UserProfile(
                    id = uid,
                    uid = uid,
                    username = cleanedUser,
                    usernameLower = lower,
                    displayName = cleanedName,
                    bio = cleanedBio,
                    avatarColorIndex = colorIdx,
                    online = true,
                    statusNote = "",
                    showActivityStatus = true,
                    showReadReceipts = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        currentProfile: UserProfile,
        newUsername: String,
        displayName: String,
        bio: String,
        avatarColorIndex: Int,
        showActivityStatus: Boolean,
        showReadReceipts: Boolean
    ): Result<Unit> {
        val cleanedUser = newUsername.trim().removePrefix("@")
        val newLower = cleanedUser.lowercase()
        val oldLower = currentProfile.usernameLower
        val cleanedName = displayName.trim().take(40)
        val cleanedBio = bio.trim().take(150)
        val colorIdx = avatarColorIndex.coerceIn(0, 7)

        if (!USERNAME_REGEX.matches(cleanedUser)) {
            return Result.failure(IllegalArgumentException("Username must be 3–20 letters, numbers, or underscore."))
        }
        if (cleanedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }

        var path = "users/${currentProfile.uid}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val batch = db.batch()

            if (newLower != oldLower) {
                val newClaimRef = db.collection("usernames").document(newLower)
                val existingClaim = newClaimRef.get().await()
                if (existingClaim.exists() && existingClaim.getString("uid") != uid) {
                    return Result.failure(IllegalStateException("@$cleanedUser is already taken."))
                }
                if (!existingClaim.exists()) {
                    batch.set(
                        newClaimRef,
                        mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp())
                    )
                }
                if (oldLower.isNotBlank()) {
                    batch.delete(db.collection("usernames").document(oldLower))
                }
            }

            val updates = mapOf(
                "username" to cleanedUser,
                "usernameLower" to newLower,
                "displayName" to cleanedName,
                "bio" to cleanedBio,
                "avatarColorIndex" to colorIdx,
                "showActivityStatus" to showActivityStatus,
                "showReadReceipts" to showReadReceipts,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(db.collection("users").document(uid), updates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.success(Unit)
            }
            docRef.update(
                mapOf(
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStatusNote(note: String): Result<Unit> {
        val cleaned = note.trim().take(60)
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "statusNote" to cleaned,
                    "statusNoteUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun searchUsersByUsername(rawQuery: String): Result<List<UserProfile>> {
        val q = rawQuery.trim().removePrefix("@").lowercase()
        val path = "users"
        return try {
            val myUid = requireUserId()
            if (q.isEmpty()) return Result.success(emptyList())
            val snap = db.collection("users")
                .orderBy("usernameLower")
                .startAt(q)
                .endAt(q + "\uf8ff")
                .limit(20)
                .get()
                .await()
            val users = snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                .filter { it.uid != myUid }
            Result.success(users)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRecentProfiles(excludeUid: String): Result<List<UserProfile>> {
        return try {
            requireUserId()
            val snap = db.collection("users")
                .limit(20)
                .get()
                .await()
            val users = snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                .filter { it.uid != excludeUid }
            Result.success(users)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "friendRequests"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FriendRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendFriendRequest(me: UserProfile, target: UserProfile): Result<Unit> {
        var path = "friendRequests"
        return try {
            val uid = requireUserId()
            val docId = requestDocId(uid, target.uid)
            path = "friendRequests/$docId"
            val docRef = db.collection("friendRequests").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val status = existing.getString("status")
                if (status == "declined") {
                    docRef.update(
                        mapOf(
                            "status" to "pending",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(Unit)
            }
            val payload = mapOf(
                "fromUid" to uid,
                "toUid" to target.uid,
                "memberUids" to listOf(uid, target.uid),
                "fromUsername" to me.username.take(20),
                "fromDisplayName" to me.displayName.take(40),
                "fromAvatarColorIndex" to me.avatarColorIndex.coerceIn(0, 7),
                "toUsername" to target.username.take(20),
                "toDisplayName" to target.displayName.take(40),
                "toAvatarColorIndex" to target.avatarColorIndex.coerceIn(0, 7),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(request: FriendRequest, accept: Boolean): Result<String?> {
        val docId = request.id.ifBlank { requestDocId(request.fromUid, request.toUid) }
        val path = "friendRequests/$docId"
        return try {
            val uid = requireUserId()
            val newStatus = if (accept) "accepted" else "declined"
            db.collection("friendRequests").document(docId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (accept) {
                val chatId = deterministicChatId(request.fromUid, uid)
                val chatRef = db.collection("chats").document(chatId)
                val existingChat = chatRef.get().await()
                if (!existingChat.exists()) {
                    val memberUids = listOf(request.fromUid, uid).sorted()
                    val chatPayload = mapOf(
                        "memberUids" to memberUids,
                        "memberNames" to mapOf(
                            request.fromUid to request.fromDisplayName.take(40),
                            uid to request.toDisplayName.take(40)
                        ),
                        "memberUsernames" to mapOf(
                            request.fromUid to request.fromUsername.take(20),
                            uid to request.toUsername.take(20)
                        ),
                        "memberColors" to mapOf(
                            request.fromUid to request.fromAvatarColorIndex.coerceIn(0, 7),
                            uid to request.toAvatarColorIndex.coerceIn(0, 7)
                        ),
                        "lastMessageText" to "You are now connected. Say hi!",
                        "lastMessageType" to "system",
                        "lastMessageSenderUid" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to mapOf(request.fromUid to 0L, uid to 0L),
                        "typingUids" to emptyList<String>(),
                        "readBy" to mapOf(uid to FieldValue.serverTimestamp()),
                        "mutedBy" to emptyList<String>(),
                        "pinnedBy" to emptyList<String>(),
                        "blockedBy" to emptyList<String>(),
                        "vanishMode" to false,
                        "vanishModeUpdatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    chatRef.set(chatPayload).await()
                }
                Result.success(chatId)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureChatThread(me: UserProfile, other: UserProfile): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val chatId = deterministicChatId(uid, other.uid)
            path = "chats/$chatId"
            val chatRef = db.collection("chats").document(chatId)
            val snap = chatRef.get().await()
            if (!snap.exists()) {
                val memberUids = listOf(uid, other.uid).sorted()
                val chatPayload = mapOf(
                    "memberUids" to memberUids,
                    "memberNames" to mapOf(
                        uid to me.displayName.take(40),
                        other.uid to other.displayName.take(40)
                    ),
                    "memberUsernames" to mapOf(
                        uid to me.username.take(20),
                        other.uid to other.username.take(20)
                    ),
                    "memberColors" to mapOf(
                        uid to me.avatarColorIndex.coerceIn(0, 7),
                        other.uid to other.avatarColorIndex.coerceIn(0, 7)
                    ),
                    "lastMessageText" to "You are now connected. Say hi!",
                    "lastMessageType" to "system",
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to mapOf(uid to 0L, other.uid to 0L),
                    "typingUids" to emptyList<String>(),
                    "readBy" to mapOf(uid to FieldValue.serverTimestamp()),
                    "mutedBy" to emptyList<String>(),
                    "pinnedBy" to emptyList<String>(),
                    "blockedBy" to emptyList<String>(),
                    "vanishMode" to false,
                    "vanishModeUpdatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(chatPayload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ChatThread> { uid in it.pinnedBy }
                                .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
                        )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChat(chatId: String, uid: String): Flow<ChatThread?> = flow {
        if (uid.isBlank() || chatId.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> = flow {
        if (uid.isBlank() || chatId.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        chat: ChatThread,
        text: String,
        imageBase64: String? = null,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        replyToTextOverride: String? = null,
        encrypted: Boolean = false,
        encryptedPreview: String? = null
    ): Result<Unit> {
        val chatId = chat.id
        var path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val otherUid = chat.otherUid(uid)
            val isImage = !imageBase64.isNullOrBlank()
            val maxTextLen = if (encrypted) 4000 else 2000
            val cleanedText = text.trim().take(maxTextLen)
            if (!isImage && cleanedText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Message cannot be empty."))
            }

            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            path = msgRef.path
            val resolvedReplyText = replyToTextOverride ?: replyTo?.let {
                if (it.unsent) "Message unsent"
                else if (it.messageType == "image" && it.text.isBlank()) "Photo"
                else it.text.take(140)
            }
            val payload = mutableMapOf<String, Any?>(
                "senderUid" to uid,
                "memberUids" to chat.memberUids,
                "text" to cleanedText,
                "messageType" to if (isImage) "image" else "text",
                "imageBase64" to imageBase64,
                "replyToMessageId" to replyTo?.id,
                "replyToText" to resolvedReplyText?.take(if (encrypted) 600 else 160),
                "replyToSenderName" to replySenderName?.take(40),
                "encrypted" to encrypted,
                "reactions" to emptyMap<String, String>(),
                "edited" to false,
                "unsent" to false,
                "vanish" to chat.vanishMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(payload).await()

            val preview = encryptedPreview?.take(600) ?: when {
                chat.vanishMode -> "Vanish message"
                isImage && cleanedText.isBlank() -> "Sent a photo"
                isImage -> "Photo: $cleanedText"
                else -> cleanedText
            }.take(200)

            val newUnread = chat.unreadCounts.toMutableMap().apply {
                this[uid] = 0L
                this[otherUid] = (this[otherUid] ?: 0L) + 1L
            }
            val newTyping = chat.typingUids.filter { it != uid }
            val chatUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to preview,
                "lastMessageType" to if (isImage) "image" else "text",
                "lastMessageSenderUid" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to newUnread,
                "typingUids" to newTyping,
                "readBy.$uid" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("chats").document(chatId).update(chatUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        chatId: String,
        messageId: String,
        newText: String,
        encrypted: Boolean = false
    ): Result<Unit> {
        val cleaned = newText.trim().take(if (encrypted) 4000 else 2000)
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleaned,
                        "encrypted" to encrypted,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unsendMessage(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to "",
                        "imageBase64" to null,
                        "encrypted" to false,
                        "unsent" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chat: ChatThread, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "chats/${chat.id}/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji
            }
            db.collection("chats").document(chat.id)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTyping(chat: ChatThread, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "chats/${chat.id}"
        return try {
            val current = chat.typingUids.toMutableList()
            val changed = if (isTyping) {
                if (uid in current) false else { current.add(uid); true }
            } else {
                current.remove(uid)
            }
            if (!changed) return Result.success(Unit)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "typingUids" to current.take(2),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatRead(chat: ChatThread): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "chats/${chat.id}"
        return try {
            val newUnread = chat.unreadCounts.toMutableMap()
            newUnread[uid] = 0L
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "unreadCounts" to newUnread,
                    "readBy.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChatListFlag(chat: ChatThread, field: String): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val existingList = when (field) {
                "mutedBy" -> chat.mutedBy
                "pinnedBy" -> chat.pinnedBy
                "blockedBy" -> chat.blockedBy
                else -> return Result.failure(IllegalArgumentException("Unsupported field"))
            }
            val updated = existingList.toMutableList()
            if (uid in updated) updated.remove(uid) else updated.add(uid)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    field to updated.take(2),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setVanishMode(chat: ChatThread, enabled: Boolean, currentMessages: List<ChatMessage>): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "vanishMode" to enabled,
                    "vanishModeUpdatedBy" to uid,
                    "lastMessageText" to if (enabled) "Turned on Vanish Mode" else "Turned off Vanish Mode",
                    "lastMessageType" to "system",
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!enabled) {
                val vanishMsgs = currentMessages.filter { it.vanish }
                if (vanishMsgs.isNotEmpty()) {
                    val batch = db.batch()
                    vanishMsgs.forEach { msg ->
                        batch.delete(
                            db.collection("chats").document(chat.id)
                                .collection("messages").document(msg.id)
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatForMe(chat: ChatThread): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "clearedAt.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    companion object {
        val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")
    }
}
