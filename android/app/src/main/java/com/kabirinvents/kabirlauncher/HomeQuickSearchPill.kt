package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val HOME_SEARCH_PILL_AREA = 58.dp

// Test previews already draw this same bitmap in the launcher window.
internal val LocalHomeSearchTestWallpaper = staticCompositionLocalOf<Bitmap?> { null }

internal fun homeSearchPillUsesFooter(items: List<HomeItem>, savedPage: Int, screenHeightDp: Int): Boolean =
    screenHeightDp >= 380 && items.none { it.kind == "search_bar" && it.page == savedPage }

@Composable
internal fun HomeQuickSearchPill(a: MainActivity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pixels = rememberControlLensWallpaper(a)
    val window = LocalWindowInfo.current.containerSize
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val glass = pixels != null && window.width > 0 && window.height > 0 && Build.VERSION.SDK_INT >= 33
    val brightness = remember(pixels, bounds, window) {
        if (pixels != null) homeLensSampleLuminance(pixels, bounds, window) else 0f
    }
    val palette = setupLensPalette(brightness, pressed)
    val paint = if (glass && pixels != null && Build.VERSION.SDK_INT >= 33) {
        Modifier.wallpaperLensPaint(pixels, bounds, window, palette.tint)
    } else {
        Modifier.background(if (pressed) Color(0xFF34373D) else Color(0xFF202329))
    }
    val ink = if (glass) palette.ink else Color.White
    val edge = if (a.highContrast) Color.White else if (glass) palette.edge else Color.White.copy(alpha = .30f)
    val label = uiString(R.string.search)
    Box(
        modifier.widthIn(min = if (a.largeTouchTargets) 112.dp else 96.dp, max = 160.dp)
            .heightIn(min = if (a.largeTouchTargets) 54.dp else 48.dp)
            .clip(CircleShape)
            .testTag("home_quick_search")
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Smaller visual pill, full accessible hit target around it.
        Box(
            Modifier.widthIn(min = 88.dp).heightIn(min = 34.dp)
                .clip(CircleShape)
                .then(if (glass) Modifier.testTag("home_search_refraction") else Modifier)
                .onGloballyPositioned { if (glass) bounds = it.boundsInWindow() }
                .then(paint)
                .border(if (a.highContrast) 2.dp else 1.dp, edge, CircleShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun rememberControlLensWallpaper(a: MainActivity): Bitmap? {
    val sample = LocalHomeSearchTestWallpaper.current
    LocalLauncherOptics.current?.let { return it.image }
    var savingPower by remember(a) { mutableStateOf(a.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true) }
    DisposableEffect(a) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                savingPower = a.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(a, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { a.unregisterReceiver(receiver) }
    }
    val supported = Build.VERSION.SDK_INT >= 33 && !a.highContrast &&
        (sample != null || a.visualQuality.allowBlur) &&
        !savingPower
    if (!supported) return null
    if (sample != null) return sample

    var changed by remember { mutableIntStateOf(0) }
    DisposableEffect(a) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { changed++ }
        }
        ContextCompat.registerReceiver(a, receiver, IntentFilter(Intent.ACTION_WALLPAPER_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { a.unregisterReceiver(receiver) }
    }
    val style = a.wallpaperStyle
    val size = LocalWindowInfo.current.containerSize
    val image by produceState<Bitmap?>(null, listOf(a.activeHomeModeId, style, size, changed, a.wallpaperPhotoRevision)) {
        value = null
        value = withContext(Dispatchers.IO) {
            if (size.width == 0 || size.height == 0) return@withContext null
            runCatching {
                val id = WallpaperManager.getInstance(a).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                if (style == -1 || !LauncherWallpapers.ownsHomeLensWallpaper(a, id)) null
                else LauncherWallpapers.selectedPreview(a, style, 360, (360f * size.height / size.width).toInt().coerceIn(200, 920))
            }.getOrNull() ?: LauncherWallpapers.bundledAurora(a)
        }
    }
    return image
}

private fun homeLensSampleLuminance(image: Bitmap, box: Rect, window: IntSize): Float {
    if (box.width <= 0f || window.width <= 0 || window.height <= 0) return 0f
    val cropScale = maxOf(window.width.toFloat() / image.width, window.height.toFloat() / image.height)
    val left = (window.width - image.width * cropScale) * .5f
    val top = (window.height - image.height * cropScale) * .5f
    var light = 0f
    for (i in -1..1) for (j in -1..1) {
        val x = ((box.center.x + box.width * .28f * i - left) / cropScale).toInt().coerceIn(0, image.width - 1)
        val y = ((box.center.y + box.height * .28f * j - top) / cropScale).toInt().coerceIn(0, image.height - 1)
        light += Color(image.getPixel(x, y)).luminance() * .70f
    }
    return light / 9f
}

internal fun hasWallpaperLens(image: Bitmap?): Boolean =
    image != null && Build.VERSION.SDK_INT >= 33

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
    var bounds by remember { mutableStateOf(Rect.Zero) }
    return clip(shape).onGloballyPositioned { bounds = it.boundsInWindow() }
        .wallpaperLensPaint(image, bounds, window, tint, radius)
}

@Composable
@RequiresApi(33)
private fun Modifier.wallpaperLensPaint(image: Bitmap, bounds: Rect, window: IntSize, tint: Color, radius: Dp? = null): Modifier {
    // Keep one native shader and texture per visible surface, even while the pill expands.
    val cachedShader = remember { lazy(LazyThreadSafetyMode.NONE) { RuntimeShader(HOME_SEARCH_LENS_AGSL) } }
    val texture = remember(image) { lazy(LazyThreadSafetyMode.NONE) { BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) } }
    val cachedPaint = remember(cachedShader) {
        lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = cachedShader.value } }
    }
    return drawWithCache {
        val shader = cachedShader.value
        val paint = cachedPaint.value
        shader.setInputShader("wallpaper", texture.value)
        val scale = maxOf(window.width.toFloat() / image.width, window.height.toFloat() / image.height)
        val sourceLeft = (window.width - image.width * scale) * .5f
        val sourceTop = (window.height - image.height * scale) * .5f
        shader.setFloatUniform("extent", size.width, size.height)
        shader.setFloatUniform("cornerRadius", radius?.toPx() ?: minOf(size.width, size.height) * .5f)
        shader.setFloatUniform("origin", bounds.left - sourceLeft, bounds.top - sourceTop)
        shader.setFloatUniform("scaleFactor", scale)
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        onDrawBehind {
            if (bounds.width <= 0f) drawRect(tint)
            else drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
        }
    }
}

private const val HOME_SEARCH_LENS_AGSL = """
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
    float2 displaced = p - normal * edge * radius * 0.43;
    half3 source = wallpaper.eval((displaced + origin) / max(scaleFactor, 0.001)).rgb;
    half3 finalColor = mix(source * 0.79, tint.rgb, tint.a);
    half glint = half(edge * edge * (0.035 + 0.065 * clamp(-normal.y, 0.0, 1.0)));
    return half4(mix(finalColor, half3(1.0), glint), 1.0);
}
"""
