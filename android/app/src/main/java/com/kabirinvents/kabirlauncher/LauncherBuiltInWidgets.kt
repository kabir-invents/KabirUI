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

internal const val BATTERY_PREVIEW_PERCENT = 88

/** Stable samples in setup and the picker use the same faces as real home widgets. */
@Composable internal fun BatteryChoicePreview(style: Int, settings: BatteryWidgetSettings? = null) {
    val sample = BATTERY_PREVIEW_PERCENT
    // The editor can demonstrate the charging indicator; compare gallery faces at rest.
    val charging = settings != null
    val color = batteryWidgetColor(settings?.accent ?: 0, sample, charging)
    BatteryStyleFace(
        style, sample, charging,
        { sample / 100f }, { color },
        reducedMotion = true, showPercentage = settings?.showPercentage ?: true,
        showStatus = settings?.showStatus ?: false,
        showChargingIndicator = settings?.showChargingIndicator ?: true,
        surfaceAlpha = settings?.surfaceAlpha ?: 1f,
        compactAccent = color.takeUnless { settings == null || settings.accent == 0 }
    )
}

/** The same gauge draws in Widget Store, setup, and on home. */
@Suppress("UNUSED_PARAMETER")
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
    AdaptiveGaugeFace(battery, charging, level, fillColor, ring = false, reducedMotion = reducedMotion,
        showPercentage = showPercentage, showStatus = showStatus,
        showChargingIndicator = showChargingIndicator, opacity = surfaceAlpha)
}

@Suppress("UNUSED_PARAMETER")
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
    AdaptiveGaugeFace(battery, charging, level, fillColor, ring = true, reducedMotion = reducedMotion,
        showPercentage = showPercentage, showStatus = showStatus,
        showChargingIndicator = showChargingIndicator, opacity = surfaceAlpha)
}

@Suppress("UNUSED_PARAMETER")
@Composable internal fun WeatherWidget(
    reading: WeatherReading?,
    settings: WeatherWidgetSettings,
    stale: Boolean = false,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    AdaptiveWeatherFace(reading, settings, stale, modifier)
}

internal fun weatherLayoutFor(widthDp: Float, heightDp: Float): Int = when (weatherFaceShape(widthDp, heightDp)) {
    WidgetFaceShape.MINI -> 0
    WidgetFaceShape.SQUARE -> 1
    WidgetFaceShape.WIDE -> 2
    WidgetFaceShape.TALL -> 3
    WidgetFaceShape.DETAIL -> 4
}

internal fun weatherAccent(code: Int) = if (code == 0) Color(0xFFFFD64A) else Color(0xFFD5E8BE)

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

