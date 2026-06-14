package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "battery_triggers")
data class BatteryTrigger(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val percentage: Int,
    val type: String, // "LOW_BATTERY" or "HIGH_BATTERY"
    val isEnabled: Boolean = true,
    val isVoiceEnabled: Boolean = true,
    val isToneEnabled: Boolean = true
)
