package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompactBatteryWidgetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactStylesRenderChargeReadingsAndUnknownSeparately() {
        val style = mutableIntStateOf(WidgetStyleCatalog.SOLID_BATTERY_STYLE)
        val percent = mutableIntStateOf(0)
        val charging = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 140.dp, height = 65.dp)) {
                    BatteryStyleFace(
                        style.intValue, percent.intValue, charging.value,
                        { percent.intValue.coerceAtLeast(0) / 100f }, { Color.Green }
                    )
                }
            }
        }
        for ((id, tag) in listOf(
            WidgetStyleCatalog.SOLID_BATTERY_STYLE to "battery_solid_fill",
            WidgetStyleCatalog.THIN_BATTERY_STYLE to "battery_thin_meter"
        )) {
            compose.runOnIdle { style.intValue = id; percent.intValue = 0; charging.value = false }
            compose.onNodeWithTag(tag).assertIsDisplayed()
            if (id == WidgetStyleCatalog.SOLID_BATTERY_STYLE) {
                compose.onNodeWithTag(tag).assertWidthIsEqualTo(140.dp).assertHeightIsEqualTo(56.dp)
            }
            compose.onNodeWithText("0%").assertIsDisplayed()
            compose.onNodeWithTag("compact_battery_charging").assertDoesNotExist()
            compose.runOnIdle { percent.intValue = 55; charging.value = true }
            compose.onNodeWithText("55%").assertIsDisplayed()
            compose.onNodeWithTag("compact_battery_charging").assertIsDisplayed()
            compose.runOnIdle { percent.intValue = -1; charging.value = false }
            compose.onNodeWithContentDescription(uiString(R.string.battery_level_unavailable)).assertIsDisplayed()
            compose.onNodeWithText("0%").assertDoesNotExist()
        }
    }
}
