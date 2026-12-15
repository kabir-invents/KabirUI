package com.kabirinvents.kabirlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class BatteryWidgetSettingsTest {
    @Test fun newAccentChoicesAreAppendedAfterExistingSavedChoices() {
        assertEquals(listOf("Battery status", "Mint", "Ocean", "Amber", "Violet"), batteryAccentNames.take(5))
        assertEquals(listOf("Coral", "Glacier", "Citrus", "Rose", "Terracotta", "Cobalt", "Mauve", "Olive"), batteryAccentNames.drop(5))
        assertEquals(12, BatteryWidgetSettings.fromJson(JSONObject().put("accent", 12).toString()).accent)
    }

    @Test fun newAccentsRemainVisibleOnVeryLightAndVeryDarkWidgetSurfaces() {
        for (index in 5..12) {
            val color = batteryWidgetColor(index, 100, false)
            val linear = listOf(color.red, color.green, color.blue).map { channel ->
                if (channel <= 0.04045f) channel / 12.92f else ((channel + 0.055f) / 1.055f).pow(2.4f)
            }
            val luminance = .2126f * linear[0] + .7152f * linear[1] + .0722f * linear[2]
            val contrastAgainstBlack = (luminance + .05f) / .05f
            val contrastAgainstWhite = 1.05f / (luminance + .05f)
            assertTrue("accent $index must maintain 3:1 contrast", minOf(contrastAgainstBlack, contrastAgainstWhite) >= 3f)
        }
    }

    @Test fun accentSelectionRoundTripsPerWidgetAndDefaultsToBatteryStatus() {
        for (accent in batteryAccentNames.indices) {
            val saved = BatteryWidgetSettings(accent, showPercentage = false, showStatus = false)
            assertEquals(saved, BatteryWidgetSettings.fromJson(saved.toJson().toString()))
        }
        assertEquals(BatteryWidgetSettings(), BatteryWidgetSettings.fromJson("{}"))
    }

    @Test fun olderBatteryWidgetSettingsKeepBothLabelsEnabled() {
        val restored = BatteryWidgetSettings.fromJson(JSONObject().put("accent", 3).toString())
        assertEquals(3, restored.accent)
        assertTrue(restored.showPercentage)
        assertTrue(restored.showStatus)
        assertTrue(restored.showChargingIndicator)
        assertEquals(false, BatteryWidgetSettings.fromJson("{\"show_status\":false}").showChargingIndicator)
    }

    @Test fun unsupportedAccentsAreSafelyClamped() {
        assertEquals(0, BatteryWidgetSettings.fromJson(JSONObject().put("accent", -1).toString()).accent)
        assertEquals(batteryAccentNames.lastIndex, BatteryWidgetSettings.fromJson(JSONObject().put("accent", 99).toString()).accent)
    }

    @Test fun surfaceOpacityIsSavedAndOlderWidgetSettingsKeepTheSolidDefault() {
        val saved = BatteryWidgetSettings(accent = 4, showPercentage = false, showStatus = true, surfaceAlpha = .62f)
        assertEquals(saved, BatteryWidgetSettings.fromJson(saved.toJson().toString()))
        assertEquals(1f, BatteryWidgetSettings.fromJson("{}").surfaceAlpha, 0f)
        assertEquals(.35f, BatteryWidgetSettings.fromJson("{\"surface_alpha\":0.1}").surfaceAlpha, 0f)
        assertEquals(1f, BatteryWidgetSettings.fromJson("{\"surface_alpha\":2.0}").surfaceAlpha, 0f)
    }

    @Test fun chargingIndicatorCanBeCustomizedIndependentlyAndRoundTrips() {
        val saved = BatteryWidgetSettings(showStatus = true, showChargingIndicator = false)
        assertEquals(saved, BatteryWidgetSettings.fromJson(saved.toJson().toString()))
        assertTrue(BatteryWidgetSettings.fromJson("{}").showChargingIndicator)
    }
}
