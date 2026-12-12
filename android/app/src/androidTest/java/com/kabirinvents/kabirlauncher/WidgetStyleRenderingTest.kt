package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.key
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import java.util.Date

@RunWith(AndroidJUnit4::class)
class WidgetStyleRenderingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun pineGlassShortWidgetShowsRingPercentageAndChargingBolt() {
        val charging = mutableStateOf(true)
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                FocusedTheme(activity) {
                    Box(Modifier.requiredSize(132.dp, 75.dp)) {
                        PineGlassBatteryFace(92, charging.value, { .92f }, { Color.Green }, reducedMotion = true)
                    }
                }
            }
        }
        compose.onNodeWithTag("battery_compact_ring").assertIsDisplayed()
        compose.onNodeWithText("92%", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Charging", useUnmergedTree = true).onFirst().assertExists()
        compose.runOnIdle { charging.value = false }
        compose.onNodeWithContentDescription("Charging", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun batteryGaugePaletteUsesRedWhiteGreenIndependentlyOfCharging() {
        for (charging in listOf(false, true)) {
            assertEquals(Color(0xFFFF453A), batteryBarColor(0, charging))
            assertEquals(Color.White, batteryBarColor(50, charging))
            assertEquals(Color(0xFF34E87A), batteryBarColor(100, charging))
        }
    }

    @Test fun narrowBatteryFaceFitsThreeDigitsAndShowsControls() {
        val a = compose.activity
        val showPercent = mutableStateOf(true)
        val showBolt = mutableStateOf(true)
        compose.runOnUiThread {
            a.setContent {
                FocusedTheme(a) {
                    Box(Modifier.requiredSize(127.dp, 70.dp)) {
                        PineGlassBatteryFace(100, true, { 1f }, { Color.Green }, reducedMotion = true,
                            showPercentage = showPercent.value, showChargingIndicator = showBolt.value)
                    }
                }
            }
        }
        val node = compose.onNodeWithTag("battery_gauge_reading", useUnmergedTree = true)
        val lines = mutableListOf<TextLayoutResult>()
        node.assertTextEquals("100%").assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(lines)) }
        check(!lines.single().isLineEllipsized(0))
        compose.runOnIdle { showBolt.value = false }
        compose.onNodeWithTag("battery_compact_charging",useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle { showPercent.value = false }
        node.assertDoesNotExist()
    }

    @Test fun setupOffersPineGlassAndClassicBarAndSelectsEachIndependently() {
        val activity = compose.activity
        val selected = mutableStateOf(0)
        val classic = WidgetStyleCatalog.CLASSIC_BATTERY_STYLE
        compose.runOnUiThread {
            activity.setContent {
                FocusedTheme(activity) {
                    StyleGallery(false, selected.value, Date()) { selected.value = it }
                }
            }
        }
        compose.onNodeWithTag("setup_widget_battery_style_0").assertIsDisplayed()
        compose.onNodeWithTag("setup_widget_battery_style_$classic").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(classic, selected.value) }
        compose.onNodeWithTag("setup_widget_battery_style_0").performClick()
        compose.runOnIdle { assertEquals(0, selected.value) }
        compose.onNodeWithTag("setup_widget_battery_style_1").assertDoesNotExist()
    }

    @Test fun classicBarUsesSeparateRenderPathAndHonorsChargingVisibility() {
        val activity = compose.activity
        val charging = mutableStateOf(true)
        val showBolt = mutableStateOf(true)
        compose.runOnUiThread {
            activity.setContent {
                FocusedTheme(activity) {
                    Box(Modifier.requiredSize(132.dp, 75.dp)) {
                        BatteryStyleFace(
                            WidgetStyleCatalog.CLASSIC_BATTERY_STYLE, 92, charging.value,
                            { .92f }, { Color.Green }, showChargingIndicator = showBolt.value
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("battery_classic_bar").assertIsDisplayed()
        compose.onNodeWithText("92%", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("battery_classic_charging", useUnmergedTree = true).assertExists()
        compose.runOnIdle { showBolt.value = false }
        compose.onNodeWithTag("battery_classic_charging", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { showBolt.value = true; charging.value = false }
        compose.onNodeWithTag("battery_classic_charging", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun captureBatteryPreviewsFromOneByOneThroughThreeByThree() {
        val selected = mutableStateOf(RenderCase("battery", 0, 1, 1))
        val activity = compose.activity
        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.setContent {
                val item = selected.value
                FocusedTheme(activity) {
                    key(item.style, item.widthCells, item.heightCells) {
                        val width = (item.widthCells * 80 + (item.widthCells - 1) * 8).dp
                        val height = (item.heightCells * 80 + (item.heightCells - 1) * 8).dp
                        Box(
                            Modifier.requiredSize(width, height)
                                .background(Color(0xFF0B1010)).testTag("battery_size_capture"),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) { BatteryChoicePreview(item.style) }
                    }
                }
            }
        }
        val root = File(activity.getExternalFilesDir(null), "battery-sizes").apply { mkdirs() }
        val capture = compose.onNodeWithTag("battery_size_capture")
        var saved = 0
        for (width in 1..3) for (height in 1..3) {
            for (style in WidgetStyleCatalog.pickerBatteryStyles) {
                compose.runOnIdle { selected.value = RenderCase("battery", style, width, height) }
                compose.waitForIdle()
                compose.onNodeWithText("88%", useUnmergedTree = true).assertIsDisplayed()
                val bitmap = capture.captureToImage().asAndroidBitmap()
                File(root, "${width}x${height}-$style.png").outputStream().use {
                    check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
                saved++
            }
        }
        assertEquals(27, saved)
    }

    @Test fun captureAllBuiltInStoreWidgetsAtNineSizes() {
        val activity = compose.activity
        val widget = mutableStateOf(storeWidgets.first())
        val span = mutableStateOf(1 to 1)
        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.setContent {
                val item = widget.value
                val (w, h) = span.value
                FocusedTheme(activity) {
                    key(item.key, w, h) {
                        Box(
                            Modifier.requiredSize((88 * w - 8).dp, (88 * h - 8).dp)
                                .background(Color(0xFF0B1010)).testTag("store_size_capture")
                        ) { WidgetStorePreviewFace(item, activity.changelogVersionName) }
                    }
                }
            }
        }
        val output = File(activity.getExternalFilesDir(null), "widget-store-sizes").apply { mkdirs() }
        val tile = compose.onNodeWithTag("store_size_capture")
        assertEquals(6, storeWidgets.size)
        var saved = 0
        for (w in 1..3) for (h in 1..3) for (item in storeWidgets) {
            compose.runOnIdle { widget.value = item; span.value = w to h }
            compose.waitForIdle()
            if (item.kind == "battery") compose.onNodeWithText("88%", useUnmergedTree = true).assertIsDisplayed()
            if (item.style == WidgetStyleCatalog.SOLID_BATTERY_STYLE) {
                val fill = compose.onNodeWithTag("battery_solid_fill", useUnmergedTree = true).assertIsDisplayed()
                assertEquals(tile.fetchSemanticsNode().boundsInRoot, fill.fetchSemanticsNode().boundsInRoot)
            }
            if (item.kind == "changelog") compose.onNodeWithTag("whats_new_widget").assertIsDisplayed()
            if (item.kind == "weather") {
                compose.onNodeWithTag("weather_current_temperature", useUnmergedTree = true)
                    .assertTextEquals("22°").assertIsDisplayed()
                val forecast = compose.onNodeWithTag("weather_forecast_row", useUnmergedTree = true)
                val metrics = compose.onNodeWithTag("weather_metrics_row", useUnmergedTree = true)
                if (w == 2 && h == 1) {
                    val textLayout = mutableListOf<TextLayoutResult>()
                    val range = compose.onNodeWithTag("weather_temperature_range", useUnmergedTree = true)
                        .assertTextEquals("H 24°  L 20°").assertIsDisplayed()
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                            check(getLayout(textLayout))
                        }.fetchSemanticsNode().boundsInRoot
                    val frame = compose.onNodeWithTag("weather_face_wide", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    compose.onNodeWithTag("weather_wide_city", useUnmergedTree = true)
                        .assertTextEquals("Singapore").assertIsDisplayed()
                    check(!textLayout.single().isLineEllipsized(0) && range.bottom < frame.bottom - frame.height * .06f) {
                        "Wide weather range is clipped"
                    }
                }
                if (w == 3 && h == 3) {
                    forecast.assertIsDisplayed()
                    metrics.assertIsDisplayed()
                    for (metric in listOf("54%", "11 km/h", "10%")) {
                        val value = compose.onNodeWithText(metric, useUnmergedTree = true).assertIsDisplayed()
                        check(value.fetchSemanticsNode().boundsInRoot.bottom <=
                            tile.fetchSemanticsNode().boundsInRoot.bottom - 12f) { "Clipped $metric" }
                    }
                } else {
                    forecast.assertDoesNotExist()
                    metrics.assertDoesNotExist()
                }
            }
            val bitmap = tile.captureToImage().asAndroidBitmap()
            File(output, "${w}x${h}-${item.key}.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
            saved++
        }
        assertEquals(54, saved)
    }

    private data class RenderCase(val kind: String, val style: Int, val widthCells: Int, val heightCells: Int)

    @Test fun everyNewClockAndBatteryStyleRendersFromOneByOneThroughFourByFour() {
        val cases = listOf(1 to 1, 2 to 1, 2 to 2, 3 to 1, 3 to 2, 4 to 4)
        val selected = mutableStateOf(RenderCase("clock", 48, 1, 1))
        val activity = compose.activity

        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.power = 0
            activity.setContent {
                val item = selected.value
                FocusedTheme(activity) {
                    key(item.kind, item.style, item.widthCells, item.heightCells) {
                        val width = (item.widthCells * 80 + (item.widthCells - 1) * 8).dp
                        val height = (item.heightCells * 80 + (item.heightCells - 1) * 8).dp
                        Box(Modifier.requiredSize(width, height).testTag("widget_style_render")) {
                            if(item.kind == "clock") {
                                ClockStyleFace(item.style, Date(1_792_000_000_000L), 76, configOverride = ClockConfig())
                            } else {
                                BatteryStyleFace(item.style, 76, true, { .76f }, { Color(0xFFB6DAFF) })
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        for(kind in listOf("clock", "battery")) {
            for(style in 48..57) {
                for((width, height) in cases) {
                    compose.runOnUiThread { selected.value = RenderCase(kind, style, width, height) }
                    compose.waitUntil(15_000) {
                        compose.onAllNodesWithTag("widget_style_render").fetchSemanticsNodes().isNotEmpty()
                    }
                }
            }
        }

        assertEquals("Ten clock styles must be present", 58, WidgetStyleCatalog.clockNames.size)
        assertEquals("Legacy and Solid Fill battery styles must be present", 60, WidgetStyleCatalog.batteryNames.size)
    }

    @Test fun captureAll58ClockWidgetStyles() {
        val selectedStyle = mutableStateOf(0)
        val activity = compose.activity
        val resolver = activity.contentResolver
        var savedCount = 0

        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.power = 0
            activity.setContent {
                val style = selectedStyle.value
                FocusedTheme(activity) {
                    key(style) {
                        Box(
                            Modifier
                                .background(Color(0xFF0E1116))
                                .padding(12.dp)
                                .requiredSize(344.dp, 168.dp)
                                .testTag("widget_style_capture")
                        ) {
                            ClockStyleFace(style, Date(1_792_000_000_000L), 76, configOverride = ClockConfig())
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        WidgetStyleCatalog.clockNames.forEachIndexed { style, name ->
            compose.runOnUiThread { selectedStyle.value = style }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("widget_style_capture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            val bitmap = compose.onNodeWithTag("widget_style_capture").captureToImage().asAndroidBitmap()
            val safeName = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val fileName = "%02d_%s.png".format(style, safeName)
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/clock_styles")
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to insert MediaStore entry for $fileName")
            resolver.openOutputStream(uri)!!.use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            savedCount++
        }

        assertEquals(58, savedCount)
    }

    @Test fun captureBatteryAndWeatherWidgets() {
        val selectedBattery = mutableStateOf(0)
        val selectedWeatherSize = mutableStateOf<Pair<Int, Int>?>(null)
        val activity = compose.activity
        val resolver = activity.contentResolver
        val sampleReading = setupPreviewWeatherReading()
        val sampleSettings = WeatherWidgetSettings(place = WeatherPlace("Cupertino", 37.323, -122.032), fahrenheit = false)
        var savedCount = 0

        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.power = 0
            activity.setContent {
                val wSize = selectedWeatherSize.value
                val bStyle = selectedBattery.value
                FocusedTheme(activity) {
                    if (wSize != null) {
                        val wDp = (wSize.first * 80 + (wSize.first - 1) * 8).dp
                        val hDp = (wSize.second * 80 + (wSize.second - 1) * 8).dp
                        key(wSize.first, wSize.second) {
                            Box(
                                Modifier
                                    .background(Color(0xFF0E1116))
                                    .padding(12.dp)
                                    .requiredSize(wDp, hDp)
                                    .testTag("bw_capture")
                            ) {
                                WeatherWidget(sampleReading, sampleSettings, reducedMotion = true)
                            }
                        }
                    } else {
                        key(bStyle) {
                            Box(
                                Modifier
                                    .background(Color(0xFF0E1116))
                                    .padding(12.dp)
                                    .requiredSize(168.dp, 168.dp)
                                    .testTag("bw_capture")
                            ) {
                                BatteryStyleFace(bStyle, 76, true, { .76f }, { Color(0xFFB6DAFF) })
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        WidgetStyleCatalog.batteryNames.forEachIndexed { style, name ->
            compose.runOnUiThread { selectedWeatherSize.value = null; selectedBattery.value = style }
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("bw_capture").fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            val bitmap = compose.onNodeWithTag("bw_capture").captureToImage().asAndroidBitmap()
            val safeName = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val fileName = "battery_%02d_%s.png".format(style, safeName)
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/battery_weather")
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to insert $fileName")
            resolver.openOutputStream(uri)!!.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            savedCount++
        }

        val weatherSizes = listOf(2 to 1, 2 to 2, 4 to 2, 4 to 4)
        weatherSizes.forEach { (w, h) ->
            compose.runOnUiThread { selectedWeatherSize.value = w to h }
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("bw_capture").fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            val bitmap = compose.onNodeWithTag("bw_capture").captureToImage().asAndroidBitmap()
            val fileName = "weather_${w}x${h}.png"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/battery_weather")
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to insert $fileName")
            resolver.openOutputStream(uri)!!.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            savedCount++
        }

        assertEquals(WidgetStyleCatalog.batteryNames.size + weatherSizes.size, savedCount)
    }
}
