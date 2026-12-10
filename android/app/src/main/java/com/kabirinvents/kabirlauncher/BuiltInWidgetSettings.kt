package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


@Composable
internal fun BuiltInWidgetSettings(
    a: MainActivity,
    widget: HomeItem,
    onBack: () -> Unit,
    onClockOptions: () -> Unit,
    clockSettings: ClockWidgetSettings? = null
) {
    if (widget.kind == "weather") {
        var settings by remember(widget.id, widget.settingsJson) { mutableStateOf(a.weatherWidgetSettings(widget)) }
        FocusedTheme(a) {
            FocusedPage(uiText("Weather widget"), uiText("City and temperature unit"), onBack = onBack) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    WidgetSettingsPreview {
                        WidgetSpanPreview(widget.w, widget.h, a.columns, a.rows) {
                            WeatherWidget(
                                a.widgetWeather[widget.id],
                                settings.copy(place = if (settings.source == "auto") a.deviceWeatherPlace ?: settings.place else settings.place),
                                a.widgetWeatherError[widget.id] ?: false,
                                a.reducedMotion
                            )
                        }
                    }
                    SettingsSectionCard(uiString(R.string.temperature)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !settings.fahrenheit,
                                onClick = {
                                    settings = settings.copy(fahrenheit = false)
                                    a.updateWeatherWidgetSettings(widget.id, settings)
                                },
                                label = { Text(uiString(R.string.celsius_c)) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = settings.fahrenheit,
                                onClick = {
                                    settings = settings.copy(fahrenheit = true)
                                    a.updateWeatherWidgetSettings(widget.id, settings)
                                },
                                label = { Text(uiString(R.string.fahrenheit_f)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    SettingsSectionCard(uiString(R.string.details)) {
                        FocusToggle(
                            uiString(R.string.show_hourly_forecast),
                            settings.showHourlyForecast,
                            "Show upcoming hours on larger widgets"
                        ) {
                            settings = settings.copy(showHourlyForecast = it)
                            a.updateWeatherWidgetSettings(widget.id, settings)
                        }
                        FocusToggle(
                            uiString(R.string.show_weather_details),
                            settings.showMetrics,
                            "Show humidity, wind, and rain chance"
                        ) {
                            settings = settings.copy(showMetrics = it)
                            a.updateWeatherWidgetSettings(widget.id, settings)
                        }
                    }
                    SettingsSectionCard {
                        WeatherLocationEditor(
                            a,
                            source = settings.source,
                            place = settings.place,
                            onSelection = { mode, city ->
                                settings = settings.copy(source = mode, place = city)
                                a.updateWeatherWidgetSettings(widget.id, settings)
                            }
                        )
                    }
                }
            }
        }
        return
    }
    val clock = widget.kind == "clock"
    var browsingStyles by rememberSaveable(widget.id) { mutableStateOf(false) }
    var batterySettings by remember(widget.id, widget.settingsJson) { mutableStateOf(a.batteryWidgetSettings(widget)) }
    val names = if (clock) clockNames else batteryNames
    val style = widget.style.coerceIn(names.indices)
    val canChangeStyle = WidgetStyleCatalog.stylesInGroup(widget.kind, "All").any { it != style }

    fun updateBattery(next: BatteryWidgetSettings) {
        batterySettings = next
        a.updateBatteryWidgetSettings(widget.id, next)
    }

    val preview: @Composable () -> Unit = {
        WidgetSettingsPreview {
            WidgetSpanPreview(widget.w, widget.h, a.columns, a.rows) {
                if (clock) {
                    Clock(
                        style,
                        clockSettings?.config,
                        a.widgetWeather[widget.id],
                        if (clockSettings?.source == "auto") a.deviceWeatherPlace ?: clockSettings.place else clockSettings?.place,
                        a.widgetWeatherError[widget.id] ?: false,
                        true
                    )
                } else {
                    BatteryWidget(
                        a.reducedMotion,
                        style,
                        accent = batterySettings.accent,
                        showPercentage = batterySettings.showPercentage,
                        showStatus = batterySettings.showStatus,
                        showChargingIndicator = batterySettings.showChargingIndicator,
                        surfaceAlpha = batterySettings.surfaceAlpha
                    )
                }
            }
        }
    }
    FocusedTheme(a) {
        FocusedPage(title = uiText(if (clock) "Clock" else "Battery"), onBack = onBack) {
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                preview()
                if (clock || canChangeStyle) SettingsSectionCard(uiString(R.string.style)) {
                    if (clock) {
                        NavigationCard(
                            uiString(R.string.clock_settings),
                            uiText("Time format, weather, color, and layout"),
                            onClockOptions
                        )
                    }
                    if (canChangeStyle) NavigationCard(uiString(R.string.style), uiText(names[style])) { browsingStyles = true }
                }
                if (!clock) {
                    BatteryDisplayOptions(batterySettings, ::updateBattery)
                }
            }
        }
        if (browsingStyles) {
            WidgetStylePicker(
                widget,
                onPick = {
                    if (it != style) a.setWidgetStyle(widget.id, it)
                    browsingStyles = false
                },
                onClose = { browsingStyles = false },
                batterySettings = batterySettings.takeUnless { clock },
                clockSettings = clockSettings.takeIf { clock }
            )
        }
    }
}

@Composable
internal fun WidgetSettingsPreview(height: Dp = 176.dp, content: @Composable BoxScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            uiString(R.string.preview),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF12141E),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF1A1F35),
                                Color(0xFF12141E),
                                Color(0xFF1C1628)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalContentColor provides KabirDesign.ink) { content() }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0F0F12),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            content()
        }
    }
}

