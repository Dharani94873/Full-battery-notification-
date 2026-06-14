package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.service.BatteryAlarmService
import com.example.ui.LiveBatteryVisualizer
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun battery_visualizer_screenshot() {
    val testState = BatteryAlarmService.BatteryState(
        percentage = 88,
        temperatureCelsius = 35.5f,
        voltageVolts = 4.12f,
        chargingSource = "AC Charger",
        status = "Charging",
        isPlugged = true
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        LiveBatteryVisualizer(
            state = testState,
            isMonitoring = true,
            isAlarmRinging = false,
            onDismissAlarm = {}
        )
      }
    }

    composeTestRule.waitForIdle()

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
