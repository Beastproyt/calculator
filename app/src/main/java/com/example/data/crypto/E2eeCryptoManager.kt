package com.example.data.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedKeyBackup(
    val encryptedPrivateKey: String,
    val salt: String,
    val iv: String,
    val iterations: Int,
    val keyVersion: Int = 1
)

object E2eeCryptoManager {

    private const val E2EE_PREFIX = "e2e1:"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "memorihallcalc_e2ee_wrap_v1"
    private const val CACHE_PREFS = "memorihallcalc_e2ee_cache"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val PBKDF2_SALT_BYTES = 16
    const val PBKDF2_ITERATIONS = 120_000
    private val HKDF_INFO = "MemoriHallCalc-E2EE-v1".toByteArray(Charsets.UTF_8)
    private val secureRandom = SecureRandom()

    private val chatKeyCache = ConcurrentHashMap<String, SecretKey>()

    fun clearSessionCache() {
        chatKeyCache.clear()
    }

    fun isEncryptedPayload(value: String?): Boolean =
        value != null && value.startsWith(E2EE_PREFIX)

    fun generateIdentityKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return generator.generateKeyPair()
    }

    fun encodePublicKey(publicKey: PublicKey): String =
        Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)

    fun decodePublicKey(base64: String): PublicKey {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    fun encodePrivateKey(privateKey: PrivateKey): ByteArray = privateKey.encoded

    fun decodePrivateKey(pkcs8Bytes: ByteArray): PrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pkcs8Bytes))

    fun derivePublicKeyFromPrivate(privateKey: PrivateKey): PublicKey {
        val ecPrivate = privateKey as java.security.interfaces.ECPrivateKey
        val params = ecPrivate.params
        val s = ecPrivate.s
        val w = multiplyPoint(params.generator, s, params.curve)
        val pubSpec = java.security.spec.ECPublicKeySpec(w, params)
        return KeyFactory.getInstance("EC").generatePublic(pubSpec)
    }

    fun getOrDeriveChatKey(
        chatId: String,
        myPrivateKey: PrivateKey,
        partnerPublicKeyBase64: String
    ): SecretKey {
        val cacheKey = "$chatId::${partnerPublicKeyBase64.hashCode()}"
        chatKeyCache[cacheKey]?.let { return it }

        val partnerPub = decodePublicKey(partnerPublicKeyBase64)
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(myPrivateKey)
        ka.doPhase(partnerPub, true)
        val sharedSecret = ka.generateSecret()

        val salt = MessageDigest.getInstance("SHA-256")
            .digest(chatId.toByteArray(Charsets.UTF_8))
        val derived = hkdfSha256(ikm = sharedSecret, salt = salt, info = HKDF_INFO, length = 32)
        val aesKey = SecretKeySpec(derived, "AES")
        chatKeyCache[cacheKey] = aesKey
        return aesKey
    }

    fun encryptString(sharedKey: SecretKey, plaintext: String): String {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$E2EE_PREFIX$ivB64:$ctB64"
    }

    fun decryptString(sharedKey: SecretKey, payload: String?): String? {
        if (payload.isNullOrEmpty()) return payload
        if (!payload.startsWith(E2EE_PREFIX)) return payload // legacy unencrypted message
        return try {
            val parts = payload.removePrefix(E2EE_PREFIX).split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun wrapPrivateKeyWithPassphrase(privateKey: PrivateKey, passphrase: String): EncryptedKeyBackup {
        val salt = ByteArray(PBKDF2_SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val kek = derivePassphraseKey(passphrase, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(encodePrivateKey(privateKey))

        return EncryptedKeyBackup(
            encryptedPrivateKey = Base64.encodeToString(encrypted, Base64.NO_WRAP),
            salt = Base64.encodeToString(salt, Base64.NO_WRAP),
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS,
            keyVersion = 1
        )
    }

    fun unwrapPrivateKeyWithPassphrase(backup: EncryptedKeyBackup, passphrase: String): PrivateKey {
        val salt = Base64.decode(backup.salt, Base64.NO_WRAP)
        val iv = Base64.decode(backup.iv, Base64.NO_WRAP)
        val encrypted = Base64.decode(backup.encryptedPrivateKey, Base64.NO_WRAP)
        val kek = derivePassphraseKey(passphrase, salt, backup.iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val pkcs8 = cipher.doFinal(encrypted)
        return decodePrivateKey(pkcs8)
    }

    fun savePrivateKeyLocally(context: Context, uid: String, privateKey: PrivateKey, publicKeyB64: String) {
        val masterKey = getOrCreateKeystoreKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val wrapped = cipher.doFinal(encodePrivateKey(privateKey))
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(wrapped, Base64.NO_WRAP)

        context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("priv_ct_$uid", ctB64)
            .putString("priv_iv_$uid", ivB64)
            .putString("pub_$uid", publicKeyB64)
            .apply()
    }

    fun loadLocalPrivateKey(context: Context, uid: String): Pair<PrivateKey, String>? {
        return try {
            val prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            val ctB64 = prefs.getString("priv_ct_$uid", null) ?: return null
            val ivB64 = prefs.getString("priv_iv_$uid", null) ?: return null
            val pubB64 = prefs.getString("pub_$uid", null) ?: return null

            val masterKey = getOrCreateKeystoreKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                masterKey,
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            val pkcs8 = cipher.doFinal(Base64.decode(ctB64, Base64.NO_WRAP))
            decodePrivateKey(pkcs8) to pubB64
        } catch (_: Exception) {
            null
        }
    }

    fun clearLocalPrivateKey(context: Context, uid: String) {
        context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("priv_ct_$uid")
            .remove("priv_iv_$uid")
            .remove("pub_$uid")
            .apply()
    }

    fun computeSafetyFingerprint(pubKeyA: String, pubKeyB: String): String {
        val combined = listOf(pubKeyA.trim(), pubKeyB.trim()).sorted().joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(combined.toByteArray(Charsets.UTF_8))
        return (0 until 6).joinToString(" ") { idx ->
            val b0 = digest[idx * 4].toInt() and 0xFF
            val b1 = digest[idx * 4 + 1].toInt() and 0xFF
            val b2 = digest[idx * 4 + 2].toInt() and 0xFF
            val num = ((b0 shl 16) or (b1 shl 8) or b2) % 10000
            num.toString().padStart(4, '0')
        }
    }

    private fun derivePassphraseKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)

        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info)
        mac.update(1.toByte())
        val okm = mac.doFinal()
        return okm.copyOf(length)
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    // Standard double-and-add elliptic curve point multiplication for deriving EC public point from private scalar
    private fun multiplyPoint(
        point: java.security.spec.ECPoint,
        scalar: java.math.BigInteger,
        curve: java.security.spec.EllipticCurve
    ): java.security.spec.ECPoint {
        val field = curve.field as java.security.spec.ECFieldFp
        val p = field.p
        val a = curve.a
        var result = java.security.spec.ECPoint.POINT_INFINITY
        var addend = point
        var k = scalar
        while (k > java.math.BigInteger.ZERO) {
            if (k.testBit(0)) {
                result = addPoints(result, addend, a, p)
            }
            addend = doublePoint(addend, a, p)
            k = k.shiftRight(1)
        }
        return result
    }

    private fun addPoints(
        p1: java.security.spec.ECPoint,
        p2: java.security.spec.ECPoint,
        a: java.math.BigInteger,
        p: java.math.BigInteger
    ): java.security.spec.ECPoint {
        if (p1 == java.security.spec.ECPoint.POINT_INFINITY) return p2
        if (p2 == java.security.spec.ECPoint.POINT_INFINITY) return p1
        if (p1.affineX == p2.affineX) {
            return if (p1.affineY == p2.affineY) doublePoint(p1, a, p)
            else java.security.spec.ECPoint.POINT_INFINITY
        }
        val num = p2.affineY.subtract(p1.affineY).mod(p)
        val den = p2.affineX.subtract(p1.affineX).modInverse(p)
        val lambda = num.multiply(den).mod(p)
        val x3 = lambda.multiply(lambda).subtract(p1.affineX).subtract(p2.affineX).mod(p)
        val y3 = lambda.multiply(p1.affineX.subtract(x3)).subtract(p1.affineY).mod(p)
        return java.security.spec.ECPoint(x3, y3)
    }

    private fun doublePoint(
        pt: java.security.spec.ECPoint,
        a: java.math.BigInteger,
        p: java.math.BigInteger
    ): java.security.spec.ECPoint {
        if (pt == java.security.spec.ECPoint.POINT_INFINITY || pt.affineY == java.math.BigInteger.ZERO) {
            return java.security.spec.ECPoint.POINT_INFINITY
        }
        val three = java.math.BigInteger.valueOf(3)
        val two = java.math.BigInteger.valueOf(2)
        val num = three.multiply(pt.affineX).multiply(pt.affineX).add(a).mod(p)
        val den = two.multiply(pt.affineY).modInverse(p)
        val lambda = num.multiply(den).mod(p)
        val x3 = lambda.multiply(lambda).subtract(two.multiply(pt.affineX)).mod(p)
        val y3 = lambda.multiply(pt.affineX.subtract(x3)).subtract(pt.affineY).mod(p)
        return java.security.spec.ECPoint(x3, y3)
    }
}
