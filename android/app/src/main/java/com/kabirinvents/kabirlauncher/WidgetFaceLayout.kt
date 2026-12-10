package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

internal enum class WidgetFaceShape { MINI, TALL, WIDE, SQUARE, DETAIL }

internal fun widgetFaceShape(width: Float, height: Float): WidgetFaceShape = when {
    width >= 212f && height >= 212f && width < height * 1.48f && height < width * 1.48f -> WidgetFaceShape.DETAIL
    width >= 120f && (height < 106f || width >= height * 1.48f) -> WidgetFaceShape.WIDE
    height >= 112f && (width < 106f || height >= width * 1.48f) -> WidgetFaceShape.TALL
    width >= 106f && height >= 92f -> WidgetFaceShape.SQUARE
    else -> WidgetFaceShape.MINI
}

internal val widgetFaceSurface = Color(0xFF15171C)
internal val widgetFaceInk = Color(0xFFF5F6F7)
internal val widgetFaceSecondary = Color(0xFFBEC3CC)
internal val widgetFaceLine = Color(0xFF30343C)
private val gaugeTrack = Color(0xFF333942)

@Composable
internal fun WidgetFaceFrame(
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
    content: @Composable BoxWithConstraintsScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val height = if (constraints.hasBoundedHeight) maxHeight else 110.dp
        val corner = minOf(24.dp, minOf(maxWidth, height) * .16f)
        val alpha = opacity.coerceIn(0f, 1f)
        Surface(
            Modifier.fillMaxWidth().height(height),
            color = widgetFaceSurface.copy(alpha = alpha),
            contentColor = widgetFaceInk,
            shape = RoundedCornerShape(corner),
            border = if (alpha > .01f) BorderStroke(1.dp, widgetFaceLine.copy(alpha = alpha * .72f)) else null
        ) {
            BoxWithConstraints(Modifier.fillMaxSize(), content = content)
        }
    }
}

@Composable
internal fun WidgetFaceText(
    text: String, size: Float, modifier: Modifier = Modifier,
    color: Color = widgetFaceInk, weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start, lines: Int = 1,
    font: FontFamily = LocalKabirFont.current
) {
    val textSize = (size.coerceAtLeast(1f) / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp
    Text(
        text, modifier = modifier, color = color, fontFamily = font,
        fontWeight = weight, fontSize = textSize, lineHeight = textSize * 1.13f,
        letterSpacing = if (size >= 28f) (-.025f * textSize.value).sp else 0.sp,
        textAlign = align, maxLines = lines, softWrap = lines > 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFeatureSettings = "tnum", platformStyle = PlatformTextStyle(includeFontPadding = false))
    )
}

private fun faceInset(w: Dp, h: Dp) = minOf(w * .12f, h * .16f, 24.dp)

