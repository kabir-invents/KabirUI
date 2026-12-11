package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Use IDs outside the saved category namespace for virtual folders; they aren't move targets.
internal const val LIBRARY_SUGGESTIONS = "@suggestions"
internal const val LIBRARY_RECENT_INSTALLS = "@recently-added"
internal const val LIBRARY_HIDDEN = "@hidden"
private const val LIBRARY_CREATIVITY = "@creativity"
private val appLibraryMail = setOf("com.google.android.gm", "com.microsoft.office.outlook")
private val appLibraryCameras = setOf("com.android.camera2", "com.google.android.googlecamera", "com.sec.android.app.camera")

internal data class AppLibraryFolder(val id: String, val title: String, val apps: List<DeviceApp>)

internal data class AppLibraryPreview(val direct: List<DeviceApp>, val miniatures: List<DeviceApp>)

internal fun appLibraryPreview(apps: List<DeviceApp>): AppLibraryPreview =
    if (apps.size <= 4) AppLibraryPreview(apps, emptyList())
    else AppLibraryPreview(apps.take(3), apps.drop(3).take(4))

internal fun appLibraryFolders(
    apps: List<DeviceApp>,
    hidden: Set<String>,
    config: AppDrawerConfig,
    label: (DeviceApp) -> String,
    suggestionKeys: List<String>,
    installedTimes: Map<String, Long>,
    usageTimes: Map<String, Long>
): List<AppLibraryFolder> {
    val safe = AppDrawerStore.normalize(config)
    val visible = apps.filterNot { it.key in hidden }.distinctBy { it.key }
    val sorted = AppDrawerStore.sortApps(visible, safe.sortMode, label, installedTimes, usageTimes, safe.customOrder)
    val byKey = visible.associateBy { it.key }
    val suggestions = (suggestionKeys.mapNotNull(byKey::get) + sorted)
        .distinctBy { it.key.substringBefore('/') }.take(7)
    val newest = visible.asSequence().filter { (installedTimes[it.key.substringBefore('/')] ?: 0L) > 0L }
        .sortedWith(compareByDescending<DeviceApp> { installedTimes[it.key.substringBefore('/')] ?: 0L }
            .thenBy { label(it).lowercase(Locale.ROOT) }.thenBy { it.key })
        .distinctBy { it.key.substringBefore('/') }.take(7).toList()
    val buckets = sorted.groupBy { app ->
        val pkg = app.key.substringBefore('/').lowercase(Locale.ROOT)
        safe.categoryOverrides[app.key.substringBefore('/')] ?: when {
            pkg in appLibraryMail -> "communication"
            app.category == 3 || pkg in appLibraryCameras -> LIBRARY_CREATIVITY
            else -> AppDrawerStore.autoCategoryId(app)
        }
    }
    return buildList {
        if (suggestions.isNotEmpty()) add(AppLibraryFolder(LIBRARY_SUGGESTIONS, "", suggestions))
        if (newest.isNotEmpty()) add(AppLibraryFolder(LIBRARY_RECENT_INSTALLS, "", newest))
        if (safe.showCategoryButtons) {
            val categories = AppDrawerStore.categories(safe).filter { it.id != "all" }
            val defaultLibraryOrder = listOf("communication", "utilities", "media", "games")
            val ordered = if (safe.pageOrder == AppDrawerConfig.DEFAULT_PAGE_ORDER) {
                defaultLibraryOrder.mapNotNull { id -> categories.firstOrNull { it.id == id } }
            } else categories
            ordered.forEach { category ->
                buckets[category.id]?.let { add(AppLibraryFolder(category.id, category.title, it)) }
                if (category.id == "utilities") {
                    buckets[LIBRARY_CREATIVITY]?.let { add(AppLibraryFolder(LIBRARY_CREATIVITY, "", it)) }
                }
            }
        } else if (sorted.isNotEmpty()) {
            add(AppLibraryFolder("all", "", sorted))
        }
    }
}

@Composable
internal fun AppLibraryFolder.localizedLibraryTitle(): String = when (id) {
    LIBRARY_SUGGESTIONS -> uiString(R.string.app_library_suggestions)
    LIBRARY_RECENT_INSTALLS -> uiString(R.string.recently_added)
    LIBRARY_CREATIVITY -> uiString(R.string.app_library_creativity)
    LIBRARY_HIDDEN -> uiString(R.string.hidden_apps)
    "all" -> uiString(R.string.all_apps_2)
    "communication" -> uiString(R.string.app_library_social)
    "media" -> uiString(R.string.app_library_entertainment)
    else -> DrawerCategory(id, title, id in AppDrawerConfig.DEFAULT_PAGE_ORDER).localizedTitle()
}

/** Build one small texture per wallpaper off the UI thread, not every time the drawer opens. */
@Composable
internal fun rememberAppLibraryLens(wallpaper: Bitmap?): Bitmap? = key(wallpaper) {
    val image by produceState<Bitmap?>(null) {
        val source = wallpaper ?: return@produceState
        value = withContext(Dispatchers.Default) {
            fun height(width: Int) = ((source.height.toLong() * width) / source.width).toInt().coerceIn(1, 920)
            // The upsample avoids hard texel edges in the lens and softens the static backdrop.
            val coarse = Bitmap.createScaledBitmap(source, 56, height(56), true)
            Bitmap.createScaledBitmap(coarse, 360, height(360), true)
        }
    }
    image
}

