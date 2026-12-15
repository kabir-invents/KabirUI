package com.kabirinvents.kabirlauncher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun StartupLoadingOverlay(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    val enterAlpha = remember { Animatable(0f) }
    val enterScale = remember { Animatable(0.82f) }

    LaunchedEffect(Unit) {
        launch { enterAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        launch { enterScale.animateTo(1.0f, tween(800, easing = FastOutSlowInEasing)) }
        delay(1000L)
        visible = false
        delay(600L)
        onFinished()
    }

    val infinite = rememberInfiniteTransition(label = "startup_loading")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_alpha",
    )
    val barProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bar_slide",
    )

    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val power = activity?.power ?: 500
    val reducedMotion = activity?.reducedMotion ?: false

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(600)),
        modifier = Modifier.fillMaxSize().zIndex(200f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
                .testTag("startup_loading_screen"),
            contentAlignment = Alignment.Center,
        ) {
            DataPixelArc(
                power = power,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxSize(),
                dimBands = listOf(0.42f..0.60f),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = glowAlpha * enterAlpha.value),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = size.minDimension * 0.55f,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.kabirui_submark),
                        contentDescription = "KabirUI",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(96.dp)
                            .alpha(enterAlpha.value)
                            .graphicsLayer {
                                val combined = enterScale.value * pulseScale
                                scaleX = combined
                                scaleY = combined
                            },
                    )
                }
                Spacer(Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    val segmentWidthDp = 36.dp
                    val travelDp = 120.dp - segmentWidthDp
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((travelDp.toPx() * barProgress).roundToInt(), 0) }
                            .width(segmentWidthDp)
                            .height(2.dp)
                            .background(Color.White),
                    )
                }
            }
        }
    }
}
