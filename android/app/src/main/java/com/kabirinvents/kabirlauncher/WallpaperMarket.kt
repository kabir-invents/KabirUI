package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class WallpaperResolution(val label: String, val width: Int, val height: Int)
internal val wallpaperResolutions = listOf(
    WallpaperResolution("720p", 720, 1280),
    WallpaperResolution("1080p", 1080, 1920),
    WallpaperResolution("2K", 1440, 2560),
    WallpaperResolution("4K", 2160, 3840)
)

private enum class MarketPage { GALLERY, DETAIL, RESOLUTION, STUDIO }

internal fun filterWallpaperEntries(
    entries: List<LauncherWallpapers.MarketItem>,
    category: String,
    query: String,
    favoriteIds: Set<Int> = emptySet()
): List<LauncherWallpapers.MarketItem> {
    val needle = query.trim()
    return entries.filter { entry ->
        (category == "All" || (category == "Favorites" && entry.id in favoriteIds) || entry.category.equals(category, ignoreCase = true)) &&
            (needle.isEmpty() || entry.name.contains(needle, ignoreCase = true) ||
                entry.category.contains(needle, ignoreCase = true) ||
                entry.subtitle.contains(needle, ignoreCase = true))
    }
}

@Composable
internal fun WallpaperMarketContent(
    a: MainActivity,
    selected: Int,
    onSelect: (Int) -> Unit,
    onApply: (Int, WallpaperResolution) -> Unit,
    onBack: () -> Unit = {},
    onPickPhoto: (() -> Unit)? = null,
    resolution: Int = a.wallpaperResolution,
    onResolution: (Int) -> Unit = { a.wallpaperResolution = it; a.save() },
    footer: (@Composable () -> Unit)? = null,
    applying: Boolean = false,
    applyError: String? = null,
    onPreviewChange: () -> Unit = {},
    offerAppAurora: Boolean = false,
    backdrop: (@Composable BoxScope.() -> Unit)? = null
) {
    val marketPrefs = remember(a) { a.getSharedPreferences("wallpaper_market_memory", android.content.Context.MODE_PRIVATE) }
    var category by remember { mutableStateOf(marketPrefs.getString("last_category", "All") ?: "All") }
    LaunchedEffect(category) { marketPrefs.edit().putString("last_category", category).apply() }
    var search by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableStateOf(MarketPage.GALLERY) }
    var detail by rememberSaveable { mutableIntStateOf(selected.coerceAtLeast(0)) }
    var studioSettings by remember(a.activeHomeModeId) { mutableStateOf(a.currentWallpaperStudioSettings()) }
    var studioError by remember { mutableStateOf<String?>(null) }
    var studioPreparing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val compactLandscape = configuration.screenWidthDp >= 600 && configuration.screenHeightDp < 600
    val res = wallpaperResolutions[resolution.coerceIn(0, wallpaperResolutions.lastIndex)]
    var catalogItems by remember { mutableStateOf(LauncherWallpapers.marketItems) }
    var catalogLoading by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = marketPrefs.getInt("scroll_index", 0),
        initialFirstVisibleItemScrollOffset = marketPrefs.getInt("scroll_offset", 0)
    )
    LaunchedEffect(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset) {
        marketPrefs.edit()
            .putInt("scroll_index", gridState.firstVisibleItemIndex)
            .putInt("scroll_offset", gridState.firstVisibleItemScrollOffset)
            .apply()
    }
    LaunchedEffect(a.wallpaperPhotoRevision, a.activeHomeModeId) {
        if (PersonalWallpaper.hasPending(a, a.activeHomeModeId)) {
            onSelect(PersonalWallpaper.STYLE)
            studioSettings = a.currentWallpaperStudioSettings()
            studioError = null
            page = MarketPage.STUDIO
        }
    }
    LaunchedEffect(refresh) {
        catalogLoading = true; catalogError = null
        try {
            withContext(Dispatchers.IO) { RemoteWallpapers.loadCatalog(a) }
            catalogItems = LauncherWallpapers.marketItems
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { catalogError = "Couldn’t load wallpapers. Check your connection and retry." }
        finally { catalogLoading = false }
    }
    val entry = catalogItems.firstOrNull { it.id == detail }

    fun back() {
        if (applying || studioPreparing) return
        onPreviewChange()
        when (page) {
            MarketPage.GALLERY -> onBack()
            MarketPage.DETAIL -> page = MarketPage.GALLERY
            MarketPage.RESOLUTION -> page = MarketPage.DETAIL
            MarketPage.STUDIO -> page = MarketPage.GALLERY
        }
    }

    fun applyStudioPhoto() {
        if (studioPreparing) return
        studioPreparing = true
        studioError = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { PersonalWallpaper.renderStudio(a, a.activeHomeModeId, studioSettings) }
                a.updateWallpaperStudioSettings(studioSettings)
                a.save()
                if (footer != null) page = MarketPage.GALLERY
                onSelect(PersonalWallpaper.STYLE)
                onApply(PersonalWallpaper.STYLE, wallpaperResolutions[resolution.coerceIn(0, wallpaperResolutions.lastIndex)])
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                studioError = uiString(R.string.wallpaper_prepare_error)
            } finally {
                studioPreparing = false
            }
        }
    }

    FocusedTheme(a) {
        FocusedPage(
            when (page) {
                MarketPage.GALLERY -> "Wallpaper Market"
                MarketPage.RESOLUTION -> "Image size"
                MarketPage.DETAIL -> entry?.name ?: "Wallpaper"
                MarketPage.STUDIO -> "Wallpaper Studio"
            },
            when (page) {
                MarketPage.STUDIO -> "Adjust crop, brightness, and color."
                else -> ""
            },
            onBack = { back() },
            compactTitle = page == MarketPage.GALLERY || page == MarketPage.STUDIO,
            backdrop = backdrop,
            footer = when (page) {
                MarketPage.GALLERY -> footer
                MarketPage.STUDIO -> ({
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (studioError ?: applyError)?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                        PremiumButton(if (studioPreparing || applying) uiString(R.string.preparing_wallpaper) else uiFormat(R.string.wallpaper_apply_to_mode, "mode" to a.activeHomeModeName), ::applyStudioPhoto, enabled = !studioPreparing && !applying)
                    }
                })
                else -> null
            }
        ) {
            when (page) {
                MarketPage.GALLERY -> {
                    val entries = filterWallpaperEntries(catalogItems, category, search, a.wallpaperFavorites)
                    val controls: @Composable ColumnScope.() -> Unit = {
                        WallpaperSearchField(search, { search = it.take(64) })
                        WallpaperFilters(category, listOf("All", "Favorites") + catalogItems.map { it.category }.distinct()) {
                            category = it
                        }
                        if (offerAppAurora) WallpaperSourceAction(
                            "Aurora", selected == LauncherWallpapers.APP_AURORA, !applying,
                            { onSelect(LauncherWallpapers.APP_AURORA) }, Modifier.fillMaxWidth()
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WallpaperSourceAction(
                                "Keep current",
                                selected == -1,
                                !applying,
                                {
                                    onPreviewChange()
                                    onSelect(-1)
                                    if (footer == null) onApply(-1, res)
                                },
                                Modifier.weight(1f)
                            )
                            if (onPickPhoto != null) {
                                WallpaperSourceAction(
                                    if (selected == PersonalWallpaper.STYLE) "Change photo" else "Choose photo",
                                    false,
                                    !applying,
                                    onPickPhoto,
                                    Modifier.weight(1f)
                                )
                            }
                        }
                        if (onPickPhoto != null && selected == PersonalWallpaper.STYLE &&
                            PersonalWallpaper.hasPendingOrSaved(a, a.activeHomeModeId)
                        ) {
                            PineGlassSecondaryButton(onClick = {
                                onPreviewChange()
                                studioSettings = a.currentWallpaperStudioSettings()
                                studioError = null
                                page = MarketPage.STUDIO
                            }, enabled = !applying, modifier = Modifier.testTag("wallpaper_open_studio")) {
                                Text(uiString(R.string.edit) + " · " + uiString(R.string.your_photo))
                            }
                        }
                        (applyError ?: a.wallpaperPhotoError)?.let {
                            Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        if (catalogLoading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 4.dp))
                        catalogError?.let { message ->
                            Text(uiText(message), color = MaterialTheme.colorScheme.error)
                            PineGlassSecondaryButton(onClick = { refresh++ }) { Text(uiString(R.string.retry)) }
                        }
                    }
                    val wallpaperGrid: @Composable (Modifier) -> Unit = { gridModifier ->
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(if (configuration.screenHeightDp <= 700) 128.dp else 140.dp),
                            state = gridState,
                            modifier = gridModifier.fillMaxWidth().testTag("wallpaper_catalog_grid"),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (entries.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        when {
                                            category == "Favorites" && a.wallpaperFavorites.isEmpty() -> uiString(R.string.wallpaper_favorites_empty)
                                            search.isBlank() -> uiString(R.string.wallpaper_category_empty)
                                            else -> uiFormat(R.string.wallpaper_search_empty, "query" to search.trim())
                                        },
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            items(entries, key = { it.id }) { item ->
                                WallpaperMarketTile(
                                    a = a,
                                    item = item,
                                    selected = selected == item.id,
                                    favorite = item.id in a.wallpaperFavorites,
                                    resolution = resolution,
                                    compact = configuration.screenHeightDp <= 700,
                                    onSelect = {
                                        if (!applying) {
                                            onPreviewChange()
                                            detail = item.id
                                            if (!RemoteWallpapers.hasResolution(item.id, resolution)) {
                                                onResolution(wallpaperResolutions.indices.firstOrNull { RemoteWallpapers.hasResolution(item.id, it) } ?: 0)
                                            }
                                            page = MarketPage.DETAIL
                                        }
                                    },
                                    onFavorite = { a.setWallpaperFavorite(item.id, item.id !in a.wallpaperFavorites) }
                                )
                            }
                        }
                    }
                    if (compactLandscape) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(
                                Modifier.weight(.38f).fillMaxHeight().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                content = controls
                            )
                            wallpaperGrid(Modifier.weight(.62f).fillMaxHeight())
                        }
                    } else {
                        controls()
                        // This nested page's weighted lazy grid can resolve to 0x0 on compact
                        // windows. Give it a bounded height so the wallpaper cards stay visible.
                        wallpaperGrid(Modifier.fillMaxWidth().weight(1f).heightIn(min = 48.dp))
                    }
                }
                MarketPage.DETAIL -> {
                    val preview: @Composable () -> Unit = {
                        WallpaperApplyPreview(a, detail, applying, applyError) {
                            onSelect(detail)
                            onApply(detail, res)
                            if (footer != null) page = MarketPage.GALLERY
                        }
                    }
                    val options: @Composable () -> Unit = {
                        entry?.subtitle?.takeIf { it.isNotBlank() }?.let {
                            Text(uiText(it), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
                        }
                        NavigationCard(uiString(R.string.resolution), "${res.label} (${res.width} × ${res.height}, ${RemoteWallpapers.sizeLabel(detail, resolution)})") {
                            if (!applying) page = MarketPage.RESOLUTION
                        }
                        if (entry != null) SelectionCard(uiString(R.string.save_wallpaper), entry.id in a.wallpaperFavorites, { a.setWallpaperFavorite(entry.id, entry.id !in a.wallpaperFavorites) }, "Keep it in Favorites.")
                    }
                    if (compactLandscape) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(.48f).fillMaxHeight().verticalScroll(rememberScrollState()).testTag("wallpaper_market_detail_preview")) { preview() }
                            Column(Modifier.weight(.52f).fillMaxHeight().verticalScroll(rememberScrollState()).testTag("wallpaper_market_detail_actions")) { options() }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp).testTag("wallpaper_market_detail_scroll"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            preview()
                            options()
                        }
                    }
                }
                MarketPage.RESOLUTION -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("wallpaper_resolution_scroll")) {
                    wallpaperResolutions.forEachIndexed { index, item ->
                        if (!RemoteWallpapers.hasResolution(detail, index)) return@forEachIndexed
                        SelectionCard(item.label, resolution == index, { onResolution(index) }, "${item.width} × ${item.height} (${RemoteWallpapers.sizeLabel(detail, index)})")
                    }
                }
                MarketPage.STUDIO -> WallpaperStudioEditor(
                    a = a,
                    settings = studioSettings,
                    onSettings = { studioSettings = it.normalized(); studioError = null }
                )
            }
        }
    }
}

