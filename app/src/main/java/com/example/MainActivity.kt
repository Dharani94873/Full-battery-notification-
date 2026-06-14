package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.ChargeHistoryRepository
import com.example.data.PreferencesManager
import com.example.service.BatteryAlarmService
import com.example.ui.BatteryDashboardScreen
import com.example.ui.BatteryViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private var batteryService: BatteryAlarmService? = null
    private var isBound = false

    private val prefs by lazy { PreferencesManager(this) }
    private val db by lazy { AppDatabase.getDatabase(this) }
    private val repository by lazy { ChargeHistoryRepository(db.chargeHistoryDao(), db.batteryTriggerDao()) }

    // Custom view model factory for VM level constructor injections
    @Suppress("UNCHECKED_CAST")
    inner class Factory : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BatteryViewModel(repository, prefs) as T
        }
    }

    private val viewModel: BatteryViewModel by viewModels { Factory() }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as BatteryAlarmService.LocalBinder
            batteryService = binder.getService()
            viewModel.updateServiceBinding(batteryService)
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            batteryService = null
            viewModel.updateServiceBinding(null)
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request runtime permission for notifications on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                101
            )
        }

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    BatteryDashboardScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Bind to battery foreground monitor service
        val intent = Intent(this, BatteryAlarmService::class.java)
        try {
            bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) {
            // Service not registered or start fails gracefully
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncServiceActiveState(this)
    }

    override fun onStop() {
        super.onStop()
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (e: Exception) {
                // Ignore service unbinding crashes
            }
            isBound = false
            batteryService = null
            viewModel.updateServiceBinding(null)
        }
    }
}

