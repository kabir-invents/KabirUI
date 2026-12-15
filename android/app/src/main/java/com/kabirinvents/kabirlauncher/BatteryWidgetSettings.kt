package com.kabirinvents.kabirlauncher

import org.json.JSONObject

internal val batteryAccentNames = listOf("Battery status", "Mint", "Ocean", "Amber", "Violet") + WidgetAccentPalette.names

internal data class BatteryWidgetSettings(
    val accent: Int = 0,
    val showPercentage: Boolean = true,
    val showStatus: Boolean = true,
    val showChargingIndicator: Boolean = true,
    val surfaceAlpha: Float = 1f
) {
    fun toJson() = JSONObject()
        .put("accent", accent)
        .put("show_percentage", showPercentage)
        .put("show_status", showStatus)
        .put("show_charging_indicator", showChargingIndicator)
        .put("surface_alpha", surfaceAlpha.coerceIn(.35f, 1f))

    companion object {
        fun fromJson(value: String): BatteryWidgetSettings = runCatching {
            JSONObject(value).let { json ->
                BatteryWidgetSettings(
                    accent = json.optInt("accent", 0).coerceIn(0, batteryAccentNames.lastIndex),
                    showPercentage = json.optBoolean("show_percentage", true),
                    showStatus = json.optBoolean("show_status", true),
                    showChargingIndicator = json.optBoolean("show_charging_indicator", json.optBoolean("show_status", true)),
                    surfaceAlpha = json.optDouble("surface_alpha", 1.0).toFloat().coerceIn(.35f, 1f)
                )
            }
        }.getOrDefault(BatteryWidgetSettings())
    }
}
