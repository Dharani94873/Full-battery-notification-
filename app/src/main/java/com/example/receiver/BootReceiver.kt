package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.PreferencesManager
import com.example.service.BatteryAlarmService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "Boot completed broadcast received")
            val prefs = PreferencesManager(context)
            if (prefs.isMonitoringActive) {
                Log.d("BootReceiver", "Monitoring is enabled in preferences, starting service...")
                val serviceIntent = Intent(context, BatteryAlarmService::class.java)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                } catch (e: Exception) {
                    Log.e("BootReceiver", "Failed to auto-start service on boot", e)
                }
            } else {
                Log.d("BootReceiver", "Monitoring is disabled. Skipping auto-start.")
            }
        }
    }
}
