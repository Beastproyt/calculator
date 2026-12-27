package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.VaultThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "memori_calc_prefs")

enum class CalcSkinMode(val storageKey: String, val displayName: String, val subtitle: String) {
    OBSIDIAN_SLATE("obsidian_slate", "Obsidian Slate", "Matte dark & cyan teal"),
    PURE_TITANIUM("pure_titanium", "Pure Titanium", "Studio light & amber");

    companion object {
        fun fromKey(key: String?): CalcSkinMode =
            entries.firstOrNull { it.storageKey == key } ?: OBSIDIAN_SLATE
    }
}

data class VaultSettingsState(
    val hasCustomPin: Boolean = false,
    val pinHash: String? = null,
    val themeMode: VaultThemeMode = VaultThemeMode.MIDNIGHT_VELVET,
    val calcSkinMode: CalcSkinMode = CalcSkinMode.OBSIDIAN_SLATE,
    val calcHapticsEnabled: Boolean = true,
    val vaultIdleLockSeconds: Int = 5
)

class AppPreferences(private val context: Context) {

    private val pinHashKey = stringPreferencesKey("vault_pin_hash")
    private val hasCustomPinKey = booleanPreferencesKey("has_custom_pin")
    private val themeModeKey = stringPreferencesKey("vault_theme_mode")
    private val calcSkinKey = stringPreferencesKey("calc_skin_mode")
    private val calcHapticsKey = booleanPreferencesKey("calc_haptics")
    private val idleLockSecondsKey = intPreferencesKey("vault_idle_lock_seconds")

    val settingsFlow: Flow<VaultSettingsState> = context.appDataStore.data.map { prefs ->
        VaultSettingsState(
            hasCustomPin = prefs[hasCustomPinKey] ?: false,
            pinHash = prefs[pinHashKey],
            themeMode = VaultThemeMode.fromKey(prefs[themeModeKey]),
            calcSkinMode = CalcSkinMode.fromKey(prefs[calcSkinKey]),
            calcHapticsEnabled = prefs[calcHapticsKey] ?: true,
            vaultIdleLockSeconds = prefs[idleLockSecondsKey] ?: DEFAULT_IDLE_LOCK_SECONDS
        )
    }

    suspend fun verifyPin(candidate: String): Boolean {
        val prefs = context.appDataStore.data.first()
        return verifyPinFast(candidate, prefs[pinHashKey])
    }

    suspend fun saveCustomPin(newPin: String) {
        val cleaned = newPin.trim()
        require(cleaned.length in 4..8 && cleaned.all { it.isDigit() }) {
            "PIN must be 4 to 8 digits"
        }
        context.appDataStore.edit { prefs ->
            prefs[pinHashKey] = hashPin(cleaned)
            prefs[hasCustomPinKey] = true
        }
    }

    suspend fun setThemeMode(mode: VaultThemeMode) {
        context.appDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.storageKey
        }
    }

    suspend fun setCalcSkinMode(mode: CalcSkinMode) {
        context.appDataStore.edit { prefs ->
            prefs[calcSkinKey] = mode.storageKey
        }
    }

    suspend fun setCalcHapticsEnabled(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[calcHapticsKey] = enabled
        }
    }

    suspend fun setVaultIdleLockSeconds(seconds: Int) {
        val allowed = if (seconds in IDLE_LOCK_OPTIONS) seconds else DEFAULT_IDLE_LOCK_SECONDS
        context.appDataStore.edit { prefs ->
            prefs[idleLockSecondsKey] = allowed
        }
    }

    companion object {
        const val DEFAULT_SETUP_PIN = "38120"
        const val DEFAULT_IDLE_LOCK_SECONDS = 5
        val IDLE_LOCK_OPTIONS = listOf(5, 10, 30, 0)

        fun verifyPinFast(candidate: String, storedHash: String?): Boolean {
            val cleaned = candidate.trim()
            if (cleaned.isEmpty()) return false
            return if (storedHash.isNullOrBlank()) {
                cleaned == DEFAULT_SETUP_PIN
            } else {
                hashPin(cleaned) == storedHash
            }
        }

        fun hashPin(pin: String): String {
            val salted = "MemoriHallCalc_v1::$pin"
            val bytes = MessageDigest.getInstance("SHA-256").digest(salted.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
