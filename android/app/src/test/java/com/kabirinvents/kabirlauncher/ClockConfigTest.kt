package com.kabirinvents.kabirlauncher

import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ClockConfigTest {
    @Test fun typefaceSettingRoundTripsAndOldBackupsUseKabirUiDefault() {
        val saved = ClockConfig(typeface = 3, time24 = true, color = 2, scale = 1.2f)
        assertEquals(saved, ClockConfig.fromJson(saved.toJson()))
        assertEquals(0, ClockConfig.fromJson(JSONObject("{}" )).typeface)
    }

    @Test fun cursiveTypefaceIsSavedAndRestored() {
        assertEquals(4, ClockConfig.fromJson(ClockConfig(typeface = 4).toJson()).typeface)
    }

    @Test fun secondsSettingDefaultsOffForOlderBackupsAndRoundTripsWhenEnabled() {
        assertFalse(ClockConfig.fromJson(JSONObject("{}" )).showSeconds)
        assertTrue(ClockConfig.fromJson(ClockConfig(showSeconds = true).toJson()).showSeconds)
    }

    @Test fun clockUpdatesAlignToSecondOrMinuteBoundaries() {
        assertEquals(1_000L, clockRefreshDelay(true, 12_000L))
        assertEquals(1L, clockRefreshDelay(true, 12_999L))
        assertEquals(60_000L, clockRefreshDelay(false, 120_000L))
        assertEquals(1L, clockRefreshDelay(false, 59_999L))
    }

    @Test fun secondsStayAsSeparateGroupsInSplitClockStyles() {
        assertEquals(listOf(" 8", "04", "09"), clockDigitGroups("8", "04", "09", true))
        assertEquals(listOf(" 8", "04"), clockDigitGroups("8", "04", "09", false))
        assertEquals(listOf("8", "04", "09"), clockTimeGroups("8", "04", "09", true))
        assertEquals("8:04:09 PM", clockTimeDisplay("8", "04", "09", true, " PM"))
        assertEquals("8:04 PM", clockTimeDisplay("8", "04", "09", false, " PM"))
    }

    @Test fun clockTextShrinksToFitNarrowDatePanelsAndRespectsFontScale() {
        val shortTime = clockTextFitSizeSp(120f, "9:08 PM", 1f)
        val timeWithSeconds = clockTextFitSizeSp(120f, "9:08:02 PM", 1f)
        assertTrue(timeWithSeconds < shortTime)
        assertEquals(timeWithSeconds / 2f, clockTextFitSizeSp(120f, "9:08:02 PM", 2f), .01f)
        assertEquals(8f, clockTextFitSizeSp(40f, "12:34:56 PM", 2f), .01f)
    }

    @Test fun secondsPreferenceSurvivesPerWidgetSettingsBackupJson() {
        val saved = ClockWidgetSettings(config = ClockConfig(showSeconds = true))
        val restored = ClockWidgetSettings.fromJson(saved.toJson().toString(), ClockWidgetSettings())
        assertTrue(restored.config.showSeconds)
    }

    @Test fun invalidTypefaceSettingIsClampedToSupportedChoices() {
        assertEquals(0, ClockConfig.fromJson(JSONObject().put("typeface", -8)).typeface)
        assertEquals(clockTypefaceNames.lastIndex, ClockConfig.fromJson(JSONObject().put("typeface", 100)).typeface)
    }

    @Test fun accentColorsAppendWithoutChangingExistingClockColorChoices() {
        assertEquals(clockTextColorNames.size, clockTextColors.size)
        assertEquals(listOf("Style default / white", "Cream", "Mint", "Blue", "Lavender", "Rose", "Gold"), clockTextColorNames.take(7))
        assertEquals(listOf("Coral", "Glacier", "Citrus", "Rose Ink", "Terracotta", "Cobalt", "Mauve", "Olive"), clockTextColorNames.drop(7))
        assertEquals(WidgetAccentPalette.colors, clockTextColors.drop(7))
        assertEquals(clockTextColorNames.lastIndex, ClockConfig.fromJson(ClockConfig(color = clockTextColorNames.lastIndex).toJson()).color)
        assertEquals(clockTextColorNames.lastIndex, ClockConfig.fromJson(JSONObject().put("color", 99)).color)
    }

    @Test fun addedClockAccentsRemainReadableOnKabirUiDarkSurface() {
        fun luminance(color: Color): Double {
            fun linear(channel: Float): Double = if (channel <= .04045f) channel / 12.92 else ((channel + .055f) / 1.055).pow(2.4)
            return .2126 * linear(color.red) + .7152 * linear(color.green) + .0722 * linear(color.blue)
        }
        val background = luminance(Color(0xFF101614))
        clockTextColors.drop(7).forEachIndexed { index, color ->
            val contrast = (luminance(color) + .05) / (background + .05)
            assertTrue("clock accent $index should keep a contrast buffer", contrast >= 4.75)
        }
    }
}
