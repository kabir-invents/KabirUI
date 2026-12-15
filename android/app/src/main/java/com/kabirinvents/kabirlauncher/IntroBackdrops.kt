package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

internal val IntroGeistSans = FontFamily(Font(R.font.geist_sans_variable))
internal val IntroGeistPixel = FontFamily(Font(R.font.geist_pixel_square))
internal val IntroSecondaryGrey = Color(0xFFA1A1AA)

/**
 * Monochrome Data Pixel Arc backdrop for the Step 4 Hero screen.
 * Off below 380, lower-density static between 380..749, full animated at 750+.
 */
@Composable
internal fun DataPixelArc(
    power: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    dimBands: List<ClosedFloatingPointRange<Float>> = listOf(0.42f..0.60f),
) {
    if (power < 380) return
    val animated = power >= 750 && !reducedMotion
    val phase = if (animated) {
        val transition = rememberInfiniteTransition(label = "data_pixel_arc")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arc_phase"
        )
        value
    } else {
        0.9f
    }

    val cols = if (power >= 750) 30 else 18
    val rows = if (power >= 750) 22 else 14

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val stepX = w / (cols + 1)
        val stepY = h / (rows + 1)
        val arcCenterX = w * 0.5f
        val arcCenterY = h * 0.66f
        val arcRadius = minOf(w, h) * 0.62f
        val bandThickness = minOf(w, h) * 0.30f

        for (r in 1..rows) {
            val y = r * stepY
            for (c in 1..cols) {
                val x = c * stepX
                val dx = x - arcCenterX
                val dy = y - arcCenterY
                val dist = kotlin.math.hypot(dx, dy)
                val bandDelta = kotlin.math.abs(dist - arcRadius) / bandThickness
                if (bandDelta > 1.9f || y > h * 0.88f) continue

                val gaussian = exp(-(bandDelta * bandDelta * 0.85f))
                val angle = kotlin.math.atan2(dy, dx)
                val wave = if (animated) {
                    0.65f + 0.35f * sin(angle * 4f - phase + r * 0.25f)
                } else {
                    0.80f + 0.20f * cos(angle * 3f)
                }
                val ny = y / h
                val textZoneMask = if (dimBands.any { ny in it }) 0.12f else 1f
                val alpha = (gaussian * wave * 0.78f * textZoneMask).coerceIn(0f, 0.82f)
                if (alpha < 0.04f) continue

                val radius = (2.2.dp.toPx() + gaussian * 2.4.dp.toPx())
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * Faint monochrome Wave Arcs backdrop for feature screens (Steps 5-7).
 * Full at 600+, fewer and slower below 600, static when reducedMotion is enabled.
 */
@Composable
internal fun WaveArcs(
    power: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val full = power >= 600
    val arcCount = if (full) 7 else 3
    val durationMs = if (full) 9600 else 13500
    val phase = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "wave_arcs")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        value
    } else {
        0.5f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val strokeWidth = 2.6.dp.toPx()

        for (i in 0 until arcCount) {
            val fraction = i.toFloat() / (arcCount - 1).coerceAtLeast(1)
            val baseY = h * (0.16f + fraction * 0.68f)
            val amp = h * (0.075f + 0.040f * sin(phase + i * 0.65f))
            val path = Path().apply {
                moveTo(-w * 0.08f, baseY + amp)
                cubicTo(
                    w * 0.28f,
                    baseY - amp * 1.45f,
                    w * 0.68f,
                    baseY + amp * 1.35f,
                    w * 1.08f,
                    baseY - amp * 0.65f
                )
            }
            val alpha = (0.24f + (1f - kotlin.math.abs(fraction - 0.5f) * 1.2f).coerceAtLeast(0f) * 0.26f)
            drawPath(
                path = path,
                color = Color.White.copy(alpha = alpha),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Per-letter hero title for Step 4 ("Meet KabirUI 6"):
 * "Meet" in Geist Sans Bold, "KabirUI 6" in Geist Pixel.
 * Full blur-to-sharp at power >= 120, rise + fade only below 120.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PerLetterHeroTitle(
    prefix: String,
    wordmark: String,
    power: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val useBlur = power >= 120 && !reducedMotion
    val tokens = remember(prefix, wordmark) {
        buildList {
            prefix.trim().split(" ").filter { it.isNotEmpty() }.forEach { word ->
                add(word to false)
            }
            wordmark.trim().split(" ").filter { it.isNotEmpty() }.forEach { word ->
                add(word to true)
            }
        }
    }

    var globalIndex = 0
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tokens.forEach { (word, isPixel) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                word.forEach { ch ->
                    val charIdx = globalIndex++
                    AnimatedHeroGlyph(
                        char = ch.toString(),
                        isPixel = isPixel,
                        index = charIdx,
                        useBlur = useBlur,
                        reducedMotion = reducedMotion
                    )
                }
            }
        }
        if (tokens.isEmpty()) {
            Spacer(Modifier.width(1.dp))
        }
    }
}

@Composable
private fun AnimatedHeroGlyph(
    char: String,
    isPixel: Boolean,
    index: Int,
    useBlur: Boolean,
    reducedMotion: Boolean
) {
    val anim = remember(char, index) { androidx.compose.animation.core.Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(char, index, reducedMotion) {
        if (reducedMotion) {
            anim.snapTo(1f)
        } else {
            delay(index * 42L)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520)
            )
        }
    }
    val p = anim.value
    val blurDp = if (useBlur) ((1f - p) * 10f).dp else 0.dp
    val glyphModifier = Modifier
        .graphicsLayer {
            alpha = p
            translationY = (1f - p) * 16.dp.toPx()
        }
        .let { if (blurDp > 0.2.dp) it.blur(blurDp) else it }

    val chromeBrush = remember {
        androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFD6E4FF),
                Color(0xFF94A3B8),
                Color(0xFFF8FAFC),
                Color(0xFFCBD5E1)
            )
        )
    }

    Text(
        text = char,
        style = androidx.compose.ui.text.TextStyle(
            brush = chromeBrush,
            fontFamily = if (isPixel) IntroGeistPixel else IntroGeistSans,
            fontWeight = if (isPixel) FontWeight.Normal else FontWeight.Bold,
            fontSize = if (isPixel) 36.sp else 35.sp,
            lineHeight = 42.sp,
            letterSpacing = if (isPixel) 0.sp else (-0.03).em,
            shadow = androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, 3f),
                blurRadius = 10f
            )
        ),
        modifier = glyphModifier
    )
}
