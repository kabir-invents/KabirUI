package com.kabirinvents.kabirlauncher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.widget.FrameLayout
import android.view.animation.PathInterpolator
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

/** Draw a short, GPU-friendly icon lift before Android takes over the app window. */
internal class AppLaunchMotion {
    private var animator: ValueAnimator? = null
    val running get() = animator != null
    internal var drewExpandedFrame = false
        private set

    fun start(source: View, launchBounds: Rect, icon: Bitmap, shape: Shape, launch: (Rect) -> Unit): Boolean {
        val layer = source as? FrameLayout ?: return false
        if (!layer.isAttachedToWindow || !layer.isShown) return false
        if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return false
        if (running) return true
        val origin = Rect(launchBounds)
        if (!origin.intersect(0, 0, source.width, source.height)) return false
        drewExpandedFrame = false
        val cx = origin.exactCenterX()
        val cy = origin.exactCenterY()
        fun expanded(scale: Float): RectF {
            val halfWidth = origin.width() * scale * .5f
            val halfHeight = origin.height() * scale * .5f
            return RectF(cx - halfWidth, cy - halfHeight, cx + halfWidth, cy + halfHeight)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val iconBox = RectF(0f, 0f, origin.width().toFloat(), origin.height().toFloat())
        val outline = shape.createOutline(Size(iconBox.width(), iconBox.height()), LayoutDirection.Ltr,
            Density(source.resources.displayMetrics.density))
        val clip = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        }.asAndroidPath()
        var scale = 1f
        val area = Rect().also { expanded(1.46f).roundOut(it) }
        val cue = object : View(source.context) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val state = canvas.save()
                canvas.translate(-area.left.toFloat(), -area.top.toFloat())
                canvas.scale(scale, scale, cx, cy)
                canvas.translate(origin.left.toFloat(), origin.top.toFloat())
                canvas.clipPath(clip)
                canvas.drawBitmap(icon, null, iconBox, paint)
                canvas.restoreToCount(state)
                if (scale >= 1.05f) drewExpandedFrame = true
            }
        }.apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            elevation = 24f * resources.displayMetrics.density
        }
        layer.addView(cue, FrameLayout.LayoutParams(area.width(), area.height()).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.LEFT
            leftMargin = area.left
            topMargin = area.top
        })
        val motion = ValueAnimator.ofFloat(1f, 1.42f).apply {
            duration = 135L
            interpolator = PathInterpolator(.16f, .7f, .24f, 1f)
            addUpdateListener {
                scale = it.animatedValue as Float
                cue.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) {
                        layer.removeView(cue)
                        animator = null
                    } else {
                        // Allow the final invalidation to draw before switching windows.
                        layer.postOnAnimation {
                            layer.postOnAnimation {
                                layer.removeView(cue)
                                animator = null
                                if (layer.isAttachedToWindow && layer.isShown) {
                                    val next = Rect()
                                    expanded(scale).roundOut(next)
                                    launch(next)
                                }
                            }
                        }
                    }
                }
            })
        }
        animator = motion
        layer.postOnAnimation { motion.start() }
        return true
    }
}
