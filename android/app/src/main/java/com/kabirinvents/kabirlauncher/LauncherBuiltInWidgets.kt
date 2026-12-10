package com.kabirinvents.kabirlauncher

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Job
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@Composable internal fun rememberBatteryStatus(): Pair<Int, Boolean> {
    val context = LocalContext.current
    var status by remember { mutableStateOf(BatteryStatus()) }
    DisposableEffect(context) {
        fun updateStatus(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val fromBroadcast = batteryStatusFromExtras(level, scale, plugged)
            status = if (fromBroadcast.percent >= 0) fromBroadcast else {
                val capacity = context.getSystemService(BatteryManager::class.java)
                    ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                batteryStatusFromExtras(level, scale, plugged, capacity)
            }
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context?, intent: Intent?) {
                updateStatus(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyBattery = androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        // Apply the current reading immediately instead of depending on every device
        // delivering the sticky broadcast through onReceive during registration.
        updateStatus(stickyBattery)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return status.percent to status.charging
}

/** Use the real cell bounds on home, and a finite height in the widget picker. */
@Composable internal fun WidgetFrame(glass: Boolean = false, glassAlpha: Float = .38f, content: @Composable BoxWithConstraintsScope.() -> Unit) {
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val q = activity?.visualQuality
    val resolvedGlassAlpha = glassAlpha.coerceIn(0.08f, 0.92f)
    val edge = q?.glassEdgeFactor ?: 1f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bounds = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(110.dp)
        if (!glass && glassAlpha <= 0.01f) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides KabirDesign.ink) {
                BoxWithConstraints(bounds.padding(if (maxWidth < 120.dp) 6.dp else 12.dp)) {
                    content()
                }
            }
        } else {
            val contentPadding = if (maxWidth < 120.dp) 6.dp else if (maxWidth >= 140.dp) 16.dp else 12.dp
            val verticalPadding = if (maxHeight < 110.dp) 10.dp else contentPadding
            val frameShape = RoundedCornerShape(26.dp)
            Surface(
                modifier = bounds
                    .padding(3.dp)
                    .clip(frameShape)
                    .liquidGlass(activity),
                shape = frameShape,
                color = Color(0xFF0A0A0A).copy(alpha = resolvedGlassAlpha),
                border = BorderStroke(
                    1.dp,
                    Color.White.copy(alpha = (0.14f * edge).coerceIn(0.08f, 0.22f))
                )
            ) {
                Box(Modifier.fillMaxSize().clip(frameShape)) {
                    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = contentPadding, vertical = verticalPadding)) {
                        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides KabirDesign.ink) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun Clock(style: Int = 0,config:ClockConfig?=null,weather:WeatherReading?=null,place:WeatherPlace?=null,stale:Boolean?=null,instanceScoped:Boolean=false) {
    var now by remember { mutableStateOf(Date()) }
    val battery = rememberBatteryStatus().first
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val showSeconds = config?.showSeconds ?: LocalPreviewClock.current?.showSeconds ?: activity?.clockConfig?.showSeconds ?: false
    var clockVisible by remember(activity) { mutableStateOf(activity?.lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) ?: true) }
    DisposableEffect(activity) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> clockVisible = true
                androidx.lifecycle.Lifecycle.Event.ON_STOP, androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> clockVisible = false
                else -> Unit
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(showSeconds, clockVisible) {
        if (clockVisible) while(true) { now = Date(); delay(clockRefreshDelay(showSeconds,System.currentTimeMillis())) }
    }
    ClockStyleFace(style, now, battery,config,weather,place,stale,instanceScoped)
}

// The default gauge color represents charge level, independently of the charging bolt.
@Suppress("UNUSED_PARAMETER")
internal fun batteryBarColor(level: Int, charging: Boolean): Color {
    if (level < 0) return Color(0xFF9AA3AD)
    val clamped = level.coerceIn(0, 100)
    val red = Color(0xFFFF453A)
    val green = Color(0xFF34E87A)
    return if (clamped <= 50) lerpColor(red, Color.White, clamped / 50f)
        else lerpColor(Color.White, green, (clamped - 50) / 50f)
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        start.red + (end.red - start.red) * f,
        start.green + (end.green - start.green) * f,
        start.blue + (end.blue - start.blue) * f,
        start.alpha + (end.alpha - start.alpha) * f
    )
}

internal fun batteryWidgetColor(accent: Int, level: Int, charging: Boolean): Color {
    val normalized = accent.coerceIn(0, batteryAccentNames.lastIndex)
    if (normalized >= 5) return WidgetAccentPalette.colors[normalized - 5]
    return when (normalized) {
        1 -> Color(0xFFB9F6A5)
        2 -> Color(0xFF8EDBFF)
        3 -> Color(0xFFFFC982)
        4 -> Color(0xFFD4B5FF)
        else -> batteryBarColor(level, charging)
    }
}

@Composable internal fun ChargingBolt(modifier: Modifier, reducedMotion: Boolean, color: Color) {
    val pulse = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "charging_bolt")
        transition.animateFloat(0.5f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bolt_pulse")
    } else remember { mutableFloatStateOf(1f) }
    Canvas(modifier.graphicsLayer { alpha = pulse.value; scaleX = 0.90f + 0.10f * pulse.value; scaleY = scaleX }
        .semantics { contentDescription = uiString(R.string.charging) }) {
        val bolt = Path().apply {
            moveTo(size.width * .58f, size.height * .04f)
            lineTo(size.width * .16f, size.height * .56f)
            lineTo(size.width * .46f, size.height * .56f)
            lineTo(size.width * .36f, size.height * .96f)
            lineTo(size.width * .86f, size.height * .40f)
            lineTo(size.width * .55f, size.height * .40f)
            close()
        }
        drawPath(bolt, Color.White)
        drawPath(bolt, color.copy(alpha = 0.85f))
    }
}

