package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tally_khata_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class BusinessSettings(
    val shopName: String = "আমার ব্যবসা প্রতিষ্ঠান",
    val ownerName: String = "",
    val shopPhone: String = "",
    val shopAddress: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastBackupAt: Long? = null
)

data class PinSecuritySettings(
    val isPinEnabled: Boolean = false,
    val hasCompletedPinPrompt: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val lockOnBackground: Boolean = true,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val SHOP_NAME = stringPreferencesKey("shop_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val SHOP_PHONE = stringPreferencesKey("shop_phone")
        val SHOP_ADDRESS = stringPreferencesKey("shop_address")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")

        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val HAS_COMPLETED_PIN_PROMPT = booleanPreferencesKey("has_completed_pin_prompt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
    }

    val settingsFlow: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        BusinessSettings(
            shopName = prefs[Keys.SHOP_NAME]?.ifBlank { "আমার ব্যবসা প্রতিষ্ঠান" } ?: "আমার ব্যবসা প্রতিষ্ঠান",
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            shopPhone = prefs[Keys.SHOP_PHONE] ?: "",
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: "",
            themeMode = mode,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT]
        )
    }

    val pinSecurityFlow: Flow<PinSecuritySettings> = context.dataStore.data.map { prefs ->
        PinSecuritySettings(
            isPinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            hasCompletedPinPrompt = prefs[Keys.HAS_COMPLETED_PIN_PROMPT] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            lockOnBackground = prefs[Keys.LOCK_ON_BACKGROUND] ?: true,
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateBusinessProfile(
        shopName: String,
        ownerName: String,
        shopPhone: String,
        shopAddress: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME] = shopName.trim().ifBlank { "আমার ব্যবসা প্রতিষ্ঠান" }
            prefs[Keys.OWNER_NAME] = ownerName.trim()
            prefs[Keys.SHOP_PHONE] = shopPhone.trim()
            prefs[Keys.SHOP_ADDRESS] = shopAddress.trim()
        }
    }

    suspend fun setLastBackupAt(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = timestamp
        }
    }

    suspend fun savePin(hash: String, salt: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_ENABLED] = true
            prefs[Keys.HAS_COMPLETED_PIN_PROMPT] = true
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun skipInitialPinSetup() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_PIN_PROMPT] = true
            prefs[Keys.PIN_ENABLED] = false
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_ENABLED] = false
            prefs[Keys.PIN_HASH] = ""
            prefs[Keys.PIN_SALT] = ""
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setLockOnBackground(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCK_ON_BACKGROUND] = enabled
        }
    }

    suspend fun recordFailedPinAttempt(attempts: Int, lockoutUntilMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = attempts
            prefs[Keys.LOCKOUT_UNTIL] = lockoutUntilMillis
        }
    }

    suspend fun resetFailedPinAttempts() {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }
}
