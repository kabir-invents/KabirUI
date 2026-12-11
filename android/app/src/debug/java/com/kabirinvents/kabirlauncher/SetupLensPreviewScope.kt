package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SetupLensPreviewScope(a: MainActivity, content: @Composable () -> Unit) {
    val enabled = a.intent?.getBooleanExtra(EXTRA_ENABLE_SETUP_LENS_PREVIEW, false) == true &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !a.highContrast &&
        a.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true
    if (!enabled) {
        content()
        return
    }
    val photo by produceState<Bitmap?>(null, a) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                a.assets.open("wallpapers/aurora.webp").use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                }
            }.getOrNull()
        }
    }
    val backdrop = rememberLayerBackdrop()
    val renderer = photo?.let { bitmap -> remember(backdrop, bitmap) { AuroraControlLens(backdrop, bitmap) } }
    CompositionLocalProvider(LocalSetupControlLens provides renderer, content = content)
}

/** Draw the one app-owned image; controls share its captured layer, with no polling or blur. */
private class AuroraControlLens(private val backdrop: LayerBackdrop, private val bitmap: Bitmap) : SetupControlLens {
    private var scene by mutableStateOf(Rect.Zero)
    private val image = bitmap.asImageBitmap()

    @Composable
    override fun Scene() {
        Box(Modifier.fillMaxSize().testTag("setup_adaptive_glass_scene")
            .layerBackdrop(backdrop).onGloballyPositioned { scene = it.boundsInRoot() }) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .36f)))
        }
    }

    @Composable
    override fun surface(shape: Shape, pressed: Boolean, isThumb: Boolean): SetupLensSurface {
        var bounds by remember { mutableStateOf(Rect.Zero) }
        val palette = remember(scene, bounds, pressed) {
            setupLensPalette(sampleArea(bounds), pressed)
        }
        val draw = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                lens(
                    refractionHeight = (if (isThumb) 9.dp else 13.dp).toPx(),
                    refractionAmount = (if (isThumb) 14.dp else 21.dp).toPx(),
                    depthEffect = true,
                    chromaticAberration = false,
                )
            },
            onDrawSurface = { drawRect(palette.tint) },
        )
        return SetupLensSurface(draw, palette.ink, palette.edge)
    }

    private fun sampleArea(target: Rect): Float {
        val source = scene
        if (source.width <= 0f || source.height <= 0f || target.width <= 0f) return 0f
        // Match ContentScale.Crop; sample multiple local points rather than global wallpaper colour.
        val scale = maxOf(source.width / bitmap.width, source.height / bitmap.height)
        val left = source.left + (source.width - bitmap.width * scale) * .5f
        val top = source.top + (source.height - bitmap.height * scale) * .5f
        var sum = 0f
        for (i in -1..1) for (j in -1..1) {
            val x = ((target.center.x + i * target.width * .28f - left) / scale).toInt().coerceIn(0, bitmap.width - 1)
            val y = ((target.center.y + j * target.height * .28f - top) / scale).toInt().coerceIn(0, bitmap.height - 1)
            val raw = Color(bitmap.getPixel(x, y))
            val scrimmed = Color(raw.red * .64f, raw.green * .64f, raw.blue * .64f, 1f)
            sum += scrimmed.luminance()
        }
        return sum / 9f
    }
}
