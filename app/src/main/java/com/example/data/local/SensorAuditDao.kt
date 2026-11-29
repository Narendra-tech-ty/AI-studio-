package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorAuditDao {
    @Query("SELECT * FROM sensor_audit_events ORDER BY timestamp DESC LIMIT 200")
    fun observeAllEvents(): Flow<List<SensorAuditEntity>>

    @Query("SELECT * FROM sensor_audit_events WHERE category = :category ORDER BY timestamp DESC LIMIT 200")
    fun observeEventsByCategory(category: AuditCategory): Flow<List<SensorAuditEntity>>

    @Query("SELECT COUNT(*) FROM sensor_audit_events WHERE severity IN ('WARNING', 'ALERT')")
    fun observeAlertCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: SensorAuditEntity)

    @Query("DELETE FROM sensor_audit_events")
    suspend fun clearAllEvents()
}