@Composable
internal fun AdaptiveGaugeFace(
    battery: Int, charging: Boolean, level: () -> Float, fillColor: () -> Color,
    ring: Boolean, reducedMotion: Boolean, showPercentage: Boolean,
    showStatus: Boolean, showChargingIndicator: Boolean, opacity: Float
) {
    val label = if (battery < 0) uiString(R.string.battery_trio_unavailable) else "$battery%"
    val desc = if (battery < 0) uiString(R.string.battery_level_unavailable)
        else uiFormat(R.string.battery_battery_percent, "battery" to battery)
    val status = when {
        battery < 0 -> uiString(R.string.battery_status_unknown)
        charging && battery == 100 -> uiString(R.string.fully_charged)
        charging -> uiString(R.string.charging)
        battery in 0..14 -> uiString(R.string.battery_status_low)
        else -> null
    }
    val bolt = charging && showChargingIndicator
    WidgetFaceFrame(
        Modifier.semantics { contentDescription = desc }
            .testTag(if (ring) "battery_compact_ring" else "battery_classic_bar"),
        opacity = opacity
    ) {
        val width = maxWidth
        val height = maxHeight
        val wide = widgetFaceShape(width.value, height.value) == WidgetFaceShape.WIDE
        val inset = faceInset(width, height)
        val showCaption = showStatus && status != null && height >= 106.dp && width >= 105.dp
        val progress = { if (battery < 0) 0f else level().coerceIn(0f, 1f) }
        val dialSize = minOf(if (wide) width * .34f else width * .76f,
            height * if (showCaption) .68f else .76f)
        @Composable fun Dial() {
            Canvas(Modifier.size(dialSize)) {
                val stroke = (this.size.minDimension * .065f).coerceAtLeast(1f)
                val padding = stroke / 2f
                val bounds = Size(this.size.width - stroke, this.size.height - stroke)
                drawCircle(gaugeTrack, bounds.width / 2f, style = Stroke(stroke))
                val arc = progress()
                if (arc >= .999f) drawCircle(fillColor(), bounds.width / 2f, style = Stroke(stroke))
                else if (arc > 0f) {
                    drawArc(fillColor(), -90f, 360f * arc, false, Offset(padding, padding), bounds,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
        }
        @Composable fun Reading(textSize: Float, vertical: Boolean = false) {
            val boltSize = minOf(16.dp, width * .13f, height * .19f)
            val tag = if (ring) "battery_compact_charging" else "battery_classic_charging"
            @Composable fun Bolt() {
                ChargingBolt(Modifier.size(boltSize).testTag(tag), reducedMotion, fillColor())
            }
            if (vertical) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (bolt) Bolt()
                    if (showPercentage) WidgetFaceText(label, textSize, weight = FontWeight.SemiBold)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showPercentage) WidgetFaceText(label, textSize, weight = FontWeight.SemiBold)
                    if (bolt) Bolt()
                }
            }
        }
        if (ring && wide) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(minOf(12.dp, width * .07f), Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dial()
                if (showPercentage || bolt) Reading(minOf(width.value * if (bolt) .20f else .235f, height.value * .46f))
            }
        } else if (ring) {
            Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Dial()
                    Reading(dialSize.value * if (bolt) .29f else .34f, vertical = true)
                }
                if (showCaption && status != null) WidgetFaceText(status, 11f, color = widgetFaceSecondary)
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalArrangement = Arrangement.spacedBy(minOf(10.dp, height * .075f), Alignment.CenterVertically)
            ) {
                if (showPercentage || bolt) Reading(minOf(width.value * if (bolt) .23f else .28f, height.value * .40f, 62f))
                Canvas(Modifier.fillMaxWidth().height(minOf(13.dp, height * .095f, width * .070f))) {
                    val radius = CornerRadius(size.height / 2f)
                    drawRoundRect(gaugeTrack, cornerRadius = radius)
                    val fill = size.width * progress()
                    if (fill > 0f) drawRoundRect(fillColor(), size = Size(fill, size.height), cornerRadius = radius)
                }
                if (showCaption && status != null) WidgetFaceText(status, 11f, color = widgetFaceSecondary)
            }
        }
    }
}