@Composable
internal fun AppLibraryBackdrop(wallpaper: Bitmap?) {
    Box(Modifier.fillMaxSize().background(Color(0xFF121417))) {
        if (wallpaper != null) {
            val image = remember(wallpaper) { wallpaper.asImageBitmap() }
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .92f),
                .32f to Color.Black.copy(alpha = .52f),
                1f to Color.Black.copy(alpha = .38f),
            )
        ))
    }
}

@Composable
internal fun AppLibraryFolders(
    a: MainActivity,
    folders: List<AppLibraryFolder>,
    wallpaper: Bitmap?,
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    modifier: Modifier = Modifier,
    onOpen: (AppLibraryFolder) -> Unit,
    onLaunch: (DeviceApp) -> Unit,
    onHold: (DeviceApp) -> Unit,
) {
    val narrow = LocalConfiguration.current.screenWidthDp < 340
    val sidePadding = if (narrow) 14.dp else 20.dp
    val tilePadding = if (narrow) 10.dp else 12.dp
    LazyVerticalGrid(
        columns = GridCells.Fixed(2), state = state,
        modifier = modifier.fillMaxWidth().testTag("app_library_folders"),
        contentPadding = PaddingValues(start = sidePadding, end = sidePadding, top = 10.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(folders, key = { it.id }) { folder ->
            val title = folder.localizedLibraryTitle()
            val preview = remember(folder.apps) { appLibraryPreview(folder.apps) }
            val open = { onOpen(folder) }
            val openLabel = uiString(R.string.app_library_open_folder)
            val shape = RoundedCornerShape(26.dp)
            val nativeGlass = !a.highContrast && hasWallpaperLens(wallpaper)
            val material = if (nativeGlass) Modifier.wallpaperLensSurface(
                wallpaper, shape, Color(0xFF1A1D27).copy(alpha = .43f), 26.dp,
            ) else Modifier.background(if (a.highContrast) Color(0xFF222222) else Color(0xFF2B2D34), shape)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).then(material)
                        .border(if (a.highContrast) 2.dp else 1.dp,
                            Color.White.copy(alpha = if (a.highContrast) .80f else .26f), shape)
                        .padding(tilePadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(2) { row ->
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(2) { col ->
                                val index = 2 * row + col
                                val slot = Modifier.weight(1f).fillMaxHeight()
                                val app = preview.direct.getOrNull(index)
                                when {
                                    app != null -> AppLibraryDirectIcon(a, folder.id, app, slot, onLaunch, onHold)
                                    index == 3 && preview.miniatures.isNotEmpty() -> Column(
                                        slot.clip(RoundedCornerShape(12.dp))
                                            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = open)
                                            .semantics { contentDescription = title }
                                            .testTag("app_library_expand_${folder.id}"),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        repeat(2) { miniRow ->
                                            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                repeat(2) { miniCol ->
                                                    val miniApp = preview.miniatures.getOrNull(2 * miniRow + miniCol)
                                                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                                        if (miniApp != null) AppIcon(miniApp, a.round, Modifier.fillMaxSize().aspectRatio(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> Spacer(slot)
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = openLabel, onClick = open)
                        .testTag("app_library_folder_${folder.id}").padding(horizontal = 3.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLibraryDirectIcon(
    a: MainActivity,
    folderId: String,
    app: DeviceApp,
    modifier: Modifier,
    onLaunch: (DeviceApp) -> Unit,
    onHold: (DeviceApp) -> Unit,
) {
    val label = a.appLabel(app)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = remember(app.key) { LaunchIconAnchor() }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        if (pressed && !a.reducedMotion) .92f else 1f,
        if (a.reducedMotion) snap() else tween(145, easing = FastOutSlowInEasing),
        label = "library icon press",
    )
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.clip(shape)
        .then(if (focused) Modifier.border(2.dp, Color.White, shape) else Modifier)
        .onGloballyPositioned { bounds = it.boundsInWindow() }
        .combinedClickable(
            interactionSource = interaction, indication = null, role = Role.Button,
            onClick = { anchor.capture(a); onLaunch(app) },
            onLongClickLabel = uiFormat(R.string.app_options_for_label, "label" to label),
            onLongClick = { a.appMenuAnchor = bounds; onHold(app) },
        )
        .semantics { contentDescription = label }
        .testTag("app_library_icon_${folderId}_${app.key}"),
        contentAlignment = Alignment.Center,
    ) {
        val frameFraction = when (a.drawerConfig.density) {
            DrawerDensity.COMPACT -> .78f
            DrawerDensity.COMFORTABLE -> .93f
            DrawerDensity.LARGE -> 1f
        }
        AppIcon(app, a.round, Modifier.widthIn(max = 86.dp).fillMaxWidth(frameFraction).aspectRatio(1f)
            .graphicsLayer { scaleX = scale; scaleY = scale }.onGloballyPositioned { anchor.coordinates = it })
    }
}