@Composable internal fun BatteryWidget(
    reducedMotion: Boolean = false,
    style: Int = 0,
    preview: Boolean = false,
    accent: Int = 0,
    showPercentage: Boolean = true,
    showStatus: Boolean = true,
    showChargingIndicator: Boolean = true,
    surfaceAlpha: Float = 1f
) {
    var demoLevel by remember { mutableIntStateOf(100) }
    var demoCharging by remember { mutableStateOf(false) }
    LaunchedEffect(preview) {
        if(preview)while(true){
            delay(100)
            if(demoCharging){
                if(demoLevel==100)demoCharging=false else demoLevel+=1
            }else{
                if(demoLevel==10)demoCharging=true else demoLevel-=1
            }
        }
    }
    val (battery, charging) = if(preview) demoLevel to demoCharging else rememberBatteryStatus()
    val color = animateColorAsState(batteryWidgetColor(accent, battery, charging),
        if(reducedMotion) snap() else tween(if(preview)100 else 450, easing = LinearEasing), label = "battery_color")
    val level = animateFloatAsState(battery.coerceIn(0, 100) / 100f,
        if(reducedMotion) snap() else tween(if(preview)100 else 600, easing = if(preview)LinearEasing else FastOutSlowInEasing), label = "battery_level")
    if (style == WidgetStyleCatalog.CLASSIC_BATTERY_STYLE) {
        ClassicBarBatteryFace(battery, charging, { level.value }, { color.value }, reducedMotion, preview, showPercentage, showChargingIndicator, surfaceAlpha, showStatus)
        return
    }
    if (style != 0) {
        BatteryStyleFace(style, battery, charging, { level.value }, { color.value }, reducedMotion, showPercentage,
            showStatus, surfaceAlpha, showChargingIndicator,
            compactAccent = if (accent == 0) null else batteryWidgetColor(accent, battery, charging))
        return
    }
    PineGlassBatteryFace(
        battery = battery,
        charging = charging,
        level = { level.value },
        fillColor = { color.value },
        reducedMotion = reducedMotion,
        preview = preview,
        showPercentage = showPercentage,
        showStatus = showStatus,
        showChargingIndicator = showChargingIndicator,
        surfaceAlpha = surfaceAlpha
    )
}

/** Stable samples in setup and the picker use the same faces as real home widgets. */
@Composable internal fun BatteryChoicePreview(style: Int, settings: BatteryWidgetSettings? = null) {
    val classic = style == WidgetStyleCatalog.CLASSIC_BATTERY_STYLE
    val compact = style == WidgetStyleCatalog.SOLID_BATTERY_STYLE || style == WidgetStyleCatalog.THIN_BATTERY_STYLE
    val sample = when { classic -> 92; compact -> 88; else -> 46 }
    val charging = !compact
    val color = batteryWidgetColor(settings?.accent ?: 0, sample, charging)
    BatteryStyleFace(
        style, sample, charging,
        { sample / 100f }, { color },
        reducedMotion = true, showPercentage = settings?.showPercentage ?: true,
        showStatus = settings?.showStatus ?: !classic,
        showChargingIndicator = settings?.showChargingIndicator ?: true,
        surfaceAlpha = settings?.surfaceAlpha ?: 1f,
        compactAccent = color.takeUnless { settings == null || settings.accent == 0 }
    )
}

