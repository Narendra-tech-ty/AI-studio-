package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.privacyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sensor_guard_prefs"
)

data class PrivacyMonitorSettings(
    val backgroundMonitorEnabled: Boolean = false,
    val cameraWatchEnabled: Boolean = true,
    val micWatchEnabled: Boolean = true,
    val alertNotificationsEnabled: Boolean = true
)

class PrivacyPreferencesDataStore(private val context: Context) {
    private object Keys {
        val BACKGROUND_MONITOR = booleanPreferencesKey("background_monitor_enabled")
        val CAMERA_WATCH = booleanPreferencesKey("camera_watch_enabled")
        val MIC_WATCH = booleanPreferencesKey("mic_watch_enabled")
        val ALERT_NOTIFICATIONS = booleanPreferencesKey("alert_notifications_enabled")
    }

    val settingsFlow: Flow<PrivacyMonitorSettings> = context.privacyDataStore.data.map { prefs ->
        PrivacyMonitorSettings(
            backgroundMonitorEnabled = prefs[Keys.BACKGROUND_MONITOR] ?: false,
            cameraWatchEnabled = prefs[Keys.CAMERA_WATCH] ?: true,
            micWatchEnabled = prefs[Keys.MIC_WATCH] ?: true,
            alertNotificationsEnabled = prefs[Keys.ALERT_NOTIFICATIONS] ?: true
        )
    }

    suspend fun setBackgroundMonitorEnabled(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.BACKGROUND_MONITOR] = enabled }
    }

    suspend fun setCameraWatchEnabled(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.CAMERA_WATCH] = enabled }
    }

    suspend fun setMicWatchEnabled(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.MIC_WATCH] = enabled }
    }

    suspend fun setAlertNotificationsEnabled(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.ALERT_NOTIFICATIONS] = enabled }
    }
}
