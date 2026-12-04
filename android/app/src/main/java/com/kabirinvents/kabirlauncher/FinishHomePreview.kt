package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date

internal data class FinishWallpaper(val settled: Boolean = false, val image: ImageBitmap? = null)

@Composable
internal fun rememberFinishWallpaper(a: MainActivity, choice: Int): FinishWallpaper {
    val current = a.wallpaperStyle
    return key(choice, current, a.activeHomeModeId) {
        val state by produceState(FinishWallpaper(), choice, current, a.activeHomeModeId) {
            val image = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        choice == -1 && current == -1 -> null
                        choice == -1 || choice == PersonalWallpaper.STYLE || choice == 0 ->
                            LauncherWallpapers.bitmap(a, if (choice == -1) current else choice, 540, 960).asImageBitmap()
                        else -> RemoteWallpapers.preview(a, choice)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            value = FinishWallpaper(true, image)
        }
        state
    }
}

@Composable
internal fun FinishHomePreview(
    a: MainActivity,
    items: List<HomeItem>,
    dock: List<String>,
    columns: Int,
    rows: Int,
    wallpaper: FinishWallpaper,
    modifier: Modifier = Modifier,
    progress: () -> Float = { 1f },
    bottomOverlay: Dp = 130.dp,
    immersive: Boolean = true,
    selectedId: String? = null,
    onItem: ((HomeItem) -> Unit)? = null,
) {
    val motion = !a.reducedMotion && a.power != 0
    val scale by animateFloatAsState(if (immersive) 1f else .94f, if (motion) tween(550) else snap(), label = "Home preview framing")
    val now = remember { Date() }
    val battery = remember(a) {
        a.getSystemService(android.os.BatteryManager::class.java)
            ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
    }
    val installed = a.apps
    val modules = a.installedKabirUiModules
    val apps = remember(installed, modules) {
        (installed + KabirUiFeatureModules.drawerApps(modules)).associateBy { it.key }
    }
    BoxWithConstraints(
        modifier.fillMaxSize().clip(RoundedCornerShape(if (immersive) 0.dp else 22.dp))
            .background(Color(0xFF101E19)).graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        wallpaper.image?.let {
            Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = (progress() * 2f).coerceIn(0f, 1f) }, contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .22f)))
        val cellWidth = (maxWidth - 24.dp).coerceAtLeast(1.dp) / columns
        val hasDock = dock.any { it.isNotBlank() }
        val top = 72.dp.coerceAtMost(maxHeight * .2f)
        val dockHeight = if (hasDock) 56.dp.coerceAtMost(maxHeight * .16f) else 0.dp
        val bottom = bottomOverlay.coerceAtMost(maxHeight * .58f)
        val cellHeight = (maxHeight - top - bottom - dockHeight).coerceAtLeast(1.dp) / rows
        val iconSize = minOf(cellWidth * .64f, cellHeight * .60f, 54.dp)
        items.filter { it.page == 0 }.forEach { item ->
            key(item.id) {
                val x by androidx.compose.animation.core.animateDpAsState(
                    12.dp + cellWidth * item.x, if (motion) tween(360) else snap(), label = "Home item column"
                )
                val y by androidx.compose.animation.core.animateDpAsState(
                    top + cellHeight * item.y, if (motion) tween(360) else snap(), label = "Home item row"
                )
                val layer = if (item.kind == "app") .32f else .62f
                val selected = item.id == selectedId
                val shape = RoundedCornerShape(13.dp)
                val itemModifier = Modifier.offset(x, y).size(cellWidth * item.w, cellHeight * item.h)
                    .graphicsLayer {
                        alpha = ((progress() - layer) / (1f - layer)).coerceIn(0f, 1f)
                        translationY = (1f - alpha) * 14.dp.toPx()
                    }
                    .padding(3.dp).clip(shape)
                    .then(if (selected) Modifier.border(2.dp, Color(0xFFB5F6D8), shape) else Modifier)
                    .testTag("finish_home_item_${item.id}")
                    .then(if (onItem != null) Modifier.clickable { onItem(item) } else Modifier)
                Box(itemModifier, contentAlignment = Alignment.Center) {
                    when (item.kind) {
                        "app" -> apps[item.key]?.let { app ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AppIcon(app, a.round, Modifier.size(iconSize))
                                if (LocalPreviewLabels.current ?: a.labels) Text(
                                    a.appLabel(app), color = Color.White, fontSize = 11.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                )
                            }
                        }
                        "clock" -> ClockStyleFace(item.style, now, battery)
                        "battery" -> BatteryWidget(reducedMotion = true, style = item.style)
                        "weather" -> WeatherWidget(a.weather, a.weatherWidgetSettings(item), reducedMotion = true)
                        "search_bar" -> Text(uiString(R.string.search_apps_and_more), color = Color.White)
                        "quick_apps" -> Row { dock.mapNotNull(apps::get).forEach { AppIcon(it, a.round, Modifier.size(iconSize)) } }
                    }
                }
            }
        }
        if (hasDock) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = bottom)
                    .fillMaxWidth().height(dockHeight).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(24.dp)),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                dock.mapNotNull(apps::get).forEach { AppIcon(it, a.round, Modifier.size(minOf(38.dp, dockHeight * .78f))) }
            }
        }
    }
}

@Composable
internal fun ApplyingHomeOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize().background(Color(0xB2091711)).clickable(
            interactionSource = null, indication = null, onClick = {},
        ).testTag("applying_home_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color(0xEF1D3329)) {
            Text(
                "Applying your home…",
                Modifier.padding(horizontal = 24.dp, vertical = 19.dp).semantics { heading() },
                color = Color.White,
            )
        }
    }
}
