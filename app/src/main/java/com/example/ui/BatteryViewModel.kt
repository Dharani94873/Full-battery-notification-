package com.example.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChargeHistory
import com.example.data.ChargeHistoryRepository
import com.example.data.PreferencesManager
import com.example.data.BatteryTrigger
import com.example.service.BatteryAlarmService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BatteryViewModel(
    private val repository: ChargeHistoryRepository,
    private val prefs: PreferencesManager
) : ViewModel() {

    // History data flow
    val chargeHistory: StateFlow<List<ChargeHistory>> = repository.allHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Advanced threshold triggers database-backed flow
    val batteryTriggers: StateFlow<List<BatteryTrigger>> = repository.allTriggers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Tutorial onboarding wizard states
    private val _isTutorialCompleted = MutableStateFlow(prefs.isTutorialCompleted)
    val isTutorialCompleted: StateFlow<Boolean> = _isTutorialCompleted.asStateFlow()

    // Bound service instance
    private val _boundService = MutableStateFlow<BatteryAlarmService?>(null)
    val boundService: StateFlow<BatteryAlarmService?> = _boundService

    // Active Alarm State
    private val _isAlarmRinging = MutableStateFlow(false)
    val isAlarmRinging: StateFlow<Boolean> = _isAlarmRinging

    // Service Toggle state
    private val _isServiceActive = MutableStateFlow(false)
    val isServiceActive: StateFlow<Boolean> = _isServiceActive

    // Local snapshot of battery details for when Service is not active
    private val _fallbackBatteryState = MutableStateFlow(BatteryAlarmService.BatteryState())
    val fallbackBatteryState: StateFlow<BatteryAlarmService.BatteryState> = _fallbackBatteryState

    // Live Editable Settings
    private val _targetPercentage = MutableStateFlow(prefs.targetPercentage)
    val targetPercentage: StateFlow<Int> = _targetPercentage.asStateFlow()

    private val _isRingtoneEnabled = MutableStateFlow(prefs.isRingtoneEnabled)
    val isRingtoneEnabled: StateFlow<Boolean> = _isRingtoneEnabled.asStateFlow()

    private val _isVoiceEnabled = MutableStateFlow(prefs.isVoiceEnabled)
    val isVoiceEnabled: StateFlow<Boolean> = _isVoiceEnabled.asStateFlow()

    private val _repeatAlarm = MutableStateFlow(prefs.repeatAlarm)
    val repeatAlarm: StateFlow<Boolean> = _repeatAlarm.asStateFlow()

    private val _vibrateEnabled = MutableStateFlow(prefs.vibrateEnabled)
    val vibrateEnabled: StateFlow<Boolean> = _vibrateEnabled.asStateFlow()

    private val _gradualVolume = MutableStateFlow(prefs.gradualVolume)
    val gradualVolume: StateFlow<Boolean> = _gradualVolume.asStateFlow()

    private val _voiceLanguage = MutableStateFlow(prefs.voiceLanguage)
    val voiceLanguage: StateFlow<String> = _voiceLanguage.asStateFlow()

    private val _voiceVolume = MutableStateFlow(prefs.voiceVolume)
    val voiceVolume: StateFlow<Float> = _voiceVolume.asStateFlow()

    private val _voiceText = MutableStateFlow(prefs.voiceText)
    val voiceText: StateFlow<String> = _voiceText.asStateFlow()

    private val _selectedRingtoneTitle = MutableStateFlow("Default Alarm Tone")
    val selectedRingtoneTitle: StateFlow<String> = _selectedRingtoneTitle.asStateFlow()

    fun updateServiceBinding(service: BatteryAlarmService?) {
        _boundService.value = service
        if (service != null) {
            _isServiceActive.value = true
            // Sync ringing state from service directly
            viewModelScope.launch {
                service.isAlarmRinging.collect {
                    _isAlarmRinging.value = it
                }
            }
        } else {
            _isServiceActive.value = false
            _isAlarmRinging.value = false
        }
    }

    fun syncServiceActiveState(context: Context) {
        _isServiceActive.value = prefs.isMonitoringActive
        if (!prefs.isMonitoringActive) {
            fetchFallbackStatus(context)
        }
    }

    fun fetchFallbackStatus(context: Context) {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryIntent = context.registerReceiver(null, intentFilter)
        if (batteryIntent != null) {
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percentage = if (level != -1 && scale != -1) (level * 100 / scale) else 0

            val temp = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            val volt = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f

            val statusInt = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isNowCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
                    statusInt == BatteryManager.BATTERY_STATUS_FULL

            val statusStr = when (statusInt) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                else -> "Unplugged"
            }

            _fallbackBatteryState.value = BatteryAlarmService.BatteryState(
                percentage = percentage,
                temperatureCelsius = temp,
                voltageVolts = volt,
                chargingSource = if (isNowCharging) "Connected" else "Discharging",
                status = statusStr,
                isPlugged = isNowCharging
            )
        }
    }

    fun toggleMonitoringService(context: Context) {
        val newState = !prefs.isMonitoringActive
        prefs.isMonitoringActive = newState
        _isServiceActive.value = newState

        val serviceIntent = Intent(context, BatteryAlarmService::class.java)
        if (newState) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } else {
            context.stopService(serviceIntent)
            _boundService.value = null
        }
    }

    fun dismissActiveAlarm() {
        _boundService.value?.dismissAlarm()
        _isAlarmRinging.value = false
    }

    // Live Settings operations
    fun setTargetPercentage(value: Int) {
        prefs.targetPercentage = value
        _targetPercentage.value = value
    }

    fun setRingtoneEnabled(enabled: Boolean) {
        prefs.isRingtoneEnabled = enabled
        _isRingtoneEnabled.value = enabled
    }

    fun setVoiceEnabled(enabled: Boolean) {
        prefs.isVoiceEnabled = enabled
        _isVoiceEnabled.value = enabled
    }

    fun setRepeatAlarm(enabled: Boolean) {
        prefs.repeatAlarm = enabled
        _repeatAlarm.value = enabled
    }

    fun setVibrateEnabled(enabled: Boolean) {
        prefs.vibrateEnabled = enabled
        _vibrateEnabled.value = enabled
    }

    fun setGradualVolume(enabled: Boolean) {
        prefs.gradualVolume = enabled
        _gradualVolume.value = enabled
    }

    fun setVoiceLanguage(langCode: String) {
        prefs.voiceLanguage = langCode
        _voiceLanguage.value = langCode
        _boundService.value?.setTtsLanguage(langCode)
    }

    fun setVoiceVolume(volume: Float) {
        prefs.voiceVolume = volume
        _voiceVolume.value = volume
    }

    fun setVoiceText(text: String) {
        prefs.voiceText = text
        _voiceText.value = text
    }

    fun setSelectedRingtone(uriString: String, context: Context) {
        prefs.selectedRingtoneUri = uriString
        resolveRingtoneTitle(uriString, context)
    }

    fun resolveRingtoneTitle(uriString: String, context: Context) {
        if (uriString.isEmpty()) {
            _selectedRingtoneTitle.value = "Default Alarm Tone"
            return
        }
        viewModelScope.launch {
            try {
                val ringtone = RingtoneManager.getRingtone(context, android.net.Uri.parse(uriString))
                _selectedRingtoneTitle.value = ringtone?.getTitle(context) ?: "Unknown Tone"
            } catch (e: Exception) {
                _selectedRingtoneTitle.value = "Custom Tone"
            }
        }
    }

    // Testing Features
    fun triggerTestAlert() {
        val service = _boundService.value
        if (service != null) {
            service.triggerAlarm()
        } else {
            // If service isn't currently running, trigger it briefly locally
            _isAlarmRinging.value = true
        }
    }

    // Onboarding Tutorial Operations
    fun setTutorialCompleted(completed: Boolean) {
        prefs.isTutorialCompleted = completed
        _isTutorialCompleted.value = completed
    }

    // Trigger CRUD operations
    fun addTrigger(percentage: Int, type: String) {
        viewModelScope.launch {
            repository.insertTrigger(
                BatteryTrigger(
                    percentage = percentage.coerceIn(1, 100),
                    type = type,
                    isEnabled = true,
                    isVoiceEnabled = prefs.isVoiceEnabled,
                    isToneEnabled = prefs.isRingtoneEnabled
                )
            )
        }
    }

    fun updateTrigger(trigger: BatteryTrigger) {
        viewModelScope.launch {
            repository.updateTrigger(trigger)
        }
    }

    fun deleteTrigger(trigger: BatteryTrigger) {
        viewModelScope.launch {
            repository.deleteTrigger(trigger)
        }
    }

    fun resetDefaultTriggers() {
        viewModelScope.launch {
            repository.populateDefaultTriggers()
        }
    }

    fun clearLogHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }
}
