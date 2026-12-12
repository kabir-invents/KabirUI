package com.kabirinvents.kabirlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.app.WallpaperManager
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun useNativeControlGlass(api: Int, highContrast: Boolean, savingPower: Boolean, allowEffects: Boolean) =
    api >= 33 && !highContrast && !savingPower && allowEffects

internal fun sameLauncherWallpaper(recorded: Int, actual: Int, style: Int): Boolean =
    recorded > 0 && recorded == actual && style != -1

private const val WALLPAPER_PROVENANCE = "glass_wallpaper_provenance"

/** Only record the ID returned by a successful launcher-owned wallpaper operation. */
internal fun Context.setLauncherWallpaper(image: Bitmap) {
    val manager = WallpaperManager.getInstance(this)
    val id = manager.setBitmap(image, null, true, WallpaperManager.FLAG_SYSTEM)
    getSharedPreferences(WALLPAPER_PROVENANCE, Context.MODE_PRIVATE).edit().putInt("id", id).apply()
}

/** External wallpaper remains visible through translucent chrome; never replace it with a stock image. */
@Composable
internal fun rememberLauncherOpticalMaterial(a: MainActivity): LauncherOpticalMaterial? {
    val pm = remember(a) { a.getSystemService(PowerManager::class.java) }
    val manager = remember(a) { WallpaperManager.getInstance(a) }
    var savingPower by remember(pm) { mutableStateOf(pm?.isPowerSaveMode == true) }
    var actualId by remember(manager) { mutableIntStateOf(-1) }
    var wallpaperRevision by remember(manager) { mutableIntStateOf(0) }
    DisposableEffect(a, pm, manager) {
        fun refresh() {
            savingPower = pm?.isPowerSaveMode == true
            if (Build.VERSION.SDK_INT >= 33) {
                actualId = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
            }
        }
        refresh()
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        a.lifecycle.addObserver(observer)
        val power = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }
        val wallpaper = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                refresh()
                wallpaperRevision++
            }
        }
        ContextCompat.registerReceiver(a, power, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(a, wallpaper, IntentFilter(Intent.ACTION_WALLPAPER_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            a.lifecycle.removeObserver(observer)
            a.unregisterReceiver(power)
            a.unregisterReceiver(wallpaper)
        }
    }
    if (Build.VERSION.SDK_INT < 33) return null
    val enabled = a.liquidGlassControls && useNativeControlGlass(Build.VERSION.SDK_INT, a.highContrast, savingPower, a.visualQuality.allowBlur)
    val style = a.wallpaperStyle
    val size = LocalWindowInfo.current.containerSize
    val homeMode = a.activeHomeModeId
    val photoRevision = a.wallpaperPhotoRevision
    val cache = remember(homeMode, style, size, actualId, wallpaperRevision, photoRevision) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(cache) {
        val current = actualId
        cache.value = withContext(Dispatchers.IO) {
            val recorded = a.getSharedPreferences(WALLPAPER_PROVENANCE, Context.MODE_PRIVATE).getInt("id", -1)
            if (!sameLauncherWallpaper(recorded, current, style) || size.width <= 0 || size.height <= 0) return@withContext null
            runCatching {
                LauncherWallpapers.selectedPreview(a, style, 360, (360f * size.height / size.width).toInt().coerceIn(200, 960))
            }.getOrNull()
        }
    }
    val bitmap = cache.value
    return remember(bitmap, enabled) { LauncherOpticalMaterial(bitmap, enabled) }
}

/** Bends the wallpaper layer behind the surface, never the labels or scrolling content above it. */
@Composable
internal fun Modifier.wallpaperLensSurface(
    image: Bitmap?,
    shape: Shape,
    tint: Color,
    radius: Dp? = null,
): Modifier {
    if (image == null || Build.VERSION.SDK_INT < 33) return this
    val window = LocalWindowInfo.current.containerSize
    if (window.width == 0 || window.height == 0) return this
    var origin by remember { mutableStateOf<Offset?>(null) }
    return clip(shape).onGloballyPositioned { origin = it.localToWindow(Offset.Zero) }
        .wallpaperLensPaint(image, origin, window, tint, radius)
}

@Composable
@RequiresApi(33)
private fun Modifier.wallpaperLensPaint(image: Bitmap, origin: Offset?, window: IntSize, tint: Color, radius: Dp? = null): Modifier {
    // Keep one native shader and texture per visible surface, even while the pill expands.
    val cachedShader = remember { lazy(LazyThreadSafetyMode.NONE) { runCatching { RuntimeShader(KABIR_CONTROL_LENS_AGSL) }.getOrNull() } }
    val texture = remember(image) { lazy(LazyThreadSafetyMode.NONE) { BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) } }
    val cachedPaint = remember(cachedShader) {
        lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = cachedShader.value } }
    }
    return drawWithCache {
        val shader = cachedShader.value ?: return@drawWithCache onDrawBehind { drawRect(tint) }
        val paint = cachedPaint.value
        shader.setInputShader("wallpaper", texture.value)
        val scale = maxOf(window.width.toFloat() / image.width, window.height.toFloat() / image.height)
        val sourceLeft = (window.width - image.width * scale) * .5f
        val sourceTop = (window.height - image.height * scale) * .5f
        shader.setFloatUniform("extent", size.width, size.height)
        shader.setFloatUniform("cornerRadius", radius?.toPx() ?: minOf(size.width, size.height) * .5f)
        shader.setFloatUniform("origin", (origin?.x ?: 0f) - sourceLeft, (origin?.y ?: 0f) - sourceTop)
        shader.setFloatUniform("scaleFactor", scale)
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        onDrawBehind {
            if (origin == null || !origin.x.isFinite() || !origin.y.isFinite()) drawRect(tint)
            else drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
        }
    }
}

private const val KABIR_CONTROL_LENS_AGSL = """
uniform shader wallpaper;
uniform float2 extent;
uniform float2 origin;
uniform float scaleFactor;
uniform float cornerRadius;
uniform half4 tint;

half4 main(float2 p) {
    float2 centered = p - extent * 0.5;
    float radius = clamp(cornerRadius, 0.1, min(extent.x, extent.y) * 0.5);
    float2 inner = max(extent * 0.5 - radius, 0.0);
    float2 q = abs(centered) - inner;
    float2 rounded = max(q, 0.0);
    float roundLength = length(rounded);
    float distanceToEdge = min(max(q.x, q.y), 0.0) + roundLength - radius;
    float edge = 1.0 - smoothstep(0.0, radius * 0.72, max(-distanceToEdge, 0.0));
    float2 normal = roundLength > 0.1
        ? (rounded / roundLength * sign(centered))
        : (q.x > q.y ? float2(sign(centered.x), 0.0) : float2(0.0, sign(centered.y)));
    float2 displaced = p - normal * edge * min(radius, 64.0) * 0.53;
    half3 source = wallpaper.eval((displaced + origin) / max(scaleFactor, 0.001)).rgb;
    half3 finalColor = mix(source * 0.86, tint.rgb, tint.a);
    half glint = half(edge * edge * (0.018 + 0.042 * clamp(-normal.y, 0.0, 1.0)));
    return half4(mix(finalColor, half3(1.0), glint), 1.0);
}
"""
