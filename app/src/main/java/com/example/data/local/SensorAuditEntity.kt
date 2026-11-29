package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AuditCategory(val label: String) {
    CAMERA("Camera"),
    MICROPHONE("Mic"),
    SENSOR("Sensors"),
    HARDWARE("Hardware"),
    PERMISSION("Permissions"),
    SYSTEM("Sentinel")
}

enum class AuditSeverity {
    SAFE,
    INFO,
    WARNING,
    ALERT
}

@Entity(tableName = "sensor_audit_events")
data class SensorAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val category: AuditCategory,
    val title: String,
    val detail: String,
    val severity: AuditSeverity,
    val isBackground: Boolean = false
)
