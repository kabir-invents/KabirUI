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

@Composable internal fun IconSearch(color: Color = Color.White, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.32f
        val center = Offset(size.width * 0.40f, size.height * 0.40f)
        drawCircle(color = color, radius = r, center = center, style = Stroke(width = 2.dp.toPx()))
        drawLine(color = color, start = Offset(center.x + r * 0.7f, center.y + r * 0.7f), end = Offset(size.width * 0.88f, size.height * 0.88f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable internal fun IconChatCategory(color: Color = Color.White, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width * 0.75f
        val h = size.height * 0.60f
        val top = size.height * 0.18f
        val left = size.width * 0.12f
        drawRoundRect(color = color, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(width = 1.8f.dp.toPx()))
        val dotR = 1.2f.dp.toPx()
        val cy = top + h / 2f
        drawCircle(color = color, radius = dotR, center = Offset(left + w * 0.3f, cy))
        drawCircle(color = color, radius = dotR, center = Offset(left + w * 0.5f, cy))
        drawCircle(color = color, radius = dotR, center = Offset(left + w * 0.7f, cy))
    }
}

@Composable internal fun IconMediaCategory(color: Color = Color.White, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.22f)
            lineTo(size.width * 0.78f, size.height * 0.50f)
            lineTo(size.width * 0.32f, size.height * 0.78f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = 1.8f.dp.toPx(), join = StrokeJoin.Round))
    }
}

@Composable internal fun IconGamesCategory(color: Color = Color.White, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val rect = Rect(size.width * 0.12f, size.height * 0.25f, size.width * 0.88f, size.height * 0.75f)
        drawRoundRect(color = color, topLeft = rect.topLeft, size = rect.size, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(width = 1.8f.dp.toPx()))
        val cx = rect.left + rect.width * 0.28f
        val cy = rect.top + rect.height * 0.50f
        drawLine(color = color, start = Offset(cx - 4.dp.toPx(), cy), end = Offset(cx + 4.dp.toPx(), cy), strokeWidth = 1.8f.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(cx, cy - 4.dp.toPx()), end = Offset(cx, cy + 4.dp.toPx()), strokeWidth = 1.8f.dp.toPx(), cap = StrokeCap.Round)
        val bx = rect.left + rect.width * 0.72f
        drawCircle(color = color, radius = 1.8f.dp.toPx(), center = Offset(bx, cy - 3.dp.toPx()))
        drawCircle(color = color, radius = 1.8f.dp.toPx(), center = Offset(bx + 3.dp.toPx(), cy))
    }
}

@Composable internal fun IconUtilsCategory(color: Color = Color.White, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val s = 5.5f.dp.toPx()
        val g = 4.dp.toPx()
        val startX = (size.width - (s * 2 + g)) / 2f
        val startY = (size.height - (s * 2 + g)) / 2f
        for (row in 0..1) for (col in 0..1) {
            drawRoundRect(color = color, topLeft = Offset(startX + col * (s + g), startY + row * (s + g)), size = Size(s, s), cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(width = 1.6f.dp.toPx()))
        }
    }
}

@Composable internal fun IconAllAppsCategory(color: Color = Color.White, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val r = 2.dp.toPx()
        val g = 4.5f.dp.toPx()
        val startX = (size.width - (r * 4 + g)) / 2f
        val startY = (size.height - (r * 4 + g)) / 2f
        for (row in 0..1) for (col in 0..1) {
            drawCircle(color = color, radius = r, center = Offset(startX + col * (r * 2 + g) + r, startY + row * (r * 2 + g) + r))
        }
    }
}

@Composable internal fun IconEyeHidden(color: Color = Color.White, isHidden: Boolean = false, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val rx = size.width * 0.38f
        val ry = size.height * 0.22f
        val path = Path().apply {
            moveTo(center.x - rx, center.y)
            quadraticTo(center.x, center.y - ry * 1.8f, center.x + rx, center.y)
            quadraticTo(center.x, center.y + ry * 1.8f, center.x - rx, center.y)
        }
        drawPath(path = path, color = color, style = Stroke(width = 1.8f.dp.toPx()))
        drawCircle(color = color, radius = 3.2f.dp.toPx(), center = center)
        if (isHidden) {
            drawLine(color = color, start = Offset(size.width * 0.22f, size.height * 0.22f), end = Offset(size.width * 0.78f, size.height * 0.78f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable fun shimmerBrush(showShimmer: Boolean = true, targetValue: Float = 1000f): Brush {
    return if (showShimmer) {
        val shimmerColors = listOf(
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.06f)
        )
        val transition = rememberInfiniteTransition(label = "shimmer")
        val translateAnimation by transition.animateFloat(
            initialValue = 0f,
            targetValue = targetValue,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_anim"
        )
        Brush.linearGradient(
            colors = shimmerColors,
            start = Offset(translateAnimation - 300f, translateAnimation - 300f),
            end = Offset(translateAnimation, translateAnimation)
        )
    } else {
        Brush.linearGradient(colors = listOf(Color.Transparent, Color.Transparent))
    }
}

@Composable internal fun SkeletonAppTile(round: Boolean, modifier: Modifier = Modifier) {
    val brush = shimmerBrush()
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(modifier = Modifier.size(52.dp).clip(if (round) CircleShape else RoundedCornerShape(16.dp)).background(brush))
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.width(48.dp).height(10.dp).clip(RoundedCornerShape(4.dp)).background(brush))
    }
}

