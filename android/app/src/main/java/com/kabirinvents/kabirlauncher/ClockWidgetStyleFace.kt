package com.kabirinvents.kabirlauncher

import androidx.compose.animation.*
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

/** Kabir chrome for style faces — tile radius, pine composite fill, soft glass edge + sheen. */
@Composable private fun StyleFrame(style: Int, configOverride:ClockConfig?=null, content: @Composable BoxWithConstraintsScope.() -> Unit) {
    val config = configOverride ?: LocalPreviewClock.current ?: (androidx.activity.compose.LocalActivity.current as? MainActivity)?.clockConfig ?: ClockConfig()
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val accent = MaterialTheme.colorScheme.primary
    val q = activity?.visualQuality
    val edge = q?.glassEdgeFactor ?: 1f
    val contentColor = if (config.color == 0) inks[style.coerceIn(0, inks.lastIndex)] else clockTextColors[config.color]
    if (style == 0) {
        val showChrome = config.opacity > 0.01f
        WidgetFrame(
            glass = showChrome,
            glassAlpha = if (showChrome) config.opacity.coerceIn(0.08f, 0.92f) else 0f
        ) {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = clockTypeface(config))
            ) { content() }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bounds = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(110.dp)
        val contentPad = if (maxWidth < 120.dp) 6.dp else 10.dp
        val frameShape = KabirDesign.shape(KabirDesign.Radii.tile)
        val face = backgrounds[style.coerceIn(0, backgrounds.lastIndex)]
        val surfaceAlpha = (0.90f - 0.65f * config.opacity.coerceIn(0f, 1f)).coerceIn(0.25f, 0.90f)
        val tinted = face.copy(alpha = 0.90f)
            .compositeOver(KabirDesign.pine.copy(alpha = 0.92f))
            .copy(alpha = surfaceAlpha)
        Surface(
            modifier = bounds.padding(3.dp),
            shape = frameShape,
            color = tinted,
            contentColor = contentColor,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = .26f * edge),
                        accent.copy(alpha = .10f * edge),
                        Color.White.copy(alpha = .12f * edge)
                    )
                )
            )
        ) {
            Box(Modifier.fillMaxSize().clip(frameShape)) {
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = .12f * edge),
                                Color.Transparent,
                                KabirDesign.mint.copy(alpha = .05f * edge)
                            )
                        )
                    )
                )
                BoxWithConstraints(
                    Modifier.fillMaxSize().padding(contentPad),
                ) {
                    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = clockTypeface(config))) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable internal fun ClockStyleFace(style: Int, now: Date, battery: Int, configOverride:ClockConfig?=null, weatherOverride:WeatherReading?=null, placeOverride:WeatherPlace?=null, staleOverride:Boolean?=null, instanceScoped:Boolean=false) {
    val st = WidgetStyleCatalog.normalize("clock", style)
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val config = configOverride ?: LocalPreviewClock.current ?: activity?.clockConfig ?: ClockConfig()
    val weather = if(instanceScoped)weatherOverride else weatherOverride ?: activity?.weather
    val place = if(instanceScoped)placeOverride else placeOverride ?: activity?.weatherPlace
    val stale = if(instanceScoped)staleOverride==true else staleOverride ?: (activity?.weatherError == true)
    val hours = SimpleDateFormat(if(config.time24) {if(config.leadingZero) "HH" else "H"} else {if(config.leadingZero) "hh" else "h"}, Locale.getDefault()).format(now)
    val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(now)
    val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(now)
    val minuteDisplay = if(config.showSeconds) "$minutes:$seconds" else minutes
    val date = SimpleDateFormat(when(config.dateFormat){1->"EEE, MMM d";2->"dd / MM / yyyy";else->"EEE, MMMM d"}, Locale.getDefault()).format(now)
    val suffix=if(config.showAmPm && !config.time24) " ${SimpleDateFormat("a",Locale.getDefault()).format(now)}" else ""
    val weight=FontWeight.Medium
    val reducedMotion = activity?.reducedMotion == true
    val fullTimeContent = @Composable { text: String ->
        if (reducedMotion) {
            Text(text)
        } else {
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut())
                },
                label = "ClockMinuteRoll"
            ) { targetText ->
                Text(targetText)
            }
        }
    }
    StyleFrame(st,config) {
        val ink = if(config.color == 0) inks[st] else clockTextColors[config.color]
        val width = maxWidth; val height = maxHeight
        val fs = LocalDensity.current.fontScale
        val font = clockTypeface(config)
        val compact = width < 120.dp || height < 65.dp
        val details=if(st!=0 && !compact) listOfNotNull(
            if(st==2)clockTimeDisplay(hours, minutes, seconds, config.showSeconds, suffix) else null,
            if(config.showDate && st !in listOf(11, 13, 15, 32, 33, 34, 36, 37, 38, 39, 40, 42, 43, 44, 45, 46, 47))date else null,
            if(config.showWeather)weather?.temperature(config.fahrenheit) else null,
            if(config.showWeather && config.showCondition)weather?.condition else null,
            if(config.showWeather && config.showLocation)place?.name else null,
            if(config.showBattery && battery>=0)"$battery%" else null).joinToString(", ") else ""
        val detailFontSp = (12f * config.detailScale.coerceIn(0.75f, 1.35f) / fs).coerceIn(8f, 19f)
        val hasDetails = details.isNotBlank()
        Column(Modifier.fillMaxSize(),horizontalAlignment=clockAlignment(config.alignment),verticalArrangement=Arrangement.Center) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val faceWidth=maxWidth;val faceHeight=maxHeight
        val fullTime = clockTimeDisplay(hours, minutes, seconds, config.showSeconds, suffix)
        val extraCapHeight = when {
            !compact && st == 1 -> 18f
            !compact && st == 4 -> 14f
            else -> 0f
        }
        val availH = (faceHeight.value - extraCapHeight).coerceAtLeast(18f)
        val charFactor = (fullTime.length * 0.62f).coerceAtLeast(3.1f)
        val maxTimeSp = minOf(faceWidth.value / charFactor, availH * 0.64f).coerceAtLeast(1f)
        val maximumTextSp = (minOf(faceWidth.value / (fullTime.length * 0.50f).coerceAtLeast(2.5f), availH * 0.88f) / fs).coerceAtLeast(1f)
        val minimumTextSp = minOf(8f, maximumTextSp)
        val preferredTextSp = maxTimeSp * config.scale.coerceIn(0.65f, 1.35f) / fs
        val textSizeVal = preferredTextSp.coerceAtMost(maximumTextSp).coerceAtLeast(minimumTextSp)
        val textSize = textSizeVal.sp
        val tightStyle = LocalTextStyle.current.copy(
            lineHeight = (textSizeVal * 1.05f).sp,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
        )
        @Composable fun AdditionalClockStyle() {
            when(st) {
                40 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = clockAlignment(config.alignment)) {
                    if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                        letterSpacing = 1.4.sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .46f / fs).sp,
                        lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Normal, maxLines = 1, softWrap = false)
                    Canvas(Modifier.fillMaxWidth(.88f).height(27.dp).padding(top = 6.dp)) {
                        val horizon = size.height * .82f
                        drawLine(ink.copy(alpha = .32f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
                        drawArc(Brush.horizontalGradient(listOf(ink.copy(alpha = .12f), ink.copy(alpha = .9f), ink.copy(alpha = .12f))),
                            190f, 160f, false, Offset(size.width * .28f, horizon - size.height * .9f),
                            Size(size.width * .44f, size.height * 1.8f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                        drawCircle(ink, 2.5.dp.toPx(), Offset(size.width * .5f, horizon))
                    }
                }
                41 -> Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val groups = clockTimeGroups(hours, minutes, seconds, config.showSeconds)
                    val labels = if(config.showSeconds) listOf(R.string.clock_face_hour, R.string.clock_face_minute, R.string.clock_face_second) else listOf(R.string.clock_face_hour, R.string.clock_face_minute)
                    groups.forEachIndexed { index, value ->
                        Surface(Modifier.weight(1f).fillMaxHeight(.72f), shape = RoundedCornerShape(14.dp),
                            color = ink.copy(alpha = if(index == 2) .08f else .12f), border = BorderStroke(1.dp, ink.copy(alpha = .12f))) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(value, fontSize = minOf(textSizeVal * .72f, faceWidth.value * .18f / fs).sp,
                                    lineHeight = (textSizeVal * .76f).sp, style = tightStyle, fontFamily = font,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                Text(uiString(labels[index]), fontFamily = font, fontSize = (7f / fs).sp, letterSpacing = .8.sp,
                                    color = ink.copy(alpha = .62f), maxLines = 1)
                            }
                        }
                    }
                    if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (8f / fs).sp, maxLines = 1)
                }
                42 -> Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val dateOrbSize = minOf(faceHeight * .68f, 68.dp)
                    val timeColumnWidth = (faceWidth.value - dateOrbSize.value - 37f).coerceAtLeast(36f)
                    Box(Modifier.size(dateOrbSize), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val radius = size.minDimension * .42f
                            drawCircle(ink.copy(alpha = .16f), radius, style = Stroke(1.dp.toPx()))
                            drawCircle(ink.copy(alpha = .32f), radius * .72f, style = Stroke(1.dp.toPx()))
                            val day = Calendar.getInstance().apply { time = now }.get(Calendar.DAY_OF_MONTH)
                            val angle = day / 31f * (2 * PI).toFloat() - PI.toFloat() / 2f
                            drawCircle(ink, 3.dp.toPx(), Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius))
                        }
                        Text(SimpleDateFormat("d", Locale.getDefault()).format(now), fontFamily = font, fontSize = (20f / fs).sp,
                            fontWeight = FontWeight.Light, color = ink, maxLines = 1)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        if(config.showDate && !compact) Text(SimpleDateFormat("EEEE, MMMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, letterSpacing = .7.sp, color = ink.copy(alpha = .68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fullTime, fontSize = minOf(textSizeVal * .83f, clockTextFitSizeSp(timeColumnWidth, fullTime, fs)).sp,
                            lineHeight = (textSizeVal * .9f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    }
                }
                43 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxWidth(.92f).fillMaxHeight(.8f).align(Alignment.BottomCenter)) {
                        val horizon = size.height * .76f
                        val sunRadius = minOf(size.width * .12f, size.height * .27f)
                        drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .42f), ink.copy(alpha = .10f), Color.Transparent),
                            Offset(size.width * .5f, horizon), sunRadius * 2.2f), sunRadius * 2.2f, Offset(size.width * .5f, horizon))
                        drawCircle(ink.copy(alpha = .72f), sunRadius, Offset(size.width * .5f, horizon))
                        val ridge = Path().apply { moveTo(0f, horizon + size.height * .08f); lineTo(size.width * .22f, horizon - size.height * .06f); lineTo(size.width * .4f, horizon + size.height * .04f); lineTo(size.width * .65f, horizon - size.height * .1f); lineTo(size.width, horizon + size.height * .06f) }
                        drawPath(ridge, ink.copy(alpha = .48f), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
                        drawLine(ink.copy(alpha = .24f), Offset(0f, horizon + size.height * .12f), Offset(size.width, horizon + size.height * .12f), 1.dp.toPx())
                    }
                    Column(Modifier.align(Alignment.TopCenter).padding(top = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .9f, faceHeight.value * .5f / fs).sp,
                            lineHeight = (textSizeVal * .95f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                }
                44 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .48f / fs).sp,
                        lineHeight = (textSizeVal * 1.02f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    Canvas(Modifier.fillMaxWidth(.9f).height(18.dp).padding(top = 5.dp)) {
                        val count = 30
                        val gap = 2.dp.toPx()
                        val widthPerMark = (size.width - gap * (count - 1)) / count
                        val calendar = Calendar.getInstance().apply { time = now }
                        val progress = (if(config.showSeconds) calendar.get(Calendar.SECOND) else calendar.get(Calendar.MINUTE)) / 60f * count
                        if(widthPerMark > 0f) repeat(count) { mark ->
                            val amount = (progress - mark).coerceIn(0f, 1f)
                            val height = size.height * if(mark % 5 == 0) .82f else .48f
                            val top = size.height - height
                            drawRoundRect(ink.copy(alpha = .14f), Offset(mark * (widthPerMark + gap), top), Size(widthPerMark, height), CornerRadius(widthPerMark / 2))
                            if(amount > 0f) drawRoundRect(ink.copy(alpha = .88f), Offset(mark * (widthPerMark + gap), top + height * (1 - amount)),
                                Size(widthPerMark, height * amount), CornerRadius(widthPerMark / 2))
                        }
                    }
                    if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                        letterSpacing = .8.sp, color = ink.copy(alpha = .66f), maxLines = 1)
                }
                45 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .82f)) {
                        val radius = size.minDimension * .42f
                        drawCircle(ink.copy(alpha = .06f), radius * 1.25f)
                        drawCircle(ink.copy(alpha = .22f), radius, style = Stroke(1.dp.toPx()))
                        drawCircle(ink.copy(alpha = .1f), radius * .78f, style = Stroke(1.dp.toPx()))
                        drawCircle(ink.copy(alpha = .55f), 2.5.dp.toPx(), Offset(center.x, center.y - radius))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .86f, faceWidth.value * .53f / fs).sp,
                            lineHeight = (textSizeVal * .94f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                }
                46 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val dateCardWidth = minOf(42.dp, faceWidth * .23f)
                    val timeColumnWidth = (faceWidth.value - dateCardWidth.value - 27f).coerceAtLeast(36f)
                    Column(Modifier.width(dateCardWidth).clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = .1f)).padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()), fontFamily = font, fontSize = (8f / fs).sp,
                            letterSpacing = .6.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                        Text(SimpleDateFormat("d", Locale.getDefault()).format(now), fontFamily = font, fontSize = (20f / fs).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault()), fontFamily = font, fontSize = (8f / fs).sp,
                            color = ink.copy(alpha = .68f), maxLines = 1)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight(.54f).background(ink.copy(alpha = .28f)))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .9f, clockTextFitSizeSp(timeColumnWidth, fullTime, fs)).sp,
                            lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .68f), maxLines = 1)
                    }
                }
                47 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .88f)) {
                        val radius = size.minDimension * .34f
                        val stroke = 2.dp.toPx()
                        val bounds = Size(radius * 2, radius * 2)
                        val topLeft = Offset(center.x - radius, center.y - radius)
                        drawArc(ink.copy(alpha = .12f), 0f, 360f, false, topLeft, bounds, style = Stroke(stroke))
                        val calendar = Calendar.getInstance().apply { time = now }
                        drawArc(ink.copy(alpha = .48f), -90f, (calendar.get(Calendar.HOUR_OF_DAY) % 12 + calendar.get(Calendar.MINUTE) / 60f) * 30f,
                            false, topLeft, bounds, style = Stroke(stroke, cap = StrokeCap.Round))
                        val inner = radius * .73f
                        val innerTopLeft = Offset(center.x - inner, center.y - inner)
                        val innerBounds = Size(inner * 2, inner * 2)
                        drawArc(ink.copy(alpha = .16f), 0f, 360f, false, innerTopLeft, innerBounds, style = Stroke(stroke))
                        drawArc(Brush.sweepGradient(listOf(ink.copy(alpha = .2f), ink, ink.copy(alpha = .2f))), -90f,
                            calendar.get(Calendar.MINUTE) * 6f, false, innerTopLeft, innerBounds,
                            style = Stroke(stroke * 1.3f, cap = StrokeCap.Round))
                        if(config.showSeconds) {
                            val angle = calendar.get(Calendar.SECOND) * PI / 30 - PI / 2
                            drawCircle(ink, 2.dp.toPx(), Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .58f, faceWidth.value * .34f / fs).sp,
                            lineHeight = (textSizeVal * .65f).sp, style = tightStyle, fontFamily = font, fontWeight = FontWeight.Medium,
                            maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now),
                            fontFamily = font, fontSize = (detailFontSp * .72f).coerceIn(7f, 11f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                }
                48 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = clockAlignment(config.alignment)) {
                    if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                        letterSpacing = 1.2.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                    Text(fullTime, fontSize = minOf(textSizeVal * .94f, faceHeight.value * .48f / fs).sp,
                        lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font, fontWeight = weight,
                        maxLines = 1, softWrap = false)
                    Canvas(Modifier.fillMaxWidth(.88f).height(minOf(18.dp, faceHeight * .2f))) {
                        val y = size.height * .55f
                        drawLine(ink.copy(alpha = .18f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        drawArc(Brush.horizontalGradient(listOf(ink.copy(alpha = .12f), ink.copy(alpha = .78f), ink.copy(alpha = .12f))),
                            198f, 144f, false, Offset(size.width * .31f, y - size.height * .68f),
                            Size(size.width * .38f, size.height * 1.36f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                        drawCircle(ink, 2.dp.toPx(), Offset(size.width * .5f, y))
                    }
                }
                49 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .88f)) {
                        val radius = size.minDimension * .4f
                        val bounds = Size(radius * 2, radius * 2)
                        val topLeft = Offset(center.x - radius, center.y - radius)
                        drawCircle(ink.copy(alpha = .13f), radius, style = Stroke(1.2.dp.toPx()))
                        val calendar = Calendar.getInstance().apply { time = now }
                        val hourAngle = (calendar.get(Calendar.HOUR_OF_DAY) % 12 + calendar.get(Calendar.MINUTE) / 60f) * 30f - 90f
                        val minuteAngle = calendar.get(Calendar.MINUTE) * 6f - 90f
                        fun point(degrees: Float, length: Float) = center + Offset(cos(degrees * PI / 180).toFloat(), sin(degrees * PI / 180).toFloat()) * length
                        drawLine(ink.copy(alpha = .78f), center, point(hourAngle, radius * .46f), 2.2.dp.toPx(), StrokeCap.Round)
                        drawLine(ink, center, point(minuteAngle, radius * .78f), 1.4.dp.toPx(), StrokeCap.Round)
                        if(config.showSeconds) drawCircle(ink.copy(alpha = .68f), 1.8.dp.toPx(), point(calendar.get(Calendar.SECOND) * 6f - 90f, radius * .9f))
                        drawCircle(ink, 2.5.dp.toPx(), center)
                        drawArc(ink.copy(alpha = .14f), -90f, 360f, false, topLeft, bounds, style = Stroke(1.dp.toPx()))
                    }
                    Text(fullTime, fontSize = minOf(textSizeVal * .55f, faceWidth.value * .34f / fs).sp,
                        lineHeight = (textSizeVal * .62f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                }
                50 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .9f)) {
                        val radius = size.minDimension * .4f
                        val calendar = Calendar.getInstance().apply { time = now }
                        val dayProgress = (calendar.get(Calendar.DAY_OF_MONTH) - 1) / calendar.getActualMaximum(Calendar.DAY_OF_MONTH).toFloat()
                        repeat(2) { ring ->
                            val r = radius * (1f - ring * .22f)
                            val bounds = Size(r * 2, r * 2)
                            val topLeft = Offset(center.x - r, center.y - r)
                            drawArc(ink.copy(alpha = .12f), -90f, 360f, false, topLeft, bounds, style = Stroke(1.3.dp.toPx()))
                            drawArc(ink.copy(alpha = if(ring == 0) .56f else .3f), -90f,
                                if(ring == 0) dayProgress * 360f else calendar.get(Calendar.HOUR_OF_DAY) / 24f * 360f,
                                false, topLeft, bounds, style = Stroke(if(ring == 0) 2.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .72f, faceWidth.value * .42f / fs).sp,
                            lineHeight = (textSizeVal * .78f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = weight, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now),
                            fontFamily = font, fontSize = (detailFontSp * .72f).coerceIn(7f, 11f).sp, color = ink.copy(alpha = .72f), maxLines = 1)
                    }
                }
                51 -> Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val digits = if(config.showSeconds) listOf(hours, minutes, seconds) else listOf(hours, minutes)
                    digits.forEachIndexed { index, value ->
                        Surface(Modifier.weight(1f).fillMaxHeight(.62f), shape = RoundedCornerShape(10.dp),
                            color = ink.copy(alpha = if(index == 1) .13f else .07f), border = BorderStroke(1.dp, ink.copy(alpha = .12f))) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(value, fontSize = minOf(textSizeVal * .76f, faceWidth.value * .18f / fs).sp,
                                    lineHeight = (textSizeVal * .8f).sp, style = tightStyle, fontFamily = font,
                                    fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (8f / fs).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
                52 -> if(faceWidth > faceHeight * 1.45f) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.width(3.dp).fillMaxHeight(.54f).background(ink.copy(alpha = .72f), RoundedCornerShape(3.dp)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                                letterSpacing = .9.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                            Text(fullTime, fontSize = minOf(textSizeVal, (faceWidth.value - 40f) / charFactor).sp,
                                lineHeight = (textSizeVal * 1.05f).sp, style = tightStyle, fontFamily = font,
                                fontWeight = weight, maxLines = 1, softWrap = false)
                        }
                        Canvas(Modifier.width(minOf(48.dp, faceHeight * .54f)).height(faceHeight * .5f)) {
                            val radius = minOf(size.width * .42f, size.height * .72f)
                            val centerY = size.height * .76f
                            drawArc(ink.copy(alpha = .16f), 180f, 180f, false, Offset(center.x - radius, centerY - radius),
                                Size(radius * 2, radius * 2), style = Stroke(1.4.dp.toPx()))
                            drawArc(Brush.horizontalGradient(listOf(ink.copy(alpha = .22f), ink.copy(alpha = .84f))), 180f,
                                Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY) / 23f * 180f, false,
                                Offset(center.x - radius, centerY - radius), Size(radius * 2, radius * 2),
                                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                } else Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .44f / fs).sp,
                        lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    Canvas(Modifier.fillMaxWidth(.75f).height(minOf(14.dp, faceHeight * .18f))) {
                        val y = size.height * .65f
                        drawLine(ink.copy(alpha = .18f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        drawArc(ink.copy(alpha = .7f), 200f, 140f, false, Offset(size.width * .34f, -size.height * .2f),
                            Size(size.width * .32f, size.height * 1.4f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
                53 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal * .94f, faceHeight.value * .46f / fs).sp,
                        lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    Canvas(Modifier.fillMaxWidth(.92f).height(minOf(20.dp, faceHeight * .22f)).padding(top = 4.dp)) {
                        val points = 32
                        val progress = Calendar.getInstance().apply { time = now }.get(Calendar.SECOND) / 60f
                        val path = Path().apply {
                            for(point in 0..points) {
                                val x = size.width * point / points
                                val phase = point / points.toFloat() * 4f * PI
                                val envelope = .25f + .75f * ((point / points.toFloat()) / progress.coerceAtLeast(.08f)).coerceIn(0f, 1f)
                                val y = size.height * (.5f + .28f * sin(phase).toFloat() * envelope)
                                if(point == 0) moveTo(x, y) else lineTo(x, y)
                            }
                        }
                        drawPath(path, ink.copy(alpha = .8f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
                54 -> Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Canvas(Modifier.width(minOf(18.dp, faceWidth * .12f)).fillMaxHeight(.68f)) {
                        val calendar = Calendar.getInstance().apply { time = now }
                        repeat(9) { step ->
                            val y = size.height * step / 8f
                            val length = if(step % 2 == 0) size.width * .9f else size.width * .52f
                            val active = step <= calendar.get(Calendar.MINUTE) / 7
                            drawLine(ink.copy(alpha = if(active) .78f else .2f), Offset(size.width - length, y), Offset(size.width, y),
                                if(step % 2 == 0) 1.6.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                        Text(fullTime, fontSize = minOf(textSizeVal, (faceWidth.value - 38f) / charFactor).sp,
                            lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font, fontWeight = weight,
                            maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                }
                55 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .86f)) {
                        val calendar = Calendar.getInstance().apply { time = now }
                        val radius = size.minDimension * .39f
                        val bounds = Size(radius * 2, radius * 2)
                        val topLeft = Offset(center.x - radius, center.y - radius)
                        val totalDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                        drawCircle(ink.copy(alpha = .12f), radius, style = Stroke(1.2.dp.toPx()))
                        drawArc(ink.copy(alpha = .72f), -90f, calendar.get(Calendar.DAY_OF_MONTH) / totalDays.toFloat() * 360f,
                            false, topLeft, bounds, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                        repeat(12) { tick ->
                            val angle = tick * PI / 6 - PI / 2
                            val point = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                            drawCircle(ink.copy(alpha = if(tick % 3 == 0) .55f else .22f), if(tick % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx(), point)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .65f, faceWidth.value * .4f / fs).sp,
                            lineHeight = (textSizeVal * .72f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = weight, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(SimpleDateFormat("d MMM", Locale.getDefault()).format(now),
                            fontFamily = font, fontSize = (detailFontSp * .72f).coerceIn(7f, 11f).sp, color = ink.copy(alpha = .74f), maxLines = 1)
                    }
                }
                56 -> if(faceWidth > faceHeight * 1.5f) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(fullTime, Modifier.weight(1.2f), fontSize = minOf(textSizeVal, (faceWidth.value - 92f) / charFactor).sp,
                            lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = weight, maxLines = 1, softWrap = false)
                        Box(Modifier.width(1.dp).fillMaxHeight(.5f).background(ink.copy(alpha = .25f)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if(config.showDate) Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                                fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, letterSpacing = .8.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                            Text(SimpleDateFormat("d MMM", Locale.getDefault()).format(now), fontFamily = font, fontSize = (detailFontSp * .9f).coerceAtLeast(8f).sp,
                                color = ink.copy(alpha = .82f), maxLines = 1)
                        }
                    }
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .46f / fs).sp,
                        lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
                57 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .92f)) {
                        val radius = size.minDimension * .39f
                        val calendar = Calendar.getInstance().apply { time = now }
                        repeat(24) { tick ->
                            val angle = tick * 2 * PI / 24 - PI / 2
                            val inner = radius * if(tick % 6 == 0) .82f else .9f
                            val outer = radius
                            val start = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * inner
                            val end = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * outer
                            drawLine(ink.copy(alpha = if(tick <= calendar.get(Calendar.HOUR_OF_DAY)) .72f else .19f), start, end,
                                if(tick % 6 == 0) 1.8.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                        }
                        val angle = (calendar.get(Calendar.HOUR_OF_DAY) + calendar.get(Calendar.MINUTE) / 60.0) * PI / 12 - PI / 2
                        drawLine(ink, center, center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius * .62f, 2.dp.toPx(), StrokeCap.Round)
                        drawCircle(ink, 2.dp.toPx(), center)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(fullTime, fontSize = minOf(textSizeVal * .57f, faceWidth.value * .34f / fs).sp,
                            lineHeight = (textSizeVal * .64f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = (detailFontSp * .68f).coerceIn(7f, 10f).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                    }
                }
            }
        }
        when {
            st == 0 -> ReferenceClockBody(now, battery, config, weather, place, stale)
            st == 10 -> Box(Modifier.fillMaxSize().padding(2.dp), contentAlignment = Alignment.Center) {
                val orbitSide = minOf(faceWidth, faceHeight) * .86f
                Canvas(Modifier.size(orbitSide)) {
                    val radius = (size.minDimension * .43f).coerceAtLeast(4f)
                    val strokePx = 2.dp.toPx()
                    drawCircle(ink.copy(alpha = .12f), radius, style = Stroke(strokePx))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(ink.copy(alpha = .65f), -90f, minute * 6f, false,
                        topLeft = center - Offset(radius, radius), size = Size(radius * 2, radius * 2),
                        style = Stroke(strokePx, cap = StrokeCap.Round))
                    val angle = minute * PI / 30 - PI / 2
                    drawCircle(ink, 3.dp.toPx(), center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius)
                }
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .55f / fs).sp,
                    lineHeight = (textSizeVal * 1.05f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 2 -> Box(Modifier.fillMaxSize().padding(2.dp), contentAlignment = Alignment.Center) {
                val dialSide = minOf(faceWidth, faceHeight) * config.scale.coerceIn(.65f, 1f)
                Canvas(Modifier.size(dialSide)) {
                    val r = (size.minDimension * .44f).coerceAtLeast(4f); val c = center
                    drawCircle(ink.copy(alpha = .15f), r, c, style = Stroke(2.dp.toPx()))
                    repeat(12) { n ->
                        val angle = n * PI / 6 - PI / 2
                        fun point(radius: Float) = c + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                        drawLine(ink.copy(alpha = .65f), point(r * .86f), point(r), 2.dp.toPx(), StrokeCap.Round)
                    }
                    val calendar = Calendar.getInstance().apply { time = now }
                    fun hand(angle: Double, length: Float, stroke: Float) {
                        drawLine(ink, c, c + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * length, stroke, StrokeCap.Round)
                    }
                    hand((calendar.get(Calendar.HOUR) + calendar.get(Calendar.MINUTE) / 60.0) * PI / 6 - PI / 2, r * .50f, 3.dp.toPx())
                    hand(calendar.get(Calendar.MINUTE) * PI / 30 - PI / 2, r * .74f, 2.dp.toPx())
                    if(config.showSeconds) hand(calendar.get(Calendar.SECOND) * PI / 30 - PI / 2, r * .82f, 1.dp.toPx())
                    drawCircle(ink, 3.dp.toPx(), c)
                }
            }
            st == 3 && !compact -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                val splitScale = config.scale.coerceIn(0.65f, 1.35f)
                val splitHourSp = minOf(faceWidth.value * .28f * splitScale, availH * .82f).coerceAtLeast(8f) / fs
                val splitMinSp = minOf(faceWidth.value * .22f * splitScale, availH * .64f).coerceAtLeast(8f) / fs
                Text(hours, fontSize = splitHourSp.sp, lineHeight = (splitHourSp * 1.04f).sp, style = tightStyle, fontWeight = weight, fontFamily = font, maxLines = 1, softWrap = false)
                Column(verticalArrangement = Arrangement.Center) {
                    Text(minutes + if(config.showSeconds) "" else suffix, fontSize = splitMinSp.sp, lineHeight = (splitMinSp * 1.04f).sp, style = tightStyle, fontWeight = weight, fontFamily = font, maxLines = 1, softWrap = false)
                    if(config.showSeconds) Text(seconds + suffix, fontSize = (splitMinSp * .52f).sp,
                        lineHeight = (splitMinSp * .56f).sp, style = tightStyle, fontWeight = weight,
                        fontFamily = font, maxLines = 1, softWrap = false)
                }
            }
            st == 7 -> Row(Modifier.fillMaxSize().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val timeTiles = clockTimeGroups(hours, minutes, seconds, config.showSeconds).toMutableList().also {
                    if(!config.showSeconds && suffix.isNotBlank()) it[1] += suffix
                }
                val tileSp = (minOf(faceWidth.value * if(config.showSeconds) .16f else .21f, availH * .56f) * config.scale.coerceIn(0.65f, 1.35f) / fs).coerceIn(8f, (availH * .76f / fs).coerceAtLeast(8f))
                timeTiles.forEach { value ->
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .07f)), contentAlignment = Alignment.Center) {
                        HorizontalDivider(color = Color.Black.copy(alpha = .4f))
                        Text(value, fontSize = tileSp.sp, lineHeight = (tileSp * 1.04f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    }
                }
                if(config.showSeconds && suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (9f / fs).sp, fontWeight = weight, maxLines = 1)
            }
            st == 11 && !compact && config.showDate -> Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = (textSizeVal * .78f).sp, lineHeight = (textSizeVal * .82f).sp,
                        style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    Text(date, fontSize = detailFontSp.sp, lineHeight = (detailFontSp * 1.1f).sp,
                        fontFamily = font, color = ink.copy(alpha = .8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val day = SimpleDateFormat("d", Locale.getDefault()).format(now)
                val month = SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
                Surface(shape = RoundedCornerShape(14.dp), color = ink.copy(alpha = .10f), contentColor = ink) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day, fontSize = (minOf(faceHeight.value * .34f, 26f) / fs).sp,
                            lineHeight = (minOf(faceHeight.value * .36f, 28f) / fs).sp,
                            fontFamily = font, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(month, fontFamily = font, fontSize = (9f / fs).sp, lineHeight = (11f / fs).sp, letterSpacing = 1.sp, maxLines = 1)
                    }
                }
            }
            st == 12 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(3.dp).fillMaxHeight(.66f).background(ink.copy(alpha = .75f), RoundedCornerShape(3.dp)))
                val railTextSize = minOf(textSizeVal, (faceWidth.value - 30f) / charFactor).coerceAtLeast(8f)
                Text(fullTime, Modifier.weight(1f), fontSize = railTextSize.sp, lineHeight = (railTextSize * 1.05f).sp,
                    style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 13 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if(config.showDate) {
                    val calendar = Calendar.getInstance().apply { time = now }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (9f / fs).sp, lineHeight = (11f / fs).sp, letterSpacing = 1.sp, maxLines = 1)
                        Text(calendar.get(Calendar.DAY_OF_MONTH).toString(),
                            fontFamily = font, fontSize = (minOf(faceHeight.value * .37f, 28f) / fs).sp,
                            lineHeight = (minOf(faceHeight.value * .39f, 30f) / fs).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight(.52f).background(ink.copy(alpha = .32f)))
                }
                val daymarkSp = minOf(textSizeVal, (faceWidth.value - if(config.showDate) 70f else 20f) / charFactor).coerceAtLeast(8f)
                Text(fullTime, Modifier.weight(1f), fontSize = daymarkSp.sp, lineHeight = (daymarkSp * 1.05f).sp,
                    style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 14 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth(.82f).fillMaxHeight(.72f).align(Alignment.TopCenter)) {
                    val radius = minOf(size.width * .43f, size.height * .66f)
                    val centerY = size.height * .82f
                    val bounds = Size(radius * 2, radius * 2)
                    val topLeft = Offset(center.x - radius, centerY - radius)
                    drawArc(ink.copy(alpha = .18f), 200f, 140f, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(ink.copy(alpha = .82f), 200f, minute / 59f * 140f, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    repeat(7) { index ->
                        val angle = (200 + index * (140.0 / 6)) * PI / 180
                        val inner = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius - 4.dp.toPx())
                        val outer = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius + 2.dp.toPx())
                        drawLine(ink.copy(alpha = .55f), inner, outer, 1.4.dp.toPx(), StrokeCap.Round)
                    }
                }
                Text(fullTime, Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp), fontSize = (minOf(faceHeight.value * .42f, textSizeVal) / fs).sp,
                    lineHeight = (textSizeVal * 1.05f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 15 -> Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val sidecarSp = minOf(textSizeVal, (faceWidth.value - if(config.showDate) 66f else 20f) / charFactor).coerceAtLeast(8f)
                Text(fullTime, Modifier.weight(if(config.showDate) 1.2f else 1f), fontSize = sidecarSp.sp, lineHeight = (sidecarSp * 1.05f).sp,
                    style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                if(config.showDate) {
                    Box(Modifier.width(2.dp).fillMaxHeight(.54f).background(ink.copy(alpha = .65f), RoundedCornerShape(2.dp)))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (9f / fs).sp, lineHeight = (11f / fs).sp, letterSpacing = 1.sp, maxLines = 1)
                        Text(SimpleDateFormat("MMM d", Locale.getDefault()).format(now), fontFamily = font, fontSize = detailFontSp.sp,
                            lineHeight = (detailFontSp * 1.1f).sp, color = ink.copy(alpha = .78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            st == 16 -> Row(Modifier.fillMaxSize().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val digitGroups = clockDigitGroups(hours, minutes, seconds, config.showSeconds)
                val tileValues = digitGroups.joinToString("").map { it.toString() }
                val colonPositions = buildSet { var position = 0; digitGroups.dropLast(1).forEach { position += it.length; add(position) } }
                val tileSp = (minOf(faceWidth.value * if(config.showSeconds) .12f else .19f, availH * .45f) * config.scale.coerceIn(0.65f, 1.35f) / fs).coerceAtLeast(8f)
                tileValues.forEachIndexed { index, value ->
                    if(index in colonPositions) Text(":", fontFamily = font, fontSize = (tileSp * .66f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Box(Modifier.weight(1f).fillMaxHeight(.78f).clip(RoundedCornerShape(7.dp))
                        .background(ink.copy(alpha = if(index in 2..3) .13f else .07f)), contentAlignment = Alignment.Center) {
                        Text(value, fontSize = tileSp.sp, lineHeight = (tileSp * 1.04f).sp, style = tightStyle,
                            fontFamily = font, fontWeight = weight, maxLines = 1)
                    }
                }
                if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (9f / fs).sp, fontWeight = weight, maxLines = 1)
            }
            st == 17 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .88f)) {
                    val radius = size.minDimension * .32f
                    drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .16f), ink.copy(alpha = .04f), Color.Transparent), center, radius * 1.55f), radius * 1.55f, center)
                    drawCircle(ink.copy(alpha = .22f), radius, center, style = Stroke(1.dp.toPx()))
                    drawCircle(ink.copy(alpha = .12f), radius * .72f, center, style = Stroke(1.dp.toPx()))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    val angle = minute * PI / 30 - PI / 2
                    drawCircle(ink, 3.dp.toPx(), center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius)
                }
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .48f / fs).sp,
                    lineHeight = (textSizeVal * 1.05f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 18 -> Box(Modifier.fillMaxSize().padding(4.dp)) {
                Canvas(Modifier.fillMaxWidth(.88f).fillMaxHeight(.68f).align(Alignment.TopCenter)) {
                    val radius = minOf(size.width * .45f, size.height * .90f).coerceAtLeast(4f)
                    val centerY = size.height * .94f
                    val topLeft = Offset(center.x - radius, centerY - radius)
                    val bounds = Size(radius * 2, radius * 2)
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(ink.copy(alpha = .16f), 195f, 150f, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(ink.copy(alpha = .86f), 195f, 150f * minute / 59f, false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    val angle = (195 + 150.0 * minute / 59.0) * PI / 180
                    drawCircle(ink, 3.dp.toPx(), Offset(center.x + cos(angle).toFloat() * radius, centerY + sin(angle).toFloat() * radius))
                }
                Column(Modifier.align(Alignment.Center).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .44f / fs).sp, lineHeight = (textSizeVal * 1.04f).sp,
                        style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .75f), maxLines = 1)
                }
            }
            st == 19 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font,
                    fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, letterSpacing = 1.2.sp, color = ink.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val monoSp = (minOf(faceWidth.value * if(config.showSeconds) .14f else .24f, faceHeight.value * .48f, 48f) * config.scale.coerceIn(0.65f, 1.35f) / fs).coerceAtLeast(8f)
                    Text(hours, fontFamily = font, fontSize = monoSp.sp, lineHeight = (monoSp * 1.05f).sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    Text(":", fontFamily = font, fontSize = (monoSp * .78f).sp, color = ink.copy(alpha = .55f), maxLines = 1)
                    Text(minuteDisplay, fontFamily = font, fontSize = monoSp.sp, lineHeight = (monoSp * 1.05f).sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                }
                if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (9f / fs).sp, color = ink.copy(alpha = .72f))
            }
            st == 20 -> Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val calendar = Calendar.getInstance().apply { time = now }
                if(config.showDate) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (9f / fs).sp, letterSpacing = 1.sp, maxLines = 1)
                        Text(calendar.get(Calendar.DAY_OF_MONTH).toString(), fontFamily = font, fontSize = (minOf(faceHeight.value * .42f, 32f) / fs).sp,
                            lineHeight = (minOf(faceHeight.value * .44f, 34f) / fs).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (9f / fs).sp, letterSpacing = .8.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight(.55f).background(ink.copy(alpha = .32f)))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal * .86f, (faceWidth.value - 70f) / fullTime.length * 1.55f).coerceAtLeast(8f).sp,
                        lineHeight = (textSizeVal * .90f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .76f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            st == 21 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .50f / fs).sp, lineHeight = (textSizeVal * 1.05f).sp,
                    style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .75f), maxLines = 1)
                Canvas(Modifier.fillMaxWidth(.82f).padding(top = 7.dp).height(9.dp)) {
                    val radius = CornerRadius(size.height / 2)
                    drawRoundRect(ink.copy(alpha = .16f), cornerRadius = radius)
                    val progress = (Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE) + 1) / 60f
                    val width = size.width * progress
                    drawRoundRect(ink.copy(alpha = .82f), size = Size(width, size.height), cornerRadius = radius)
                    drawCircle(ink, size.height * .72f, Offset(width.coerceInOrCenter(size.height / 2, size.width - size.height / 2), size.height / 2))
                }
            }
            st == 22 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                val labels = listOf("M", "T", "W", "T", "F", "S", "S")
                val today = (Calendar.getInstance().apply { time = now }.get(Calendar.DAY_OF_WEEK) + 5) % 7
                if(config.showDate) {
                    Row(Modifier.fillMaxWidth(.82f), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        labels.forEachIndexed { index, label ->
                            Box(Modifier.size(if(index == today) 20.dp else 16.dp).clip(CircleShape)
                                .background(if(index == today) ink.copy(alpha = .22f) else Color.Transparent), contentAlignment = Alignment.Center) {
                                Text(label, fontFamily = font, fontSize = (8f / fs).sp, color = if(index == today) ink else ink.copy(alpha = .55f), maxLines = 1)
                            }
                        }
                    }
                }
                Text(fullTime, Modifier.padding(top = 5.dp), fontSize = minOf(textSizeVal, faceHeight.value * .46f / fs).sp,
                    lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .75f), maxLines = 1)
            }
            st == 23 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val step = 14.dp.toPx()
                    var x = step
                    while(x < size.width) { drawLine(ink.copy(alpha = .045f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx()); x += step }
                    var y = step
                    while(y < size.height) { drawLine(ink.copy(alpha = .045f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .50f / fs).sp, lineHeight = (textSizeVal * 1.04f).sp,
                        style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .75f), maxLines = 1)
                }
            }
            st == 24 -> Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val timeTiles = clockTimeGroups(hours, minutes, seconds, config.showSeconds).toMutableList().also {
                    if(!config.showSeconds && suffix.isNotBlank()) it[1] += suffix
                }
                timeTiles.forEach { value ->
                    Surface(Modifier.weight(1f).fillMaxHeight(.7f), shape = RoundedCornerShape(13.dp),
                        color = ink.copy(alpha = .08f), border = BorderStroke(1.dp, ink.copy(alpha = .14f))) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(value, fontSize = minOf(textSizeVal * .72f, (faceWidth.value * (if(config.showSeconds) .17f else .25f)) / fs).sp,
                                lineHeight = (textSizeVal * .78f).sp, style = tightStyle, fontFamily = font,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
                if(config.showSeconds && suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (8f / fs).sp, maxLines = 1)
            }
            st == 25 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val grid = 12.dp.toPx()
                    var x = grid
                    while (x < size.width) { drawLine(ink.copy(alpha = .055f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx()); x += grid }
                    var y = grid
                    while (y < size.height) { drawLine(ink.copy(alpha = .055f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += grid }
                    val corner = minOf(size.width, size.height) * .10f
                    drawLine(ink.copy(alpha = .6f), Offset(0f, corner), Offset(0f, 0f), 1.dp.toPx())
                    drawLine(ink.copy(alpha = .6f), Offset(0f, 0f), Offset(corner, 0f), 1.dp.toPx())
                    drawLine(ink.copy(alpha = .6f), Offset(size.width - corner, size.height), Offset(size.width, size.height), 1.dp.toPx())
                    drawLine(ink.copy(alpha = .6f), Offset(size.width, size.height - corner), Offset(size.width, size.height), 1.dp.toPx())
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font,
                        fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, letterSpacing = 1.1.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                    Text(fullTime, Modifier.padding(vertical = 3.dp), fontSize = minOf(textSizeVal * .88f, faceHeight.value * .48f / fs).sp,
                        lineHeight = (textSizeVal * .95f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    Text(uiString(R.string.local_01), fontFamily = font, fontSize = (8f / fs).sp,
                        letterSpacing = 1.2.sp, color = ink.copy(alpha = .6f), maxLines = 1)
                }
            }
            st == 26 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth(.78f).fillMaxHeight(.8f).align(Alignment.TopCenter)) {
                    val radius = minOf(size.width * .42f, size.height * .68f).coerceAtLeast(5.dp.toPx())
                    val centerY = size.height * .78f
                    val arc = Size(radius * 2f, radius * 2f)
                    val origin = Offset(center.x - radius, centerY - radius)
                    drawArc(ink.copy(alpha = .14f), 180f, 180f, false, origin, arc,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(Brush.horizontalGradient(listOf(ink.copy(alpha = .34f), ink)), 180f, 180f * minute / 59f,
                        false, origin, arc, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .2f), Color.Transparent)), radius * .65f,
                        Offset(center.x, centerY))
                    drawCircle(ink.copy(alpha = .76f), radius * .35f, Offset(center.x, centerY))
                }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .46f / fs).sp,
                        lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    if (config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp,
                        color = ink.copy(alpha = .76f), maxLines = 1)
                }
            }
            st == 27 -> Column(Modifier.fillMaxSize().padding(vertical = 1.dp), horizontalAlignment = clockAlignment(config.alignment),
                verticalArrangement = Arrangement.Center) {
                if (config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                    letterSpacing = 1.2.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                Text(hours, fontSize = minOf(textSizeVal * .82f, faceHeight.value * .44f / fs).sp,
                    lineHeight = (textSizeVal * .82f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(Modifier.width(12.dp), color = ink.copy(alpha = .38f))
                    Text(minuteDisplay + suffix, fontSize = minOf(textSizeVal * (if(config.showSeconds) .48f else .62f), (faceHeight.value * (if(config.showSeconds) .22f else .28f)) / fs).sp,
                        lineHeight = (textSizeVal * .66f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    HorizontalDivider(Modifier.width(12.dp), color = ink.copy(alpha = .38f))
                }
            }
            st == 28 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(Modifier.width(18.dp).fillMaxHeight(.76f)) {
                    val x = size.width / 2
                    drawLine(ink.copy(alpha = .25f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx(), StrokeCap.Round)
                    repeat(7) { tick ->
                        val y = size.height * tick / 6f
                        val longTick = tick % 3 == 0
                        drawLine(ink.copy(alpha = if (longTick) .62f else .35f), Offset(if (longTick) 0f else x * .42f, y),
                            Offset(size.width, y), 1.dp.toPx(), StrokeCap.Round)
                    }
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawCircle(ink, 3.dp.toPx(), Offset(x, size.height * minute / 59f))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal * .94f, (faceWidth.value - 32f) / charFactor).sp,
                        lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    if (config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp,
                        color = ink.copy(alpha = .74f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            st == 29 -> Row(Modifier.fillMaxSize().padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal * .94f, (faceWidth.value - 58f) / charFactor).sp,
                        lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = weight, maxLines = 1, softWrap = false)
                    if (config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp,
                        color = ink.copy(alpha = .74f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Canvas(Modifier.size(minOf(42.dp, faceHeight * .58f))) {
                    val radius = size.minDimension * .38f
                    val phase = Calendar.getInstance().apply { time = now }.get(Calendar.DAY_OF_MONTH) / 31f
                    drawCircle(ink.copy(alpha = .13f), radius * 1.25f)
                    drawCircle(ink.copy(alpha = .86f), radius)
                    drawCircle(backgrounds[st].copy(alpha = (1f - config.opacity).coerceIn(0.15f, 1f)), radius * .88f,
                        Offset(center.x + (phase - .5f) * radius * 1.15f, center.y))
                    drawArc(ink.copy(alpha = .24f), -90f, 360f * phase, false,
                        Offset(center.x - radius * 1.25f, center.y - radius * 1.25f), Size(radius * 2.5f, radius * 2.5f),
                        style = Stroke(1.dp.toPx()))
                }
            }
            st == 30 -> Column(Modifier.fillMaxSize().padding(horizontal = 7.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .50f / fs).sp,
                    lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = weight, maxLines = 1, softWrap = false)
                if (config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp,
                    color = ink.copy(alpha = .72f), maxLines = 1)
                Canvas(Modifier.fillMaxWidth(.88f).padding(top = 6.dp).height(18.dp)) {
                    val path = Path()
                    val mid = size.height / 2
                    val amplitude = size.height * .32f
                    repeat(41) { point ->
                        val x = size.width * point / 40f
                        val y = mid + sin(point * PI / 4).toFloat() * amplitude
                        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, ink.copy(alpha = .16f), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    val progress = (minute + 1) / 60f
                    val x = size.width * progress
                    drawLine(ink.copy(alpha = .5f), Offset(0f, mid), Offset(x, mid), 1.dp.toPx(), StrokeCap.Round)
                    drawCircle(ink, 3.dp.toPx(), Offset(x.coerceInOrCenter(3.dp.toPx(), size.width - 3.dp.toPx()), mid))
                }
            }
            st == 31 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                Text(hours, fontSize = minOf(textSizeVal * 1.12f, faceHeight.value * .68f / fs).sp,
                    lineHeight = (textSizeVal * 1.12f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                Box(Modifier.padding(horizontal = 8.dp).width(1.dp).fillMaxHeight(.5f).background(ink.copy(alpha = .36f)))
                Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
                    Text(minuteDisplay + suffix, fontSize = minOf(textSizeVal * (if(config.showSeconds) .36f else .48f), (faceHeight.value * (if(config.showSeconds) .23f else .30f)) / fs).sp,
                        lineHeight = (textSizeVal * .52f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    if (config.showDate && !compact) Text(SimpleDateFormat("MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                        fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp, letterSpacing = .8.sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
            }
            st == 32 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(minOf(faceWidth, faceHeight) * .92f)) {
                    val radius = size.minDimension * .40f
                    drawCircle(ink.copy(alpha = .12f), radius, style = Stroke(1.5.dp.toPx()))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(ink.copy(alpha = .2f), -90f, 360f, false, center - Offset(radius, radius),
                        Size(radius * 2, radius * 2), style = Stroke(1.dp.toPx()))
                    drawArc(ink.copy(alpha = .82f), -90f, minute * 6f, false, center - Offset(radius, radius),
                        Size(radius * 2, radius * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    repeat(8) { tick ->
                        val angle = tick * PI / 4 - PI / 2
                        val point = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                        drawCircle(ink.copy(alpha = if(tick % 2 == 0) .78f else .35f), if(tick % 2 == 0) 2.3.dp.toPx() else 1.4.dp.toPx(), point)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal * .92f, faceHeight.value * .46f / fs).sp,
                        lineHeight = (textSizeVal * .96f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(SimpleDateFormat("MMM d", Locale.getDefault()).format(now),
                        fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                }
            }
            st == 33 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                    letterSpacing = 1.1.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .52f / fs).sp,
                    lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                Canvas(Modifier.fillMaxWidth(.82f).height(12.dp).padding(top = 3.dp)) {
                    val path = Path()
                    for(point in 0..32) {
                        val x = size.width * point / 32f
                        val y = size.height * (.5f + .25f * sin(point * PI / 8).toFloat())
                        if(point == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, ink.copy(alpha = .42f), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            st == 34 -> Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val calendar = Calendar.getInstance().apply { time = now }
                if(config.showDate && !compact) {
                    Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault()), fontFamily = font, fontSize = (8f / fs).sp,
                            letterSpacing = .8.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                        Text(calendar.get(Calendar.DAY_OF_MONTH).toString(), fontFamily = font, fontSize = (minOf(faceHeight.value * .38f, 26f) / fs).sp,
                            lineHeight = (minOf(faceHeight.value * .4f, 28f) / fs).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase(Locale.getDefault()),
                            fontFamily = font, fontSize = (8f / fs).sp, letterSpacing = .5.sp, maxLines = 1)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight(.58f).background(ink.copy(alpha = .24f)))
                }
                Text(fullTime, Modifier.weight(1f), fontSize = minOf(textSizeVal * .92f, (faceWidth.value - 64f) / charFactor).sp,
                    lineHeight = (textSizeVal * .98f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st == 35 -> Row(Modifier.fillMaxSize().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val digitGroups = clockDigitGroups(hours, minutes, seconds, config.showSeconds)
                val digits = digitGroups.joinToString("").map { it.toString() }
                val colonPositions = buildSet { var position = 0; digitGroups.dropLast(1).forEach { position += it.length; add(position) } }
                val digitSize = (minOf(faceHeight.value * .46f, faceWidth.value * if(config.showSeconds) .12f else .16f) * config.scale.coerceIn(0.65f, 1.35f) / fs).coerceAtLeast(8f)
                digits.forEachIndexed { index, digit ->
                    if(index in colonPositions) Text(":", fontFamily = font, fontSize = (digitSize * .65f).sp, color = ink.copy(alpha = .62f), maxLines = 1)
                    Surface(Modifier.weight(1f).fillMaxHeight(.72f), shape = RoundedCornerShape(7.dp),
                        color = ink.copy(alpha = if(index in 2..3) .12f else .06f)) {
                        Box(contentAlignment = Alignment.Center) { Text(digit, fontSize = digitSize.sp, lineHeight = (digitSize * 1.04f).sp,
                            style = tightStyle, fontFamily = font, fontWeight = FontWeight.Medium, maxLines = 1) }
                    }
                }
                if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (9f / fs).sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            st == 36 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth(.82f).fillMaxHeight(.74f).align(Alignment.TopCenter)) {
                    val radius = minOf(size.width * .44f, size.height * .72f)
                    val centerY = size.height * .78f
                    val bounds = Size(radius * 2, radius * 2)
                    val topLeft = Offset(center.x - radius, centerY - radius)
                    val hour = Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY)
                    drawArc(ink.copy(alpha = .2f), 180f, 180f, false, topLeft, bounds,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(Brush.horizontalGradient(listOf(ink.copy(alpha = .25f), ink)), 180f, hour / 23f * 180f,
                        false, topLeft, bounds, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    val angle = (180 + hour / 23.0 * 180) * PI / 180
                    drawCircle(ink, 3.dp.toPx(), Offset(center.x + cos(angle).toFloat() * radius, centerY + sin(angle).toFloat() * radius))
                }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .46f / fs).sp, lineHeight = (textSizeVal * 1.03f).sp,
                        style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                }
            }
            st == 37 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                if(config.showDate && !compact) Text(date.uppercase(Locale.getDefault()), fontFamily = font, fontSize = (detailFontSp * .75f).coerceAtLeast(7f).sp,
                    letterSpacing = 1.2.sp, color = ink.copy(alpha = .68f), maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(hours, fontSize = minOf(textSizeVal * .85f, faceHeight.value * .48f / fs).sp,
                        lineHeight = (textSizeVal * .88f).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                    Text(":", Modifier.padding(horizontal = 2.dp), fontFamily = font, fontSize = (textSizeVal * .58f).sp, color = ink.copy(alpha = .55f), maxLines = 1)
                    Text(minutes, fontSize = minOf(textSizeVal * if(config.showSeconds) .55f else .65f, faceHeight.value * .38f / fs).sp,
                        lineHeight = (textSizeVal * (if(config.showSeconds) .58f else .68f)).sp, style = tightStyle, fontFamily = font,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    if(config.showSeconds) {
                        Text(":", Modifier.padding(horizontal = 1.dp), fontFamily = font, fontSize = (textSizeVal * .42f).sp, color = ink.copy(alpha = .55f), maxLines = 1)
                        Text(seconds, fontSize = minOf(textSizeVal * .48f, faceHeight.value * .30f / fs).sp,
                            lineHeight = (textSizeVal * .50f).sp, style = tightStyle, fontFamily = font,
                            fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    }
                    if(suffix.isNotBlank()) Text(suffix.trim(), fontFamily = font, fontSize = (8f / fs).sp, color = ink.copy(alpha = .7f), maxLines = 1)
                }
            }
            st == 38 -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = clockAlignment(config.alignment)) {
                Text(fullTime, fontSize = minOf(textSizeVal, faceHeight.value * .48f / fs).sp,
                    lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .72f), maxLines = 1)
                Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(22.dp)) {
                    val horizon = size.height * .78f
                    val sunX = size.width * .68f
                    val sunR = size.height * .44f
                    drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .8f), ink.copy(alpha = .38f)), Offset(sunX, horizon), sunR * 2), sunR, Offset(sunX, horizon))
                    drawLine(ink.copy(alpha = .44f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
                    repeat(3) { line -> drawLine(ink.copy(alpha = .18f), Offset(size.width * .18f, horizon + (line + 1) * 3.dp.toPx()),
                        Offset(size.width * .82f, horizon + (line + 1) * 3.dp.toPx()), 1.dp.toPx()) }
                }
            }
            st == 39 -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Canvas(Modifier.width(15.dp).fillMaxHeight(.72f)) {
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    repeat(9) { mark ->
                        val y = size.height * mark / 8f
                        val active = mark <= minute / 7
                        val half = if(mark % 2 == 0) size.width * .48f else size.width * .27f
                        drawLine(ink.copy(alpha = if(active) .78f else .28f), Offset(size.width - half, y), Offset(size.width, y),
                            if(mark % 2 == 0) 1.6.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                    Text(fullTime, fontSize = minOf(textSizeVal, (faceWidth.value - 36f) / charFactor).sp,
                        lineHeight = (textSizeVal * 1.04f).sp, style = tightStyle, fontFamily = font, fontWeight = weight, maxLines = 1, softWrap = false)
                    if(config.showDate && !compact) Text(date, fontFamily = font, fontSize = detailFontSp.sp, color = ink.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            st == 6 -> Box(Modifier.fillMaxSize().padding(2.dp), contentAlignment = Alignment.Center) {
                val ringSide = minOf(faceWidth, faceHeight)
                val ringSp = (minOf(ringSide.value * .25f, faceWidth.value / (fullTime.length * .72f)) * config.scale.coerceIn(0.65f, 1.35f) / fs).coerceIn(8f, (ringSide.value * .34f / fs).coerceAtLeast(8f))
                Canvas(Modifier.size(ringSide)) {
                    val strokePx = 3.dp.toPx()
                    val radius = ((size.minDimension - strokePx * 2f) * .45f).coerceAtLeast(4f)
                    drawCircle(ink.copy(alpha = .12f), radius, style = Stroke(strokePx))
                    val minute = Calendar.getInstance().apply { time = now }.get(Calendar.MINUTE)
                    drawArc(ink.copy(alpha = .65f), -90f, minute * 6f, false, topLeft = center - Offset(radius, radius), size = Size(radius * 2, radius * 2), style = Stroke(strokePx, cap = StrokeCap.Round))
                }
                Text(fullTime, fontSize = ringSp.sp, lineHeight = (ringSp * 1.04f).sp, style = tightStyle, fontFamily=font, fontWeight = weight, maxLines = 1, softWrap = false)
            }
            st in 40..57 -> AdditionalClockStyle()
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = clockAlignment(config.alignment)) {
                if(!compact && st == 1) Text(uiString(R.string.local_time), fontFamily = font, fontSize = (detailFontSp * .82f).coerceAtLeast(8f).sp, lineHeight = (detailFontSp * .95f).coerceAtLeast(10f).sp, letterSpacing = 1.sp, maxLines = 1)
                val copperFactor = if (st == 9) 0.88f else 1f
                val effectiveSp = (textSizeVal * copperFactor).coerceAtLeast(8f)
                Text(fullTime, fontSize = effectiveSp.sp, lineHeight = (effectiveSp * 1.05f).sp, style = tightStyle, fontFamily = font,
                    fontWeight = weight,
                    letterSpacing = if(st == 9) 1.5.sp else 0.sp, maxLines = 1, softWrap = false)
                if(!compact && st == 4) HorizontalDivider(Modifier.padding(top = 5.dp).width(38.dp), color = ink.copy(alpha = .6f), thickness = 2.dp)
            }
        }
        }
        if(hasDetails) {
            val topGap = config.spacing.coerceIn(0f, 16f).dp
            Text(details,modifier=Modifier.fillMaxWidth().padding(top=topGap),fontSize=detailFontSp.sp,lineHeight=(detailFontSp*1.18f).sp,fontFamily=font,fontWeight=weight,color=ink,maxLines=if(height < 120.dp) 1 else 2,overflow=TextOverflow.Ellipsis,textAlign=when(config.alignment){0->TextAlign.Start;2->TextAlign.End;else->TextAlign.Center})
        }
        }
    }
}

