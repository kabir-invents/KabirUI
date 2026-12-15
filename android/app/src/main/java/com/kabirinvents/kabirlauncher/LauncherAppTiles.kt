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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Job
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@Composable fun AppIcon(app: DeviceApp, round: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val config = LocalPreviewIcons.current ?: activity?.iconConfig ?: IconConfig(shape = if(round) 1 else 0)
    val previewCustom = LocalModePreviewCustomizations.current
    val custom = (previewCustom ?: activity?.appCustomizations)?.get(app.key) ?: AppCustomization()
    val pack = LocalPreviewPack.current ?: activity?.iconPack ?: ""
    val featureId = KabirUiFeatureModules.idForAppKey(app.key)?.takeIf { KabirUiFeatureModules.isVirtualAppKey(app.key) }
    val iconShape = if(custom.shape>=0)custom.shape else config.shape
    val unmasked = iconShape != 0
    var icon by remember(app.key, pack, unmasked) { mutableStateOf(AppCatalog.getCachedIcon(app.key, pack, unmasked)) }
    var customIcon by remember(app.key,custom.iconUri){mutableStateOf(custom.iconUri.takeIf{it.isNotBlank()}?.let(AppCatalog::getCachedCustomIcon))}
    LaunchedEffect(app.key, pack, unmasked) {
        if(icon == null && featureId == null) icon = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { AppCatalog.loadIcon(context, app.key, pack, unmasked) }
    }
    LaunchedEffect(app.key,custom.iconUri){
        if(custom.iconUri.isNotBlank() && customIcon==null){
            customIcon=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){AppCatalog.loadCustomIcon(context,custom.iconUri)}
        }
    }
    val badges = LocalPreviewBadges.current ?: activity?.badgeConfig ?: BadgeConfig(enabled = false)
    val count = if(badges.enabled) NotificationBadges.counts[app.key.substringBefore('/')] ?: 0 else 0
    val shape = remember(iconShape) { launcherIconShape(iconShape) }
    BoxWithConstraints(modifier.graphicsLayer { scaleX = config.scale*custom.scale; scaleY = config.scale*custom.scale }) {
        if(customIcon!=null)Image(customIcon!!,contentDescription=activity?.appLabel(app)?:app.label,modifier=Modifier.fillMaxSize().clip(shape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
        else if(featureId!=null)KabirFeatureLogo(featureId,Modifier.fillMaxSize())
        else if(icon != null) Image(icon!!, contentDescription = activity?.appLabel(app)?:app.label, modifier = Modifier.fillMaxSize().clip(shape))
        else Box(Modifier.fillMaxSize().clip(shape).background(Color.White.copy(alpha = .1f)))
        if(count > 0 && maxWidth >= 24.dp) {
            val badgeScale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = if (activity?.reducedMotion == true) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "badge_pop"
            )
            val badgeColor = when(badges.color) { 1 -> Color(0xFFFF6969); 2 -> Color(0xFFB9ECA7); 3 -> Color(0xFFBCE5FF); 4 -> Color.White; else -> Color(0xFFEF532D) }
            val side = (if(badges.counts) minOf(20.dp,maxWidth*.4f) else minOf(10.dp,maxWidth*.24f)) * badges.size
            Box(Modifier.align(if(badges.position == 0) Alignment.TopEnd else Alignment.TopStart)
                .graphicsLayer { scaleX = badgeScale; scaleY = badgeScale }
                .height(side).widthIn(min = side).background(badgeColor,CircleShape).border(1.dp,Color(0xFF1A1A1A),CircleShape)
                .padding(horizontal = if (badges.counts && count > 9) 5.dp else 0.dp)
                .semantics { contentDescription = uiFormat(R.string.count_active_notifications, "count" to count) }, contentAlignment = Alignment.Center) {
                if(badges.counts) Text(if(count > 99) "99+" else "$count", color = if(badgeColor == Color(0xFFEF532D) || badgeColor.luminance() <= .45f) Color.White else Color(0xFF171717),
                    fontSize = (side.value * .55f / LocalDensity.current.fontScale).sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable internal fun BoxScope.DockRemoveBadge(onRemove: () -> Unit) {
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = 2.dp, end = 2.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(KabirDesign.chromeBackground.copy(alpha = .88f))
            .border(1.dp, Color.White.copy(alpha = .32f), CircleShape)
            .clickable(onClick = onRemove)
            .semantics { contentDescription = uiString(R.string.remove_from_dock) }
            .testTag("dock_remove"),
        contentAlignment = Alignment.Center
    ) {
        Text("×", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp)
    }
}

@Composable internal fun AppTile(app: DeviceApp, labels: Boolean, round: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit, onHold: (() -> Unit)? = null, labelColor:Color=Color.White, labelOverride:String?=null, iconSizeLimit: Dp = Dp.Unspecified) {
    val activity=androidx.activity.compose.LocalActivity.current as? MainActivity
    val custom=activity?.appCustomizations?.get(app.key)?:AppCustomization()
    val visibleLabel=labels && custom.showLabel
    val displayLabel=labelOverride?.takeIf{it.isNotBlank()}?:activity?.appLabel(app)?:app.label
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val editingHome = LocalHomeEditing.current
    val jiggle = if (editingHome && activity?.reducedMotion != true) {
        val phase = remember(app.key) { ((app.key.hashCode() % 7) + 3) * 18 }
        val transition = rememberInfiniteTransition(label = "edit_jiggle_${app.key}")
        transition.animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(tween(120 + phase, easing = LinearEasing), RepeatMode.Reverse),
            label = "jiggle"
        )
    } else null
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // Keep the press feedback on the icon, not the label or touch target.
    val reduceMotion = activity?.reducedMotion == true
    val tapScale by animateFloatAsState(
        targetValue = if (!reduceMotion && pressed) .94f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(
            durationMillis = if (pressed) 75 else 100,
            easing = FastOutSlowInEasing,
        ),
        label = "app_icon_press",
    )
    val iconCoordinates = remember(app.key) { arrayOfNulls<LayoutCoordinates>(1) }
    val handleClick: () -> Unit = {
        val iconBounds = iconCoordinates[0]?.takeIf { it.isAttached }?.boundsInWindow()
        activity?.launchIconBounds = iconBounds
            ?.takeIf { it.width >= 1f && it.height >= 1f }
            ?.let { android.graphics.Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt()) }
        onClick()
    }
    val indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.14f))
    val clickMod = if (onHold != null) Modifier.combinedClickable(
        interactionSource = interactionSource,
        indication = indication,
        onClick = handleClick,
        onLongClick = {
            activity?.appMenuAnchor = anchor
            performLauncherHaptic(haptic, activity, HapticFeedbackType.LongPress)
            onHold()
        }
    ) else Modifier.clickable(
        interactionSource = interactionSource,
        indication = indication,
        onClick = handleClick
    )
    BoxWithConstraints(
        modifier
            .onGloballyPositioned { anchor = it.boundsInWindow() }
            .graphicsLayer {
                rotationZ = jiggle?.value ?: 0f
            }
            .then(clickMod)
    ) {
        val compactCell = maxHeight < 56.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            BoxWithConstraints(Modifier.weight(1f, false).padding(if(compactCell) 1.dp else 2.dp), contentAlignment = Alignment.Center) {
                val size = minOf(if (iconSizeLimit != Dp.Unspecified) iconSizeLimit else if(compactCell) 24.dp else 62.dp, maxHeight, maxWidth)
                AppIcon(app, round, Modifier.size(size)
                    .onGloballyPositioned { iconCoordinates[0] = it }
                    .graphicsLayer { scaleX = tapScale; scaleY = tapScale })
            }
            if (visibleLabel) Text(displayLabel, fontSize = if(compactCell)9.sp else (11.5f * (activity?.iconConfig?.textScale ?: 1f)).sp,
                maxLines = if(compactCell)1 else 2, overflow=TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = labelColor,
                modifier = Modifier.padding(bottom = if(compactCell)2.dp else 5.dp))
        }
    }
}

/** Observe the initial pointer pass so an upward dismiss also works over child controls. */
