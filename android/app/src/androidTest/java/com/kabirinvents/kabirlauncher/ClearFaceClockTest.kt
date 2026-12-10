package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ClearFaceClockTest {
    @get:Rule val compose = createComposeRule()

    private val now = Calendar.getInstance().apply {
        set(2026, Calendar.APRIL, 19, 12, 46, 0)
    }.time

    @Test fun showsTimeDateAndTemperatureWithCompactConditionIcon() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 190.dp, height = 90.dp)) {
                    ClockStyleFace(0, now, 88, weatherOverride = WeatherReading(28.0, 2, now.time), instanceScoped = true)
                }
            }
        }
        compose.onNodeWithText(SimpleDateFormat("h:mm", Locale.getDefault()).format(now)).assertIsDisplayed()
        compose.onNodeWithText(SimpleDateFormat("EEE, MMMM d", Locale.getDefault()).format(now)).assertIsDisplayed()
        compose.onNodeWithText("28°C").assertIsDisplayed()
        compose.onNodeWithTag("clear_face_weather_symbol").assertIsDisplayed()
        compose.onNodeWithTag("clear_face_date_weather").assertIsDisplayed()
        compose.onNodeWithTag("clear_face_background").assertDoesNotExist()
    }

    @Test fun honorsWeatherAndDateTogglesAndShowsBatteryCaption() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 240.dp, height = 135.dp)) {
                    ClockStyleFace(
                        0, now, 88,
                        configOverride = ClockConfig(showWeather = false, showDate = false, showBattery = true),
                        weatherOverride = WeatherReading(28.0, 2, now.time),
                        instanceScoped = true
                    )
                }
            }
        }
        compose.onNodeWithText("28°C").assertDoesNotExist()
        compose.onNodeWithText(SimpleDateFormat("EEE, MMMM d", Locale.getDefault()).format(now)).assertDoesNotExist()
        compose.onNodeWithText("88%").assertIsDisplayed()
    }

    @Test fun leavesWeatherOutWhenNoReadingIsAvailable() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 240.dp, height = 135.dp)) {
                    ClockStyleFace(0, now, -1, configOverride = ClockConfig(showDate = false), instanceScoped = true)
                }
            }
        }
        compose.onNodeWithText(SimpleDateFormat("h:mm", Locale.getDefault()).format(now)).assertIsDisplayed()
        compose.onNodeWithText("28°C").assertDoesNotExist()
        compose.onNodeWithTag("clear_face_weather_symbol").assertDoesNotExist()
    }
}
