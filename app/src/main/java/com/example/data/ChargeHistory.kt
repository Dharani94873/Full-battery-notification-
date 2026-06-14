package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "charge_history")
data class ChargeHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String, // "CONNECTED", "DISCONNECTED", "ALERT_TRIGGERED"
    val batteryLevel: Int,
    val details: String
)
