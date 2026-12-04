package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class WallpaperPage { ROOT, MARKET }

private data class WallpaperHubImage(val bitmap: ImageBitmap, val fromSelection: Boolean)

@Composable
internal fun WallpaperHub(a: MainActivity, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(WallpaperPage.ROOT) }
    if (page == WallpaperPage.MARKET) {
        WallpaperMarketScreen(a, { page = WallpaperPage.ROOT }, { page = WallpaperPage.ROOT })
        return
    }
    val style = a.wallpaperStyle
    val preview by key(style, a.wallpaperPhotoRevision, a.activeHomeModeId) {
        produceState<WallpaperHubImage?>(null) {
            value = withContext(Dispatchers.IO) {
                // Android does not expose a reliable bitmap of the system-managed wallpaper
                // to the launcher. A named catalog sample is not presented as that wallpaper.
                val selected = runCatching { LauncherWallpapers.selectedPreview(a, style, 240, 480) }.getOrNull()
                if (selected != null) WallpaperHubImage(selected.asImageBitmap(), true)
                else runCatching {
                    WallpaperHubImage(LauncherWallpapers.bitmap(a, 0, 240, 480).asImageBitmap(), false)
                }.getOrNull()
            }
        }
    }
    FocusedTheme(a) {
        val colors = MaterialTheme.colorScheme
        val ink = colors.onSurface
        FocusedPage(uiText("Wallpapers"), "", onBack = onBack) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("wallpaper_hub_preview"),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, ink.copy(alpha = if (a.highContrast) .32f else .13f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().background(
                            Brush.verticalGradient(listOf(ink.copy(alpha = .09f), ink.copy(alpha = .02f)))
                        ).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val frame = RoundedCornerShape(22.dp)
                        Surface(
                            Modifier.width(114.dp).height(194.dp),
                            shape = frame,
                            color = colors.surfaceVariant,
                            border = BorderStroke(2.dp, ink.copy(alpha = .32f))
                        ) {
                            Box(Modifier.fillMaxSize().clip(frame), contentAlignment = Alignment.Center) {
                                val image = preview
                                if (image != null) {
                                    Image(
                                        image.bitmap,
                                        null,
                                        Modifier.fillMaxSize().testTag(if (image.fromSelection) "wallpaper_hub_selected" else "wallpaper_hub_sample"),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            Brush.linearGradient(listOf(ink.copy(alpha = .18f), ink.copy(alpha = .03f)))
                                        ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SettingsNavGlyph(SettingsNavIcon.WALLPAPER, ink.copy(alpha = .64f), Modifier.size(34.dp))
                                    }
                                }
                            }
                        }
                        Text(
                            if (preview?.fromSelection == true) uiText("KabirUI selection") else if (style == -1) uiText("System wallpaper") else uiText("KabirUI selection"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        preview?.let { image ->
                            Text(
                                when {
                                    image.fromSelection -> uiText(LauncherWallpapers.name(style))
                                    style == -1 -> uiText("Current image unavailable. Showing Dusk as an example.")
                                    else -> uiText("Saved preview unavailable. Showing Dusk as an example.")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                NavigationCard(
                    title = uiString(R.string.change_wallpaper),
                    description = uiString(R.string.browse_wallpapers_or_pick_a_photo),
                    icon = SettingsNavIcon.MARKET,
                    onClick = { page = WallpaperPage.MARKET }
                )
            }
        }
    }
}
