package com.example.data

import com.example.data.local.AuditCategory
import com.example.data.local.AuditSeverity
import com.example.data.local.PrivacyMonitorSettings
import com.example.data.local.PrivacyPreferencesDataStore
import com.example.data.local.SensorAuditDao
import com.example.data.local.SensorAuditEntity
import kotlinx.coroutines.flow.Flow

class SensorAuditRepository(
    private val dao: SensorAuditDao,
    private val preferences: PrivacyPreferencesDataStore
) {
    val allEvents: Flow<List<SensorAuditEntity>> = dao.observeAllEvents()
    val alertCount: Flow<Int> = dao.observeAlertCount()
    val settings: Flow<PrivacyMonitorSettings> = preferences.settingsFlow

    fun eventsByCategory(category: AuditCategory): Flow<List<SensorAuditEntity>> =
        dao.observeEventsByCategory(category)

    suspend fun logEvent(
        category: AuditCategory,
        title: String,
        detail: String,
        severity: AuditSeverity,
        isBackground: Boolean = false
    ) {
        dao.insertEvent(
            SensorAuditEntity(
                category = category,
                title = title,
                detail = detail,
                severity = severity,
                isBackground = isBackground
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearAllEvents()
    }

    suspend fun setBackgroundMonitorEnabled(enabled: Boolean) =
        preferences.setBackgroundMonitorEnabled(enabled)

    suspend fun setCameraWatchEnabled(enabled: Boolean) =
        preferences.setCameraWatchEnabled(enabled)

    suspend fun setMicWatchEnabled(enabled: Boolean) =
        preferences.setMicWatchEnabled(enabled)

    suspend fun setAlertNotificationsEnabled(enabled: Boolean) =
        preferences.setAlertNotificationsEnabled(enabled)
}
