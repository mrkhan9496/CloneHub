package com.clonehub.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "clonehub_prefs")

data class CloneHubSettings(
    val onboardingDone: Boolean = false,
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val darkTheme: Boolean = true,
    val showSystemApps: Boolean = false,
    val confirmBeforeRemove: Boolean = true,
    val cloneNotificationsHintShown: Boolean = false
)

/** All user preferences and the PIN hash, persisted with DataStore. */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val pinSalt = stringPreferencesKey("pin_salt")
        val pinHash = stringPreferencesKey("pin_hash")
        val biometricEnabled = booleanPreferencesKey("biometric_enabled")
        val darkTheme = booleanPreferencesKey("dark_theme")
        val showSystemApps = booleanPreferencesKey("show_system_apps")
        val confirmBeforeRemove = booleanPreferencesKey("confirm_before_remove")
        val notificationsHintShown = booleanPreferencesKey("notifications_hint_shown")
    }

    val settings: Flow<CloneHubSettings> = context.dataStore.data.map { prefs ->
        CloneHubSettings(
            onboardingDone = prefs[Keys.onboardingDone] ?: false,
            pinEnabled = !(prefs[Keys.pinHash].isNullOrEmpty()),
            biometricEnabled = prefs[Keys.biometricEnabled] ?: false,
            darkTheme = prefs[Keys.darkTheme] ?: true,
            showSystemApps = prefs[Keys.showSystemApps] ?: false,
            confirmBeforeRemove = prefs[Keys.confirmBeforeRemove] ?: true,
            cloneNotificationsHintShown = prefs[Keys.notificationsHintShown] ?: false
        )
    }

    suspend fun setOnboardingDone(done: Boolean) = edit { it[Keys.onboardingDone] = done }
    suspend fun setBiometricEnabled(enabled: Boolean) = edit { it[Keys.biometricEnabled] = enabled }
    suspend fun setDarkTheme(dark: Boolean) = edit { it[Keys.darkTheme] = dark }
    suspend fun setShowSystemApps(show: Boolean) = edit { it[Keys.showSystemApps] = show }
    suspend fun setConfirmBeforeRemove(confirm: Boolean) = edit { it[Keys.confirmBeforeRemove] = confirm }
    suspend fun setNotificationsHintShown(shown: Boolean) = edit { it[Keys.notificationsHintShown] = shown }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        edit {
            it[Keys.pinSalt] = salt
            it[Keys.pinHash] = PinHasher.hash(pin, salt)
        }
    }

    suspend fun clearPin() = edit {
        it.remove(Keys.pinSalt)
        it.remove(Keys.pinHash)
        it[Keys.biometricEnabled] = false
    }

    /** Returns true when no PIN is set, or when [pin] matches the stored hash. */
    suspend fun verifyPin(pin: String): Boolean {
        var result = true
        context.dataStore.edit { prefs ->
            val salt = prefs[Keys.pinSalt].orEmpty()
            val hash = prefs[Keys.pinHash].orEmpty()
            result = hash.isEmpty() || PinHasher.verify(pin, salt, hash)
        }
        return result
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
