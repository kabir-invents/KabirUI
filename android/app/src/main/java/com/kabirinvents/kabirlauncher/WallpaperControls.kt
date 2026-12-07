package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class WallpaperSample(val id: Int, val name: String, val asset: String)

private val wallpaperSamples = listOf(
    WallpaperSample(90, "Aurora Eclipse", "aurora-eclipse"),
    WallpaperSample(83, "Jade Orbit", "jade-orbit"),
    WallpaperSample(85, "Glacial Mirror", "glacial-mirror")
)

@Composable
internal fun WallpaperHub(a: MainActivity, onBack: () -> Unit) {
    var marketOpen by rememberSaveable { mutableStateOf(false) }
    var collectionId by rememberSaveable { mutableStateOf<Int?>(null) }
    fun browse(id: Int? = null) {
        collectionId = id
        marketOpen = true
    }
    if (marketOpen) {
        WallpaperMarketScreen(a, onBack = { marketOpen = false }, initialSelection = collectionId, onApplied = { marketOpen = false })
        return
    }

    val style = a.wallpaperStyle
    val selected by key(style, a.wallpaperPhotoRevision, a.activeHomeModeId) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                runCatching { LauncherWallpapers.selectedPreview(a, style, 720, 1050)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    val collection by produceState(emptyList<Pair<WallpaperSample, ImageBitmap>>(), a) {
        value = withContext(Dispatchers.IO) {
            wallpaperSamples.mapNotNull { sample ->
                runCatching {
                    a.assets.open("wallpapers/${sample.asset}-720p.webp").use {
                        android.graphics.BitmapFactory.decodeStream(it)
                    }?.let { sample to it.asImageBitmap() }
                }.getOrNull()
            }
        }
    }
    // Decode a small bundled image on the first composition, independently of the collection.
    val aurora = remember(a.applicationContext) {
        a.assets.open("wallpapers/aurora.webp").use {
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            checkNotNull(android.graphics.BitmapFactory.decodeStream(it, null, options)).asImageBitmap()
        }
    }
    val hero = selected ?: aurora
    FocusedTheme(a) {
        FocusedPage(uiString(R.string.wallpaper_hub_title), onBack = onBack, plainBack = true) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    Surface(Modifier.fillMaxWidth().height((maxWidth * .9f).coerceIn(220.dp, 400.dp))
                        .testTag("wallpaper_hub_preview"), shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Box(Modifier.fillMaxSize()) {
                            Image(hero, null, Modifier.fillMaxSize().testTag(
                                    if (selected != null) "wallpaper_hub_selected" else "wallpaper_hub_sample"), contentScale = ContentScale.Crop)
                            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(
                                Brush.verticalGradient(listOf(Color.Transparent,
                                    Color.Black.copy(alpha = .94f))))
                                .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 14.dp)) {
                                Text(if (selected != null) uiText("KabirUI selection")
                                    else uiString(R.string.wallpaper_aurora_preview),
                                    color = Color.White, style = MaterialTheme.typography.labelMedium)
                                val title = if (selected != null) LauncherWallpapers.name(style) else "Aurora"
                                title?.let { Text(uiText(it), color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
                PineGlassButton(onClick = { browse() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(uiString(R.string.wallpaper_browse_collection))
                }
                PineGlassSecondaryButton(onClick = {
                    browse()
                    a.chooseWallpaperPhoto()
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(uiString(R.string.choose_photo))
                }
                if (collection.isNotEmpty()) {
                    Text(uiString(R.string.wallpaper_from_collection), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(collection.size) { index ->
                            val (entry, bitmap) = collection[index]
                            Surface(onClick = { browse(entry.id) }, modifier = Modifier.width(136.dp),
                                shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Column {
                                    Image(bitmap, null, Modifier.fillMaxWidth().height(78.dp), contentScale = ContentScale.Crop)
                                    Text(uiText(entry.name), Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
