package com.kabirinvents.kabirlauncher

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

private fun Float.coerceInOrCenter(first: Float, last: Float): Float =
    if (first <= last) coerceIn(first, last) else (first + last) / 2f

private enum class StyleSurfaceKind { GLASS, TONAL, PRIMARY_TONE, SECONDARY_TONE, PAPER, HARDWARE }

private data class ClockStylePalette(
    val kind: StyleSurfaceKind,
    val surface: Color,
    val ink: Color,
    val accent: Color,
    val mutedInk: Color,
    val border: Color,
)

private fun styleSurfaceKind(style: Int): StyleSurfaceKind = when (style) {
    0, 24, 47 -> StyleSurfaceKind.GLASS
    3, 11, 22, 34, 46 -> StyleSurfaceKind.PRIMARY_TONE
    13, 42, 52, 56 -> StyleSurfaceKind.SECONDARY_TONE
    2, 5, 8, 20, 31, 33 -> StyleSurfaceKind.PAPER
    1, 6, 10, 21, 30, 39, 44, 54 -> StyleSurfaceKind.TONAL
    else -> StyleSurfaceKind.HARDWARE
}

@Composable
private fun rememberClockPalette(style: Int, config: ClockConfig): ClockStylePalette {
    val cs = MaterialTheme.colorScheme
    val kind = styleSurfaceKind(style)
    val baseSurface = when (kind) {
        StyleSurfaceKind.GLASS -> cs.surface.copy(alpha = 0.28f)
        StyleSurfaceKind.TONAL -> lerp(cs.surfaceVariant, cs.primaryContainer, 0.22f)
        StyleSurfaceKind.PRIMARY_TONE -> cs.primaryContainer
        StyleSurfaceKind.SECONDARY_TONE -> if (style % 2 == 0) cs.secondaryContainer else cs.tertiaryContainer
        StyleSurfaceKind.PAPER -> lerp(Color(0xFFF4F0E8), cs.primaryContainer, 0.16f)
        StyleSurfaceKind.HARDWARE -> lerp(Color(0xFF0E1116), cs.primaryContainer, 0.14f)
    }
    val defaultInk = when (kind) {
        StyleSurfaceKind.GLASS -> cs.onSurface
        StyleSurfaceKind.TONAL -> cs.onSurface
        StyleSurfaceKind.PRIMARY_TONE -> cs.onPrimaryContainer
        StyleSurfaceKind.SECONDARY_TONE -> if (style % 2 == 0) cs.onSecondaryContainer else cs.onTertiaryContainer
        StyleSurfaceKind.PAPER -> Color(0xFF1A1C20)
        StyleSurfaceKind.HARDWARE -> Color(0xFFF3F6FA)
    }
    val ink = if (config.color == 0) defaultInk else clockTextColors[config.color]
    val accent = when (kind) {
        StyleSurfaceKind.PAPER -> cs.primary
        StyleSurfaceKind.HARDWARE -> if (style % 3 == 0) cs.tertiary else cs.primary
        StyleSurfaceKind.PRIMARY_TONE -> cs.primary
        StyleSurfaceKind.SECONDARY_TONE -> if (style % 2 == 0) cs.secondary else cs.tertiary
        else -> cs.primary
    }
    val border = when (kind) {
        StyleSurfaceKind.GLASS -> Color.White.copy(alpha = 0.28f)
        StyleSurfaceKind.PAPER -> Color.Black.copy(alpha = 0.08f)
        StyleSurfaceKind.HARDWARE -> accent.copy(alpha = 0.22f)
        else -> cs.outlineVariant.copy(alpha = 0.35f)
    }
    return ClockStylePalette(kind, baseSurface, ink, accent, ink.copy(alpha = 0.68f), border)
}

/** Adaptive Kabir chrome for style faces — derives surface & ink from the wallpaper MaterialTheme.colorScheme. */
@Composable private fun StyleFrame(style: Int, configOverride: ClockConfig? = null, content: @Composable BoxWithConstraintsScope.(ClockStylePalette) -> Unit) {
    val config = configOverride ?: LocalPreviewClock.current ?: (androidx.activity.compose.LocalActivity.current as? MainActivity)?.clockConfig ?: ClockConfig()
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val palette = rememberClockPalette(style, config)
    val q = activity?.visualQuality
    val edge = q?.glassEdgeFactor ?: 1f

    if (style == 0) {
        val showChrome = config.opacity > 0.01f
        WidgetFrame(
            glass = showChrome,
            glassAlpha = if (showChrome) config.opacity.coerceIn(0.08f, 0.92f) else 0f
        ) {
            CompositionLocalProvider(
                LocalContentColor provides palette.ink,
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = clockTypeface(config))
            ) { content(palette) }
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bounds = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(110.dp)
        val contentPad = if (maxWidth < 120.dp) 6.dp else 11.dp
        val frameShape = when (style) {
            6, 32, 47 -> RoundedCornerShape(28.dp)
            19, 25, 35 -> RoundedCornerShape(14.dp)
            else -> KabirDesign.shape(KabirDesign.Radii.tile)
        }
        val surfaceAlpha = when (palette.kind) {
            StyleSurfaceKind.GLASS -> (0.42f - 0.24f * config.opacity.coerceIn(0f, 1f)).coerceIn(0.16f, 0.45f)
            else -> (0.96f - 0.58f * config.opacity.coerceIn(0f, 1f)).coerceIn(0.32f, 0.96f)
        }
        Surface(
            modifier = bounds.padding(3.dp),
            shape = frameShape,
            color = palette.surface.copy(alpha = surfaceAlpha),
            contentColor = palette.ink,
            border = BorderStroke(1.dp, palette.border.copy(alpha = palette.border.alpha * edge.coerceAtLeast(0.5f)))
        ) {
            Box(Modifier.fillMaxSize().clip(frameShape)) {
                if (palette.kind == StyleSurfaceKind.GLASS || palette.kind == StyleSurfaceKind.HARDWARE) {
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (palette.kind == StyleSurfaceKind.GLASS) 0.14f else 0.06f),
                                    Color.Transparent,
                                    palette.accent.copy(alpha = 0.05f)
                                )
                            )
                        )
                    )
                }
                BoxWithConstraints(Modifier.fillMaxSize().padding(contentPad)) {
                    CompositionLocalProvider(
                        LocalContentColor provides palette.ink,
                        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = clockTypeface(config))
                    ) {
                        content(palette)
                    }
                }
            }
        }
    }
}