/** The original compact battery card: bold reading, right charging bolt, and green bar. */
@Composable internal fun ClassicBarBatteryFace(
    battery: Int,
    charging: Boolean,
    level: () -> Float,
    fillColor: () -> Color,
    reducedMotion: Boolean = true,
    preview: Boolean = true,
    showPercentage: Boolean = true,
    showChargingIndicator: Boolean = true,
    surfaceAlpha: Float = 1f,
    showStatus: Boolean = true
) {
    val description = if (battery < 0) uiString(R.string.battery_level_unavailable)
        else uiFormat(R.string.battery_battery_percent, "battery" to battery)
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clip(shape)
            .background(Brush.verticalGradient(
                listOf(Color(0xFF232836).copy(alpha = .71f * surfaceAlpha.coerceIn(.35f, 1f)),
                    Color(0xFF101116).copy(alpha = .64f * surfaceAlpha.coerceIn(.35f, 1f)))
            ))
            .border(1.dp, Color.White.copy(alpha = .16f), shape)
            .semantics { contentDescription = description }
            .testTag("battery_classic_bar")
    ) {
        val width = maxWidth
        val height = if (constraints.hasBoundedHeight) maxHeight else 75.dp
        val fontScale = LocalDensity.current.fontScale
        val sizing = minOf(width.value * .19f, height.value * .35f, 27f).coerceAtLeast(7f) / fontScale
        val hasBolt = charging && showChargingIndicator
        Column(
            Modifier.fillMaxWidth().height(height)
                .padding(horizontal = minOf(12.dp, width * .075f)),
            verticalArrangement = Arrangement.Center
        ) {
            if (showPercentage || hasBolt) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showPercentage) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            AnimatedBatteryPercent(battery, sizing.sp, reducedMotion, preview, TextAlign.Center)
                        }
                    } else Spacer(Modifier.weight(1f))
                    if (hasBolt) ChargingBolt(
                        Modifier.size(minOf(16.dp, width * .13f, height * .24f)).testTag("battery_classic_charging"),
                        reducedMotion,
                        fillColor()
                    )
                }
                Spacer(Modifier.height(minOf(4.dp, height * .07f)))
            }
            BatteryTrack(level(), fillColor(), Modifier.fillMaxWidth().height(minOf(4.dp, height * .09f)))
            if (showStatus && height >= 112.dp) {
                val status = when {
                    battery < 0 -> uiString(R.string.battery_status_unknown)
                    charging && battery == 100 -> uiString(R.string.fully_charged)
                    charging -> uiString(R.string.charging)
                    battery < 15 -> uiString(R.string.battery_status_low)
                    else -> uiString(R.string.battery_2)
                }
                Text(status, modifier = Modifier.padding(top = 6.dp), color = Color.White.copy(alpha = .76f),
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Shared pine-glass battery layout used on home and in style pickers (style 0). */
@Composable internal fun PineGlassBatteryFace(
    battery: Int,
    charging: Boolean,
    level: () -> Float,
    fillColor: () -> Color,
    reducedMotion: Boolean = false,
    preview: Boolean = false,
    showPercentage: Boolean = true,
    showStatus: Boolean = true,
    showChargingIndicator: Boolean = true,
    surfaceAlpha: Float = 1f
) {
    WidgetFrame(glass = true, glassAlpha = 0.54f) {
        val width = maxWidth
        val height = maxHeight
        val fontScale = LocalDensity.current.fontScale
        val layout = when {
            width >= 190.dp && height >= 100.dp -> 2
            width >= 82.dp && height >= 32.dp && width >= height * 1.38f -> 3
            width >= 112.dp && height >= 48.dp -> 1
            else -> 0
        }
        val pctLabel = if (showPercentage) {
            if (battery < 0) uiString(R.string.battery_trio_unavailable) else "$battery%"
        } else {
            ""
        }
        val statusLabel = when {
            battery < 0 -> uiString(R.string.battery_status_unknown)
            charging && battery == 100 -> uiString(R.string.fully_charged)
            charging -> uiString(R.string.charging)
            battery in 0..14 -> uiString(R.string.battery_status_low)
            else -> uiString(R.string.battery_2)
        }
        val a11yDescription = if (battery < 0) {
            uiString(R.string.battery_level_unavailable)
        } else {
            uiFormat(R.string.battery_battery_percent, "battery" to battery)
        }
        AnimatedContent(
            targetState = layout,
            modifier = Modifier.fillMaxSize().animateContentSize(),
            label = "battery_layout",
            transitionSpec = {
                if (reducedMotion || preview) fadeIn(snap()) togetherWith fadeOut(snap())
                else (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = .96f) + slideInHorizontally(tween(260)) { it / 10 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 12 })
            }
        ) { mode ->
            when (mode) {
                3 -> Row(
                    Modifier.fillMaxSize()
                        .semantics { contentDescription = a11yDescription }
                        .testTag("battery_compact_ring"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(minOf(8.dp, width * .075f))
                ) {
                    val ringSide = minOf(height * .83f, width * .36f, 55.dp)
                    val showsBolt = charging && showChargingIndicator
                    BatteryRing(level(), fillColor(), ringSide, "",
                        reducedMotion, showsBolt)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        if (showPercentage || showsBolt) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (showPercentage) AnimatedBatteryPercent(
                                    battery,
                                    (minOf(height.value * .37f, width.value * .177f, 25f) / fontScale).sp,
                                    reducedMotion, preview, TextAlign.Start
                                )
                                if (showsBolt && width >= 105.dp) ChargingBolt(
                                    Modifier.padding(start = 3.dp).size(minOf(14.dp, height * .30f))
                                        .testTag("battery_compact_charging"),
                                    reducedMotion, fillColor()
                                )
                            }
                        }
                        if (showStatus && height >= 38.dp) Text(
                            statusLabel, fontSize = 10.sp, lineHeight = 11.sp,
                            color = Color.White.copy(alpha = .76f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                0 -> Box(
                    Modifier.fillMaxSize().semantics { contentDescription = a11yDescription },
                    contentAlignment = Alignment.Center
                ) {
                    BatteryRing(
                        level = level(),
                        color = fillColor(),
                        size = minOf(width, height, 72.dp),
                        label = pctLabel,
                        reducedMotion = reducedMotion,
                        charging = charging && showChargingIndicator
                    )
                }
                1 -> if (height >= 96.dp) {
                    Column(
                        Modifier.fillMaxSize().semantics { contentDescription = a11yDescription },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val ringSide = minOf(width * 0.78f, if (showStatus) height * 0.74f else height * 0.88f, 92.dp)
                        BatteryRing(
                            level = level(),
                            color = fillColor(),
                            size = ringSide,
                            label = pctLabel,
                            reducedMotion = reducedMotion,
                            charging = charging && showChargingIndicator
                        )
                        if (showStatus) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                statusLabel,
                                fontSize = if (statusLabel.length > 10) 10.sp else 12.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.76f),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxSize().semantics { contentDescription = a11yDescription },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val ringSide = minOf(height * 0.78f, 48.dp)
                        val showInRing = width < 128.dp && showPercentage
                        BatteryRing(
                            level = level(),
                            color = fillColor(),
                            size = ringSide,
                            label = if (showInRing) pctLabel else "",
                            reducedMotion = reducedMotion,
                            charging = charging && showChargingIndicator
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            if (showPercentage && !showInRing) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedBatteryPercent(
                                        battery = battery,
                                        fontSize = (minOf(height.value * .34f, if (battery >= 100) 20f else 24f) / fontScale).coerceAtLeast(13f).sp,
                                        reducedMotion = reducedMotion,
                                        preview = preview,
                                        textAlign = TextAlign.Start
                                    )
                                    if (charging && showChargingIndicator) {
                                        ChargingBolt(Modifier.padding(start = 4.dp).size(13.dp), reducedMotion, fillColor())
                                    }
                                }
                            }
                            if (showStatus && height >= 48.dp) {
                                Text(
                                    statusLabel,
                                    fontSize = if (statusLabel.length > 10) 10.sp else 11.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.74f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                else -> Row(
                    Modifier.fillMaxSize().semantics { contentDescription = a11yDescription },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BatteryRing(
                        level = level(),
                        color = fillColor(),
                        size = minOf(height * 0.84f, 88.dp),
                        label = pctLabel,
                        reducedMotion = reducedMotion,
                        charging = charging && showChargingIndicator
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        if (showStatus) {
                            Text(
                                statusLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = .74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (showPercentage) {
                                AnimatedBatteryPercent(
                                    battery = battery,
                                    fontSize = (minOf(width.value / 4f, height.value * .30f, 36f) / fontScale).coerceAtLeast(14f).sp,
                                    reducedMotion = reducedMotion,
                                    preview = preview,
                                    textAlign = TextAlign.Start
                                )
                            }
                            AnimatedVisibility(
                                visible = charging && showChargingIndicator,
                                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(180)) + scaleIn(spring(dampingRatio = .65f, stiffness = 350f), initialScale = .4f),
                                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(140)) + scaleOut(tween(140), targetScale = .5f)
                            ) {
                                ChargingBolt(Modifier.padding(start = 5.dp).size(18.dp), reducedMotion, fillColor())
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        BatteryTrack(level(), fillColor(), Modifier.fillMaxWidth().height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable internal fun WeatherWidget(
    reading: WeatherReading?,
    settings: WeatherWidgetSettings,
    stale: Boolean = false,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val skyTint = when {
        reading == null -> cs.primary
        reading.code == 0 -> Color(0xFFFBBF24)
        reading.code in 1..3 -> Color(0xFF38BDF8)
        reading.code in 45..48 -> Color(0xFF94A3B8)
        reading.code >= 95 -> Color(0xFFA78BFA)
        reading.code >= 51 -> Color(0xFF60A5FA)
        else -> cs.primary
    }
    WidgetFrame(glass = true, glassAlpha = 0.54f) {
        val width = maxWidth
        val height = maxHeight
        val mode = weatherLayoutFor(width.value, height.value)
        val font = LocalKabirFont.current
        val place = settings.place
        val tightHeroStyle = LocalTextStyle.current.copy(
            fontFeatureSettings = "tnum",
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
        )
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(skyTint.copy(alpha = 0.22f), cs.primary.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.maxDimension * 0.85f
                    ),
                    radius = size.maxDimension * 0.85f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f)
                )
            }
        AnimatedContent(
            targetState = mode,
            modifier = modifier.fillMaxSize().animateContentSize(),
            label = "weather_layout",
            transitionSpec = {
                if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else (fadeIn(tween(220)) + scaleIn(tween(250), initialScale = .96f) + slideInHorizontally(tween(250)) { it / 10 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(170)) { -it / 12 })
            }
        ) { layout ->
            when {
                place == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            uiString(R.string.weather),
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (layout == 0) 12.sp else 15.sp,
                            color = Color.White
                        )
                        if (layout > 0) {
                            Text(
                                uiString(R.string.choose_a_city_in_widget_settings),
                                fontFamily = font,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = Color.White.copy(alpha = .72f),
                                modifier = Modifier.padding(top = 3.dp, start = 6.dp, end = 6.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                reading == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (stale) uiString(R.string.weather_unavailable) else uiString(R.string.loading_weather),
                        fontFamily = font,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = .82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                else -> {
                    fun convertTemp(c: Double): Int = (if (settings.fahrenheit) c * 9 / 5 + 32 else c).roundToInt()
                    val currentTemp = convertTemp(reading.celsius)
                    val hasRange = reading.nextHours.isNotEmpty()
                    val tempsC = if (hasRange) listOf(reading.celsius) + reading.nextHours.map { it.celsius } else listOf(reading.celsius)
                    val highTemp = convertTemp(tempsC.max())
                    val lowTemp = convertTemp(tempsC.min())
                    val heroTempText = "${currentTemp}°"
                    val heroA11y = uiFormat(
                        R.string.weather_widget_description,
                        "city" to place.name,
                        "temperature" to reading.temperature(settings.fahrenheit),
                        "condition" to reading.condition
                    )
                    when {
                        layout == 0 -> Row(
                            Modifier.fillMaxSize().semantics { contentDescription = heroA11y },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            WeatherSymbol(reading.code, weatherAccent(reading.code), Modifier.size(minOf(width, height, 22.dp)))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                heroTempText,
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = (minOf(width.value * .28f, height.value * .28f, 22f)).coerceAtLeast(11f).sp,
                                color = Color.White,
                                style = tightHeroStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        layout == 1 -> Column(
                            Modifier.fillMaxSize().semantics { contentDescription = heroA11y },
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    heroTempText,
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (height.value * 0.34f).coerceIn(17f, 34f).sp,
                                    lineHeight = (height.value * 0.36f).coerceIn(19f, 36f).sp,
                                    color = Color.White,
                                    style = tightHeroStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                WeatherSymbol(
                                    reading.code,
                                    weatherAccent(reading.code),
                                    Modifier.padding(top = 2.dp).size(minOf(width * 0.28f, height * 0.32f, 36.dp))
                                )
                            }
                            Column(
                                Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (height >= 96.dp) {
                                    Text(
                                        place.name,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = skyTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    reading.condition,
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = if (height < 56.dp) 10.sp else 12.sp,
                                    lineHeight = if (height < 56.dp) 12.sp else 15.sp,
                                    style = tightHeroStyle,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (height >= 104.dp && hasRange) {
                                    Text(
                                        "H:${highTemp}°  L:${lowTemp}°",
                                        fontFamily = font,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        style = tightHeroStyle,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        layout == 3 -> Column(
                            Modifier.fillMaxSize().semantics {
                                contentDescription = uiFormat(
                                    R.string.weather_widget_short_description,
                                    "city" to place.name,
                                    "temperature" to reading.temperature(settings.fahrenheit)
                                )
                            },
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WeatherSymbol(reading.code, weatherAccent(reading.code), Modifier.size(minOf(width * .52f, 42.dp)))
                                Text(
                                    heroTempText,
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    lineHeight = 38.sp,
                                    color = Color.White,
                                    style = tightHeroStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    reading.condition,
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasRange) {
                                    Text(
                                        "${highTemp}° / ${lowTemp}°",
                                        fontFamily = font,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.70f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        layout == 2 && height < 105.dp -> Row(
                            Modifier.fillMaxSize().semantics { contentDescription = heroA11y },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (width >= 200.dp) {
                                Row(
                                    Modifier.weight(1f).padding(end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        heroTempText,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 36.sp,
                                        lineHeight = 38.sp,
                                        color = Color.White,
                                        style = tightHeroStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            reading.condition,
                                            fontFamily = font,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hasRange) {
                                            Text(
                                                "${highTemp}° / ${lowTemp}°",
                                                fontFamily = font,
                                                fontSize = 11.sp,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        heroTempText,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 36.sp,
                                        lineHeight = 36.sp,
                                        color = Color.White,
                                        style = tightHeroStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        reading.condition,
                                        fontFamily = font,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (height >= 72.dp && hasRange) {
                                        Text(
                                            "${highTemp}° / ${lowTemp}°",
                                            fontFamily = font,
                                            fontSize = 10.sp,
                                            color = Color.White.copy(alpha = 0.74f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            WeatherSymbol(
                                reading.code,
                                weatherAccent(reading.code),
                                Modifier.size(minOf(40.dp, height * 0.56f))
                            )
                        }
                        layout == 2 -> Row(
                            Modifier.fillMaxSize().semantics {
                                contentDescription = "$heroA11y, ${uiFormat(R.string.weather_cloud_cover, "percent" to reading.cloudCover)}"
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(
                                Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        heroTempText,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 42.sp,
                                        lineHeight = 44.sp,
                                        color = Color.White,
                                        style = tightHeroStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    WeatherSymbol(
                                        reading.code,
                                        weatherAccent(reading.code),
                                        Modifier.size(minOf(44.dp, height * 0.34f))
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        place.name,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = skyTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            reading.condition,
                                            fontFamily = font,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (hasRange) {
                                            Text(
                                                "H:${highTemp}° L:${lowTemp}°",
                                                fontFamily = font,
                                                fontSize = 11.sp,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            if (settings.showHourlyForecast && reading.nextHours.isNotEmpty() && width >= 250.dp) {
                                Surface(
                                    modifier = Modifier.fillMaxHeight(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        reading.nextHours.take(4).forEach { hour ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(reading.localHour(hour.timeMillis).orEmpty(), fontFamily = font, fontSize = 10.sp, color = Color.White.copy(alpha = 0.68f), maxLines = 1)
                                                WeatherSymbol(hour.code, weatherAccent(hour.code), Modifier.size(20.dp))
                                                Text("${convertTemp(hour.celsius)}°", fontFamily = font, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val compactDetail = height < 175.dp
                            Column(
                                Modifier.fillMaxSize().semantics {
                                    contentDescription = listOfNotNull(
                                        heroA11y,
                                        if (settings.showHourlyForecast) uiString(R.string.weather_hourly_forecast) else null,
                                        if (settings.showMetrics) uiString(R.string.weather_metrics_description) else null
                                    ).joinToString(", ")
                                },
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            heroTempText,
                                            fontFamily = font,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (compactDetail) 36.sp else 44.sp,
                                            lineHeight = if (compactDetail) 38.sp else 46.sp,
                                            color = Color.White,
                                            style = tightHeroStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Column(horizontalAlignment = Alignment.End) {
                                            WeatherSymbol(
                                                reading.code,
                                                weatherAccent(reading.code),
                                                Modifier.padding(top = 2.dp).size(if (compactDetail) 38.dp else 48.dp)
                                            )
                                            if (stale) {
                                                Text(
                                                    uiString(R.string.cached),
                                                    fontFamily = font,
                                                    fontSize = 9.sp,
                                                    color = Color.White.copy(alpha = .62f),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(if (compactDetail) 2.dp else 6.dp))
                                    Text(
                                        place.name,
                                        fontFamily = font,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (compactDetail) 14.sp else 16.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (hasRange) "${reading.condition}  ·  H:${highTemp}°  L:${lowTemp}°" else reading.condition,
                                        fontFamily = font,
                                        fontSize = if (compactDetail) 11.sp else 13.sp,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (settings.showHourlyForecast || settings.showMetrics) {
                                    Column(
                                        Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(if (compactDetail) 5.dp else 8.dp)
                                    ) {
                                        HorizontalDivider(color = Color.White.copy(alpha = .15f), thickness = 1.dp)
                                        if (settings.showHourlyForecast) {
                                            if (reading.nextHours.isNotEmpty()) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    reading.nextHours.take(4).forEach { hour ->
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(
                                                                reading.localHour(hour.timeMillis).orEmpty(),
                                                                fontFamily = font,
                                                                fontSize = 10.sp,
                                                                color = Color.White.copy(alpha = .76f),
                                                                maxLines = 1
                                                            )
                                                            WeatherSymbol(
                                                                hour.code,
                                                                weatherAccent(hour.code),
                                                                Modifier.padding(vertical = 2.dp).size(18.dp)
                                                            )
                                                            Text(
                                                                "${convertTemp(hour.celsius)}°",
                                                                fontFamily = font,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = Color.White,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    uiString(R.string.hourly_forecast_unavailable),
                                                    fontFamily = font,
                                                    fontSize = 11.sp,
                                                    color = Color.White.copy(alpha = .72f)
                                                )
                                            }
                                        }
                                        if (settings.showMetrics) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                WeatherMetric(uiString(R.string.humidity), "${reading.humidity}%", font, Modifier.weight(1f))
                                                WeatherMetric(uiString(R.string.wind), "${reading.windSpeedKph.roundToInt()} km/h", font, Modifier.weight(1f))
                                                WeatherMetric(uiString(R.string.rain), reading.rainChancePercent?.let { "$it%" } ?: "—", font, Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

internal fun weatherLayoutFor(widthDp:Float,heightDp:Float):Int {
    val width=widthDp.coerceAtLeast(0f);val height=heightDp.coerceAtLeast(0f)
    return when {
        height>width*1.4f&&height>=100f -> 3 // tall portrait
        width>height*1.35f&&width>=125f -> 2 // landscape
        width>=190f&&height>=145f -> 4 // detailed square / large tile
        width>=92f&&height>=82f -> 1 // compact square
        else -> 0
    }
}

internal fun weatherAccent(code:Int)=if(code==0)Color(0xFFFFD64A)else Color(0xFFD5E8BE)

@Composable private fun WeatherMetric(label:String,value:String,font:FontFamily,modifier:Modifier=Modifier){
    Column(modifier){Text(label,fontFamily=font,fontSize=9.sp,color=Color.White.copy(alpha=.58f),maxLines=1,overflow=TextOverflow.Ellipsis);Text(value,fontFamily=font,fontSize=10.sp,fontWeight=FontWeight.Medium,color=Color.White.copy(alpha=.94f),maxLines=1,overflow=TextOverflow.Ellipsis)}
}

@Composable private fun AnimatedBatteryPercent(battery: Int, fontSize: TextUnit, reducedMotion: Boolean, preview: Boolean, textAlign: TextAlign) {
    AnimatedContent(
        targetState = battery,
        transitionSpec = {
            if (reducedMotion || preview) fadeIn(snap()) togetherWith fadeOut(snap())
            else (fadeIn(tween(170)) + slideInVertically(tween(210)) { it / 3 }) togetherWith
                (fadeOut(tween(130)) + slideOutVertically(tween(170)) { -it / 3 })
        },
        label = "battery_percentage"
    ) { value ->
        Text(
            if (value < 0) uiString(R.string.battery_trio_unavailable) else "$value%",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false,
            textAlign = textAlign
        )
    }
}

@Composable private fun BatteryTrack(level: Float, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(Color.White.copy(alpha = .14f), cornerRadius = radius)
        val fill = size.width * level.coerceIn(0f, 1f)
        if (fill > 0f) drawRoundRect(color, size = Size(fill, size.height), cornerRadius = radius)
    }
}

@Composable private fun BatteryDeviceGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val stroke = (size.minDimension * 0.13f).coerceIn(1.2.dp.toPx(), 2.dp.toPx())
        val bodyW = size.width * 0.56f
        val bodyH = size.height * 0.86f
        val left = (size.width - bodyW) / 2f
        val top = (size.height - bodyH) / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.24f, bodyW * 0.24f),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.42f, top + bodyH * 0.18f),
            end = Offset(size.width * 0.58f, top + bodyH * 0.18f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable private fun BatteryRing(level: Float, color: Color, size: Dp, label: String, reducedMotion: Boolean, charging: Boolean) {
    val chargeAnim = if (charging && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "battery_ring_charge")
        transition.animateFloat(0f, 360f, infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart), label = "charge_sweep")
    } else null

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = (this.size.minDimension * .115f).coerceIn(3.dp.toPx(), 7.dp.toPx())
            val diameter = (this.size.minDimension - stroke).coerceAtLeast(1f)
            val origin = Offset((this.size.width - diameter) / 2, (this.size.height - diameter) / 2)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = origin,
                size = Size(diameter, diameter),
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            val baseSweep = 360f * level.coerceIn(0f, 1f)
            if (level > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = baseSweep,
                    useCenter = false,
                    topLeft = origin,
                    size = Size(diameter, diameter),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            if (chargeAnim != null) {
                // Continuous subtle charging sweep/fill animation overlay
                val sweepLen = 75f
                val currentAngle = -90f + chargeAnim.value
                drawArc(
                    color = Color.White.copy(alpha = 0.35f),
                    startAngle = currentAngle,
                    sweepAngle = sweepLen,
                    useCenter = false,
                    topLeft = origin,
                    size = Size(diameter, diameter),
                    style = Stroke(stroke * 0.85f, cap = StrokeCap.Round)
                )
            }
        }
        val glyphSize = (size.value * if (label.isNotBlank()) 0.20f else 0.34f).coerceIn(10f, 22f).dp
        if (label.isNotBlank() && size >= 54.dp) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (charging) {
                    ChargingBolt(Modifier.size(glyphSize), reducedMotion, color)
                } else {
                    BatteryDeviceGlyph(Modifier.size(glyphSize), Color.White.copy(alpha = 0.88f))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    label,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * .23f).coerceIn(11f, 20f).sp,
                    style = LocalTextStyle.current.copy(
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else if (label.isNotBlank()) {
            Text(
                label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * .22f).coerceIn(10f, 16f).sp,
                style = LocalTextStyle.current.copy(
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                softWrap = false
            )
            AnimatedVisibility(
                visible = charging,
                modifier = Modifier.align(Alignment.TopEnd),
                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(160)) + scaleIn(spring(dampingRatio = .65f, stiffness = 350f), initialScale = .45f),
                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(120))
            ) {
                ChargingBolt(Modifier.size((size.value * .25f).coerceAtLeast(11f).dp), reducedMotion, color)
            }
        } else {
            if (charging) {
                ChargingBolt(Modifier.size(glyphSize), reducedMotion, color)
            } else {
                BatteryDeviceGlyph(Modifier.size(glyphSize), Color.White.copy(alpha = 0.90f))
            }
        }
    }
}

@Composable internal fun SearchWidget() {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth
        val height = maxHeight
        val bounds = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(56.dp)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF1E1E24).copy(alpha = 0.66f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = bounds.padding(horizontal = 4.dp, vertical = 4.dp).heightIn(min = 48.dp)
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconSearch(color = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(minOf(20.dp, width, height)))
                if (width >= 130.dp) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        uiString(R.string.search),
                        modifier = Modifier.weight(1f),
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.80f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable internal fun QuickAppsWidget(a: MainActivity) {
    WidgetFrame {
        val width = maxWidth; val height = maxHeight
        val iconSize = minOf(42.dp, width, height)
        val count = (width.value / (iconSize.value + 8f)).toInt().coerceIn(1, 4)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            (a.dock.toList()+a.items.filter{it.kind=="app"}.map{it.key}+a.recentApps.toList()).distinct().filter{it !in a.hiddenApps}.mapNotNull{key->a.apps.find{it.key==key}}.take(count).forEach { app ->
                AppIcon(app, true, Modifier.size(iconSize).clickable { a.launch(app) })
            }
        }
    }
}

@Composable internal fun BuiltInWidgetCard(title: String, subtitle: String, onAdd: () -> Unit, favorite: Boolean? = null, onFavoriteToggle: () -> Unit = {}, sizeLabel: String = "2 × 2", compact: Boolean = false, content: @Composable () -> Unit) {
    val colors=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(),shape=KabirDesign.shape(KabirDesign.Radii.lg),color=colors.surfaceVariant,contentColor=colors.onSurface,border=BorderStroke(1.dp,colors.onSurface.copy(alpha=.08f))) {
        Column(Modifier.padding(if(compact) 8.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(if(compact) 96.dp else 120.dp).clip(KabirDesign.shape(KabirDesign.Radii.sm)).background(KabirDesign.chromeRaised).padding(if(compact) 0.dp else 6.dp), contentAlignment=if(compact) Alignment.Center else Alignment.TopStart) {
                // Widget art stays faithful to its home-screen appearance in both modes.
                MaterialTheme(colorScheme=KabirDesign.colors(colors,false,dark=true)){content()}
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)) {
                    Text(uiText(if(compact) title.substringAfter(" · ") else title),style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(compact) sizeLabel else uiText(subtitle),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(favorite!=null)IconButton(onClick=onFavoriteToggle,modifier=Modifier.testTag("widget_favorite_${title.lowercase().replace(' ', '_')}").semantics { contentDescription=uiFormat(if(favorite)R.string.unsave_title_widget else R.string.save_title_widget,"title" to title) }) {
                    HeartGlyph(color=if(favorite)colors.primary else colors.onSurfaceVariant,size=20.dp)
                }
            }
            PineGlassSecondaryButton(onClick=onAdd,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics { contentDescription=uiFormat(R.string.add_title_widget, "title" to title) }) {
                Text(uiString(if(compact) R.string.widget_picker_add else R.string.add_to_home),modifier=Modifier.weight(1f))
                if(!compact)Text(sizeLabel,style=MaterialTheme.typography.labelMedium)
            }
        }
    }
}

