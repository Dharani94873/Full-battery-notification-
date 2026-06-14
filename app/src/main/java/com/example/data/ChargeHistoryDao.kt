package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargeHistoryDao {
    @Query("SELECT * FROM charge_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<ChargeHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: ChargeHistory)

    @Query("DELETE FROM charge_history")
    suspend fun clearHistory()
}
