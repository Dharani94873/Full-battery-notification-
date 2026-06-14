package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.ChargeHistory
import com.example.data.ChargeHistoryRepository
import com.example.data.PreferencesManager
import com.example.data.BatteryTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class BatteryAlarmService : Service(), TextToSpeech.OnInitListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: PreferencesManager
    private lateinit var repository: ChargeHistoryRepository
    private val triggeredIds = java.util.Collections.synchronizedSet(mutableSetOf<Int>())

    // Service state binders
    private val binder = LocalBinder()

    // Live battery status states
    private val _batteryStatus = MutableStateFlow(BatteryState())
    val batteryStatus: StateFlow<BatteryState> = _batteryStatus

    // Internal state tracking
    private var isCharging = false
    private var hasAlertedThisSession = false
    private var connectionTime: Long = 0L

    // Notification managers
    private val channelId = "battery_monitoring_channel"
    private val notificationId = 1001

    // Audio/Visual feedback components
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var vibrator: Vibrator? = null
    private var volumeHandler: Handler? = null

    // Live alarm active state
    private val _isAlarmRinging = MutableStateFlow(false)
    val isAlarmRinging: StateFlow<Boolean> = _isAlarmRinging

    data class BatteryState(
        val percentage: Int = 0,
        val temperatureCelsius: Float = 0f,
        val voltageVolts: Float = 0f,
        val chargingSource: String = "Unknown",
        val status: String = "Checking...",
        val isPlugged: Boolean = false,
        val currentNowMa: Int = 0,
        val watts: Float = 0f,
        val chargeTimeRemainingMs: Long = -1L
    )

    inner class LocalBinder : Binder() {
        fun getService(): BatteryAlarmService = this@BatteryAlarmService
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("BatteryAlarmService", "Service onCreate")
        prefs = PreferencesManager(this)
        repository = ChargeHistoryRepository(
            AppDatabase.getDatabase(this).chargeHistoryDao(),
            AppDatabase.getDatabase(this).batteryTriggerDao()
        )

        // Initialize TTS
        tts = TextToSpeech(this, this)

        // Initialize Vibrator
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        createNotificationChannel()
        startForeground(notificationId, buildNotification("Initializing monitor..."))

        // Register Dynamic BroadcastReceiver
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        registerReceiver(batteryReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("BatteryAlarmService", "Service onStartCommand")
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            setTtsLanguage(prefs.voiceLanguage)
            // Configure audio attributes to play through media audio stream
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            tts?.setAudioAttributes(audioAttributes)
            Log.d("BatteryAlarmService", "TTS Initialized successfully on MEDIA stream")
        } else {
            isTtsReady = false
            Log.e("BatteryAlarmService", "TTS Initialization failed")
        }
    }

    fun setTtsLanguage(langCode: String) {
        if (!isTtsReady) return
        val locale = when (langCode) {
            "es" -> Locale("es", "ES")
            "fr" -> Locale.FRANCE
            "de" -> Locale.GERMANY
            "hi" -> Locale("hi", "IN")
            else -> Locale.US
        }
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.e("BatteryAlarmService", "Language $langCode is not supported, falling back to US English")
            tts?.setLanguage(Locale.US)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                handleBatteryIntent(intent)
            }
        }
    }

    private fun handleBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percentage = if (level != -1 && scale != -1) (level * 100 / scale) else 0

        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val volt = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f

        val statusInt = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isPluggedInt = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)

        val isNowPlugged = isPluggedInt == BatteryManager.BATTERY_PLUGGED_AC ||
                isPluggedInt == BatteryManager.BATTERY_PLUGGED_USB ||
                isPluggedInt == BatteryManager.BATTERY_PLUGGED_WIRELESS

        val isNowCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusInt == BatteryManager.BATTERY_STATUS_FULL

        val sourceStr = when (isPluggedInt) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val statusStr = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        // Real-time hardware measurement
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        var currentNowMa = 0
        try {
            val rawCurrent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            // Scale if microAmps format
            currentNowMa = if (Math.abs(rawCurrent) > 50000) {
                rawCurrent / 1000
            } else {
                rawCurrent
            }
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Failed to read CURRENT_NOW", e)
        }

        // Wattage calculation
        val watts = if (currentNowMa != 0) {
            val amps = Math.abs(currentNowMa) / 1000f
            volt * amps
        } else {
            0f
        }

        // Charge time remaining
        var chargeTimeMs = -1L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                chargeTimeMs = batteryManager.computeChargeTimeRemaining()
            } catch (e: Exception) {
                Log.e("BatteryAlarmService", "Failed to computeChargeTimeRemaining", e)
            }
        }

        _batteryStatus.value = BatteryState(
            percentage = percentage,
            temperatureCelsius = temp,
            voltageVolts = volt,
            chargingSource = sourceStr,
            status = statusStr,
            isPlugged = isNowPlugged,
            currentNowMa = currentNowMa,
            watts = watts,
            chargeTimeRemainingMs = chargeTimeMs
        )

        // Session logic and DB insertions
        if (isNowCharging && !isCharging) {
            isCharging = true
            hasAlertedThisSession = false
            triggeredIds.clear() // Reset on new connect session
            connectionTime = System.currentTimeMillis()
            serviceScope.launch {
                repository.populateDefaultTriggers() // Make sure default thresholds exist
                repository.insertHistory(
                    ChargeHistory(
                        eventType = "CONNECTED",
                        batteryLevel = percentage,
                        details = "Connected to $sourceStr"
                    )
                )
            }
        } else if (!isNowCharging && isCharging) {
            isCharging = false
            hasAlertedThisSession = false
            triggeredIds.clear() // Reset on disconnect session
            val sessionTime = (System.currentTimeMillis() - connectionTime) / 1000
            val sessionStr = if (sessionTime > 60) "${sessionTime / 60}m" else "${sessionTime}s"
            serviceScope.launch {
                repository.insertHistory(
                    ChargeHistory(
                        eventType = "DISCONNECTED",
                        batteryLevel = percentage,
                        details = "Disconnected. Charged for $sessionStr"
                    )
                )
            }
            dismissAlarm() // Automatically reset/turn off alarm when disconnected
        }

        // Query and verify multiple battery triggers
        serviceScope.launch {
            repository.populateDefaultTriggers()
            val activeTriggers = repository.getActiveTriggers()
            for (trigger in activeTriggers) {
                val shouldTrigger = when (trigger.type) {
                    "LOW_BATTERY" -> {
                        // Triggers when unplugged and percentage falls matching threshold
                        !isNowPlugged && percentage <= trigger.percentage
                    }
                    "HIGH_BATTERY" -> {
                        // Triggers when plugged and percentage meets threshold
                        isNowPlugged && percentage >= trigger.percentage
                    }
                    else -> false
                }

                if (shouldTrigger) {
                    val key = trigger.id
                    if (!triggeredIds.contains(key)) {
                        triggeredIds.add(key)
                        repository.insertHistory(
                            ChargeHistory(
                                eventType = "ALERT_TRIGGERED",
                                batteryLevel = percentage,
                                details = "Alarm triggered: ${if (trigger.type == "LOW_BATTERY") "Low Battery" else "High Limit reached"} (${trigger.percentage}%)"
                            )
                        )
                        // Trigger actual sound/speech/vibration feedback
                        launch(Dispatchers.Main) {
                            triggerAlarmForTrigger(trigger)
                        }
                    }
                }
            }
        }

        // Keep notification updated
        updateNotification("Battery: $percentage% ($statusStr)")
    }

    fun triggerAlarmForTrigger(trigger: BatteryTrigger) {
        if (_isAlarmRinging.value) return
        _isAlarmRinging.value = true

        Log.d("BatteryAlarmService", "Alarm Triggered for trigger ${trigger.id}! Percentage: ${trigger.percentage}%")

        // 1. Speak Voice announcement if enabled
        if (trigger.isVoiceEnabled && prefs.isVoiceEnabled && isTtsReady) {
            val announcementText = if (trigger.type == "LOW_BATTERY") {
                "Battery alert! Low battery warning. Battery is at ${trigger.percentage} percent. Please plug in your charger."
            } else {
                "Battery alert! High charging threshold reached. Battery is at ${trigger.percentage} percent. Please disconnect your charger."
            }
            speakVoiceAnnouncement(announcementText, prefs.voiceVolume)
        }

        // 2. Play Ringtone if enabled
        if (trigger.isToneEnabled && prefs.isRingtoneEnabled) {
            playAlertRingtone()
        }

        // 3. Shake/Vibrate the device if enabled
        if (prefs.vibrateEnabled) {
            startContinuousVibration()
        }
    }

    fun triggerAlarm() {
        if (_isAlarmRinging.value) return
        _isAlarmRinging.value = true

        Log.d("BatteryAlarmService", "Alarm Triggered! Playing audio/speech alerts.")

        // 1. Speak Voice announcement if enabled
        if (prefs.isVoiceEnabled && isTtsReady) {
            speakVoiceAnnouncement(prefs.voiceText, prefs.voiceVolume)
        }

        // 2. Play Ringtone if enabled
        if (prefs.isRingtoneEnabled) {
            playAlertRingtone()
        }

        // 3. Shake/Vibrate the device if enabled
        if (prefs.vibrateEnabled) {
            startContinuousVibration()
        }
    }

    fun speakVoiceAnnouncement(customText: String, volume: Float) {
        if (tts == null || !isTtsReady) return
        try {
            // Set volume
            val bundle = android.os.Bundle()
            bundle.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
            tts?.speak(customText, TextToSpeech.QUEUE_FLUSH, bundle, "BatteryAlarmSpeech")
            Log.d("BatteryAlarmService", "TTS spoken completed call")
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Failed to announce TTS", e)
        }
    }

    private fun playAlertRingtone() {
        try {
            mediaPlayer?.release()
            val uriStr = prefs.selectedRingtoneUri
            val alertUri = if (uriStr.isNotEmpty()) Uri.parse(uriStr) else {
                Log.e("BatteryAlarmService", "Ringtone URI empty, falling back")
                return
            }

            // Always configure audio stream type
            mediaPlayer = MediaPlayer().apply {
                setDataSource(this@BatteryAlarmService, alertUri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = prefs.repeatAlarm
                prepare()
            }

            if (prefs.gradualVolume) {
                // Handle gradual volume increment
                mediaPlayer?.setVolume(0.1f, 0.1f)
                mediaPlayer?.start()
                startGradualVolumeIncrement()
            } else {
                mediaPlayer?.setVolume(1.0f, 1.0f)
                mediaPlayer?.start()
            }
            Log.d("BatteryAlarmService", "Ringtone playing: $alertUri")
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "MediaPlayer direct play fails", e)
            try {
                // Pure fallback
                mediaPlayer = MediaPlayer.create(this, android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI)
                mediaPlayer?.isLooping = prefs.repeatAlarm
                mediaPlayer?.start()
            } catch (ex: Exception) {
                Log.e("BatteryAlarmService", "Fallback system alarm also failed", ex)
            }
        }
    }

    private fun startGradualVolumeIncrement() {
        volumeHandler?.removeCallbacksAndMessages(null)
        volumeHandler = Handler(Looper.getMainLooper())
        var currentVolume = 0.1f
        val intervalMs = 2000L // every 2 seconds
        val step = 0.15f

        val incrementRunnable = object : Runnable {
            override fun run() {
                if (mediaPlayer == null || !_isAlarmRinging.value) return
                currentVolume = (currentVolume + step).coerceAtMost(1.0f)
                mediaPlayer?.setVolume(currentVolume, currentVolume)
                Log.d("BatteryAlarmService", "Incrementing volume to $currentVolume")
                if (currentVolume < 1.0f) {
                    volumeHandler?.postDelayed(this, intervalMs)
                }
            }
        }
        volumeHandler?.postDelayed(incrementRunnable, intervalMs)
    }

    private fun startContinuousVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 500, 200, 500, 200)
                val amplitudes = intArrayOf(0, 255, 0, 255, 0)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 500, 200, 500, 200), 0)
            }
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Failed to start vibration", e)
        }
    }

    fun dismissAlarm() {
        if (!_isAlarmRinging.value) return
        _isAlarmRinging.value = false
        Log.d("BatteryAlarmService", "Alarm Dismissed")

        // 1. Stop TTS instantly
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Error stopping TTS", e)
        }

        // 2. Stop Ringtone
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Error stopping MediaPlayer", e)
        }

        // 3. Stop volume task handler
        volumeHandler?.removeCallbacksAndMessages(null)
        volumeHandler = null

        // 4. Stop vibration
        try {
            vibrator?.cancel()
        } catch (e: Exception) {
            Log.e("BatteryAlarmService", "Error stopping vibration", e)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                channelId,
                "Battery Monitor Performance Guard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background Battery Monitoring"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Battery Guard Is Active")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, notification)
    }

    override fun onDestroy() {
        Log.d("BatteryAlarmService", "Service onDestroy")
        dismissAlarm()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // Reciever already unregistered safely
        }
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            // TTS shutdown error ignored safely
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
