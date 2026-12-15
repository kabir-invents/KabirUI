package com.kabirinvents.kabirlauncher

import android.app.ActivityOptions
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

internal fun MainActivity.captureLaunchIcon(bounds: ComposeRect) {
    launchIconBounds = bounds.takeIf { it.width >= 1f && it.height >= 1f }?.let {
        Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
    }
}

/** Read the live icon bounds on click without recomposing each drawer tile as it moves. */
internal class LaunchIconAnchor {
    var coordinates: LayoutCoordinates? = null
    fun capture(activity: MainActivity?) {
        if (activity != null) activity.captureLaunchIcon(
            coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: ComposeRect.Zero
        )
    }
}

/** Use the displayed icon as Android's opening thumbnail, not a second launcher animation. */
internal fun iconThumbnailOptions(source: View, bounds: Rect, icon: Bitmap, shape: Shape): ActivityOptions? {
    if (!source.isAttachedToWindow || bounds.isEmpty ||
        !Rect(0, 0, source.width, source.height).contains(bounds)) return null
    val size = Size(bounds.width().toFloat(), bounds.height().toFloat())
    val outline = shape.createOutline(size, LayoutDirection.Ltr, Density(source.resources.displayMetrics.density))
    val clip = when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
    }.asAndroidPath()
    val thumbnail = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
    Canvas(thumbnail).apply {
        clipPath(clip)
        val scale = maxOf(size.width / icon.width, size.height / icon.height)
        val width = icon.width * scale
        val height = icon.height * scale
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        drawBitmap(icon, null, RectF(left, top, left + width, top + height),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }
    return ActivityOptions.makeThumbnailScaleUpAnimation(source, thumbnail, bounds.left, bounds.top)
}
