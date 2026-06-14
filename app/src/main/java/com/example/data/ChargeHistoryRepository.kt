package com.example.data

import kotlinx.coroutines.flow.Flow

class ChargeHistoryRepository(
    private val chargeHistoryDao: ChargeHistoryDao,
    private val batteryTriggerDao: BatteryTriggerDao
) {
    val allHistory: Flow<List<ChargeHistory>> = chargeHistoryDao.getAllHistory()
    
    // Trigger flows & operations
    val allTriggers: Flow<List<BatteryTrigger>> = batteryTriggerDao.getAllTriggersFlow()

    suspend fun getActiveTriggers(): List<BatteryTrigger> {
        return batteryTriggerDao.getActiveTriggers()
    }

    suspend fun insertTrigger(trigger: BatteryTrigger) {
        batteryTriggerDao.insertTrigger(trigger)
    }

    suspend fun updateTrigger(trigger: BatteryTrigger) {
        batteryTriggerDao.updateTrigger(trigger)
    }

    suspend fun deleteTrigger(trigger: BatteryTrigger) {
        batteryTriggerDao.deleteTrigger(trigger)
    }

    suspend fun getTriggersDirect(): List<BatteryTrigger> {
        return batteryTriggerDao.getAllTriggersDirect()
    }

    suspend fun populateDefaultTriggers() {
        val current = batteryTriggerDao.getAllTriggersDirect()
        if (current.isEmpty()) {
            batteryTriggerDao.insertTrigger(BatteryTrigger(percentage = 20, type = "LOW_BATTERY", isEnabled = true))
            batteryTriggerDao.insertTrigger(BatteryTrigger(percentage = 80, type = "HIGH_BATTERY", isEnabled = true))
        }
    }

    suspend fun insertHistory(history: ChargeHistory) {
        chargeHistoryDao.insertHistory(history)
    }

    suspend fun clearHistory() {
        chargeHistoryDao.clearHistory()
    }
}
