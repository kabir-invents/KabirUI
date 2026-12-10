package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompactBatteryWidgetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun solidFillRendersChargeReadingsAndUnknownSeparately() {
        val percent = mutableIntStateOf(0)
        val charging = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 140.dp, height = 65.dp).testTag("solid_fill_parent")) {
                    BatteryStyleFace(
                        WidgetStyleCatalog.SOLID_BATTERY_STYLE, percent.intValue, charging.value,
                        { percent.intValue.coerceAtLeast(0) / 100f }, { Color.Green }
                    )
                }
            }
        }
        val solid = compose.onNodeWithTag("battery_solid_fill")
        solid.assertIsDisplayed()
        val parentBounds = compose.onNodeWithTag("solid_fill_parent").fetchSemanticsNode().boundsInRoot
        assertEquals("Solid Fill should use the whole slot", parentBounds, solid.fetchSemanticsNode().boundsInRoot)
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
