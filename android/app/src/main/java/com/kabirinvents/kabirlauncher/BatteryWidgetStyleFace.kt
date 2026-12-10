package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

private fun Float.coerceInOrCenter(first: Float, last: Float): Float =
    if (first <= last) coerceIn(first, last) else (first + last) / 2f

@Composable internal fun BatteryStyleFace(
    style: Int,
    battery: Int,
    charging: Boolean,
    level: () -> Float,
    fillColor: () -> Color,
    reducedMotion: Boolean = true,
    showPercentage: Boolean = true,
    showStatus: Boolean = true,
    surfaceAlpha: Float = 1f,
    showChargingIndicator: Boolean = true,
    compactAccent: Color? = null
) {
    val st = WidgetStyleCatalog.normalize("battery", style)
    if (st == WidgetStyleCatalog.SOLID_BATTERY_STYLE || st == WidgetStyleCatalog.THIN_BATTERY_STYLE) {
        CompactBatteryFace(st, battery, charging, level, compactAccent, reducedMotion,
            showPercentage, showStatus, surfaceAlpha, showChargingIndicator)
        return
    }
    if (st == WidgetStyleCatalog.CLASSIC_BATTERY_STYLE) {
        ClassicBarBatteryFace(battery, charging, level, fillColor, reducedMotion, true, showPercentage, showChargingIndicator, surfaceAlpha, showStatus)
        return
    }
    val cs = MaterialTheme.colorScheme
    val isPaper = st in listOf(20, 31, 33)
    val isPrimaryTone = st in listOf(3, 11, 22, 34, 46)
    val isSecondaryTone = st in listOf(13, 42, 52, 56)
    val isTonal = st in listOf(1, 6, 10, 21, 30, 39, 44, 54)
    val dynamicColor: Color = when {
        charging -> if (isPaper) Color(0xFF059669) else lerp(Color(0xFF34D399), cs.primary, 0.22f)
        battery in 0..19 -> if (isPaper) Color(0xFFDC2626) else Color(0xFFF87171)
        battery >= 95 -> if (isPaper) Color(0xFF0D9488) else Color(0xFF2DD4BF)
        else -> if (isPaper) cs.primary else lerp(fillColor(), cs.primary, 0.60f)
    }
    val activeFill: () -> Color = { dynamicColor }

    if (st == 0) {
        PineGlassBatteryFace(
            battery = battery,
            charging = charging,
            level = level,
            fillColor = fillColor,
            reducedMotion = reducedMotion,
            preview = true,
            showPercentage = showPercentage,
            showStatus = showStatus,
            showChargingIndicator = showChargingIndicator,
            surfaceAlpha = surfaceAlpha
        )
        return
    }
    val ink = when {
        isPaper -> Color(0xFF1A1C20)
        isPrimaryTone -> cs.onPrimaryContainer
        isSecondaryTone -> if (st % 2 == 0) cs.onSecondaryContainer else cs.onTertiaryContainer
        isTonal -> cs.onSurface
        else -> Color(0xFFF3F6FA)
    }
    val label = if(!showPercentage) "" else if(battery < 0) uiString(R.string.battery_trio_unavailable) else "$battery%"
    val state = when {
        battery < 0 -> uiString(R.string.battery_status_unknown)
        battery == 100 && charging -> uiString(R.string.battery_status_full)
        battery < 15 -> uiString(R.string.battery_status_low)
        charging -> uiString(R.string.charging)
        else -> uiString(R.string.battery_2)
    }
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val accent = dynamicColor
    val edge = activity?.visualQuality?.glassEdgeFactor ?: 1f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bounds = if(constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(110.dp)
        val contentPad = if (maxWidth < 120.dp) 6.dp else 12.dp
        val raw = when {
            isPaper -> lerp(Color(0xFFF4F0E8), cs.primaryContainer, 0.16f)
            isPrimaryTone -> cs.primaryContainer
            isSecondaryTone -> if (st % 2 == 0) cs.secondaryContainer else cs.tertiaryContainer
            isTonal -> lerp(cs.surfaceVariant, cs.primaryContainer, 0.22f)
            else -> lerp(Color(0xFF0E1116), cs.primaryContainer, 0.14f)
        }
        val surface = raw.copy(alpha = surfaceAlpha.coerceIn(.35f, .96f))
        val frameShape = if (st == 3) RoundedCornerShape(50.dp) else KabirDesign.shape(KabirDesign.Radii.tile)
        Surface(
            bounds.padding(3.dp),
            shape = frameShape,
            color = surface,
            contentColor = ink,
            border = BorderStroke(
                1.dp,
                if (isPaper) Color.Black.copy(alpha = 0.08f) else accent.copy(alpha = 0.24f * edge)
            )
        ) {
            Box(Modifier.fillMaxSize().clip(frameShape)) {
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isPaper) 0.12f else 0.07f * edge),
                                Color.Transparent,
                                accent.copy(alpha = 0.06f * edge)
                            )
                        )
                    )
                )
            BoxWithConstraints(Modifier.fillMaxSize().padding(contentPad)) {
                val width = maxWidth; val height = maxHeight
                val fs = LocalDensity.current.fontScale
                val font = LocalKabirFont.current
                val track = ink.copy(alpha = if (isPaper) 0.14f else 0.13f)
                val isRing = st == 1 || st == 4 || st == 10 || st == 25 || st == 28 || st == 30 || st == 32 || st == 36 || st in listOf(40, 44, 47, 48, 51, 53, 55)
                val ringSide = minOf(width, height)
                val textSizeVal = when {
                    isRing -> minOf(ringSide.value * .23f, 24f) / fs
                    st in listOf(21, 39) -> minOf(width.value * .16f, height.value * .28f, 24f) / fs
                    st in listOf(2, 3, 7, 8, 9, 11, 12, 13, 14, 15, 16, 17, 24, 27, 29, 31) -> minOf(width.value / 3.4f, height.value * .34f, 30f) / fs
                    else -> minOf(width.value / 3.2f, height.value * .40f, 34f) / fs
                }.coerceAtLeast(8f)
                val textSize = textSizeVal.sp
                val tightStyle = LocalTextStyle.current.copy(
                    lineHeight = (textSizeVal * 1.05f).sp,
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                )
                @Composable fun Reading(modifier: Modifier = Modifier, showSubLabel: Boolean = true) {
                    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if(showPercentage || (charging && showChargingIndicator)) Row(verticalAlignment = Alignment.CenterVertically) {
                            if(showPercentage) Text(label, fontSize = textSize, lineHeight = (textSizeVal * 1.05f).sp, style = tightStyle, fontFamily = font, fontWeight = if(st == 7 || st == 8) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
                            if(charging && showChargingIndicator) ChargingBolt(Modifier.padding(start = if(showPercentage) 3.dp else 0.dp).size(minOf(16.dp, height * .18f, width * .14f)), reducedMotion, activeFill())
                        }
                        if(showSubLabel && showStatus && height > 96.dp && width > 110.dp && (!isRing || ringSide > 100.dp)) {
                            Text(state, fontFamily = font, fontSize = (10f / fs).sp, lineHeight = (12f / fs).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                        }
                    }
                }
                when(st) {
                    13 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(.86f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            repeat(12) { dot ->
                                val filled = level().coerceIn(0f, 1f) * 12f - dot
                                Canvas(Modifier.weight(1f).height(8.dp)) {
                                    drawCircle(track, size.minDimension / 2)
                                    if(filled > 0f) drawCircle(activeFill(), size.minDimension / 2 * filled.coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    14 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(minOf(34.dp, width * .2f)).fillMaxHeight(.78f), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val w = size.width * .72f
                                val h = size.height * .76f
                                val left = (size.width - w) / 2
                                val top = (size.height - h) / 2
                                drawRoundRect(track, Offset(left, top), Size(w, h), CornerRadius(8.dp.toPx()))
                                drawRoundRect(activeFill(), Offset(left, top + h * (1 - level().coerceIn(0f, 1f))), Size(w, h * level().coerceIn(0f, 1f)), CornerRadius(8.dp.toPx()))
                                drawRoundRect(ink.copy(alpha = .65f), Offset(size.width * .40f, top - 4.dp.toPx()), Size(size.width * .20f, 4.dp.toPx()), CornerRadius(3.dp.toPx()))
                            }
                        }
                        Reading(Modifier.weight(1f))
                    }
                    15 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val strokePx = (size.minDimension * .08f).coerceIn(4.dp.toPx(), 7.dp.toPx())
                            val inset = strokePx / 2 + 2.dp.toPx()
                            val bounds = Size(size.width - inset * 2, size.height - inset * 2)
                            val count = 12
                            val sweep = 16f
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { segment ->
                                val start = 135f + segment * 270f / count
                                drawArc(track, start, sweep, false, Offset(inset, inset), bounds, style = Stroke(strokePx, cap = StrokeCap.Round))
                                val filled = (progress - segment).coerceIn(0f, 1f)
                                if(filled > 0f) drawArc(activeFill(), start, sweep * filled, false, Offset(inset, inset), bounds,
                                    style = Stroke(strokePx, cap = StrokeCap.Round))
                            }
                        }
                        Reading(showSubLabel = ringSide > 108.dp)
                    }
                    16 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(6.dp))
                        repeat(2) { row ->
                            Row(Modifier.fillMaxWidth(.84f).height(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(6) { column ->
                                    val cell = row * 6 + column
                                    val filled = level().coerceIn(0f, 1f) * 12f - cell
                                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(track)) {
                                        if(filled > 0f) Box(Modifier.fillMaxWidth(filled.coerceIn(0f, 1f)).fillMaxHeight().background(activeFill(), RoundedCornerShape(2.dp)))
                                    }
                                }
                            }
                        }
                    }
                    17 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val glowRadius = minOf(size.width, size.height) * .52f
                            drawCircle(Brush.radialGradient(listOf(activeFill().copy(alpha = .10f), Color.Transparent), center, glowRadius), glowRadius, center)
                            val barHeight = 5.dp.toPx()
                            val left = size.width * .16f
                            val barWidth = size.width * .68f
                            val top = size.height * .79f
                            drawRoundRect(track, Offset(left, top), Size(barWidth, barHeight), CornerRadius(barHeight / 2))
                            val filledWidth = barWidth * level().coerceIn(0f, 1f)
                            if(filledWidth > 0f) drawRoundRect(activeFill(), Offset(left, top), Size(filledWidth, barHeight), CornerRadius(barHeight / 2))
                        }
                        Reading(Modifier.fillMaxSize().padding(bottom = 6.dp), showSubLabel = false)
                    }
                    1, 4 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val strokePx = (size.minDimension * .085f).coerceIn(4.dp.toPx(), 7.dp.toPx())
                            val inset = strokePx / 2f + 2.dp.toPx()
                            val arcBounds = Size((size.width - 2 * inset).coerceAtLeast(4f), (size.height - 2 * inset).coerceAtLeast(4f))
                            val start = if(st == 4) 140f else -90f; val sweep = if(st == 4) 260f else 360f
                            drawArc(track, start, sweep, false, Offset(inset, inset), arcBounds, style = Stroke(strokePx, cap = StrokeCap.Round))
                            drawArc(activeFill(), start, sweep * level(), false, Offset(inset, inset), arcBounds, style = Stroke(strokePx, cap = StrokeCap.Round))
                        }
                        Reading(showSubLabel = ringSide > 108.dp)
                    }
                    10 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val strokePx = (size.minDimension * .085f).coerceIn(4.dp.toPx(), 7.dp.toPx())
                            val inset = strokePx / 2f + 2.dp.toPx()
                            val arcBounds = Size((size.width - 2 * inset).coerceAtLeast(4f), (size.height - 2 * inset).coerceAtLeast(4f))
                            val count = 16
                            val sweep = 15f
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { segment ->
                                val start = -90f + segment * 360f / count
                                drawArc(track, start, sweep, false, Offset(inset, inset), arcBounds, style = Stroke(strokePx, cap = StrokeCap.Round))
                                val filled = (progress - segment).coerceIn(0f, 1f)
                                if (filled > 0f) drawArc(activeFill(), start, sweep * filled, false, Offset(inset, inset), arcBounds,
                                    style = Stroke(strokePx, cap = StrokeCap.Round))
                            }
                        }
                        Reading(showSubLabel = ringSide > 108.dp)
                    }
                    5 -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Canvas(Modifier.width(minOf(26.dp, width * .25f)).fillMaxHeight()) {
                            drawRoundRect(track, cornerRadius = CornerRadius(6.dp.toPx()))
                            val h = size.height * level()
                            drawRoundRect(activeFill(), topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = CornerRadius(6.dp.toPx()))
                        }
                        Reading(Modifier.weight(1f))
                    }
                    6 -> Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val y = size.height * (1 - level())
                            val wave = Path().apply {
                                moveTo(0f, y)
                                cubicTo(size.width * .3f, y - 9.dp.toPx(), size.width * .7f, y + 9.dp.toPx(), size.width, y)
                                lineTo(size.width, size.height); lineTo(0f, size.height); close()
                            }
                            drawPath(wave, activeFill().copy(alpha = .3f))
                        }
                        Reading()
                    }
                    8 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.padding(top = 4.dp).size(7.dp)) { drawCircle(activeFill()) }
                        if(showStatus && height > 56.dp) Text(when { battery == 100 && charging -> uiString(R.string.battery_status_full); battery < 15 -> uiString(R.string.battery_status_low); charging -> uiString(R.string.charging); else -> uiString(R.string.battery_status_ready) }, fontSize = (9f / fs).sp, lineHeight = (11f / fs).sp, letterSpacing = 0.sp, maxLines = 1)
                    }
                    11 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth().height(28.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(5) { segment ->
                                val filled = (level().coerceIn(0f, 1f) * 5f - segment).coerceIn(0f, 1f)
                                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(track)) {
                                    if (filled > 0f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(filled).background(activeFill(), RoundedCornerShape(5.dp)))
                                }
                            }
                        }
                    }
                    12 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(9.dp))
                        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                            drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
                            val progressWidth = size.width * level().coerceIn(0f, 1f)
                            if (progressWidth > 0f) drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(activeFill().copy(alpha = .55f), activeFill())),
                                size = Size(progressWidth, size.height), cornerRadius = CornerRadius(size.height / 2)
                            )
                        }
                    }
                    18 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.86f).height(22.dp).padding(top = 7.dp)) {
                            val y = size.height * .58f
                            val end = size.width * level().coerceIn(0f, 1f)
                            drawLine(track, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
                            repeat(9) { mark ->
                                val x = size.width * mark / 8f
                                drawLine(ink.copy(alpha = .35f), Offset(x, y - 3.dp.toPx()), Offset(x, y + 3.dp.toPx()), 1.dp.toPx(), StrokeCap.Round)
                            }
                            if(end > 0f) drawLine(activeFill(), Offset(0f, y), Offset(end, y), 3.dp.toPx(), StrokeCap.Round)
                            drawCircle(activeFill(), 4.dp.toPx(), Offset(end.coerceInOrCenter(4.dp.toPx(), size.width - 4.dp.toPx()), y))
                        }
                        if(showStatus && height > 58.dp) Text(state.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }, fontSize = (8f / fs).sp, letterSpacing = 0.sp,
                            color = ink.copy(alpha = .72f), maxLines = 1)
                    }
                    19 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val stroke = (size.minDimension * .075f).coerceIn(3.dp.toPx(), 6.dp.toPx())
                            val inset = stroke / 2 + 3.dp.toPx()
                            val arcBounds = Size(size.width - inset * 2, size.height - inset * 2)
                            val segments = 4
                            val gap = 25f
                            val sweep = (360f - segments * gap) / segments
                            val progress = level().coerceIn(0f, 1f) * segments
                            repeat(segments) { segment ->
                                val start = -90f + segment * (sweep + gap)
                                drawArc(track, start, sweep, false, Offset(inset, inset), arcBounds, style = Stroke(stroke, cap = StrokeCap.Round))
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                if(amount > 0f) drawArc(activeFill(), start, sweep * amount, false, Offset(inset, inset), arcBounds,
                                    style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                        }
                        Reading(showSubLabel = ringSide > 108.dp)
                    }
                    20 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxWidth(.88f).fillMaxHeight(.60f)) {
                            val left = size.width * .08f
                            val top = size.height * .20f
                            val shellWidth = size.width * .78f
                            val shellHeight = size.height * .60f
                            val radius = CornerRadius(shellHeight * .28f)
                            drawRoundRect(track, Offset(left, top), Size(shellWidth, shellHeight), radius)
                            drawRoundRect(Color.White.copy(alpha = .22f), Offset(left, top), Size(shellWidth, shellHeight), radius,
                                style = Stroke(2.dp.toPx()))
                            val fill = (shellWidth - 5.dp.toPx()) * level().coerceIn(0f, 1f)
                            if(fill > 0f) drawRoundRect(activeFill(), Offset(left + 2.5.dp.toPx(), top + 2.5.dp.toPx()),
                                Size(fill, shellHeight - 5.dp.toPx()), CornerRadius((shellHeight - 5.dp.toPx()) * .25f))
                            drawRoundRect(ink.copy(alpha = .42f), Offset(left + shellWidth, top + shellHeight * .32f),
                                Size(size.width * .07f, shellHeight * .36f), CornerRadius(shellHeight * .12f))
                        }
                        Reading(Modifier.align(Alignment.Center).padding(top = 5.dp), showSubLabel = false)
                        if(showChargingIndicator && charging) ChargingBolt(Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 7.dp).size(16.dp), reducedMotion, activeFill())
                    }
                    21 -> Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Reading(Modifier.weight(1f), showSubLabel = false)
                        Row(Modifier.weight(1.3f).fillMaxHeight(.74f), verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(6) { index ->
                                val barFraction = .34f + index * .12f
                                val filled = (level().coerceIn(0f, 1f) * 6f - index).coerceIn(0f, 1f)
                                Box(Modifier.weight(1f).fillMaxHeight(barFraction).clip(RoundedCornerShape(4.dp)).background(track)) {
                                    if(filled > 0f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(filled).background(activeFill(), RoundedCornerShape(4.dp)))
                                }
                            }
                        }
                    }
                    22 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.86f).height(17.dp).padding(top = 5.dp)) {
                            val count = 8
                            val gap = 4.dp.toPx()
                            val diameter = (size.width - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { bead ->
                                val amount = (progress - bead).coerceIn(0f, 1f)
                                val center = Offset(bead * (diameter + gap) + diameter / 2, size.height / 2)
                                drawCircle(track, diameter / 2, center)
                                if(amount > 0f) drawCircle(activeFill(), diameter / 2 * amount, center)
                            }
                        }
                        if(showStatus && height > 60.dp) Text(if(charging) uiString(R.string.charging).uppercase(Locale.getDefault()) else uiFormat(R.string.battery_style_level_of_eight,"level" to (level().coerceIn(0f, 1f) * 8).toInt()), fontSize = (8f / fs).sp,
                            letterSpacing = 1.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                    }
                    23 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val stroke = 2.dp.toPx()
                            val radius = size.minDimension * .39f
                            val centerY = center.y * 1.03f
                            val bounds = Size(radius * 2, radius * 2)
                            val origin = Offset(center.x - radius, centerY - radius)
                            drawArc(track, 200f, 140f, false, origin, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                            val sweep = level().coerceIn(0f, 1f) * 140f
                            drawArc(activeFill(), 200f, sweep, false, origin, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                            repeat(7) { tick ->
                                val angle = (200 + tick * 140.0 / 6) * PI / 180
                                val inner = Offset(center.x + cos(angle).toFloat() * (radius - 3.dp.toPx()), centerY + sin(angle).toFloat() * (radius - 3.dp.toPx()))
                                val outer = Offset(center.x + cos(angle).toFloat() * (radius + 2.dp.toPx()), centerY + sin(angle).toFloat() * (radius + 2.dp.toPx()))
                                drawLine(ink.copy(alpha = .48f), inner, outer, 1.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        Reading(Modifier.align(Alignment.Center).padding(top = 9.dp), showSubLabel = false)
                    }
                    24 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.86f).height(24.dp).padding(top = 7.dp)) {
                            val count = 3
                            val gap = 4.dp.toPx()
                            val cell = (size.width - gap * (count - 1)) / count
                            if (cell > 0f) repeat(count) { index ->
                                val left = index * (cell + gap)
                                drawRoundRect(track, Offset(left, 0f), Size(cell, size.height), CornerRadius(size.height / 2))
                                val fraction = (level().coerceIn(0f, 1f) * count - index).coerceIn(0f, 1f)
                                if (fraction > 0f) drawRoundRect(activeFill(), Offset(left, 0f), Size(cell * fraction, size.height), CornerRadius(size.height / 2))
                            }
                            val markerX = size.width * level().coerceIn(0f, 1f)
                            drawLine(ink.copy(alpha = .72f), Offset(markerX, -2.dp.toPx()), Offset(markerX, size.height + 2.dp.toPx()), 1.dp.toPx())
                        }
                    }
                    25 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val outer = size.minDimension * .43f
                            val inner = size.minDimension * .31f
                            drawCircle(track, outer, style = Stroke(2.dp.toPx()))
                            drawArc(activeFill(), -90f, 360f * level().coerceIn(0f, 1f), false,
                                Offset(center.x - outer, center.y - outer), Size(outer * 2, outer * 2), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(ink.copy(alpha = .18f), 135f, 270f, false,
                                Offset(center.x - inner, center.y - inner), Size(inner * 2, inner * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(activeFill().copy(alpha = .76f), 135f, 270f * level().coerceIn(0f, 1f), false,
                                Offset(center.x - inner, center.y - inner), Size(inner * 2, inner * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                        }
                        Reading(showSubLabel = ringSide > 110.dp)
                    }
                    26 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(7.dp))
                        Row(Modifier.fillMaxWidth(.82f).height(24.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(6) { cell ->
                                val fraction = (level().coerceIn(0f, 1f) * 6f - cell).coerceIn(0f, 1f)
                                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(track)) {
                                    if (fraction > 0f) Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(fraction).fillMaxHeight(.68f)
                                        .clip(RoundedCornerShape(4.dp)).background(activeFill()))
                                }
                            }
                            Canvas(Modifier.width(5.dp).height(10.dp)) { drawRoundRect(ink.copy(alpha = .55f), cornerRadius = CornerRadius(2.dp.toPx())) }
                        }
                        if (showStatus && height > 65.dp) Text(if (charging) uiString(R.string.charging).uppercase(Locale.getDefault()) else uiString(R.string.power_dock).uppercase(Locale.getDefault()),
                            fontSize = (8f / fs).sp, letterSpacing = 1.sp, color = ink.copy(alpha = .68f), maxLines = 1,
                            modifier = Modifier.padding(top = 5.dp))
                    }
                    27 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(.82f).height(34.dp), verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(8) { step ->
                                val fraction = (level().coerceIn(0f, 1f) * 8f - step).coerceIn(0f, 1f)
                                val stepHeight = 9.dp + (step % 4) * 5.dp
                                Box(Modifier.weight(1f).height(stepHeight).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(track)) {
                                    if (fraction > 0f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fraction)
                                        .background(activeFill(), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                                }
                            }
                        }
                    }
                    28 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val radius = size.minDimension * .43f
                            drawCircle(Brush.radialGradient(listOf(activeFill().copy(alpha = .09f), Color.Transparent), center, radius * 1.15f), radius * 1.15f)
                            drawCircle(track, radius, style = Stroke(2.dp.toPx()))
                            drawArc(activeFill(), -90f, 360f * level().coerceIn(0f, 1f), false,
                                Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Reading(showSubLabel = false)
                            Canvas(Modifier.width(ringSide * .42f).height(10.dp).padding(top = 3.dp)) {
                                val y = size.height / 2f
                                val wh = size.height * .36f
                                val wave = Path().apply {
                                    moveTo(0f, y)
                                    cubicTo(size.width * .3f, y - wh, size.width * .7f, y + wh, size.width, y)
                                }
                                drawPath(wave, activeFill().copy(alpha = .72f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
                            }
                        }
                    }
                    29 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.84f).height(34.dp).padding(top = 7.dp)) {
                            val count = 12
                            val gap = 2.dp.toPx()
                            val barWidth = (size.width - gap * (count - 1)) / count
                            if (barWidth > 0f) repeat(count) { index ->
                                val fraction = (level().coerceIn(0f, 1f) * count - index).coerceIn(0f, 1f)
                                val barHeight = size.height * (.34f + .66f * index / (count - 1f))
                                val top = size.height - barHeight
                                drawRoundRect(track, Offset(index * (barWidth + gap), top), Size(barWidth, barHeight), CornerRadius(barWidth / 2))
                                if (fraction > 0f) drawRoundRect(activeFill(), Offset(index * (barWidth + gap), top + barHeight * (1f - fraction)),
                                    Size(barWidth, barHeight * fraction), CornerRadius(barWidth / 2))
                            }
                        }
                    }
                    30 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val radius = size.minDimension * .40f
                            repeat(3) { layer ->
                                val ring = radius * (1f - layer * .22f)
                                drawArc(ink.copy(alpha = .12f + layer * .025f), 205f, 130f, false,
                                    Offset(center.x - ring, center.y - ring), Size(ring * 2, ring * 2), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                            }
                            val sweep = 130f * level().coerceIn(0f, 1f)
                            drawArc(activeFill(), 205f, sweep, false, Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2),
                                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            val angle = (205 + sweep) * PI / 180
                            val endpoint = Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
                            drawCircle(activeFill(), 3.dp.toPx(), endpoint)
                        }
                        Reading(showSubLabel = ringSide > 110.dp)
                        if (charging && showChargingIndicator) ChargingBolt(Modifier.align(Alignment.TopEnd).padding(8.dp).size(16.dp), reducedMotion, activeFill())
                    }
                    31 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (showStatus && height > 60.dp) Text(uiString(R.string.battery_2).uppercase(Locale.getDefault()), fontSize = (8f / fs).sp,
                            letterSpacing = 1.6.sp, color = ink.copy(alpha = .62f), maxLines = 1)
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.76f).height(12.dp).padding(top = 5.dp)) {
                            val centerY = size.height / 2
                            drawLine(track, Offset(0f, centerY), Offset(size.width, centerY), 2.dp.toPx(), StrokeCap.Round)
                            val end = size.width * level().coerceIn(0f, 1f)
                            drawLine(activeFill(), Offset(0f, centerY), Offset(end, centerY), 2.dp.toPx(), StrokeCap.Round)
                            drawCircle(activeFill(), 3.dp.toPx(), Offset(end.coerceInOrCenter(3.dp.toPx(), size.width - 3.dp.toPx()), centerY))
                        }
                        if (showStatus && height > 85.dp) Text(state.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }, fontSize = (8f / fs).sp,
                            letterSpacing = .7.sp, color = ink.copy(alpha = .65f), maxLines = 1, modifier = Modifier.padding(top = 5.dp))
                    }
                    32 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val stroke = (size.minDimension * .075f).coerceIn(3.dp.toPx(), 6.dp.toPx())
                            val inset = stroke / 2 + 2.dp.toPx()
                            val bounds = Size(size.width - inset * 2, size.height - inset * 2)
                            val count = 24
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { mark ->
                                val start = -90f + mark * 360f / count
                                drawArc(track, start, 9f, false, Offset(inset, inset), bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                                val amount = (progress - mark).coerceIn(0f, 1f)
                                if(amount > 0f) drawArc(activeFill(), start, 9f * amount, false, Offset(inset, inset), bounds,
                                    style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                        }
                        Reading(showSubLabel = ringSide > 112.dp)
                    }
                    33 -> Row(Modifier.fillMaxSize().padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Canvas(Modifier.width(minOf(32.dp, width * .22f)).fillMaxHeight(.76f)) {
                            val left = size.width * .16f
                            val top = size.height * .08f
                            val cellWidth = size.width * .68f
                            val cellHeight = size.height * .84f
                            val gap = 2.dp.toPx()
                            val count = 8
                            val cellHeightEach = (cellHeight - gap * (count - 1)) / count
                            drawRoundRect(track, Offset(left, top), Size(cellWidth, cellHeight), CornerRadius(5.dp.toPx()), style = Stroke(2.dp.toPx()))
                            drawRoundRect(ink.copy(alpha = .42f), Offset(size.width * .4f, top - 4.dp.toPx()), Size(size.width * .2f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                            repeat(count) { segment ->
                                val fromBottom = count - 1 - segment
                                val amount = (level().coerceIn(0f, 1f) * count - fromBottom).coerceIn(0f, 1f)
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(left + 2.dp.toPx(), top + segment * (cellHeightEach + gap)),
                                    Size((cellWidth - 4.dp.toPx()) * amount, cellHeightEach), CornerRadius(2.dp.toPx()))
                            }
                        }
                        Reading(Modifier.weight(1f))
                    }
                    34 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.88f).height(36.dp).padding(top = 5.dp)) {
                            val progress = level().coerceIn(0f, 1f)
                            val baseline = size.height * .52f
                            val amplitude = size.height * .28f
                            val path = Path()
                            repeat(33) { point ->
                                val x = size.width * point / 32f
                                val y = baseline + sin(point * PI / 4).toFloat() * amplitude
                                if(point == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, track, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                            val active = Path()
                            repeat(33) { point ->
                                val x = size.width * point / 32f
                                if(x > size.width * progress) return@repeat
                                val y = baseline + sin(point * PI / 4).toFloat() * amplitude
                                if(point == 0) active.moveTo(x, y) else active.lineTo(x, y)
                            }
                            drawPath(active, activeFill(), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                            drawCircle(activeFill(), 3.dp.toPx(), Offset((size.width * progress).coerceInOrCenter(3.dp.toPx(), size.width - 3.dp.toPx()), baseline))
                        }
                    }
                    35 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.88f).height(18.dp).padding(top = 5.dp)) {
                            val count = 10
                            val gap = 3.dp.toPx()
                            val diameter = (size.width - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { bead ->
                                val center = Offset(bead * (diameter + gap) + diameter / 2, size.height / 2)
                                val amount = (progress - bead).coerceIn(0f, 1f)
                                drawCircle(track, diameter / 2, center)
                                if(amount > 0f) drawCircle(activeFill(), diameter / 2 * amount, center)
                            }
                        }
                        if(showStatus && height > 62.dp) Text(state.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }, fontSize = (8f / fs).sp,
                            letterSpacing = .8.sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                    36 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide)) {
                            val radius = size.minDimension * .4f
                            val outer = Size(radius * 2, radius * 2)
                            val inset = Offset(center.x - radius, center.y - radius)
                            val innerRadius = radius * .72f
                            val inner = Size(innerRadius * 2, innerRadius * 2)
                            val innerInset = Offset(center.x - innerRadius, center.y - innerRadius)
                            drawArc(track, 135f, 270f, false, inset, outer, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(activeFill(), 135f, 270f * level().coerceIn(0f, 1f), false, inset, outer,
                                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(ink.copy(alpha = .13f), -90f, 360f, false, innerInset, inner, style = Stroke(1.2.dp.toPx()))
                        }
                        Reading(showSubLabel = ringSide > 118.dp)
                    }
                    37 -> Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Reading(Modifier.weight(1f), showSubLabel = false)
                        Column(Modifier.width(22.dp).fillMaxHeight(.76f), verticalArrangement = Arrangement.spacedBy(3.dp),
                            horizontalAlignment = Alignment.End) {
                            repeat(8) { segment ->
                                val fromBottom = 7 - segment
                                val amount = (level().coerceIn(0f, 1f) * 8f - fromBottom).coerceIn(0f, 1f)
                                Box(Modifier.fillMaxWidth(if(segment % 2 == 0) .9f else .64f).weight(1f)
                                    .clip(RoundedCornerShape(3.dp)).background(track)) {
                                    if(amount > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(amount).background(activeFill(), RoundedCornerShape(3.dp)))
                                }
                            }
                        }
                    }
                    38 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.86f).height(20.dp).padding(top = 6.dp)) {
                            val inset = 1.dp.toPx()
                            val shellHeight = size.height - inset * 2
                            val bodyWidth = size.width * .9f
                            drawRoundRect(track, Offset(0f, inset), Size(bodyWidth, shellHeight), CornerRadius(shellHeight / 2))
                            drawRoundRect(ink.copy(alpha = .34f), Offset(bodyWidth, size.height * .34f), Size(size.width - bodyWidth, size.height * .32f), CornerRadius(2.dp.toPx()))
                            val fillWidth = (bodyWidth - 2 * inset) * level().coerceIn(0f, 1f)
                            if(fillWidth > 0f) drawRoundRect(Brush.horizontalGradient(listOf(activeFill().copy(alpha = .65f), activeFill())),
                                Offset(inset, inset * 2), Size(fillWidth, shellHeight - inset * 2), CornerRadius(shellHeight / 2))
                        }
                        if(showStatus && height > 62.dp) Text(state, fontSize = (8f / fs).sp, color = ink.copy(alpha = .68f), maxLines = 1)
                    }
                    39 -> Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Reading(Modifier.weight(1f), showSubLabel = false)
                        Box(Modifier.width(1.dp).fillMaxHeight(.48f).background(ink.copy(alpha = .22f)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if(showStatus) Text(state.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }, fontSize = (8f / fs).sp,
                                letterSpacing = .6.sp, color = ink.copy(alpha = .7f), maxLines = 1)
                            Canvas(Modifier.fillMaxWidth().height(14.dp).padding(top = 5.dp)) {
                                val centerY = size.height / 2
                                drawLine(track, Offset(0f, centerY), Offset(size.width, centerY), 2.dp.toPx(), StrokeCap.Round)
                                val end = size.width * level().coerceIn(0f, 1f)
                                drawLine(activeFill(), Offset(0f, centerY), Offset(end, centerY), 2.5.dp.toPx(), StrokeCap.Round)
                                drawCircle(activeFill(), 2.8.dp.toPx(), Offset(end.coerceInOrCenter(2.8.dp.toPx(), size.width - 2.8.dp.toPx()), centerY))
                            }
                            if(charging && showChargingIndicator) ChargingBolt(Modifier.size(12.dp).padding(top = 1.dp), reducedMotion, activeFill())
                        }
                    }
                    40 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .86f)) {
                            val radius = size.minDimension * .41f
                            val bounds = Size(radius * 2, radius * 2)
                            val topLeft = Offset(center.x - radius, center.y - radius)
                            drawArc(track, 135f, 270f, false, topLeft, bounds, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                            val sweep = 270f * level().coerceIn(0f, 1f)
                            drawArc(Brush.sweepGradient(listOf(activeFill().copy(alpha = .2f), activeFill(), activeFill().copy(alpha = .8f))),
                                135f, sweep, false, topLeft, bounds, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                            val angle = (135 + sweep) * PI / 180
                            val end = Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
                            drawCircle(activeFill().copy(alpha = .25f), 7.dp.toPx(), end)
                            drawCircle(activeFill(), 3.5.dp.toPx(), end)
                        }
                        Reading(showSubLabel = ringSide > 104.dp)
                    }
                    41 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Canvas(Modifier.width(minOf(30.dp, width * .22f)).fillMaxHeight(.74f)) {
                            val count = 8
                            val gap = 3.dp.toPx()
                            val segmentHeight = (size.height - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { segment ->
                                val top = size.height - segmentHeight - segment * (segmentHeight + gap)
                                drawRoundRect(track, Offset(size.width * .1f, top), Size(size.width * .8f, segmentHeight), CornerRadius(segmentHeight * .42f))
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(size.width * .1f, top + segmentHeight * (1f - amount)),
                                    Size(size.width * .8f, segmentHeight * amount), CornerRadius(segmentHeight * .42f))
                            }
                        }
                        Reading(Modifier.weight(1f))
                    }
                    42 -> Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val surfaceY = size.height * (1f - level().coerceIn(0f, 1f))
                            val wave = Path().apply {
                                moveTo(0f, surfaceY)
                                cubicTo(size.width * .28f, surfaceY - 10.dp.toPx(), size.width * .7f, surfaceY + 10.dp.toPx(), size.width, surfaceY)
                                lineTo(size.width, size.height); lineTo(0f, size.height); close()
                            }
                            drawPath(wave, activeFill().copy(alpha = .38f))
                            drawLine(activeFill().copy(alpha = .76f), Offset(0f, surfaceY), Offset(size.width, surfaceY), 1.5.dp.toPx())
                        }
                        Reading()
                    }
                    43 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.88f).height(20.dp).padding(top = 5.dp)) {
                            val count = 18
                            val gap = 2.dp.toPx()
                            val cell = (size.width - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            if(cell > 0f) repeat(count) { segment ->
                                val top = if(segment % 3 == 0) size.height * .1f else size.height * .3f
                                val height = size.height - top
                                val x = segment * (cell + gap)
                                drawRoundRect(track, Offset(x, top), Size(cell, height), CornerRadius(1.dp.toPx()))
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(x, top + height * (1f - amount)), Size(cell, height * amount), CornerRadius(1.dp.toPx()))
                            }
                        }
                    }
                    44 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .86f)) {
                            val count = 20
                            val radius = size.minDimension * .4f
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { dot ->
                                val angle = dot * 2 * PI / count - PI / 2
                                val point = Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
                                val amount = (progress - dot).coerceIn(0f, 1f)
                                drawCircle(track, 2.4.dp.toPx(), point)
                                if(amount > 0f) drawCircle(activeFill(), (1.2f + 1.2f * amount) * 2.dp.toPx(), point)
                            }
                        }
                        Reading(showSubLabel = ringSide > 105.dp)
                    }
                    45 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.82f).height(34.dp).padding(top = 6.dp)) {
                            val count = 5
                            val gap = 4.dp.toPx()
                            val progress = level().coerceIn(0f, 1f) * count
                            val cellHeight = (size.height - gap * (count - 1)) / count
                            repeat(count) { segment ->
                                val top = size.height - cellHeight - segment * (cellHeight + gap)
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                drawRoundRect(track, Offset(size.width * .12f, top), Size(size.width * .76f, cellHeight), CornerRadius(cellHeight / 2))
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(size.width * .12f, top), Size(size.width * .76f * amount, cellHeight), CornerRadius(cellHeight / 2))
                            }
                        }
                        if(showStatus && height > 65.dp) Text(state, fontSize = (8f / fs).sp, color = ink.copy(alpha = .68f), maxLines = 1)
                    }
                    46 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Canvas(Modifier.width(18.dp).fillMaxHeight(.76f)) {
                            val count = 12
                            val gap = 2.dp.toPx()
                            val cellHeight = (size.height - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { rung ->
                                val y = size.height - cellHeight - rung * (cellHeight + gap)
                                val amount = (progress - rung).coerceIn(0f, 1f)
                                val x = if(rung % 2 == 0) 0f else size.width * .22f
                                val width = size.width - x
                                drawRoundRect(track, Offset(x, y), Size(width, cellHeight), CornerRadius(cellHeight / 2))
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(x, y), Size(width * amount, cellHeight), CornerRadius(cellHeight / 2))
                            }
                        }
                        Reading(Modifier.weight(1f))
                    }
                    47 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .94f)) {
                            repeat(3) { layer ->
                                val radius = size.minDimension * (.45f - layer * .065f)
                                val stroke = (3.dp - layer * .6.dp).toPx()
                                val topLeft = Offset(center.x - radius, center.y - radius)
                                val bounds = Size(radius * 2, radius * 2)
                                drawArc(ink.copy(alpha = .1f), -90f, 300f, false, topLeft, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                                val sweep = 300f * level().coerceIn(0f, 1f)
                                drawArc(activeFill().copy(alpha = .85f - layer * .15f), -90f, sweep, false, topLeft, bounds,
                                    style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                        }
                        Reading(showSubLabel = ringSide > 120.dp)
                        if(charging && showChargingIndicator) ChargingBolt(Modifier.align(Alignment.TopEnd).padding(7.dp).size(14.dp), reducedMotion, activeFill())
                    }
                    48 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .9f)) {
                            val radius = size.minDimension * .38f
                            val stroke = (size.minDimension * .07f).coerceIn(3.dp.toPx(), 6.dp.toPx())
                            val bounds = Size(radius * 2, radius * 2)
                            val topLeft = Offset(center.x - radius, center.y - radius)
                            drawArc(activeFill().copy(alpha = .1f), 135f, 270f, false, topLeft, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                            val sweep = 270f * level().coerceIn(0f, 1f)
                            drawArc(Brush.sweepGradient(listOf(activeFill().copy(alpha = .42f), activeFill(), activeFill().copy(alpha = .58f))),
                                135f, sweep, false, topLeft, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                            val angle = (135 + sweep) * PI / 180
                            val point = Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
                            drawCircle(activeFill().copy(alpha = .25f), stroke * 1.5f, point)
                            drawCircle(activeFill(), stroke * .55f, point)
                        }
                        Reading(showSubLabel = ringSide > 108.dp)
                        if(charging && showChargingIndicator) ChargingBolt(Modifier.align(Alignment.TopEnd).padding(6.dp).size(13.dp), reducedMotion, activeFill())
                    }
                    49 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.9f).height(minOf(18.dp, height * .18f)).padding(top = 4.dp)) {
                            val count = minOf(16, (size.width / 5.dp.toPx()).toInt().coerceAtLeast(4))
                            val gap = 2.dp.toPx()
                            val cellWidth = (size.width - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { segment ->
                                val top = if(segment % 4 == 0) 0f else size.height * .22f
                                val segmentHeight = size.height - top
                                val x = segment * (cellWidth + gap)
                                drawRoundRect(track, Offset(x, top), Size(cellWidth, segmentHeight), CornerRadius(cellWidth / 2))
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(x, top + segmentHeight * (1 - amount)),
                                    Size(cellWidth * amount, segmentHeight * amount), CornerRadius(cellWidth / 2))
                            }
                        }
                    }
                    50 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.82f).height(minOf(30.dp, height * .34f)).padding(top = 5.dp)) {
                            val count = 5
                            val gap = 3.dp.toPx()
                            val cellHeight = (size.height - gap * (count - 1)) / count
                            val progress = level().coerceIn(0f, 1f) * count
                            repeat(count) { segment ->
                                val y = size.height - cellHeight - segment * (cellHeight + gap)
                                val amount = (progress - segment).coerceIn(0f, 1f)
                                val width = size.width * if(segment % 2 == 0) .86f else .62f
                                val left = (size.width - width) / 2
                                drawRoundRect(track, Offset(left, y), Size(width, cellHeight), CornerRadius(cellHeight / 2))
                                if(amount > 0f) drawRoundRect(activeFill(), Offset(left, y), Size(width * amount, cellHeight), CornerRadius(cellHeight / 2))
                            }
                        }
                    }
                    51 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .94f)) {
                            val radius = size.minDimension * .44f
                            repeat(3) { layer ->
                                val r = radius * (1f - layer * .13f)
                                val bounds = Size(r * 2, r * 2)
                                val topLeft = Offset(center.x - r, center.y - r)
                                val stroke = (2.6f - layer * .4f).dp.toPx()
                                drawArc(track, -90f, 300f, false, topLeft, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                                val sweep = 300f * level().coerceIn(0f, 1f)
                                drawArc(activeFill().copy(alpha = .90f - layer * .16f), -90f, sweep, false, topLeft, bounds,
                                    style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                            val angle = (-90 + 300 * level().coerceIn(0f, 1f)) * PI / 180
                            val r = radius
                            drawCircle(activeFill(), 2.5.dp.toPx(), Offset(center.x + cos(angle).toFloat() * r, center.y + sin(angle).toFloat() * r))
                        }
                        Reading(showSubLabel = ringSide > 120.dp)
                    }
                    52 -> Box(Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val fraction = level().coerceIn(0f, 1f)
                            val surfaceY = size.height * (1f - fraction)
                            val wave = Path().apply {
                                moveTo(0f, surfaceY)
                                cubicTo(size.width * .25f, surfaceY - 5.dp.toPx(), size.width * .72f, surfaceY + 5.dp.toPx(), size.width, surfaceY)
                                lineTo(size.width, size.height); lineTo(0f, size.height); close()
                            }
                            drawPath(wave, activeFill().copy(alpha = .24f))
                            drawLine(activeFill().copy(alpha = .72f), Offset(0f, surfaceY), Offset(size.width, surfaceY), 1.4.dp.toPx())
                        }
                        Reading()
                        if(charging && showChargingIndicator) ChargingBolt(Modifier.align(Alignment.TopEnd).padding(5.dp).size(13.dp), reducedMotion, activeFill())
                    }
                    53 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(ringSide * .92f)) {
                            val radius = size.minDimension * .43f
                            val bounds = Size(radius * 2, radius * 2)
                            val topLeft = Offset(center.x - radius, center.y - radius)
                            drawCircle(track, radius, style = Stroke(1.5.dp.toPx()))
                            val sweep = 330f * level().coerceIn(0f, 1f)
                            drawArc(Brush.sweepGradient(listOf(activeFill().copy(alpha = .24f), activeFill(), activeFill().copy(alpha = .68f))),
                                -90f, sweep, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            val angle = (-90 + sweep) * PI / 180
                            drawCircle(activeFill(), 3.5.dp.toPx(), Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius))
                        }
                        Reading(showSubLabel = ringSide > 116.dp)
                    }
                    54 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Spacer(Modifier.height(8.dp))
                        Canvas(Modifier.fillMaxWidth(.86f).height(26.dp)) {
                            val columns = 10
                            val rows = 2
                            val count = columns * rows
                            val progress = level().coerceIn(0f, 1f) * count
                            val spacingX = size.width / columns
                            val spacingY = size.height / rows
                            val dotR = minOf(spacingX, spacingY) * .28f
                            repeat(count) { dot ->
                                val col = dot % columns
                                val row = dot / columns
                                val point = Offset((col + .5f) * spacingX, (row + .5f) * spacingY)
                                drawCircle(track, dotR, point)
                                val amount = (progress - dot).coerceIn(0f, 1f)
                                if (amount > 0f) drawCircle(activeFill().copy(alpha = .55f + .45f * amount), dotR, point)
                            }
                        }
                    }
                    55 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.fillMaxWidth(.72f).height(minOf(28.dp, height * .28f))) {
                            val radius = minOf(size.width * .46f, size.height * .86f)
                            val centerY = size.height * .94f
                            val bounds = Size(radius * 2, radius * 2)
                            val topLeft = Offset(center.x - radius, centerY - radius)
                            drawArc(track, 180f, 180f, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(Brush.horizontalGradient(listOf(activeFill().copy(alpha = .4f), activeFill())), 180f,
                                180f * level().coerceIn(0f, 1f), false, topLeft, bounds, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round))
                        }
                        Reading(showSubLabel = false)
                    }
                    56 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Canvas(Modifier.width(minOf(28.dp, width * .23f)).fillMaxHeight(.72f)) {
                            val left = size.width * .12f
                            val top = size.height * .06f
                            val bodyWidth = size.width * .76f
                            val bodyHeight = size.height * .88f
                            val fraction = level().coerceIn(0f, 1f)
                            drawRoundRect(track, Offset(left, top), Size(bodyWidth, bodyHeight), CornerRadius(bodyWidth * .2f), style = Stroke(1.6.dp.toPx()))
                            val fillHeight = (bodyHeight - 4.dp.toPx()) * fraction
                            drawRoundRect(activeFill(), Offset(left + 2.dp.toPx(), top + bodyHeight - 2.dp.toPx() - fillHeight),
                                Size(bodyWidth - 4.dp.toPx(), fillHeight), CornerRadius(bodyWidth * .16f))
                            drawRoundRect(activeFill().copy(alpha = .56f), Offset(size.width * .36f, 0f), Size(size.width * .28f, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                        }
                        Reading(Modifier.weight(1f))
                    }
                    57 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Reading(showSubLabel = false)
                        Canvas(Modifier.fillMaxWidth(.9f).height(minOf(22.dp, height * .22f)).padding(top = 5.dp)) {
                            val count = 36
                            val progress = level().coerceIn(0f, 1f)
                            val path = Path()
                            for(point in 0..count) {
                                val x = size.width * point / count
                                val phase = point / count.toFloat() * 4f * PI
                                val amplitude = size.height * .34f * progress
                                val y = size.height * .5f + sin(phase).toFloat() * amplitude
                                if(point == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawLine(track, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
                            if(progress > 0f) drawPath(path, activeFill(), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                            val endX = size.width * progress
                            drawLine(activeFill().copy(alpha = .2f), Offset(0f, size.height / 2), Offset(endX, size.height / 2), size.height * .72f, StrokeCap.Round)
                        }
                    }
                    else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        if(st == 7 && showStatus && height > 65.dp) Text(uiString(R.string.power_status), fontFamily = font, fontSize = (9f / fs).sp, lineHeight = (11f / fs).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                        Reading(Modifier.fillMaxWidth(), showSubLabel = height > 105.dp)
                        Spacer(Modifier.height(if(height < 85.dp) 4.dp else 6.dp))
                        Canvas(Modifier.fillMaxWidth().height(if(st == 2 || st == 9) 12.dp else if(st == 3) 8.dp else 5.dp)) {
                            if(st in listOf(2, 9)) {
                                val count = minOf(if(st == 2) 10 else 20, (size.width / 6.dp.toPx()).toInt().coerceAtLeast(3)); val gap = 3.dp.toPx(); val cell = (size.width - gap * (count - 1)) / count
                                if(cell > 0) repeat(count) { n ->
                                    drawRoundRect(track, Offset(n * (cell + gap), 0f), Size(cell, size.height), CornerRadius(2.dp.toPx()))
                                    val fraction = (level() * count - n).coerceIn(0f, 1f)
                                    if(fraction > 0) drawRoundRect(activeFill(), Offset(n * (cell + gap), 0f), Size(cell * fraction, size.height), CornerRadius(2.dp.toPx()))
                                }
                            } else {
                                drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
                                drawRoundRect(activeFill(), size = Size(size.width * level(), size.height), cornerRadius = CornerRadius(size.height / 2))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

