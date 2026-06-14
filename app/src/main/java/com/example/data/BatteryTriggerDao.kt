package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryTriggerDao {
    @Query("SELECT * FROM battery_triggers ORDER BY type DESC, percentage ASC")
    fun getAllTriggersFlow(): Flow<List<BatteryTrigger>>

    @Query("SELECT * FROM battery_triggers")
    suspend fun getAllTriggersDirect(): List<BatteryTrigger>

    @Query("SELECT * FROM battery_triggers WHERE isEnabled = 1")
    suspend fun getActiveTriggers(): List<BatteryTrigger>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrigger(trigger: BatteryTrigger)

    @Update
    suspend fun updateTrigger(trigger: BatteryTrigger)

    @Delete
    suspend fun deleteTrigger(trigger: BatteryTrigger)

    @Query("DELETE FROM battery_triggers")
    suspend fun clearTriggers()
}
