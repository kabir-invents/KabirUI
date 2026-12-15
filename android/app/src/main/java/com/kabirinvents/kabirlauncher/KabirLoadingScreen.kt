package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Step 1 loading screen: liquid-chrome AGSL K logo (with static KabirLogo fallback below API 33),
 * Canvas radial glow pulse, and a sliding white progress bar.
 * Gated by PerformanceScore (score <= 1 static, 2..599 static glow + linear bar, >= 600 full pulse/scale).
 */
@Composable
internal fun KabirLoadingOverlay(
    a: MainActivity,
    status: String? = null,
    modifier: Modifier = Modifier,
    scrimColor: Color = Color(0xFF090A0F).copy(alpha = 0.94f),
) {
    val reduced = a.reducedMotion || a.power <= 1
    val fullMotion = !reduced && a.visualQuality.allowAmbient // score >= 600

    val entrance = remember(fullMotion) { Animatable(if (fullMotion) 0f else 1f) }
    LaunchedEffect(fullMotion) {
        if (fullMotion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 420f))
        } else {
            entrance.snapTo(1f)
        }
    }

    val barSlide = if (!reduced) {
        rememberInfiniteTransition(label = "kabir_loading_bar").animateFloat(
            initialValue = -0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
            label = "bar_slide"
        ).value
    } else 0.275f

    Box(
        modifier
            .background(Color.Black)
            .testTag("kabir_loading_overlay"),
        contentAlignment = Alignment.Center
    ) {
        DataPixelArc(
            power = a.power,
            reducedMotion = a.reducedMotion,
            modifier = Modifier.fillMaxSize(),
            dimBands = listOf(0.46f..0.55f),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                Modifier.graphicsLayer {
                    val p = entrance.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = if (fullMotion) 0.84f + 0.16f * p else 1f
                    scaleX = s
                    scaleY = s
                }
            ) {
                LiquidChromeLogo(
                    a = a,
                    modifier = Modifier.size(84.dp),
                    contentDescription = "KabirUI"
                )
            }

            // Sliding white progress bar
            Box(
                Modifier
                    .width(156.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(68.dp)
                        .graphicsLayer {
                            translationX = barSlide * 156.dp.toPx()
                        }
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }

            if (!status.isNullOrBlank()) {
                Text(
                    text = status,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
