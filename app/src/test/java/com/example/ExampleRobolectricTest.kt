package com.example
 
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.PreferencesManager
import com.example.receiver.BootReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
 
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
 
    @Test
    fun test_appNameIsCorrect_andMatchesPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Battery Alarm Pro", appName)
 
        val prefs = PreferencesManager(context)
        prefs.targetPercentage = 95
        assertEquals(95, prefs.targetPercentage)
    }
 
    @Test
    fun test_defaultPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
         
        // Assert defaults
        assertEquals(100, prefs.targetPercentage)
        assertTrue(prefs.isRingtoneEnabled)
        assertTrue(prefs.repeatAlarm)
        assertTrue(prefs.vibrateEnabled)
    }
 
    @Test
    fun test_bootReceiver_triggersWithoutCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiver = BootReceiver()
        val intent = Intent(Intent.ACTION_BOOT_COMPLETED)
         
        // Ensure boot receiver does not crash on receive
        receiver.onReceive(context, intent)
    }
}
