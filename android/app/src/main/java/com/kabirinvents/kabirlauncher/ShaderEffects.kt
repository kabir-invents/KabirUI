package com.kabirinvents.kabirlauncher

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private const val LIQUID_CHROME_AGSL = """
    uniform shader composable;
    uniform float2 resolution;
    uniform float time;
    uniform float intensity;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float wave = sin(uv.x * 7.5 + time * 1.4) * cos(uv.y * 6.0 - time * 1.1);
        float2 warped = fragCoord + float2(wave, -wave) * (2.5 * intensity);
        half4 base = composable.eval(warped);
        if (base.a <= 0.01) {
            return base;
        }
        float sheenBand = smoothstep(0.35, 0.95, sin((uv.x * 1.3 + uv.y * 0.9) * 4.5 - time * 1.8 + wave * 0.6));
        float luma = dot(base.rgb, half3(0.299, 0.587, 0.114));
        half3 chrome = mix(base.rgb, half3(luma), 0.35 * intensity);
        chrome += half3(sheenBand * 0.24 * intensity) * base.a;
        return half4(clamp(chrome, 0.0, 1.0), base.a);
    }
"""

private const val LIQUID_GLASS_AGSL = """
    uniform shader composable;
    uniform float2 resolution;
    uniform float intensity;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float2 centered = uv - float2(0.5);
        float edgeX = smoothstep(0.32, 0.5, abs(centered.x));
        float edgeY = smoothstep(0.25, 0.5, abs(centered.y));
        float edge = max(edgeX, edgeY);
        float2 refractOffset = centered * (edge * 5.0 * intensity);
        half4 base = composable.eval(fragCoord - refractOffset);
        if (base.a <= 0.01) {
            return base;
        }
        float topRim = smoothstep(0.18, 0.0, uv.y) * 0.16 * intensity;
        float sideRim = edge * 0.08 * intensity;
        half3 glass = base.rgb + half3(topRim + sideRim) * base.a;
        return half4(clamp(glass, 0.0, 1.0), base.a);
    }
"""

/**
 * Renders the KabirUI logo with a monochrome liquid-chrome AGSL shader on Android 13+
 * when the performance slider and motion settings allow ambient effects.
 * Falls back to the static logo with zero shader overhead when performance is lowered.
 */
@Composable
internal fun LiquidChromeLogo(
    a: MainActivity?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val powerFactor = if (a != null) ((a.power - 1).coerceIn(0, 999) / 999f) else 0f
    val active = a != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !a.reducedMotion &&
        a.power > 1 &&
        powerFactor > 0f

    if (!active || a == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        KabirLogo(modifier = modifier, contentDescription = contentDescription)
        return
    }

    LiquidChromeLogoApi33(
        a = a,
        intensity = powerFactor,
        modifier = modifier,
        contentDescription = contentDescription,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LiquidChromeLogoApi33(
    a: MainActivity,
    intensity: Float,
    modifier: Modifier,
    contentDescription: String?,
) {
    var resumed by remember(a) {
        mutableStateOf(a.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(a) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = a.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        a.lifecycle.addObserver(observer)
        onDispose { a.lifecycle.removeObserver(observer) }
    }

    val phase = remember { Animatable(0f) }
    LaunchedEffect(resumed, intensity) {
        if (resumed) {
            while (true) {
                val durationMs = ((1f - phase.value) * 6000f / intensity.coerceAtLeast(0.25f))
                    .toInt()
                    .coerceAtLeast(1)
                phase.animateTo(1f, tween(durationMs, easing = LinearEasing))
                phase.snapTo(0f)
            }
        }
    }

    val shader = remember { RuntimeShader(LIQUID_CHROME_AGSL) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    Image(
        painter = painterResource(R.drawable.kabirui_icon_art),
        contentDescription = contentDescription,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .onSizeChanged { size = it }
            .graphicsLayer {
                if (size.width > 0 && size.height > 0) {
                    shader.setFloatUniform("resolution", size.width.toFloat(), size.height.toFloat())
                    shader.setFloatUniform("time", phase.value * 6.2831855f)
                    shader.setFloatUniform("intensity", intensity)
                    renderEffect = RenderEffect
                        .createRuntimeShaderEffect(shader, "composable")
                        .asComposeRenderEffect()
                }
            },
    )
}

/**
 * Applies a native Android 13+ AGSL liquid-glass edge refraction and specular rim highlight
 * when the performance slider and motion settings allow ambient effects.
 */
@Composable
internal fun Modifier.liquidGlass(a: MainActivity?): Modifier {
    val powerFactor = if (a != null) ((a.power - 1).coerceIn(0, 999) / 999f) else 0f
    val active = a != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !a.reducedMotion &&
        a.power > 1 &&
        powerFactor > 0f
    if (!active || a == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    val intensity = powerFactor
    val shader = remember { RuntimeShader(LIQUID_GLASS_AGSL) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    return this
        .onSizeChanged { size = it }
        .graphicsLayer {
            if (size.width > 0 && size.height > 0) {
                shader.setFloatUniform("resolution", size.width.toFloat(), size.height.toFloat())
                shader.setFloatUniform("intensity", intensity)
                renderEffect = RenderEffect
                    .createRuntimeShaderEffect(shader, "composable")
                    .asComposeRenderEffect()
            }
        }
}
