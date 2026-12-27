package com.example.data.crypto

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.PrivateKey
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey

sealed interface E2eeVaultState {
    data object Idle : E2eeVaultState
    data object Loading : E2eeVaultState
    data object NeedsSetup : E2eeVaultState
    data object NeedsUnlock : E2eeVaultState
    data class Ready(val publicKeyBase64: String) : E2eeVaultState
    data class Error(val message: String) : E2eeVaultState
}

class E2eeManager(context: Context) {

    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val _state = MutableStateFlow<E2eeVaultState>(E2eeVaultState.Idle)
    val state: StateFlow<E2eeVaultState> = _state.asStateFlow()

    @Volatile
    private var activeUid: String? = null

    @Volatile
    private var activePrivateKey: PrivateKey? = null

    @Volatile
    private var activePublicKeyB64: String? = null

    private val partnerPublicKeyCache = ConcurrentHashMap<String, String>()

    fun isReady(): Boolean = activePrivateKey != null && activePublicKeyB64 != null

    fun currentPublicKey(): String? = activePublicKeyB64

    fun clearSession() {
        activeUid = null
        activePrivateKey = null
        activePublicKeyB64 = null
        partnerPublicKeyCache.clear()
        E2eeCryptoManager.clearSessionCache()
        _state.value = E2eeVaultState.Idle
    }