@Composable
private fun WallpaperStudioEditor(
    a: MainActivity,
    settings: WallpaperStudioSettings,
    onSettings: (WallpaperStudioSettings) -> Unit
) {
    val previewNow = remember { Date() }
    val previewTime = remember(previewNow) { SimpleDateFormat("h:mm", Locale.getDefault()).format(previewNow) }
    val previewDate = remember(previewNow) { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(previewNow).uppercase(Locale.getDefault()) }
    val modeId = a.activeHomeModeId
    val screenAspect = a.resources.displayMetrics.widthPixels.coerceAtLeast(1).toFloat() / a.resources.displayMetrics.heightPixels.coerceAtLeast(1)
    val configuration = LocalConfiguration.current
    val tabletLayout = configuration.screenWidthDp >= 720 && configuration.screenHeightDp >= 480
    val compactLayout = !tabletLayout && configuration.screenHeightDp <= 420
    val compactPreviewHeight = (configuration.screenHeightDp - 250).coerceIn(118, 160).dp
    val previewHeight = when { tabletLayout -> 250.dp; compactLayout -> compactPreviewHeight; else -> 328.dp }
    val previewWidth = when {
        tabletLayout -> (250f * .58f).dp
        compactLayout -> (previewHeight.value * .58f).coerceIn(74f, 94f).dp
        else -> (328f * screenAspect).coerceIn(132f, 190f).dp
    }
    var photo by remember(modeId, a.wallpaperPhotoRevision) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(modeId, a.wallpaperPhotoRevision) { mutableStateOf(true) }
    LaunchedEffect(modeId, a.wallpaperPhotoRevision) {
        loading = true
        photo = withContext(Dispatchers.IO) {
            runCatching {
                PersonalWallpaper.restoreStudioSource(a, modeId)
                PersonalWallpaper.decodeStudioPreview(a, modeId)?.asImageBitmap()
            }.getOrNull()
        }
        loading = false
    }

    val modeCard: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .07f))
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.activeHomeModeName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(uiString(R.string.saved_to_this_home_mode), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(uiString(R.string.home), fontSize = 11.sp, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
        }
    }

    val phonePreview: @Composable (Modifier) -> Unit = { containerModifier ->
        val currentSettings by rememberUpdatedState(settings)
        val currentOnSettings by rememberUpdatedState(onSettings)
        Box(containerModifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
            Box(
                Modifier.width(previewWidth).fillMaxHeight()
                    .clip(RoundedCornerShape(30.dp))
                    .background(KabirDesign.chromeSurface)
                    .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(30.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val s = currentSettings
                            val xRange = (size.width * (s.zoom - 1f) * .5f).coerceAtLeast(size.width * .05f)
                            val yRange = (size.height * (s.zoom - 1f) * .5f).coerceAtLeast(size.height * .05f)
                            currentOnSettings(s.copy(
                                panX = (s.panX - dragAmount.x / xRange).coerceIn(-1f, 1f),
                                panY = (s.panY - dragAmount.y / yRange).coerceIn(-1f, 1f)
                            ))
                        }
                    }
                    .testTag("wallpaper_studio_preview")
            ) {
                photo?.let { bitmap ->
                    Image(
                        bitmap,
                        contentDescription = uiString(R.string.wallpaper_preview_drag_to_reposition),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        colorFilter = wallpaperToneMatrix(settings.tone)?.let { ColorFilter.colorMatrix(ColorMatrix(it)) },
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = settings.zoom
                            scaleY = settings.zoom
                            translationX = -settings.panX * size.width * (settings.zoom - 1f) * .5f
                            translationY = -settings.panY * size.height * (settings.zoom - 1f) * .5f
                        }
                    )
                } ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    else Text(uiString(R.string.choose_a_photo_to_preview), fontSize = 12.sp, color = Color.White.copy(alpha = .8f))
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.dim)))
                val apps = remember(a.apps, a.installedKabirUiModules) {
                    (a.apps + KabirUiFeatureModules.drawerApps(a.installedKabirUiModules)).associateBy { it.key }
                }
                val previewSettingsJson = remember(a.round, a.labels) {
                    org.json.JSONObject().put("round", a.round).put("labels", a.labels)
                }
                CompositionLocalProvider(
                    LocalPreviewPack provides a.iconPack,
                    LocalPreviewIcons provides a.iconConfig,
                    LocalPreviewBadges provides a.badgeConfig,
                    LocalModePreviewCustomizations provides a.appCustomizations
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = if (compactLayout) 5.dp else 8.dp, vertical = if (compactLayout) 6.dp else 10.dp)) {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val cols = a.columns.coerceIn(1, 20)
                            val rows = a.rows.coerceIn(1, 20)
                            val free = a.freePlacementEnabled
                            val scale = (maxWidth.value / configuration.screenWidthDp.coerceAtLeast(1)).coerceIn(.1f, 1f)
                            val density = LocalDensity.current
                            for (item in a.items.filter { it.page == 0 && (it.stackId.isBlank() || it.stackActive) }) {
                                val x = if (free) FreeWorkspace.x(item, cols) else item.x.toFloat() / cols
                                val y = if (free) FreeWorkspace.y(item, rows) else item.y.toFloat() / rows
                                Box(
                                    Modifier.offset(maxWidth * x, maxHeight * y)
                                        .size(maxWidth / cols * item.w.coerceIn(1, cols), maxHeight / rows * item.h.coerceIn(1, rows))
                                        .clip(RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
                                        ModeItemPreview(a, item, previewSettingsJson, apps, a.dock, a.items, a.appCustomizations)
                                    }
                                }
                            }
                        }
                        val dockKeys = a.dock.filter { it.isNotBlank() }
                        val dockHeight = if (compactLayout) 22.dp else 30.dp
                        val dockIconSize = if (compactLayout) 15.dp else 21.dp
                        if (dockKeys.isNotEmpty()) {
                            Row(
                                Modifier.height(dockHeight).fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = .12f))
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                dockKeys.forEach { key ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        apps[key]?.let { AppIcon(it, a.round, Modifier.size(dockIconSize)) }
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.height(dockHeight))
                        }
                        Spacer(Modifier.height(if (compactLayout) 3.dp else 5.dp))
                        Box(Modifier.align(Alignment.CenterHorizontally).width(if (compactLayout) 36.dp else 54.dp).height(2.dp).clip(CircleShape).background(Color.White.copy(alpha = .76f)))
                    }
                }
            }
        }
    }

    val controls: @Composable () -> Unit = {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(uiString(R.string.zoom), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text("${(settings.zoom * 100).toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LiquidGlassSlider(
                value = settings.zoom,
                onValueChange = { onSettings(settings.copy(zoom = it)) },
                valueRange = 1f..2.5f,
                modifier = Modifier.semantics{contentDescription=uiString(R.string.wallpaper_zoom)}.testTag("wallpaper_studio_zoom")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(uiString(R.string.readability), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(if (settings.dim < .04f) uiText("Original") else uiFormat(R.string.wallpaper_dim_percent, "percent" to (settings.dim * 100).toInt()), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LiquidGlassSlider(
                value = settings.dim,
                onValueChange = { onSettings(settings.copy(dim = it)) },
                valueRange = 0f..0.55f,
                modifier = Modifier.semantics{contentDescription=uiString(R.string.wallpaper_dimming)}.testTag("wallpaper_studio_dim")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(uiString(R.string.color_tone), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("natural" to "Natural", "warm" to "Warm", "cool" to "Cool", "mono" to "Mono").forEach { (tone, label) ->
                    FilterChip(
                        selected = settings.tone == tone,
                        onClick = { onSettings(settings.copy(tone = tone)) },
                        label = { Text(uiText(label)) },
                        modifier = Modifier.testTag("wallpaper_tone_$tone")
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(uiString(R.string.framing), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(uiString(R.string.reset_the_crop_and_brightness), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PineGlassSecondaryButton(onClick = { onSettings(WallpaperStudioSettings()) }, modifier = Modifier.testTag("wallpaper_studio_reset")) { Text(uiString(R.string.reset)) }
        }
      }
    }

    if (tabletLayout) {
        Row(
            Modifier.fillMaxSize().testTag("wallpaper_studio_tablet_layout"),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(.42f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                phonePreview(Modifier)
            }
            Column(
                Modifier.weight(.58f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                modeCard()
                Text(uiString(R.string.drag_the_preview_to_reframe), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                controls()
            }
        }
    } else if (compactLayout) {
        Row(
            Modifier.fillMaxSize().testTag("wallpaper_studio_compact_layout"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(Modifier.weight(.34f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                phonePreview(Modifier)
            }
            Column(
                Modifier.weight(.66f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                modeCard()
                Text(uiString(R.string.drag_the_preview_to_reframe), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                controls()
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            modeCard()
            phonePreview(Modifier.fillMaxWidth())
            Text(uiString(R.string.zoom_in_then_drag_to_reframe), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
            controls()
        }
    }
}

@Composable
private fun WallpaperSourceAction(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PineGlassSecondaryButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.semantics { this.selected = selected },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(uiText(label), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WallpaperSearchField(value: String, onValueChange: (String) -> Unit, readOnly: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = true,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier.fillMaxWidth().testTag("wallpaper_search"),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(colors.surfaceVariant, RoundedCornerShape(14.dp))
                    .padding(start = 12.dp, end = if (value.isEmpty()) 12.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconSearch(colors.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(uiString(R.string.search_wallpapers), style = style, color = colors.onSurfaceVariant)
                    input()
                }
                if (value.isNotEmpty()) TextButton(onClick = { onValueChange("") }, modifier = Modifier.testTag("wallpaper_search_clear")) {
                    Text(uiString(R.string.clear))
                }
            }
        }
    )
}

@Composable
private fun WallpaperFilters(selected: String, labels: List<String>, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(end = 16.dp)
    ) {
        items(labels.size) { index ->
            val label = labels[index]
            val chipText = if (label == "Favorites") "Saved" else label
            FilterChip(selected == label, onClick = { onSelect(label) }, label = { Text(uiText(chipText)) })
        }
    }
}

@Composable
private fun WallpaperApplyPreview(
    a: MainActivity,
    id: Int,
    applying: Boolean,
    error: String?,
    onApply: () -> Unit
) {
    val height = (LocalConfiguration.current.screenHeightDp * .36f).dp.coerceIn(128.dp, 300.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("wallpaper_selected_preview"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column {
            WallpaperThumbnail(a, id, Modifier.fillMaxWidth().height(height))
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                PremiumButton(
                    if (applying) "Applying…" else uiString(R.string.set_wallpaper),
                    onApply,
                    enabled = !applying,
                    modifier = Modifier.testTag("wallpaper_apply_selected")
                )
            }
        }
    }
}

@Composable
private fun WallpaperThumbnail(a: MainActivity, id: Int, modifier: Modifier, localOnly: Boolean = false) {
    var preview by remember(id, a.wallpaperPhotoRevision, a.activeHomeModeId, localOnly) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(id, a.wallpaperPhotoRevision, a.activeHomeModeId, localOnly) { mutableStateOf(true) }
    LaunchedEffect(id, a.wallpaperPhotoRevision, a.activeHomeModeId, localOnly) {
        if (id > 0 && !localOnly) {
            preview = withContext(Dispatchers.IO) { runCatching { LauncherWallpapers.bitmap(a, id, 360, 640).asImageBitmap() }.getOrNull() }
            loading = false
            val remote = withContext(Dispatchers.IO) { runCatching { RemoteWallpapers.preview(a, id)?.asImageBitmap() }.getOrNull() }
            if (remote != null) preview = remote
            return@LaunchedEffect
        }
        loading = true
        preview = withContext(Dispatchers.IO) {
            runCatching {
                if (localOnly && id != PersonalWallpaper.STYLE) LauncherWallpapers.bitmap(a, id, 240, 360).asImageBitmap()
                else if (id == PersonalWallpaper.STYLE) {
                    PersonalWallpaper.decodePendingOrSavedPreview(a, a.activeHomeModeId)?.asImageBitmap()
                        ?: LauncherWallpapers.bitmap(a, 0, 720, 1280).asImageBitmap()
                } else LauncherWallpapers.bitmap(a, id, 720, 1280).asImageBitmap()
            }.getOrNull()
        }
        loading = false
    }
    Box(modifier.background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
        preview?.let { Image(it, contentDescription = LauncherWallpapers.name(id), modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
            ?: if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(uiString(R.string.preview_unavailable), fontSize = 10.sp, color = Color.White.copy(alpha = .7f))
    }
}

@Composable
private fun WallpaperMarketTile(
    a: MainActivity,
    item: LauncherWallpapers.MarketItem,
    selected: Boolean,
    favorite: Boolean,
    resolution: Int = 0,
    compact: Boolean = false,
    onSelect: () -> Unit,
    onFavorite: () -> Unit,
    localOnlyImage: Boolean = false
) {
    Column(
        Modifier.then(if (compact) Modifier.height(108.dp) else Modifier).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = .07f), RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect)
            .padding(8.dp)
            .testTag("wallpaper_tile_${item.id}")
    ) {
        Box(Modifier.fillMaxWidth().then(if (compact) Modifier.weight(1f) else Modifier.aspectRatio(.8f)).clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))) {
            WallpaperThumbnail(a, item.id, Modifier.fillMaxSize(), localOnly = localOnlyImage)
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = .68f))
                    .clickable(onClick = onFavorite)
                    .testTag("wallpaper_favorite_${item.id}")
                    .semantics { contentDescription = uiFormat(if (favorite) R.string.remove_wallpaper_favorite else R.string.save_wallpaper_favorite, "name" to item.name) },
                contentAlignment = Alignment.Center
            ) {
                HeartGlyph(
                    color = if (favorite) KabirDesign.readableAccent(MaterialTheme.colorScheme.primary, Color(0xFF222222), dark = true) else Color.White.copy(alpha = if (favorite) 1f else .78f),
                    size = 13.dp,
                )
            }
        }
        Text(item.name, fontSize = if (compact) 12.sp else 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (compact) 2.dp else 7.dp, bottom = if (compact) 1.dp else 3.dp))
        val sizeText = RemoteWallpapers.sizeLabel(item.id, resolution).let { if (it == "Included") "0.01 MB" else it }
        val meta = if (localOnlyImage) item.subtitle else "${item.category}, $sizeText"
        if (!compact) Text(meta, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = if (selected) 1.dp else 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) Text(uiString(R.string.selected), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** A read-only sample of the actual gallery tiles and local wallpaper renderer. */
@Composable
internal fun WallpaperMarketExamplePreview(a: MainActivity) {
    val examples = listOf(
        LauncherWallpapers.MarketItem(0, "Dusk", "Color", "Soft blue hour"),
        LauncherWallpapers.MarketItem(6, "Orbit", "AMOLED", "Near-black orbital lines"),
        LauncherWallpapers.MarketItem(7, "Halo", "AMOLED", "Minimal luminous halo"),
        LauncherWallpapers.MarketItem(8, "Contour", "AMOLED", "Black contour curves")
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp).testTag("market_wallpaper_market_example"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WallpaperSearchField("", {}, readOnly = true)
        WallpaperFilters("All", listOf("All", "Favorites", "Color", "AMOLED")) {}
        LazyVerticalGrid(GridCells.Fixed(2), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(examples, key = { it.id }) { item ->
                WallpaperMarketTile(a, item, selected = item.id == 0, favorite = false, onSelect = {}, onFavorite = {}, localOnlyImage = true)
            }
        }
    }
}

@Composable
internal fun WallpaperMarketScreen(a: MainActivity, onBack: () -> Unit, initialSelection: Int? = null, onApplied: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(initialSelection ?: a.wallpaperStyle) }
    var resolution by rememberSaveable { mutableIntStateOf(a.wallpaperResolution) }
    var applying by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(a.wallpaperPhotoRevision) {
        if (PersonalWallpaper.hasPending(a, a.activeHomeModeId)) selected = PersonalWallpaper.STYLE
    }

    fun apply(requestedStyle: Int, requestedResolution: Int) {
        if (applying) return
        applying = true; error = null
        scope.launch {
            var wallpaperApplied = false
            try {
                val isPrivate = a.homeModeRepository.activeMode()?.isPrivate == true
                val res = wallpaperResolutions[requestedResolution.coerceIn(0, wallpaperResolutions.lastIndex)]
                withContext(Dispatchers.IO) {
                    if (isPrivate) {
                        when {
                            requestedStyle == -1 -> {
                                RemoteWallpapers.clearActiveDownload(a)
                                PrivateModeWallpapers.deleteWallpaper(a, a.activeHomeModeId)
                            }
                            requestedStyle == PersonalWallpaper.STYLE -> {
                                PersonalWallpaper.commitAndApply(a, a.activeHomeModeId)
                                RemoteWallpapers.clearActiveDownload(a)
                            }
                            requestedStyle > 0 -> {
                                RemoteWallpapers.downloadAndApplyPrivate(a, requestedStyle, requestedResolution, a.activeHomeModeId)
                            }
                            else -> {
                                LauncherWallpapers.apply(a, requestedStyle, res.width, res.height)
                                PrivateModeWallpapers.deleteWallpaper(a, a.activeHomeModeId)
                                RemoteWallpapers.clearActiveDownload(a)
                            }
                        }
                    } else if (requestedStyle == -1) {
                        RemoteWallpapers.clearActiveDownload(a)
                    } else if (requestedStyle == PersonalWallpaper.STYLE) {
                        PersonalWallpaper.commitAndApply(a, a.activeHomeModeId)
                        RemoteWallpapers.clearActiveDownload(a)
                    } else if (requestedStyle > 0) {
                        RemoteWallpapers.downloadAndApply(a, requestedStyle, requestedResolution) { file -> LauncherWallpapers.applyDownloadedFile(a, file) }
                    } else { LauncherWallpapers.apply(a, requestedStyle, res.width, res.height); RemoteWallpapers.clearActiveDownload(a) }
                }
                wallpaperApplied = true
                a.wallpaperResolution = requestedResolution
                a.wallpaperStyle = requestedStyle
                a.save()
                PersonalWallpaper.clearPending(a, a.activeHomeModeId)
                a.wallpaperPhotoError = null
                onApplied()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("WallpaperMarket", "Failed while applying wallpaper (wallpaperApplied=$wallpaperApplied)", e)
                error = if (wallpaperApplied) "Wallpaper is set, but its settings couldn’t be saved. Open the market and try again."
                    else "Couldn’t set that wallpaper. ${e.message ?: "Try another one."}"
            } finally { applying = false }
        }
    }

    WallpaperMarketContent(
        a, selected, { selected = it },
        { id, res -> apply(id, wallpaperResolutions.indexOf(res).coerceAtLeast(0)) },
        onBack = onBack,
        resolution = resolution,
        onPickPhoto = {
            if (!applying) a.chooseWallpaperPhoto()
        },
        onResolution = { resolution = it },
        applying = applying,
        applyError = error,
        onPreviewChange = { error = null }
    )
}
