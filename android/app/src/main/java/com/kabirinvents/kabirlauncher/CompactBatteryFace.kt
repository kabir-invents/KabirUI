package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class CompactBatteryBand { UNKNOWN, LOW, MIDDLE, HIGH, CHARGING }

internal fun compactBatteryBand(percent: Int, charging: Boolean) = when {
    charging -> CompactBatteryBand.CHARGING
    percent < 0 -> CompactBatteryBand.UNKNOWN
    percent <= 20 -> CompactBatteryBand.LOW
    percent < 70 -> CompactBatteryBand.MIDDLE
    else -> CompactBatteryBand.HIGH
}

private val compactTrack = widgetFaceSurface

private fun CompactBatteryBand.fill() = when (this) {
    CompactBatteryBand.UNKNOWN, CompactBatteryBand.MIDDLE -> Color(0xFF556271)
    CompactBatteryBand.LOW -> Color(0xFFAD3237)
    CompactBatteryBand.HIGH -> Color(0xFF14533E)
    CompactBatteryBand.CHARGING -> Color(0xFF087C4A)
}

private fun opaqueWhiteInkBackground(color: Color): Color {
    var background = color.copy(alpha = 1f)
    // Keep white above 4.5:1 on both sides of the charge boundary.
    while (background.luminance() > 0.18f) background = lerp(background, Color.Black, 0.12f)
    return background
}

@Composable
internal fun CompactBatteryFace(
    battery: Int,
    charging: Boolean,
    level: () -> Float,
    accent: Color?,
    reducedMotion: Boolean,
    showPercentage: Boolean,
    showStatus: Boolean,
    surfaceAlpha: Float,
    showChargingIndicator: Boolean
) {
    val band = compactBatteryBand(battery, charging)
    val fill = remember(band, accent, surfaceAlpha) {
        val base = if (charging) band.fill() else accent ?: band.fill()
        lerp(compactTrack, opaqueWhiteInkBackground(base), surfaceAlpha.coerceIn(.6f, 1f))
    }
    val label = if (battery < 0) uiString(R.string.battery_trio_unavailable) else "$battery%"
    val description = if (battery < 0) uiString(R.string.battery_level_unavailable)
        else uiFormat(R.string.battery_battery_percent, "battery" to battery)
    val status = when {
        battery < 0 -> uiString(R.string.battery_status_unknown)
        charging && battery == 100 -> uiString(R.string.fully_charged)
        charging -> uiString(R.string.charging)
        battery <= 20 -> uiString(R.string.battery_status_low)
        else -> null
    }
    val boltVisible = charging && showChargingIndicator

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val w = maxWidth
        val availableHeight = if (constraints.hasBoundedHeight) maxHeight else 72.dp
        val h = availableHeight
        val fontScale = LocalDensity.current.fontScale
        val showCaption = showStatus && status != null &&
            availableHeight >= 106.dp && w >= 105.dp
        val textSize = minOf(w.value * if (boltVisible) .20f else .26f, h.value * if (showCaption) .40f else .48f, 74f) / fontScale
        val gap = minOf(5.dp, h * .08f)
        val shape = RoundedCornerShape(minOf(24.dp, minOf(w, h) * .16f))

        @Composable fun Rating() {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                if (showPercentage) {
                    Text(
                        label, color = Color.White, fontSize = textSize.sp, fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalKabirFont.current, maxLines = 1,
                        style = TextStyle(fontFeatureSettings = "tnum", platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
                if (boltVisible) {
                    ChargingBolt(
                        Modifier.size(minOf(16.dp, w * .12f, h * .32f)).testTag("compact_battery_charging"),
                        reducedMotion, Color.White
                    )
                }
            }
        }

        @Composable fun Status() {
            if (showCaption && status != null) {
                Text(status, color = Color.White, fontSize = (10f / fontScale).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Surface(
            Modifier.fillMaxWidth().height(h)
                .semantics { contentDescription = description }
                .testTag("battery_solid_fill"),
            shape = shape,
            color = compactTrack.copy(alpha = surfaceAlpha.coerceIn(.35f, 1f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val fraction = if (battery < 0) 0f else level().coerceIn(0f, 1f)
                    if (fraction > 0f) {
                        val height = size.height * fraction
                        drawRect(fill, topLeft = Offset(0f, size.height - height), size = Size(size.width, height))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Rating()
                    Status()
                }
            }
        }
    }
}
