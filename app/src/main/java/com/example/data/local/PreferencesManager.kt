package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppNotificationSound
import com.example.domain.ManagementMode
import com.example.domain.SoundSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "atur_uang_prefs")

data class UserSettings(
    val isDarkMode: Boolean = false,
    val managementMode: ManagementMode = ManagementMode.COMBINED,
    val hasCompletedOnboarding: Boolean = false,
    val defaultInitialBalance: Long = 0L,
    val defaultMonthlyLimit: Long = 3_000_000L,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val soundSource: SoundSource = SoundSource.APP_PRESET,
    val appSoundKey: String = AppNotificationSound.CHIME_KEUANGAN.key,
    val systemSoundUri: String? = null,
    val systemSoundTitle: String? = null,
    val googleEmail: String? = null,
    val googleDisplayName: String? = null,
    val lastDriveBackupMillis: Long? = null,
    val autoCloudBackupEnabled: Boolean = true,
    val hasPendingCloudBackup: Boolean = false,
    val activeProfileId: Long = 1L
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val MANAGEMENT_MODE = stringPreferencesKey("management_mode")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val DEFAULT_INITIAL_BALANCE = longPreferencesKey("default_initial_balance")
        val DEFAULT_MONTHLY_LIMIT = longPreferencesKey("default_monthly_limit")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val SOUND_SOURCE = stringPreferencesKey("sound_source")
        val APP_SOUND_KEY = stringPreferencesKey("app_sound_key")
        val SYSTEM_SOUND_URI = stringPreferencesKey("system_sound_uri")
        val SYSTEM_SOUND_TITLE = stringPreferencesKey("system_sound_title")
        val GOOGLE_EMAIL = stringPreferencesKey("google_email")
        val GOOGLE_DISPLAY_NAME = stringPreferencesKey("google_display_name")
        val LAST_DRIVE_BACKUP_MILLIS = longPreferencesKey("last_drive_backup_millis")
        val AUTO_CLOUD_BACKUP_ENABLED = booleanPreferencesKey("auto_cloud_backup_enabled")
        val HAS_PENDING_CLOUD_BACKUP = booleanPreferencesKey("has_pending_cloud_backup")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val LEGACY_PROFILE_SYNCED = booleanPreferencesKey("legacy_profile_synced")
    }

    val userSettingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.MANAGEMENT_MODE]?.let { name ->
            runCatching { ManagementMode.valueOf(name) }.getOrNull()
        } ?: ManagementMode.COMBINED

        val soundSource = prefs[Keys.SOUND_SOURCE]?.let { name ->
            runCatching { SoundSource.valueOf(name) }.getOrNull()
        } ?: SoundSource.APP_PRESET

        UserSettings(
            isDarkMode = prefs[Keys.IS_DARK_MODE] ?: false,
            managementMode = mode,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            defaultInitialBalance = prefs[Keys.DEFAULT_INITIAL_BALANCE] ?: 0L,
            defaultMonthlyLimit = prefs[Keys.DEFAULT_MONTHLY_LIMIT] ?: 3_000_000L,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            soundSource = soundSource,
            appSoundKey = prefs[Keys.APP_SOUND_KEY] ?: AppNotificationSound.CHIME_KEUANGAN.key,
            systemSoundUri = prefs[Keys.SYSTEM_SOUND_URI],
            systemSoundTitle = prefs[Keys.SYSTEM_SOUND_TITLE],
            googleEmail = prefs[Keys.GOOGLE_EMAIL],
            googleDisplayName = prefs[Keys.GOOGLE_DISPLAY_NAME],
            lastDriveBackupMillis = prefs[Keys.LAST_DRIVE_BACKUP_MILLIS],
            autoCloudBackupEnabled = prefs[Keys.AUTO_CLOUD_BACKUP_ENABLED] ?: true,
            hasPendingCloudBackup = prefs[Keys.HAS_PENDING_CLOUD_BACKUP] ?: false,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L
        )
    }

    suspend fun getSnapshot(): UserSettings = userSettingsFlow.first()

    suspend fun isLegacyProfileSynced(): Boolean {
        return context.dataStore.data.first()[Keys.LEGACY_PROFILE_SYNCED] ?: false
    }

    suspend fun markLegacyProfileSynced() {
        context.dataStore.edit { it[Keys.LEGACY_PROFILE_SYNCED] = true }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_MODE] = enabled }
    }

    suspend fun setManagementMode(mode: ManagementMode) {
        context.dataStore.edit { it[Keys.MANAGEMENT_MODE] = mode.name }
    }

    suspend fun completeOnboarding(
        mode: ManagementMode,
        initialBalance: Long,
        monthlyLimit: Long
    ) {
        context.dataStore.edit {
            it[Keys.HAS_COMPLETED_ONBOARDING] = true
            it[Keys.MANAGEMENT_MODE] = mode.name
            it[Keys.DEFAULT_INITIAL_BALANCE] = initialBalance
            it[Keys.DEFAULT_MONTHLY_LIMIT] = monthlyLimit
        }
    }

    suspend fun setDefaultTargets(initialBalance: Long, monthlyLimit: Long) {
        context.dataStore.edit {
            it[Keys.DEFAULT_INITIAL_BALANCE] = initialBalance
            it[Keys.DEFAULT_MONTHLY_LIMIT] = monthlyLimit
        }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour
            it[Keys.REMINDER_MINUTE] = minute
        }
    }

    suspend fun setAppSound(soundKey: String) {
        context.dataStore.edit {
            it[Keys.SOUND_SOURCE] = SoundSource.APP_PRESET.name
            it[Keys.APP_SOUND_KEY] = soundKey
        }
    }

    suspend fun setSystemSound(uri: String, title: String) {
        context.dataStore.edit {
            it[Keys.SOUND_SOURCE] = SoundSource.SYSTEM_RINGTONE.name
            it[Keys.SYSTEM_SOUND_URI] = uri
            it[Keys.SYSTEM_SOUND_TITLE] = title
        }
    }

    suspend fun setGoogleAccount(email: String?, displayName: String?) {
        context.dataStore.edit {
            if (email != null) it[Keys.GOOGLE_EMAIL] = email else it.remove(Keys.GOOGLE_EMAIL)
            if (displayName != null) it[Keys.GOOGLE_DISPLAY_NAME] = displayName else it.remove(Keys.GOOGLE_DISPLAY_NAME)
        }
    }

    suspend fun setLastDriveBackupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_DRIVE_BACKUP_MILLIS] = millis }
    }

    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLOUD_BACKUP_ENABLED] = enabled }
    }

    suspend fun setPendingAutoCloudBackup(pending: Boolean) {
        context.dataStore.edit { it[Keys.HAS_PENDING_CLOUD_BACKUP] = pending }
    }
}