private val DOT_FONT = mapOf(
    '0' to intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110),
    '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
    '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
    '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
    '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
    '5' to intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110),
    '6' to intArrayOf(0b01110, 0b10000, 0b11110, 0b10001, 0b10001, 0b10001, 0b01110),
    '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
    '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
    '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00001, 0b01110),
    ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
)

@Composable
private fun DotMatrixClockCanvas(text: String, activeColor: Color, dimColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val glyphs = text.filter { it in DOT_FONT }
        if (glyphs.isEmpty()) return@Canvas
        val colsPerGlyph = glyphs.map { if (it == ':') 2 else 5 }
        val totalCols = colsPerGlyph.sum() + (glyphs.length - 1).coerceAtLeast(0)
        val dotStep = minOf(size.width / totalCols.coerceAtLeast(1), size.height / 7f)
        val radius = (dotStep * 0.36f).coerceAtLeast(1.2f)
        val startX = (size.width - totalCols * dotStep) / 2f + dotStep / 2f
        val startY = (size.height - 7f * dotStep) / 2f + dotStep / 2f
        var colOffset = 0
        glyphs.forEachIndexed { gi, ch ->
            val rows = DOT_FONT[ch] ?: return@forEachIndexed
            val widthCols = colsPerGlyph[gi]
            for (r in 0 until 7) {
                val mask = rows[r]
                for (c in 0 until widthCols) {
                    val bit = if (ch == ':') (if (c == 0) (mask shr 2) and 1 else 0) else (mask shr (4 - c)) and 1
                    val cx = startX + (colOffset + c) * dotStep
                    val cy = startY + r * dotStep
                    drawCircle(if (bit == 1) activeColor else dimColor, radius, Offset(cx, cy))
                }
            }
            colOffset += widthCols + 1
        }
    }
}