@Composable
internal fun AdaptiveClockFace(
    config: ClockConfig, time: String, date: String, shortDate: String,
    weather: WeatherReading?, place: WeatherPlace?, battery: Int, stale: Boolean,
    font: FontFamily, ink: Color
) {
    val alignment = clockAlignment(config.alignment)
    val textAlign = when (config.alignment) {
        0 -> TextAlign.Start
        2 -> TextAlign.End
        else -> TextAlign.Center
    }
    WidgetFaceFrame(opacity = config.opacity) {
        val w = maxWidth
        val h = maxHeight
        val shape = widgetFaceShape(w.value, h.value)
        val inset = faceInset(w, h)
        val detailSize = minOf((w.value - 2 * inset.value) * .16f, h.value * .135f, 16f)
        val detail = detailSize * config.detailScale.coerceIn(.75f, 1.35f)
        val allowed = shape != WidgetFaceShape.MINI
        val dateText = if (allowed && config.showDate) {
            if (config.dateFormat == 0 && w < 185.dp) shortDate else date
        } else null
        val reading = weather.takeIf { allowed && config.showWeather }
        val status = if (allowed) listOfNotNull(
            reading?.condition?.takeIf { config.showCondition && (shape == WidgetFaceShape.DETAIL || h < 105.dp) },
            place?.name?.takeIf { config.showLocation && it.isNotBlank() },
            "$battery%".takeIf { config.showBattery && battery >= 0 },
            uiString(R.string.cached).takeIf { reading != null && stale }
        ).joinToString(" · ") else ""
        val infoVisible = dateText != null || reading != null || status.isNotEmpty()
        val gap = minOf(config.spacing.dp, h * .04f, 6.dp)
        @Composable fun Time(available: Dp, heightLimit: Float, align: TextAlign = textAlign) {
            val widthLimit = available.value / (time.length * .60f).coerceAtLeast(2.65f)
            val size = minOf(widthLimit, heightLimit * config.scale.coerceIn(.65f, 1.35f))
            WidgetFaceText(time, size, Modifier.fillMaxWidth(), ink, FontWeight.SemiBold, align, font = font)
        }
        @Composable fun Temperature(reading: WeatherReading, size: Float) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (config.showCondition) WeatherSymbol(reading.code, ink,
                    Modifier.size((size * 1.12f).dp).testTag("clear_face_weather_symbol"))
                WidgetFaceText(reading.temperature(config.fahrenheit), size, color = ink, weight = FontWeight.Medium, font = font)
            }
        }
        @Composable fun Details(cap: Float, divider: Boolean = false) {
            if (dateText != null) WidgetFaceText(dateText, minOf(detail, cap), color = ink.copy(alpha = .86f), font = font)
            if (divider && reading != null) HorizontalDivider(color = ink.copy(alpha = .16f))
            if (reading != null) Temperature(reading, minOf(detail * 1.20f, cap + 2f))
            if (status.isNotEmpty()) WidgetFaceText(status, minOf(detail * .85f, cap),
                color = ink.copy(alpha = .78f), align = textAlign, font = font)
        }
        val innerWidth = w - inset * 2
        if (shape == WidgetFaceShape.WIDE && infoVisible) {
            val right = innerWidth * if (w < 155.dp) .48f else .46f
            Row(
                Modifier.fillMaxSize().padding(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(maxOf(6.dp, w * .04f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val timeArea = innerWidth - right - maxOf(6.dp, w * .04f)
                Box(Modifier.weight(1f)) { Time(timeArea, h.value * .54f, TextAlign.Start) }
                Column(Modifier.width(right), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)) {
                    Details(minOf(right.value * .145f, h.value * .19f))
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                horizontalAlignment = if (infoVisible) alignment else Alignment.CenterHorizontally
            ) {
                Time(innerWidth, h.value * if (infoVisible) .42f else .65f,
                    if (shape == WidgetFaceShape.MINI) TextAlign.Center else textAlign)
                if (infoVisible) Details(h.value * .16f, divider = shape == WidgetFaceShape.DETAIL)
            }
        }
    }
}

@Composable
internal fun AdaptiveWeatherFace(
    reading: WeatherReading?, settings: WeatherWidgetSettings, stale: Boolean, modifier: Modifier
) {
    val place = settings.place
    val description = if (reading != null && place != null) uiFormat(
        R.string.weather_widget_description, "city" to place.name,
        "temperature" to reading.temperature(settings.fahrenheit), "condition" to reading.condition
    ) else null
    WidgetFaceFrame(modifier.then(if (description != null) Modifier.semantics {
        contentDescription = description
    } else Modifier)) {
        val w = maxWidth
        val h = maxHeight
        val shape = widgetFaceShape(w.value, h.value)
        val inset = faceInset(w, h)
        if (place == null || reading == null) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                if (place == null) {
                    WidgetFaceText(uiString(R.string.weather), 14f, weight = FontWeight.SemiBold, align = TextAlign.Center)
                    if (shape != WidgetFaceShape.MINI) WidgetFaceText(
                        uiString(R.string.choose_a_city_in_widget_settings), 11f, color = widgetFaceSecondary,
                        align = TextAlign.Center, lines = 2
                    )
                } else WidgetFaceText(
                    uiString(if (stale) R.string.weather_unavailable else R.string.loading_weather),
                    12f, color = widgetFaceSecondary, align = TextAlign.Center, lines = 2
                )
            }
            return@WidgetFaceFrame
        }

        fun converted(c: Double) = (if (settings.fahrenheit) c * 9 / 5 + 32 else c).roundToInt()
        val temperature = "${converted(reading.celsius)}°"
        val hourly = reading.nextHours.take(4)
        val temperatures = listOf(reading.celsius) + reading.nextHours.map { it.celsius }
        val range = if (hourly.isEmpty()) null else
            "H ${converted(temperatures.max())}°  L ${converted(temperatures.min())}°"
        val detail = minOf(w.value * .12f, h.value * .125f, 16f)
        @Composable fun Symbol(size: Dp) {
            WeatherSymbol(reading.code, weatherAccent(reading.code), Modifier.size(size))
        }
        @Composable fun Condition(size: Float, lines: Int = 1) {
            WidgetFaceText(uiText(reading.condition), size, lines = lines, weight = FontWeight.Medium)
        }
        @Composable fun Range(size: Float) {
            if (range != null) WidgetFaceText(
                range, size, Modifier.testTag("weather_temperature_range"), color = widgetFaceSecondary
            )
        }
        @Composable fun Hero(size: Float) {
            WidgetFaceText(temperature, size, Modifier.testTag("weather_current_temperature"), weight = FontWeight.SemiBold)
        }
        @Composable fun Stale() {
            if (stale) WidgetFaceText(uiString(R.string.cached), 10f, color = widgetFaceSecondary)
        }

        when (shape) {
            WidgetFaceShape.MINI -> Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Symbol(minOf(24.dp, h * .27f, w * .37f))
                Hero(minOf(w.value * .35f, h.value * .43f))
            }
            WidgetFaceShape.WIDE -> Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Hero(minOf(w.value * .25f, h.value * .40f))
                    Symbol(minOf(23.dp, w * .14f, h * .33f))
                    Box(Modifier.weight(1f)) { Condition(minOf(12f, w.value * .072f), lines = 2) }
                }
                Range(minOf(11.5f, h.value * .15f))
                Stale()
            }
            WidgetFaceShape.TALL -> Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Symbol(minOf(42.dp, w * .49f))
                Hero(minOf(w.value * .42f, h.value * .29f))
                Condition(detail, lines = 2)
                Range(detail * .87f)
                Stale()
            }
            WidgetFaceShape.SQUARE, WidgetFaceShape.DETAIL -> {
                val detailed = shape == WidgetFaceShape.DETAIL
                val rowGap = if (detailed) minOf(7.dp, h * .026f) else 5.dp
                Column(
                    Modifier.fillMaxSize().padding(horizontal = inset),
                    verticalArrangement = Arrangement.spacedBy(rowGap, Alignment.CenterVertically)
                ) {
                    WidgetFaceText(place.name, detail, color = widgetFaceSecondary, weight = FontWeight.Medium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Hero(minOf(w.value * .35f, h.value * if (detailed) .215f else .31f))
                        Symbol(minOf(w * .23f, h * if (detailed) .22f else .26f))
                    }
                    if (detailed) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { Condition(detail) }
                            Range(detail * .86f)
                        }
                    } else {
                        Condition(detail, lines = 2)
                        Range(detail * .87f)
                    }
                    Stale()
                    if (detailed && settings.showHourlyForecast && hourly.isEmpty()) {
                        WidgetFaceText(uiString(R.string.hourly_forecast_unavailable), 11f, color = widgetFaceSecondary)
                    }
                    if (detailed && settings.showHourlyForecast && hourly.isNotEmpty()) {
                        HorizontalDivider(color = widgetFaceLine)
                        Row(Modifier.fillMaxWidth().testTag("weather_forecast_row"),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (hour in hourly) Column(
                                Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                WidgetFaceText(reading.localHour(hour.timeMillis).orEmpty(), 11f, color = widgetFaceSecondary)
                                WeatherSymbol(hour.code, weatherAccent(hour.code), Modifier.size(18.dp))
                                WidgetFaceText("${converted(hour.celsius)}°", 13f, weight = FontWeight.Medium)
                            }
                        }
                    }
                    if (detailed && settings.showMetrics) {
                        HorizontalDivider(color = widgetFaceLine)
                        Row(Modifier.fillMaxWidth().testTag("weather_metrics_row"),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(
                                uiString(R.string.humidity) to "${reading.humidity}%",
                                uiString(R.string.wind) to "${reading.windSpeedKph.roundToInt()} km/h",
                                uiString(R.string.rain) to (reading.rainChancePercent?.let { "$it%" } ?: "—")
                            ).forEach { (label, value) ->
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    WidgetFaceText(label, 10f, color = widgetFaceSecondary)
                                    WidgetFaceText(value, 13f, weight = FontWeight.Medium)
                                }
                            }
                        }
                        if (h >= 294.dp) {
                            val sunTimes = listOfNotNull(
                                reading.localTime(reading.sunriseMillis)?.let { uiString(R.string.sunrise) to it },
                                reading.localTime(reading.sunsetMillis)?.let { uiString(R.string.sunset) to it }
                            )
                            if (sunTimes.isNotEmpty()) Row(
                                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                sunTimes.forEach { (label, value) ->
                                    WidgetFaceText("$label · $value", 12f, Modifier.weight(1f), color = widgetFaceSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
