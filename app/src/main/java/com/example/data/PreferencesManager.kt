package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("battery_alarm_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_TARGET_PERCENTAGE = "target_percentage"
        private const val KEY_ALARM_RINGTONE_ENABLED = "alarm_ringtone_enabled"
        private const val KEY_ALARM_VOICE_ENABLED = "alarm_voice_enabled"
        private const val KEY_SELECTED_RINGTONE_URI = "selected_ringtone_uri"
        private const val KEY_REPEAT_ALARM = "repeat_alarm"
        private const val KEY_VIBRATE_ENABLED = "vibrate_enabled"
        private const val KEY_GRADUAL_VOLUME = "gradual_volume"
        private const val KEY_VOICE_LANGUAGE = "voice_language"
        private const val KEY_VOICE_VOLUME = "voice_volume"
        private const val KEY_VOICE_TEXT = "voice_text"
        private const val KEY_MONITORING_ACTIVE = "monitoring_active"
        private const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
    }

    var targetPercentage: Int
        get() = prefs.getInt(KEY_TARGET_PERCENTAGE, 100)
        set(value) = prefs.edit().putInt(KEY_TARGET_PERCENTAGE, value.coerceIn(50, 100)).apply()

    var isRingtoneEnabled: Boolean
        get() = prefs.getBoolean(KEY_ALARM_RINGTONE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ALARM_RINGTONE_ENABLED, value).apply()

    var isVoiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_ALARM_VOICE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ALARM_VOICE_ENABLED, value).apply()

    var selectedRingtoneUri: String
        get() {
            val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            return prefs.getString(KEY_SELECTED_RINGTONE_URI, defaultUri?.toString() ?: "") ?: ""
        }
        set(value) = prefs.edit().putString(KEY_SELECTED_RINGTONE_URI, value).apply()

    var repeatAlarm: Boolean
        get() = prefs.getBoolean(KEY_REPEAT_ALARM, true)
        set(value) = prefs.edit().putBoolean(KEY_REPEAT_ALARM, value).apply()

    var vibrateEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATE_ENABLED, value).apply()

    var gradualVolume: Boolean
        get() = prefs.getBoolean(KEY_GRADUAL_VOLUME, false)
        set(value) = prefs.edit().putBoolean(KEY_GRADUAL_VOLUME, value).apply()

    var voiceLanguage: String
        get() = prefs.getString(KEY_VOICE_LANGUAGE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_VOICE_LANGUAGE, value).apply()

    var voiceVolume: Float
        get() = prefs.getFloat(KEY_VOICE_VOLUME, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_VOICE_VOLUME, value.coerceIn(0.0f, 1.0f)).apply()

    var voiceText: String
        get() = prefs.getString(KEY_VOICE_TEXT, "Battery has reached the target percentage! Please disconnect charger.") ?: "Battery has reached the target percentage! Please disconnect charger."
        set(value) = prefs.edit().putString(KEY_VOICE_TEXT, value).apply()

    var isMonitoringActive: Boolean
        get() = prefs.getBoolean(KEY_MONITORING_ACTIVE, true)
        set(value) = prefs.edit().putBoolean(KEY_MONITORING_ACTIVE, value).apply()

    var isTutorialCompleted: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, value).apply()
}