@Composable internal fun ClockStyleFace(style: Int, now: Date, battery: Int, configOverride: ClockConfig? = null, weatherOverride: WeatherReading? = null, placeOverride: WeatherPlace? = null, staleOverride: Boolean? = null, instanceScoped: Boolean = false) {
    val st = WidgetStyleCatalog.normalize("clock", style)
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val config = configOverride ?: LocalPreviewClock.current ?: activity?.clockConfig ?: ClockConfig()
    val weather = if (instanceScoped) weatherOverride else weatherOverride ?: activity?.weather
    val place = if (instanceScoped) placeOverride else placeOverride ?: activity?.weatherPlace
    val hours = SimpleDateFormat(if (config.time24) { if (config.leadingZero) "HH" else "H" } else { if (config.leadingZero) "hh" else "h" }, Locale.getDefault()).format(now)
    val paddedHours = SimpleDateFormat(if (config.time24) "HH" else "hh", Locale.getDefault()).format(now)
    val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(now)
    val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(now)
    val date = SimpleDateFormat(when (config.dateFormat) { 1 -> "EEE, MMM d"; 2 -> "dd / MM / yyyy"; else -> "EEE, MMMM d" }, Locale.getDefault()).format(now)
    val shortDate = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
    val dayNum = SimpleDateFormat("d", Locale.getDefault()).format(now)
    val dayName = SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
    val monthName = SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
    val suffix = if (config.showAmPm && !config.time24) " ${SimpleDateFormat("a", Locale.getDefault()).format(now)}" else ""
    val cal = remember(now) { Calendar.getInstance().apply { time = now } }
    val minuteVal = cal.get(Calendar.MINUTE)
    val hour24Val = cal.get(Calendar.HOUR_OF_DAY)
    val secondVal = cal.get(Calendar.SECOND)

    // Styles that render their own date inside their custom layout so the bottom footer doesn't duplicate it.
    val rendersOwnDate = st in setOf(
        11, 13, 15, 16, 18, 19, 20, 21, 22, 23, 25, 26, 27, 28, 29, 30, 31,
        32, 33, 34, 35, 36, 37, 38, 39, 40, 42, 43, 44, 45, 46, 47, 48, 49,
        50, 52, 53, 54, 55, 56, 57
    )

    StyleFrame(st, config) { palette ->
        val ink = palette.ink
        val accent = palette.accent
        val muted = palette.mutedInk
        val width = maxWidth; val height = maxHeight
        val fs = LocalDensity.current.fontScale
        val font = clockTypeface(config)
        if (st == 0) {
            val fullTime = clockTimeDisplay(hours, minutes, seconds, config.showSeconds, suffix)
            val align = when (config.alignment) {
                0 -> TextAlign.Start
                2 -> TextAlign.End
                else -> TextAlign.Center
            }
            val rowArrangement = when (config.alignment) {
                0 -> Arrangement.Start
                2 -> Arrangement.End
                else -> Arrangement.Center
            }
            val canShowDetails = width >= 86.dp && height >= 38.dp
            val dateText = (if (width < 180.dp && config.dateFormat == 0) shortDate else date)
                .takeIf { canShowDetails && config.showDate }
            val reading = weather.takeIf { canShowDetails && config.showWeather }
            val temperature = reading?.temperature(config.fahrenheit)
            val condition = reading?.condition?.takeIf { config.showCondition }
            val showPrimary = dateText != null || temperature != null
            val caption = if (canShowDetails && height >= 80.dp) listOfNotNull(
                condition,
                place?.name?.takeIf { config.showLocation && it.isNotBlank() },
                "$battery%".takeIf { config.showBattery && battery >= 0 },
                uiString(R.string.cached).takeIf { reading != null && staleOverride == true }
            ).joinToString(" · ") else ""
            val timeFactor = when {
                showPrimary && caption.isNotBlank() -> 0.47f
                showPrimary || caption.isNotBlank() -> 0.55f
                else -> 0.72f
            }
            val timeLimit = minOf(
                width.value / (fullTime.length * 0.62f).coerceAtLeast(3f),
                height.value * timeFactor
            )
            val maxTime = minOf(
                width.value / (fullTime.length * 0.5f).coerceAtLeast(2.5f),
                height.value * (timeFactor + 0.13f)
            )
            val textSize = ((timeLimit * config.scale.coerceIn(0.65f, 1.35f))
                .coerceAtMost(maxTime) / fs).coerceAtLeast(1f)
            val detailSize = minOf(
                13f * config.detailScale.coerceIn(0.75f, 1.35f),
                width.value / 10f,
                height.value * if (caption.isBlank()) 0.22f else 0.16f
            )
            val detailGap = minOf(config.spacing.coerceIn(0f, 16f), height.value * 0.06f)
            val tight = LocalTextStyle.current.copy(
                fontFeatureSettings = "tnum",
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
            )
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                Text(
                    fullTime, Modifier.fillMaxWidth(), fontSize = textSize.sp, lineHeight = (textSize * 1.02f).sp,
                    style = tight, fontFamily = font, fontWeight = FontWeight.SemiBold, color = ink,
                    maxLines = 1, softWrap = false, textAlign = align
                )
                if (showPrimary) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = detailGap.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = rowArrangement
                    ) {
                        if (dateText != null) {
                            Text(
                                dateText, Modifier.weight(1f, fill = false),
                                fontSize = (detailSize / fs).sp, lineHeight = (detailSize * 1.15f / fs).sp,
                                style = tight, fontFamily = font, color = ink.copy(alpha = 0.94f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (reading != null && temperature != null) {
                            val temperatureStyle = tight.copy(
                                fontSize = (detailSize / fs).sp,
                                lineHeight = (detailSize * 1.15f / fs).sp,
                                fontFamily = font,
                                color = ink.copy(alpha = 0.94f)
                            )
                            if (dateText != null) Text(" · ", style = temperatureStyle)
                            if (condition != null) {
                                WeatherSymbol(reading.code, ink, Modifier
                                    .size((detailSize * 1.15f).dp).testTag("clear_face_weather_symbol"))
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(temperature, style = temperatureStyle, maxLines = 1, softWrap = false)
                        }
                    }
                }
                if (caption.isNotBlank()) {
                    Text(
                        caption, Modifier.fillMaxWidth().padding(top = (detailGap * 0.65f).dp),
                        fontSize = (detailSize * 0.82f / fs).sp, lineHeight = (detailSize / fs).sp,
                        style = tight, fontFamily = font, color = ink.copy(alpha = 0.78f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align
                    )
                }
            }
            return@StyleFrame
        }
        val compact = width < 120.dp || height < 65.dp
        val details = if (!compact) listOfNotNull(
            if (st == 2) clockTimeDisplay(hours, minutes, seconds, config.showSeconds, suffix) else null,
            if (config.showDate && !rendersOwnDate) date else null,
            if (config.showWeather) weather?.temperature(config.fahrenheit) else null,
            if (config.showWeather && config.showCondition) weather?.condition else null,
            if (config.showWeather && config.showLocation) place?.name else null,
            if (config.showBattery && battery >= 0) "$battery%" else null
        ).joinToString(" · ") else ""
        val detailFontSp = (11.5f * config.detailScale.coerceIn(0.75f, 1.35f) / fs).coerceIn(8f, 17f)
        val hasDetails = details.isNotBlank()

        Column(Modifier.fillMaxSize(), horizontalAlignment = clockAlignment(config.alignment), verticalArrangement = Arrangement.Center) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val faceWidth = maxWidth; val faceHeight = maxHeight
                val fullTime = clockTimeDisplay(hours, minutes, seconds, config.showSeconds, suffix)
                val availH = faceHeight.value.coerceAtLeast(18f)
                val charFactor = (fullTime.length * 0.60f).coerceAtLeast(3.0f)
                val maxTimeSp = minOf(faceWidth.value / charFactor, availH * 0.64f).coerceAtLeast(1f)
                val maximumTextSp = (minOf(faceWidth.value / (fullTime.length * 0.48f).coerceAtLeast(2.4f), availH * 0.88f) / fs).coerceAtLeast(1f)
                val minimumTextSp = minOf(8f, maximumTextSp)
                val preferredTextSp = maxTimeSp * config.scale.coerceIn(0.65f, 1.35f) / fs
                val textSizeVal = preferredTextSp.coerceAtMost(maximumTextSp).coerceAtLeast(minimumTextSp)
                val tightStyle = LocalTextStyle.current.copy(
                    lineHeight = (textSizeVal * 1.02f).sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                )

                @Composable
                fun FlipPair(rounded: Dp, cardBg: Color, borderCol: Color, showLabels: Boolean = false, hinge: Boolean = true) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val groups = clockTimeGroups(paddedHours, minutes, seconds, config.showSeconds)
                        val labels = if (config.showSeconds) listOf("HR", "MIN", "SEC") else listOf("HR", "MIN")
                        val tileSp = minOf(faceWidth.value * if (config.showSeconds) .15f else .22f, availH * .54f).coerceAtLeast(9f) / fs
                        groups.forEachIndexed { idx, value ->
                            Box(
                                Modifier.weight(1f).fillMaxHeight(.86f).clip(RoundedCornerShape(rounded))
                                    .background(cardBg)
                                    .border(1.dp, borderCol, RoundedCornerShape(rounded)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hinge) {
                                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(Alignment.TopCenter).background(Color.White.copy(alpha = 0.04f)))
                                    HorizontalDivider(Modifier.align(Alignment.Center), thickness = 1.5.dp, color = Color.Black.copy(alpha = 0.35f))
                                }
                                Text(value, fontSize = tileSp.sp, style = tightStyle, fontWeight = FontWeight.Bold, color = if (idx == 0 && palette.kind == StyleSurfaceKind.HARDWARE) accent else ink, maxLines = 1, softWrap = false)
                                if (showLabels && !compact) {
                                    Text(labels[idx], Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp), fontSize = (8.5f / fs).sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold, color = muted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                @Composable
                fun AnalogDialCanvas(sizeDp: Dp, ringColor: Color, handColor: Color, secColor: Color, filled: Boolean = false, ticks: Int = 12) {
                    Canvas(Modifier.size(sizeDp)) {
                        val r = (size.minDimension * 0.45f).coerceAtLeast(4f)
                        val c = center
                        if (filled) drawCircle(ringColor.copy(alpha = 0.14f), r, c)
                        drawCircle(ringColor.copy(alpha = 0.32f), r, c, style = Stroke(2.dp.toPx()))
                        repeat(ticks) { n ->
                            val angle = n * 2.0 * PI / ticks - PI / 2
                            val major = ticks == 12 && n % 3 == 0
                            val p1 = c + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (r * if (major) 0.78f else 0.86f)
                            val p2 = c + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * r
                            drawLine(ringColor.copy(alpha = if (major) 0.9f else 0.45f), p1, p2, if (major) 2.2.dp.toPx() else 1.2.dp.toPx(), StrokeCap.Round)
                        }
                        val hrAngle = (cal.get(Calendar.HOUR) + minuteVal / 60.0) * PI / 6 - PI / 2
                        val minAngle = minuteVal * PI / 30 - PI / 2
                        drawLine(handColor, c, c + Offset(cos(hrAngle).toFloat(), sin(hrAngle).toFloat()) * (r * 0.48f), 3.dp.toPx(), StrokeCap.Round)
                        drawLine(handColor, c, c + Offset(cos(minAngle).toFloat(), sin(minAngle).toFloat()) * (r * 0.72f), 2.dp.toPx(), StrokeCap.Round)
                        if (config.showSeconds) {
                            val secAngle = secondVal * PI / 30 - PI / 2
                            drawLine(secColor, c, c + Offset(cos(secAngle).toFloat(), sin(secAngle).toFloat()) * (r * 0.82f), 1.2.dp.toPx(), StrokeCap.Round)
                        }
                        drawCircle(secColor, 3.dp.toPx(), c)
                    }
                }

                when {
                    // #01 Local Time (Pixel-style pill badge + crisp bold time)
                    st == 1 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        if (!compact) {
                            Surface(shape = RoundedCornerShape(99.dp), color = accent.copy(alpha = 0.16f)) {
                                Text(uiString(R.string.local_time), Modifier.padding(horizontal = 10.dp, vertical = 3.dp), fontSize = (9f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = accent, maxLines = 1)
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(fullTime, fontSize = (textSizeVal * 0.94f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    // #02 Analog Dial (Braun / Swiss paper dial)
                    st == 2 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnalogDialCanvas(minOf(faceWidth, faceHeight) * 0.94f, ink, ink, accent, filled = true, ticks = 12)
                    }

                    // #03 Split Stack (Pixel Expressive 2-tone asymmetric hero)
                    st == 3 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        val heroSp = minOf(faceWidth.value * 0.30f, availH * 0.78f).coerceAtLeast(10f) / fs
                        Text(paddedHours, fontSize = heroSp.sp, style = tightStyle.copy(lineHeight = (heroSp * 0.95f).sp), fontWeight = FontWeight.Black, color = accent, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(minutes, fontSize = (heroSp * 0.64f).sp, style = tightStyle.copy(lineHeight = (heroSp * 0.66f).sp), fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, softWrap = false)
                            if (config.showSeconds || suffix.isNotBlank()) {
                                Text(if (config.showSeconds) "${seconds}s$suffix" else suffix.trim(), fontSize = (10.5f / fs).sp, fontWeight = FontWeight.Bold, color = muted, maxLines = 1)
                            }
                        }
                    }

                    // #04 Accent Rule (Minimalist bar + heavy bold time)
                    st == 4 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        Text(fullTime, fontSize = textSizeVal.sp, style = tightStyle, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, maxLines = 1, softWrap = false)
                        if (!compact) Box(Modifier.padding(top = 6.dp).width(44.dp).height(3.dp).clip(RoundedCornerShape(99.dp)).background(accent))
                    }

                    // #05 Warm Editorial (High-contrast Serif on paper)
                    st == 5 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        Text(fullTime, fontSize = (textSizeVal * 0.98f).sp, style = tightStyle, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                    }

                    // #06 Minute Ring (Clean analog progress ring on left + digital time on right)
                    st == 6 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val ringSide = minOf(faceHeight * 0.78f, faceWidth * 0.34f)
                        Box(Modifier.size(ringSide), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val sw = 4.dp.toPx()
                                val r = (size.minDimension - sw) / 2f
                                drawCircle(ink.copy(alpha = 0.12f), r, style = Stroke(sw))
                                drawArc(accent, -90f, minuteVal * 6f, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(sw, cap = StrokeCap.Round))
                            }
                            Text("$minuteVal", fontSize = (ringSide.value * 0.32f / fs).coerceAtLeast(8f).sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                        }
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - ringSide.value - 24f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    // #07 Flip Tiles (Mechanical split-flap)
                    st == 7 -> FlipPair(rounded = 12.dp, cardBg = Color.White.copy(alpha = 0.08f), borderCol = Color.White.copy(alpha = 0.12f), showLabels = false, hinge = true)

                    // #08 Clean Light (Swiss ultra-light sans on bright paper)
                    st == 8 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(fullTime, fontSize = (textSizeVal * 1.04f).sp, style = tightStyle, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp, maxLines = 1, softWrap = false)
                    }

                    // #09 Wide Copper (Wide tracked display numerals)
                    st == 9 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.86f).sp, style = tightStyle, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp, color = accent, maxLines = 1, softWrap = false)
                    }

                    // #10 Orbit Ring (Thin 24-hour orbital gauge on left + time on right)
                    st == 10 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val side = minOf(faceHeight * 0.74f, faceWidth * 0.30f)
                        Canvas(Modifier.size(side)) {
                            val r = size.minDimension * 0.42f
                            drawCircle(ink.copy(alpha = 0.14f), r, style = Stroke(2.dp.toPx()))
                            val progress = (hour24Val + minuteVal / 60f) / 24f
                            drawArc(accent, -90f, progress * 360f, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                            val a = (-90f + progress * 360f) * PI / 180.0
                            drawCircle(ink, 3.5.dp.toPx(), center + Offset(cos(a).toFloat(), sin(a).toFloat()) * r)
                        }
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - side.value - 24f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    }

                    // #11 Calendar Split (Time + bold Material You day badge)
                    st == 11 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = (textSizeVal * 0.82f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Surface(shape = RoundedCornerShape(16.dp), color = accent, contentColor = MaterialTheme.colorScheme.onPrimary) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(dayNum, fontSize = (minOf(availH * 0.36f, 26f) / fs).sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(monthName, fontSize = (9f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                            }
                        }
                    }

                    // #12 Quiet Rail (Left accent bar + clean left-aligned time)
                    st == 12 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(4.dp).fillMaxHeight(0.72f).clip(RoundedCornerShape(99.dp)).background(accent))
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.96f, (faceWidth.value - 28f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    // #13 Daymark (Left day/date column + vertical rule + bold time)
                    st == 13 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(dayName, fontSize = (9.5f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                            Text(dayNum, fontSize = (minOf(availH * 0.42f, 28f) / fs).sp, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight(0.56f).background(ink.copy(alpha = 0.22f)))
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - 72f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    // #14 Sun Dial (Solar arc cleanly ABOVE the time — never overlapping)
                    st == 14 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth(0.68f).height(26.dp)) {
                                val r = size.width * 0.38f
                                val cx = center.x; val cy = size.height * 0.92f
                                drawArc(ink.copy(alpha = 0.20f), 180f, 180f, false, Offset(cx - r, cy - r), Size(r * 2, r * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                val p = ((hour24Val - 6f) / 12f).coerceIn(0f, 1f)
                                drawArc(accent, 180f, 180f * p, false, Offset(cx - r, cy - r), Size(r * 2, r * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                                val a = (180f + 180f * p) * PI / 180.0
                                drawCircle(accent, 3.5.dp.toPx(), Offset(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r))
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(fullTime, fontSize = (textSizeVal * 0.82f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    // #15 Sidecar (Fixed proportions: time on left, divider + stacked date on right — zero clipping)
                    st == 15 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.82f, (faceWidth.value - 92f) / charFactor).coerceAtLeast(10f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Box(Modifier.width(1.5.dp).fillMaxHeight(0.60f).background(accent.copy(alpha = 0.5f)))
                        Column(Modifier.widthIn(min = 54.dp), verticalArrangement = Arrangement.Center) {
                            Text(dayName, fontSize = (10f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                            Text("$monthName $dayNum", fontSize = (13f / fs).sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                        }
                    }

                    // #16 Lattice Time (Nothing OS style 5x7 dot-matrix LED digits)
                    st == 16 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        DotMatrixClockCanvas(
                            text = "$paddedHours:$minutes",
                            activeColor = accent,
                            dimColor = ink.copy(alpha = 0.10f),
                            modifier = Modifier.fillMaxWidth(0.86f).weight(1f).padding(vertical = 4.dp)
                        )
                        if (config.showDate && !compact) {
                            Text(shortDate.uppercase(Locale.getDefault()), fontFamily = FontFamily.Monospace, fontSize = (9.5f / fs).sp, letterSpacing = 1.6.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #17 Quiet Halo (Soft concentric radar halo on left + crisp time on right)
                    st == 17 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val side = minOf(faceHeight * 0.72f, faceWidth * 0.28f)
                        Canvas(Modifier.size(side)) {
                            drawCircle(accent.copy(alpha = 0.14f), size.minDimension * 0.46f, style = Stroke(1.5.dp.toPx()))
                            drawCircle(accent.copy(alpha = 0.28f), size.minDimension * 0.30f, style = Stroke(1.5.dp.toPx()))
                            drawCircle(accent, size.minDimension * 0.12f)
                        }
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - side.value - 24f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    }

                    // #18 Solar Arc (Daylight curve at bottom + clean time & single date above)
                    st == 18 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.84f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = (detailFontSp * 0.9f).sp, color = muted, maxLines = 1)
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth(0.78f).height(18.dp).padding(top = 4.dp)) {
                                val y = size.height * 0.75f
                                val p = ((hour24Val * 60 + minuteVal) / 1440f).coerceIn(0.05f, 0.95f)
                                drawLine(ink.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
                                drawLine(accent, Offset(0f, y), Offset(size.width * p, y), 2.5.dp.toPx(), StrokeCap.Round)
                                drawCircle(accent, 4.dp.toPx(), Offset(size.width * p, y))
                            }
                        }
                    }

                    // #19 Mono Terminal (Developer/terminal monospace readout)
                    st == 19 -> Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
                        if (!compact) Text("SYS // ${shortDate.uppercase(Locale.getDefault())}", fontFamily = FontFamily.Monospace, fontSize = (9.5f / fs).sp, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("> ", fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.72f).sp, color = accent, fontWeight = FontWeight.Bold)
                            Text(fullTime, fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.82f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    // #20 Date Column (Editorial paper card with bold left date column, no duplicate date)
                    st == 20 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(dayName, fontSize = (9.5f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                            Text(dayNum, fontFamily = FontFamily.Serif, fontSize = (minOf(availH * 0.44f, 30f) / fs).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(monthName, fontSize = (9f / fs).sp, letterSpacing = 1.sp, color = muted, maxLines = 1)
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight(0.68f).background(ink.copy(alpha = 0.18f)))
                        Text(fullTime, Modifier.weight(1f), fontFamily = FontFamily.Serif, fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - 74f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                    }

                    // #21 Minute Sweep (Clean time + full-width 60-min progress bar)
                    st == 21 -> Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Text(fullTime, fontSize = (textSizeVal * 0.86f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = (detailFontSp * 0.92f).sp, color = muted, maxLines = 1)
                        }
                        if (!compact) {
                            Spacer(Modifier.height(8.dp))
                            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                                val r = size.height / 2f
                                drawRoundRect(ink.copy(alpha = 0.14f), cornerRadius = CornerRadius(r, r))
                                val w = (size.width * ((minuteVal + 1) / 60f)).coerceAtLeast(size.height)
                                drawRoundRect(accent, size = Size(w, size.height), cornerRadius = CornerRadius(r, r))
                            }
                        }
                    }

                    // #22 Week Dial (7-day pill strip + clean time)
                    st == 22 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!compact) {
                            val days = listOf("S", "M", "T", "W", "T", "F", "S")
                            val todayIdx = cal.get(Calendar.DAY_OF_WEEK) - 1
                            Row(Modifier.fillMaxWidth(0.9f), horizontalArrangement = Arrangement.SpaceEvenly) {
                                days.forEachIndexed { idx, d ->
                                    val active = idx == todayIdx
                                    Box(
                                        Modifier.size(22.dp).clip(CircleShape).background(if (active) accent else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(d, fontSize = (9.5f / fs).sp, fontWeight = if (active) FontWeight.Black else FontWeight.Medium, color = if (active) MaterialTheme.colorScheme.onPrimary else muted, maxLines = 1)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(fullTime, fontSize = (textSizeVal * 0.84f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    // #23 Soft Grid (Architectural dot grid + Swiss crosshair + time)
                    st == 23 -> Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) {
                            val step = 14.dp.toPx()
                            var x = step / 2f
                            while (x < size.width) {
                                var y = step / 2f
                                while (y < size.height) {
                                    drawCircle(ink.copy(alpha = 0.08f), 1.dp.toPx(), Offset(x, y))
                                    y += step
                                }
                                x += step
                            }
                        }
                        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 4.dp)) {
                            Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate.uppercase(Locale.getDefault()), fontSize = (10f / fs).sp, letterSpacing = 1.4.sp, color = accent, maxLines = 1)
                        }
                    }

                    // #24 Glass Chips (Translucent frosted glass tiles)
                    st == 24 -> FlipPair(rounded = 16.dp, cardBg = Color.White.copy(alpha = 0.10f), borderCol = Color.White.copy(alpha = 0.24f), showLabels = false, hinge = false)

                    // #25 Blueprint (Technical CAD grid + monospace readout)
                    st == 25 -> Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) {
                            val step = 16.dp.toPx()
                            var x = 0f
                            while (x <= size.width) { drawLine(accent.copy(alpha = 0.09f), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                            var y = 0f
                            while (y <= size.height) { drawLine(accent.copy(alpha = 0.09f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
                        }
                        Column(Modifier.align(Alignment.Center)) {
                            Text(fullTime, fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.88f).sp, style = tightStyle, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text("${dayName} // $monthName $dayNum", fontFamily = FontFamily.Monospace, fontSize = (9.5f / fs).sp, letterSpacing = 1.4.sp, color = accent, maxLines = 1)
                        }
                    }

                    // #26 Sunrise Arc (Warm bottom horizon glow + clean time above)
                    st == 26 -> Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                Brush.radialGradient(listOf(accent.copy(alpha = 0.36f), Color.Transparent), center = Offset(center.x, size.height * 1.1f), radius = size.width * 0.55f),
                                radius = size.width * 0.55f,
                                center = Offset(center.x, size.height * 1.1f)
                            )
                        }
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #27 Tall Stack (Fixed 2-line stacked giant digits + side date — zero clipping)
                    st == 27 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        val stackSp = (availH * 0.42f / fs).coerceAtLeast(12f)
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(paddedHours, fontSize = stackSp.sp, style = tightStyle.copy(lineHeight = (stackSp * 0.92f).sp), fontWeight = FontWeight.Black, color = accent, maxLines = 1, softWrap = false)
                            Text(minutes, fontSize = stackSp.sp, style = tightStyle.copy(lineHeight = (stackSp * 0.92f).sp), fontWeight = FontWeight.Black, color = ink, maxLines = 1, softWrap = false)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(dayName, fontSize = (10f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = accent, maxLines = 1)
                            Text("$monthName $dayNum", fontSize = (14f / fs).sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                            if (suffix.isNotBlank()) Text(suffix.trim(), fontSize = (10f / fs).sp, color = muted, maxLines = 1)
                        }
                    }

                    // #28 Marker Rail (Left vertical minute ruler + clean time)
                    st == 28 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Canvas(Modifier.width(18.dp).fillMaxHeight(0.76f)) {
                            val x = size.width * 0.3f
                            drawLine(ink.copy(alpha = 0.22f), Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx(), StrokeCap.Round)
                            repeat(7) { t ->
                                val y = size.height * t / 6f
                                drawLine(ink.copy(alpha = if (t % 3 == 0) 0.65f else 0.30f), Offset(0f, y), Offset(size.width * if (t % 3 == 0) 0.9f else 0.6f, y), 1.5.dp.toPx(), StrokeCap.Round)
                            }
                            drawCircle(accent, 3.5.dp.toPx(), Offset(x, size.height * minuteVal / 59f))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - 36f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #29 Moon Phase (Time on left + lunar phase graphic on right)
                    st == 29 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - 64f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                        Canvas(Modifier.size(minOf(48.dp, faceHeight * 0.62f))) {
                            val r = size.minDimension * 0.40f
                            val phase = cal.get(Calendar.DAY_OF_MONTH) / 31f
                            drawCircle(accent.copy(alpha = 0.16f), r * 1.2f)
                            drawCircle(ink.copy(alpha = 0.88f), r)
                            drawCircle(palette.surface, r * 0.88f, Offset(center.x + (phase - 0.5f) * r * 1.15f, center.y))
                        }
                    }

                    // #30 Pulse Line (Clean sine wave progress below time)
                    st == 30 -> Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.86f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = (detailFontSp * 0.9f).sp, color = muted, maxLines = 1)
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth(0.86f).height(16.dp).padding(top = 4.dp)) {
                                val p = Path()
                                val mid = size.height / 2f
                                val amp = size.height * 0.35f
                                repeat(41) { i ->
                                    val x = size.width * i / 40f
                                    val y = mid + sin(i * PI / 4).toFloat() * amp
                                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                                }
                                drawPath(p, ink.copy(alpha = 0.18f), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
                                val px = size.width * ((minuteVal + 1) / 60f)
                                drawCircle(accent, 3.dp.toPx(), Offset(px.coerceInOrCenter(3.dp.toPx(), size.width - 3.dp.toPx()), mid))
                            }
                        }
                    }

                    // #31 Type Study (Editorial paper: oversized Hour + stacked Minute/Date)
                    st == 31 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        val hSp = minOf(availH * 0.68f, faceWidth.value * 0.30f) / fs
                        Text(hours, fontFamily = FontFamily.Serif, fontSize = hSp.sp, style = tightStyle.copy(lineHeight = (hSp * 0.95f).sp), fontWeight = FontWeight.Bold, color = accent, maxLines = 1, softWrap = false)
                        Box(Modifier.padding(horizontal = 12.dp).width(1.dp).fillMaxHeight(0.56f).background(ink.copy(alpha = 0.25f)))
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(minutes, fontFamily = FontFamily.Serif, fontSize = (hSp * 0.62f).sp, style = tightStyle.copy(lineHeight = (hSp * 0.65f).sp), fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                            if (config.showDate) Text("$monthName $dayNum", fontSize = (10.5f / fs).sp, letterSpacing = 1.2.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #32 Orbital Date (Date ring on left + crisp time on right — zero overlap)
                    st == 32 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val side = minOf(faceHeight * 0.78f, faceWidth * 0.34f)
                        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.44f
                                drawCircle(ink.copy(alpha = 0.14f), r, style = Stroke(2.dp.toPx()))
                                drawArc(accent, -90f, (cal.get(Calendar.DAY_OF_MONTH) / 31f) * 360f, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(dayNum, fontSize = (15f / fs).sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(monthName, fontSize = (8.5f / fs).sp, letterSpacing = 0.8.sp, color = accent, maxLines = 1)
                            }
                        }
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - side.value - 24f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    // #33 Contour Line (Editorial paper + serif time + topographic bottom wave)
                    st == 33 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontFamily = FontFamily.Serif, fontSize = (textSizeVal * 0.92f).sp, style = tightStyle, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth(0.82f).height(14.dp).padding(top = 4.dp)) {
                                val p = Path()
                                p.moveTo(0f, size.height * 0.6f)
                                p.cubicTo(size.width * 0.25f, 0f, size.width * 0.55f, size.height, size.width, size.height * 0.35f)
                                drawPath(p, accent.copy(alpha = 0.55f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
                            }
                        }
                    }

                    // #34 Agenda Tile (Left accent calendar chip + time & date)
                    st == 34 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(14.dp), color = accent, contentColor = MaterialTheme.colorScheme.onPrimary) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(dayName, fontSize = (9f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                                Text(dayNum, fontSize = (20f / fs).sp, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.86f, (faceWidth.value - 76f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #35 Signal Rail (Crisp 2-block digital instrument — no empty left tile)
                    st == 35 -> FlipPair(rounded = 10.dp, cardBg = accent.copy(alpha = 0.14f), borderCol = accent.copy(alpha = 0.30f), showLabels = true, hinge = false)

                    // #36 Sunline (Clean golden/accent horizon rule + time + single date)
                    st == 36 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        if (!compact) Box(Modifier.padding(vertical = 5.dp).fillMaxWidth(0.55f).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, accent, Color.Transparent))))
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                    }

                    // #37 Mono Stack (Monospace time with accent colon)
                    st == 37 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(paddedHours, fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(":", fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                            Text(minutes, fontFamily = FontFamily.Monospace, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        if (config.showDate && !compact) Text(shortDate.uppercase(Locale.getDefault()), fontFamily = FontFamily.Monospace, fontSize = (9.5f / fs).sp, letterSpacing = 1.4.sp, color = muted, maxLines = 1)
                    }

                    // #38 Horizon Glow (Soft accent glow bar + bold time)
                    st == 38 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.92f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        if (!compact) Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.42f).height(4.dp).clip(RoundedCornerShape(99.dp)).background(accent))
                    }

                    // #39 Marker Strip (Left-aligned time + bottom tick ruler)
                    st == 39 -> Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
                        Text(fullTime, fontSize = (textSizeVal * 0.88f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth().height(12.dp).padding(top = 4.dp)) {
                                repeat(13) { i ->
                                    val x = size.width * i / 12f
                                    val major = i % 3 == 0
                                    drawLine(if (i <= (minuteVal / 5)) accent else ink.copy(alpha = 0.22f), Offset(x, size.height), Offset(x, if (major) 0f else size.height * 0.45f), 1.6.dp.toPx(), StrokeCap.Round)
                                }
                            }
                        }
                    }

                    // #40 Satin Horizon
                    st == 40 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (config.showDate && !compact) Text(shortDate.uppercase(Locale.getDefault()), fontSize = (9.5f / fs).sp, letterSpacing = 1.4.sp, color = accent, maxLines = 1)
                        Text(fullTime, fontSize = (textSizeVal * 0.88f).sp, style = tightStyle, fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                    }

                    // #41 Signal Split (Dual hardware cards with HR / MIN labels)
                    st == 41 -> FlipPair(rounded = 14.dp, cardBg = Color.White.copy(alpha = 0.07f), borderCol = accent.copy(alpha = 0.25f), showLabels = true, hinge = false)

                    // #42 Orbit Calendar (Fixed non-truncated header + orbital day chip + time)
                    st == 42 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val side = minOf(faceHeight * 0.72f, faceWidth * 0.28f)
                        Box(Modifier.size(side).clip(CircleShape).border(2.dp, accent, CircleShape), contentAlignment = Alignment.Center) {
                            Text(dayNum, fontSize = (16f / fs).sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if (config.showDate) Text(shortDate.uppercase(Locale.getDefault()), fontSize = (9.5f / fs).sp, letterSpacing = 1.2.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - side.value - 24f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    // #43 Sunset Arc (Clean evening glow bar + time)
                    st == 43 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                    }

                    // #44 Seconds Grid (Bold time + 30-dot LED progress bar)
                    st == 44 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.86f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (!compact) {
                            Canvas(Modifier.fillMaxWidth(0.86f).height(14.dp).padding(top = 4.dp)) {
                                val count = 24
                                val active = ((secondVal / 60f) * count).roundToInt().coerceIn(1, count)
                                repeat(count) { i ->
                                    val x = size.width * (i + 0.5f) / count
                                    drawCircle(if (i < active) accent else ink.copy(alpha = 0.16f), 2.5.dp.toPx(), Offset(x, center.y))
                                }
                            }
                            if (config.showDate) Text(shortDate, fontSize = (detailFontSp * 0.9f).sp, color = muted, maxLines = 1)
                        }
                    }

                    // #45 Halo Focus (Spacious left focus dot + clean right time)
                    st == 45 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(accent))
                        Column(Modifier.weight(1f)) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - 34f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #46 Edge Notes (Left vertical date pill + oversized time)
                    st == 46 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.22f)) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(dayName, fontSize = (9f / fs).sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                                Text(dayNum, fontSize = (18f / fs).sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(monthName, fontSize = (8.5f / fs).sp, color = muted, maxLines = 1)
                            }
                        }
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.92f, (faceWidth.value - 74f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    // #47 Spectral Sweep (Frosted glass card with clean right-aligned dial + time)
                    st == 47 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - 64f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                        AnalogDialCanvas(minOf(faceHeight * 0.72f, faceWidth * 0.30f), accent, ink, accent, filled = false, ticks = 4)
                    }

                    // #48 Horizon Line
                    st == 48 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (config.showDate && !compact) Text(shortDate.uppercase(Locale.getDefault()), fontSize = (9.5f / fs).sp, letterSpacing = 1.4.sp, color = muted, maxLines = 1)
                        Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        if (!compact) Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.70f).height(1.5.dp).background(accent.copy(alpha = 0.7f)))
                    }

                    // #49 Soft Meridian (Serif time + AM/PM pill)
                    st == 49 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fullTime, fontFamily = FontFamily.Serif, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                            if (!compact) {
                                Surface(shape = RoundedCornerShape(99.dp), color = accent.copy(alpha = 0.16f)) {
                                    Text(if (hour24Val < 12) "AM" else "PM", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = (9.5f / fs).sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                                }
                            }
                        }
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                    }

                    // #50 Daily Orbit (24h progress bar + percentage + time)
                    st == 50 -> Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center) {
                        val dayPct = (((hour24Val * 60 + minuteVal) / 1440f) * 100f).roundToInt().coerceIn(0, 100)
                        Text(fullTime, fontSize = (textSizeVal * 0.88f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (!compact) {
                            Spacer(Modifier.height(4.dp))
                            Text("${shortDate} · ${dayPct}% of day", fontSize = (10.5f / fs).sp, color = accent, maxLines = 1)
                        }
                    }

                    // #51 Quiet Blocks
                    st == 51 -> FlipPair(rounded = 18.dp, cardBg = accent.copy(alpha = 0.12f), borderCol = ink.copy(alpha = 0.10f), showLabels = false, hinge = false)

                    // #52 Sunlit Rail (Left vertical accent bar + bold time + date)
                    st == 52 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(5.dp).fillMaxHeight(0.74f).clip(RoundedCornerShape(99.dp)).background(accent))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if (config.showDate && !compact) Text(shortDate.uppercase(Locale.getDefault()), fontSize = (9.5f / fs).sp, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - 32f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    // #53 Pulse Index (Bold time + subtle baseline)
                    st == 53 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = (textSizeVal * 0.90f).sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                    }

                    // #54 Minute Path (Vertical tick rail on left + crisp time)
                    st == 54 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Canvas(Modifier.width(16.dp).fillMaxHeight(0.72f)) {
                            repeat(9) { m ->
                                val y = size.height * m / 8f
                                val active = m <= minuteVal / 7
                                drawLine(if (active) accent else ink.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width * if (m % 2 == 0) 0.95f else 0.55f, y), 1.8.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.90f, (faceWidth.value - 36f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate && !compact) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                    }

                    // #55 Halo Calendar (Clean day badge + time)
                    st == 55 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(fullTime, fontSize = minOf(textSizeVal * 0.88f, (faceWidth.value - 64f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (config.showDate) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                        }
                        Surface(shape = CircleShape, color = accent.copy(alpha = 0.18f), border = BorderStroke(1.5.dp, accent)) {
                            Text(dayNum, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = (16f / fs).sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
                        }
                    }

                    // #56 Wide Split (Oversized time on left + vertical date on right)
                    st == 56 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * 0.86f, (faceWidth.value - 84f) / charFactor).coerceAtLeast(10f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Column(horizontalAlignment = Alignment.End) {
                            Text(dayName, fontSize = (10f / fs).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = accent, maxLines = 1)
                            Text("$monthName $dayNum", fontSize = (13f / fs).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    // #57 Night Dial (Spacious analog watch dial on left + crisp digital readout on right)
                    st == 57 -> if (compact) {
                        AnalogDialCanvas(minOf(faceWidth, faceHeight) * 0.90f, accent, ink, accent, filled = false, ticks = 12)
                    } else {
                        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            AnalogDialCanvas(minOf(faceHeight * 0.82f, faceWidth * 0.36f), accent, ink, accent, filled = true, ticks = 12)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                Text(fullTime, fontSize = minOf(textSizeVal * 0.82f, (faceWidth.value - faceHeight.value * 0.82f - 28f) / charFactor).coerceAtLeast(9f).sp, style = tightStyle, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                if (config.showDate) Text(shortDate, fontSize = detailFontSp.sp, color = muted, maxLines = 1)
                            }
                        }
                    }

                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(fullTime, fontSize = textSizeVal.sp, style = tightStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (hasDetails) {
                val topGap = config.spacing.coerceIn(0f, 16f).dp
                Text(
                    details,
                    modifier = Modifier.fillMaxWidth().padding(top = topGap),
                    fontSize = detailFontSp.sp,
                    lineHeight = (detailFontSp * 1.15f).sp,
                    fontFamily = font,
                    fontWeight = FontWeight.Medium,
                    color = muted,
                    maxLines = if (height < 120.dp) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = when (config.alignment) { 0 -> TextAlign.Start; 2 -> TextAlign.End; else -> TextAlign.Center }
                )
            }
        }
    }
}