@Composable
private fun BatteryDisplayOptions(
    settings: BatteryWidgetSettings,
    update: (BatteryWidgetSettings) -> Unit
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsSectionCard(uiString(R.string.display)) {
            FocusToggle(uiString(R.string.show_percentage), settings.showPercentage, "Show battery percentage") {
                update(settings.copy(showPercentage = it))
            }
            FocusToggle(uiString(R.string.show_charge_status), settings.showStatus, "Show charging and low battery labels") {
                update(settings.copy(showStatus = it))
            }
            FocusToggle(uiString(R.string.show_charging_icon), settings.showChargingIndicator, "Show the charging bolt icon") {
                update(settings.copy(showChargingIndicator = it))
            }
            FocusSlider("Background opacity", settings.surfaceAlpha, .35f..1f, { update(settings.copy(surfaceAlpha = it)) })
            Text(
                uiString(R.string.lower_opacity_lets_more_of_your_wallpaper_show_through),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsSectionCard(uiString(R.string.accent_color)) {
            batteryAccentNames.forEachIndexed { index, name ->
                SelectionCard(
                    name, settings.accent == index,
                    { update(settings.copy(accent = index)) },
                    if (index == 0) "Changes with battery level and charging" else ""
                )
            }
        }
    }
}

/** Render at a Home slot's proportions, then fit the result into the available preview area. */
@Composable
internal fun WidgetSpanPreview(
    widthCells: Int, heightCells: Int, columns: Int, rows: Int,
    content: @Composable () -> Unit
) {
    val screen = LocalConfiguration.current
    val cellW = (screen.screenWidthDp.dp - 24.dp) / columns.coerceAtLeast(1)
    val cellH = (screen.screenHeightDp.dp - 76.dp) / rows.coerceAtLeast(1)
    val naturalW = (cellW * widthCells.coerceAtLeast(1) - 8.dp).coerceAtLeast(32.dp)
    val naturalH = (cellH * heightCells.coerceAtLeast(1) - 8.dp).coerceAtLeast(32.dp)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scale = minOf(1f, maxWidth / naturalW, maxHeight / naturalH).coerceAtLeast(.01f)
        Box(Modifier.size(naturalW * scale, naturalH * scale).testTag("widget_span_preview"),
            contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(naturalW, naturalH).graphicsLayer {
                scaleX = scale
                scaleY = scale
            }) { content() }
        }
    }
}