    suspend fun initializeForUser(uid: String) {
        if (activeUid == uid && isReady()) return
        _state.value = E2eeVaultState.Loading
        activeUid = uid

        // 1. Check hardware-protected local Android Keystore cache first (0ms unlock on normal opens!)
        val cached = withContext(Dispatchers.IO) {
            E2eeCryptoManager.loadLocalPrivateKey(appContext, uid)
        }
        if (cached != null) {
            activePrivateKey = cached.first
            activePublicKeyB64 = cached.second
            _state.value = E2eeVaultState.Ready(cached.second)
            // Ensure public key is published on users/{uid} (silent retry if offline)
            runCatching { publishPublicKey(uid, cached.second) }
            return
        }

        // 2. Otherwise check if an encrypted cloud key backup exists (reinstall / new phone flow)
        try {
            val snap = db.collection("userKeys").document(uid).get().await()
            _state.value = if (snap.exists()) {
                E2eeVaultState.NeedsUnlock
            } else {
                E2eeVaultState.NeedsSetup
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.value = E2eeVaultState.Error("Could not verify encryption keys. Check your connection.")
        }
    }

    suspend fun setupNewEncryption(uid: String, passphrase: String): Result<String> {
        val cleaned = passphrase.trim()
        if (cleaned.length < 6) {
            return Result.failure(IllegalArgumentException("Backup passphrase must be at least 6 characters."))
        }
        return try {
            val (keyPair, pubB64, backup) = withContext(Dispatchers.Default) {
                val kp = E2eeCryptoManager.generateIdentityKeyPair()
                val pub = E2eeCryptoManager.encodePublicKey(kp.public)
                val wrapped = E2eeCryptoManager.wrapPrivateKeyWithPassphrase(kp.private, cleaned)
                Triple(kp, pub, wrapped)
            }

            val payload = mapOf(
                "uid" to uid,
                "encryptedPrivateKey" to backup.encryptedPrivateKey,
                "salt" to backup.salt,
                "iv" to backup.iv,
                "iterations" to backup.iterations,
                "keyVersion" to backup.keyVersion,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("userKeys").document(uid).set(payload).await()
            publishPublicKey(uid, pubB64)

            withContext(Dispatchers.IO) {
                E2eeCryptoManager.savePrivateKeyLocally(appContext, uid, keyPair.private, pubB64)
            }
            activeUid = uid
            activePrivateKey = keyPair.private
            activePublicKeyB64 = pubB64
            _state.value = E2eeVaultState.Ready(pubB64)
            Result.success(pubB64)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun unlockWithPassphrase(uid: String, passphrase: String): Result<String> {
        val cleaned = passphrase.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your backup passphrase."))
        }
        return try {
            val snap = db.collection("userKeys").document(uid).get().await()
            if (!snap.exists()) {
                _state.value = E2eeVaultState.NeedsSetup
                return Result.failure(IllegalStateException("No backup found. Please create a new passphrase."))
            }
            val backup = EncryptedKeyBackup(
                encryptedPrivateKey = snap.getString("encryptedPrivateKey").orEmpty(),
                salt = snap.getString("salt").orEmpty(),
                iv = snap.getString("iv").orEmpty(),
                iterations = snap.getLong("iterations")?.toInt() ?: E2eeCryptoManager.PBKDF2_ITERATIONS,
                keyVersion = snap.getLong("keyVersion")?.toInt() ?: 1
            )

            val (privKey, pubB64) = withContext(Dispatchers.Default) {
                val priv = E2eeCryptoManager.unwrapPrivateKeyWithPassphrase(backup, cleaned)
                val pubPoint = E2eeCryptoManager.derivePublicKeyFromPrivate(priv)
                priv to E2eeCryptoManager.encodePublicKey(pubPoint)
            }

            publishPublicKey(uid, pubB64)
            withContext(Dispatchers.IO) {
                E2eeCryptoManager.savePrivateKeyLocally(appContext, uid, privKey, pubB64)
            }
            activeUid = uid
            activePrivateKey = privKey
            activePublicKeyB64 = pubB64
            _state.value = E2eeVaultState.Ready(pubB64)
            Result.success(pubB64)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(IllegalArgumentException("Incorrect passphrase. Please try again."))
        }
    }

    suspend fun rotateBackupPassphrase(uid: String, newPassphrase: String): Result<Unit> {
        val priv = activePrivateKey
            ?: return Result.failure(IllegalStateException("Encryption key is not unlocked."))
        val cleaned = newPassphrase.trim()
        if (cleaned.length < 6) {
            return Result.failure(IllegalArgumentException("Passphrase must be at least 6 characters."))
        }
        return try {
            val backup = withContext(Dispatchers.Default) {
                E2eeCryptoManager.wrapPrivateKeyWithPassphrase(priv, cleaned)
            }
            db.collection("userKeys").document(uid).update(
                mapOf(
                    "encryptedPrivateKey" to backup.encryptedPrivateKey,
                    "salt" to backup.salt,
                    "iv" to backup.iv,
                    "iterations" to backup.iterations,
                    "keyVersion" to backup.keyVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    fun cachePartnerPublicKey(partnerUid: String, publicKeyB64: String?) {
        if (!publicKeyB64.isNullOrBlank()) {
            partnerPublicKeyCache[partnerUid] = publicKeyB64
        }
    }

    suspend fun fetchPartnerPublicKey(partnerUid: String): String? {
        partnerPublicKeyCache[partnerUid]?.let { return it }
        return try {
            val snap = db.collection("users").document(partnerUid).get().await()
            val pub = snap.getString("e2eePublicKey")
            if (!pub.isNullOrBlank()) {
                partnerPublicKeyCache[partnerUid] = pub
            }
            pub
        } catch (_: Exception) {
            null
        }
    }

    fun getChatKeySync(chatId: String, partnerUid: String, partnerPublicKeyB64: String? = null): SecretKey? {
        val priv = activePrivateKey ?: return null
        val pub = partnerPublicKeyB64?.takeIf { it.isNotBlank() }
            ?: partnerPublicKeyCache[partnerUid]
            ?: return null
        partnerPublicKeyCache[partnerUid] = pub
        return try {
            E2eeCryptoManager.getOrDeriveChatKey(chatId, priv, pub)
        } catch (_: Exception) {
            null
        }
    }

    fun decryptTextForDisplay(
        chatId: String,
        partnerUid: String,
        rawText: String,
        partnerPublicKeyB64: String? = null
    ): String {
        if (!E2eeCryptoManager.isEncryptedPayload(rawText)) return rawText
        val key = getChatKeySync(chatId, partnerUid, partnerPublicKeyB64)
            ?: return "🔒 Encrypted message"
        return E2eeCryptoManager.decryptString(key, rawText) ?: "🔒 Encrypted message"
    }

    fun encryptForChat(chatId: String, partnerUid: String, partnerPubKey: String, plaintext: String): String? {
        val key = getChatKeySync(chatId, partnerUid, partnerPubKey) ?: return null
        return E2eeCryptoManager.encryptString(key, plaintext)
    }

    fun decryptPayload(chatId: String, partnerUid: String, partnerPubKey: String?, payload: String?): String? {
        if (payload.isNullOrEmpty()) return payload
        if (!E2eeCryptoManager.isEncryptedPayload(payload)) return payload
        val key = getChatKeySync(chatId, partnerUid, partnerPubKey) ?: return null
        return E2eeCryptoManager.decryptString(key, payload)
    }

    private suspend fun publishPublicKey(uid: String, pubB64: String) {
        val ref = db.collection("users").document(uid)
        val snap = ref.get().await()
        if (snap.exists() && snap.getString("e2eePublicKey") != pubB64) {
            ref.update(
                mapOf(
                    "e2eePublicKey" to pubB64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
