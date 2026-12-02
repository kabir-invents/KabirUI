package com.kabirinvents.kabirlauncher

internal data class BatteryStatus(val percent: Int = -1, val charging: Boolean = false)

internal fun batteryStatusFromExtras(level: Int, scale: Int, plugged: Int, capacityFallback: Int? = null): BatteryStatus {
    val percentFromExtras = if (scale > 0 && level in 0..scale) {
        (level.toLong() * 100L / scale).toInt().coerceIn(0, 100)
    } else {
        -1
    }
    val percent = percentFromExtras.takeIf { it in 0..100 }
        ?: capacityFallback?.takeIf { it in 0..100 }
        ?: -1
    return BatteryStatus(percent, plugged != 0)
}
