package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.key
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Date

@RunWith(AndroidJUnit4::class)
class WidgetStyleRenderingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
                    compose.waitForIdle()
                    compose.waitUntil(5_000) {
                        compose.onAllNodesWithTag("widget_style_render").fetchSemanticsNodes().isNotEmpty()
                    }
                }
            }
        }

        assertEquals("Ten clock styles must be present", 58, WidgetStyleCatalog.clockNames.size)
        assertEquals("Ten battery styles must be present", 58, WidgetStyleCatalog.batteryNames.size)
    }
}
