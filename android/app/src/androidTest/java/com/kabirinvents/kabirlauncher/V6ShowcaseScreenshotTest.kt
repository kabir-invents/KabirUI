package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class V6ShowcaseScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureHomeWithThreeWidgetsAndEightApps() {
        composeRule.waitUntil(20_000) {
            var ready = false
            composeRule.activityRule.scenario.onActivity { a ->
                ready = a.apps.isNotEmpty()
            }
            ready
        }

        composeRule.activityRule.scenario.onActivity { a ->
            a.onboarded = true
            a.legalConsentAccepted = true
            a.defaultLauncherGatePending = false

            val dockKeys = a.dock.toSet()
            val candidates = a.apps.filter { it.key !in dockKeys }.ifEmpty { a.apps }.take(8)

            a.items.clear()
            a.items.add(HomeItem("clock", "clock", page = 0, x = 0, y = 0, w = 4, h = 2))
            a.items.add(HomeItem("battery", "battery", page = 0, x = 0, y = 2, w = 2, h = 1))
            a.items.add(
                HomeItem(
                    id = "weather",
                    kind = "weather",
                    page = 0,
                    x = 2,
                    y = 2,
                    w = 2,
                    h = 1,
                    settingsJson = """{"place":"Singapore","source":"manual"}"""
                )
            )
            candidates.forEachIndexed { idx, app ->
                a.items.add(
                    HomeItem(
                        id = "showcase_app_$idx",
                        kind = "app",
                        key = app.key,
                        page = 0,
                        x = idx % 4,
                        y = 4 + (idx / 4),
                        w = 1,
                        h = 1
                    )
                )
            }
            a.widgetWeather["weather"] = WeatherReading(
                celsius = 26.0,
                code = 2,
                updated = System.currentTimeMillis()
            )
            a.save()
        }

        composeRule.waitUntil(20_000) {
            composeRule.onAllNodes(hasText("100%", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        Thread.sleep(1500)

        val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val cropTop = 96.coerceAtMost(shot.height / 10)
        val cropped = Bitmap.createBitmap(shot, 0, cropTop, shot.width, shot.height - cropTop)

        val dir = File("/sdcard/Download/v6_screenshots")
        dir.mkdirs()
        FileOutputStream(File(dir, "launcher_real_home.png")).use { out ->
            cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
