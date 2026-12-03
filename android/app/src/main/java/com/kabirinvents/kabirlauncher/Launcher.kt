package com.kabirinvents.kabirlauncher

import androidx.lifecycle.repeatOnLifecycle

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Job
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

// Minimalist Vector Line Icons
@Composable private fun IconSettings() {
    Canvas(Modifier.size(24.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * .32f
        val stroke = 2.dp.toPx()
        drawCircle(Color.White, radius, center, style = Stroke(stroke))
        drawCircle(Color.White, radius * .38f, center, style = Stroke(stroke))
        repeat(8) { index ->
            val angle = index * Math.PI / 4
            val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(Color.White, center + direction * radius, center + direction * (size.minDimension * .46f), stroke, StrokeCap.Round)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Launcher(a: MainActivity) {
    val launcherColors = rememberLauncherColors(a)
    val accent = launcherColors.primary
    val baseDensity=LocalDensity.current
    val accessibilityDensity=remember(baseDensity,a.accessibilityTextScale){Density(baseDensity.density,baseDensity.fontScale*a.accessibilityTextScale)}
    val kabirTypeface=remember(a.universalFontIndex){kabirFont(a.universalFontIndex)}
    val typography=remember(kabirTypeface){KabirDesign.typography.withKabirFont(kabirTypeface)}

    MaterialTheme(colorScheme = launcherColors, typography = typography) {
      CompositionLocalProvider(LocalDensity provides accessibilityDensity,LocalKabirFont provides kabirTypeface) {
        val pageStates=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        var screen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var settingsStartPage by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
        var settingsReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var wallpaperMarketReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var wallpaperHubReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var changelogReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var widgetPickerReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var importWidgetId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
        var featureReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var clockSettingsReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var activeFeatureId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("today_page") }
        var featureSettingsPage by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SettingsPage.TODAY) }
        var featureFineTune by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        var searchHandoff by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        var setupReturnScreen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
        var setupReturnsToHomeModes by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        val emptyModeIntroPrefKey = "home_mode_empty_intro_dismissed_${a.activeHomeModeId}"
        var emptyModeIntroDismissed by androidx.compose.runtime.saveable.rememberSaveable(a.activeHomeModeId) {
            mutableStateOf(a.getSharedPreferences("launcher", 0).getBoolean(emptyModeIntroPrefKey, false))
        }
        var emptyModeAppSetupOpen by androidx.compose.runtime.saveable.rememberSaveable(a.activeHomeModeId) { mutableStateOf(false) }
        var editing by remember { mutableStateOf(false) }
        var showHomeLayoutEditor by remember { mutableStateOf(false) }
        var selected by remember { mutableStateOf<String?>(null) }
        var selectedItemBounds by remember { mutableStateOf(Rect.Zero) }
        var menu by remember { mutableStateOf<DeviceApp?>(null) }
        var menuAnchor by remember { mutableStateOf(Rect.Zero) }
        var menuHomeId by remember { mutableStateOf<String?>(null) }
        fun showAppMenu(app:DeviceApp,anchor:Rect=a.appMenuAnchor,homeId:String?=null){menuAnchor=anchor;menuHomeId=homeId;menu=app}
        fun openSettings(startPage:SettingsPage=SettingsPage.ROOT){settingsStartPage=startPage;settingsReturnScreen=screen;screen=LauncherDestination.SETTINGS}
        fun openFeatures(returnTo: LauncherDestination) {
            settingsStartPage = SettingsPage.FEATURES
            settingsReturnScreen = returnTo
            screen = LauncherDestination.SETTINGS
        }
        LaunchedEffect(screen) {
            if (screen == LauncherDestination.KABIRUI_MARKET) openFeatures(LauncherDestination.HOME)
        }
        fun openFeatureApp(id:String,returnTo:LauncherDestination){
            if(id in KabirUiFeatureModules.nativeSettingsIds){KabirUiFeatureModules.settingsPageFor(id)?.let { openSettings(it) };return}
            if(id in KabirUiFeatureModules.retiredAppIds){openSettings();return}
            if(id==KabirUiFeatureModules.WALLPAPER_MARKET_ID){wallpaperMarketReturnScreen=returnTo;screen=LauncherDestination.WALLPAPER_MARKET;return}
            if(!a.isKabirUiModuleInstalled(id)){openFeatures(returnTo);return}
            val page=KabirUiFeatureModules.settingsPageFor(id)
            if(page==null){openFeatures(returnTo);return}
            activeFeatureId=id;featureReturnScreen=returnTo;featureSettingsPage=page;featureFineTune=false;screen=LauncherDestination.FEATURE_APP
        }
        fun openKabirUiApp(id:String,returnTo:LauncherDestination){
            when(id){
                KabirUiFeatureModules.SETTINGS_ID->{settingsStartPage=SettingsPage.ROOT;settingsReturnScreen=returnTo;screen=LauncherDestination.SETTINGS}
                KabirUiFeatureModules.WALLPAPER_MARKET_ID->{wallpaperMarketReturnScreen=returnTo;screen=LauncherDestination.WALLPAPER_MARKET}
                else->openFeatureApp(id,returnTo)
            }
        }
        fun launcherApp(key:String):DeviceApp? = a.apps.find { it.key == key }
            ?: KabirUiFeatureModules.drawerApps(a.installedKabirUiModules).find { it.key == key }
        fun launchLauncherApp(app:DeviceApp){
            val pinUrl=KabirUiFeatureModules.browserUrlFromKey(app.key)
            if(pinUrl!=null){a.openHttpUrl(pinUrl);return}
            val id=KabirUiFeatureModules.idForAppKey(app.key)?.takeIf { KabirUiFeatureModules.isVirtualAppKey(app.key) }
            if(id!=null)openKabirUiApp(id,LauncherDestination.HOME) else a.launch(app)
        }
        var openFolder by remember { mutableStateOf<String?>(null) }
        var folderEditor by remember { mutableStateOf(false) }
        var editedFolder by remember { mutableStateOf<String?>(null) }
        var folderSeedKeys by remember { mutableStateOf<List<String>>(emptyList()) }
        fun compactBlankDock() {
            if (a.dock.isNotEmpty() && a.dock.all { it.isBlank() }) a.dock.clear()
        }
        var widgetMenuId by remember { mutableStateOf<String?>(null) }
        var widgetMenuAnchor by remember { mutableStateOf(Rect.Zero) }
        var widgetSettingsId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
        val configurableBuiltInWidgets = remember {
            setOf("clock", "battery", "weather", "music", "timer", "countdown", "quick_note")
        }
        fun openWidgetSettings(id: String) {
            widgetMenuId = null
            widgetSettingsId = id
            selected = null
            editing = false
            screen = LauncherDestination.WIDGET_SETTINGS
        }

        // Pager page 0 is the installable Google News page; workspace storage keeps its existing 0-based model.
        val pager = rememberPagerState(initialPage = 1, pageCount = { a.homePageCount + 1 + if (editing && !a.locked && a.homePageCount < 8) 1 else 0 })
        val pagerFlingBehavior = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .32f)
        val dockDragState = remember(pager) { DraggableState { delta -> pager.dispatchRawDelta(delta * 1.9f) } }
        var dockDragActive by remember { mutableStateOf(false) }
        val clickerDragState = remember(pager) { DraggableState { delta -> pager.dispatchRawDelta(delta * 1.9f) } }
        var clickerDragActive by remember { mutableStateOf(false) }
        var dockDragOver by remember { mutableStateOf(false) }
        var trashDragOver by remember { mutableStateOf(false) }
        var dockDragging by remember { mutableStateOf(false) }
        var liveGridPreview by remember { mutableStateOf<List<HomeItem>?>(null) }
        var activeDragId by remember { mutableStateOf<String?>(null) }
        var lastHoveredCell by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
        val launcherHaptic = LocalHapticFeedback.current
        fun exitEditMode() {
            performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.TextHandleMove)
            compactBlankDock(); if (a.dock.isEmpty()) a.save()
            showHomeLayoutEditor = false
            editing = false
            selected = null
            dockDragOver = false
            trashDragOver = false
            dockDragging = false
            liveGridPreview = null
            activeDragId = null
            lastHoveredCell = null
        }
        val workspacePageProgress by remember(pager) {
            derivedStateOf { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) }
        }
        val todayPageActive = screen == LauncherDestination.HOME && pager.currentPage == 0
        var dragSourcePage by remember { mutableStateOf<Int?>(null) }
        var dragEdge by remember { mutableIntStateOf(0) }
        var pageSlideJob by remember { mutableStateOf<Job?>(null) }
        var pageSlideTarget by remember { mutableStateOf<Int?>(null) }
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val windowToken = a.window.decorView.windowToken
        val wallpaperWorkspaceSize = LocalResources.current.displayMetrics.let { it.widthPixels to it.heightPixels }
        val wallpaperProgress by remember {
            derivedStateOf {
                val totalPages = a.homePageCount + 1
                val step = 1f / maxOf(1, totalPages - 1)
                ((pager.currentPage + pager.currentPageOffsetFraction) * step).coerceIn(0f, 1f)
            }
        }
        
        LaunchedEffect(windowToken, pager, a.homePageCount, a.activeHomeModeId, wallpaperWorkspaceSize) {
            val wallpaperManager = android.app.WallpaperManager.getInstance(context)
            val pageCount = a.homePageCount + 1
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { wallpaperManager.setWallpaperOffsetSteps(1f / maxOf(1, pageCount - 1), 0f) }
                if (a.isDefaultHome()) {
                    runCatching { wallpaperManager.suggestDesiredDimensions((wallpaperWorkspaceSize.first * pageCount).coerceAtLeast(wallpaperWorkspaceSize.first), wallpaperWorkspaceSize.second) }
                }
            }
            snapshotFlow { (wallpaperProgress * 200f).toInt() / 200f }
                .distinctUntilChanged()
                .conflate()
                .collect { progress ->
                    // Quantized to ~0.5% steps so swipe frames don't binder-spam WallpaperManager.
                    if (windowToken != null) {
                        try { wallpaperManager.setWallpaperOffsets(windowToken, progress, 0f) }
                        catch (_: Exception) {}
                    }
                }
        }

        // Gesture progress is updated synchronously so overlays follow each input event.
        var searchProgress by remember { mutableFloatStateOf(if(screen == LauncherDestination.SEARCH) 1f else 0f) }
        var searchSettle by remember { mutableStateOf<Job?>(null) }
        fun settleSearch(open: Boolean) {
            searchSettle?.cancel()
            if (!open) searchHandoff = ""
            if (open != (searchProgress > .5f)) performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.TextHandleMove)
            screen = if (open) LauncherDestination.SEARCH else LauncherDestination.HOME
            searchSettle = scope.launch {
                if (a.reducedMotion) searchProgress = if (open) 1f else 0f
                else animate(searchProgress, if (open) 1f else 0f, animationSpec = spring(dampingRatio = .86f, stiffness = 1150f)) { value, _ -> searchProgress = value }
            }
        }
        var drawerProgress by remember { mutableFloatStateOf(if(screen == LauncherDestination.DRAWER) 1f else 0f) }
        var drawerSettle by remember { mutableStateOf<Job?>(null) }
        fun settleDrawer(open: Boolean) {
            drawerSettle?.cancel()
            if (open != (drawerProgress > .5f)) performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.TextHandleMove)
            screen = if (open) LauncherDestination.DRAWER else LauncherDestination.HOME
            drawerSettle = scope.launch {
                if (a.reducedMotion) drawerProgress = if (open) 1f else 0f
                else animate(drawerProgress, if (open) 1f else 0f, animationSpec = spring(dampingRatio = .86f, stiffness = 1150f)) { value, _ -> drawerProgress = value }
            }
        }
        val dockContent: @Composable () -> Unit = {
            val dockHighlight = dockDragOver
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val dockApps = a.dock.mapIndexedNotNull { idx, k -> if (k.isBlank()) null else idx to k }.take(5)
            val totalDockItems = dockApps.size + if (dockHighlight && dockApps.size in 1..4) 1 else 0
            val slotWidth = if (totalDockItems > 0) {
                ((maxWidth - 24.dp - 6.dp * (totalDockItems - 1).coerceAtLeast(0)) / totalDockItems).coerceIn(44.dp, 72.dp)
            } else 72.dp
            Surface(
                Modifier.wrapContentWidth().widthIn(min = 140.dp).height(88.dp),
                shape = KabirDesign.shape(KabirDesign.Radii.dock),
                color = when {
                    dockHighlight -> Color.White.copy(alpha = .20f)
                    a.highContrast -> Color.White.copy(alpha = .16f)
                    else -> KabirDesign.glassFillSoft.compositeOver(accent.copy(alpha = .08f))
                },
                border = when {
                    dockHighlight -> BorderStroke(1.5.dp, Color.White.copy(alpha = .75f))
                    a.highContrast -> BorderStroke(1.5.dp, Color.White.copy(alpha = .28f))
                    else -> KabirDesign.glassStrokeSoft
                }
            ) {
                Row(
                    Modifier
                        .padding(horizontal = 12.dp)
                        .animateContentSize(
                            animationSpec = if (a.reducedMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 480f)
                        ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dockApps.isEmpty()) {
                        if (dockHighlight) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight().padding(10.dp)
                                    .clip(KabirDesign.shape(KabirDesign.Radii.md))
                                    .border(1.5.dp, Color.White.copy(alpha = .55f), KabirDesign.shape(KabirDesign.Radii.md)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            }
                        } else if (editing) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight().padding(10.dp)
                                    .clip(KabirDesign.shape(KabirDesign.Radii.md))
                                    .border(1.dp, Color.White.copy(alpha = .24f), KabirDesign.shape(KabirDesign.Radii.md))
                                    .clickable { settleDrawer(true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = Color.White.copy(alpha = .75f), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    } else {
                        dockApps.forEach { (index, key) ->
                            val app = launcherApp(key)
                            var dockDragOffset by remember(key) { mutableStateOf(Offset.Zero) }
                            fun clearDockSlot() {
                                if (index !in a.dock.indices) return
                                a.dock[index] = ""
                                compactBlankDock()
                                a.save()
                            }
                            fun moveDockOutToHome() {
                                val targetUiPage = pager.currentPage.coerceIn(1, a.homePageCount)
                                val savedPage = targetUiPage - 1
                                val freeSpot = (0 until a.rows).firstNotNullOfOrNull { r ->
                                    (0 until a.columns).firstNotNullOfOrNull { c ->
                                        val candidate = HomeItem(
                                            id = java.util.UUID.randomUUID().toString(),
                                            kind = "app",
                                            key = key,
                                            page = savedPage,
                                            x = c,
                                            y = r,
                                            w = 1,
                                            h = 1
                                        )
                                        if (stackAwareGridFits(candidate, a.items, a.columns, a.rows)) candidate else null
                                    }
                                }
                                if (freeSpot != null) {
                                    clearDockSlot()
                                    a.items.add(freeSpot)
                                    a.save()
                                    performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.TextHandleMove)
                                }
                            }
                            val dockLiftMod = if (!a.locked) {
                                Modifier
                                    .graphicsLayer {
                                        translationX = dockDragOffset.x
                                        translationY = dockDragOffset.y
                                        val active = dockDragOffset != Offset.Zero
                                        scaleX = if (active) 1.12f else 1f
                                        scaleY = if (active) 1.12f else 1f
                                    }
                                    .pointerInput(key) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                editing = true
                                                selected = null
                                                dockDragging = true
                                                trashDragOver = false
                                                performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dockDragOffset += amount
                                                val overTrash = dockDragOffset.y < -with(density) { 420.dp.toPx() }
                                                if (overTrash != trashDragOver) {
                                                    trashDragOver = overTrash
                                                    if (overTrash) performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                if (trashDragOver) {
                                                    clearDockSlot()
                                                } else if (dockDragOffset.y < -with(density) { 44.dp.toPx() }) {
                                                    moveDockOutToHome()
                                                }
                                                dockDragOffset = Offset.Zero
                                                dockDragging = false
                                                trashDragOver = false
                                            },
                                            onDragCancel = {
                                                dockDragOffset = Offset.Zero
                                                dockDragging = false
                                                trashDragOver = false
                                            }
                                        )
                                    }
                            } else Modifier
                            if (app != null) {
                                Box(Modifier.size(slotWidth, 80.dp).then(dockLiftMod)) {
                                    AppTile(
                                        app, false, a.round, Modifier.fillMaxSize(),
                                        onClick = { if (editing) showAppMenu(app) else launchLauncherApp(app) }
                                    )
                                }
                            } else {
                                val tempApp = DeviceApp(key = key, label = "")
                                Box(Modifier.size(slotWidth, 80.dp).then(dockLiftMod)) {
                                    AppTile(
                                        tempApp, false, a.round, Modifier.fillMaxSize(),
                                        onClick = {
                                            if (editing) showAppMenu(tempApp)
                                            else a.open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(android.content.ComponentName.unflattenFromString(tempApp.key)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                                        }
                                    )
                                }
                            }
                        }
                        if (dockHighlight && dockApps.size < 5) {
                            Box(
                                Modifier.size(slotWidth.coerceAtMost(64.dp), 72.dp).padding(6.dp)
                                    .clip(KabirDesign.shape(KabirDesign.Radii.md))
                                    .border(1.5.dp, Color.White.copy(alpha = .55f), KabirDesign.shape(KabirDesign.Radii.md)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            }
        }
        // Composition observes only boundary changes; graphics layers read every drag frame.
        val drawerVisible by remember { derivedStateOf { drawerProgress > 0f || screen == LauncherDestination.DRAWER } }
        val searchVisible by remember { derivedStateOf { searchProgress > 0f || screen == LauncherDestination.SEARCH } }
        val searchReady by remember { derivedStateOf { screen == LauncherDestination.SEARCH && searchProgress == 1f } }
        val darkAppearance=androidx.compose.foundation.isSystemInDarkTheme()
        val opaquePage=screen !in setOf(LauncherDestination.HOME,LauncherDestination.SEARCH) || !a.onboarded
        SideEffect {
            // Older Android versions retain the explicit navigation-bar background.
            // Match its ink and fill together when entering or leaving an opaque page.
            if(android.os.Build.VERSION.SDK_INT<29) {
                @Suppress("DEPRECATION")
                a.window.navigationBarColor=(if(opaquePage&&!darkAppearance)launcherColors.background else KabirDesign.background).toArgb()
            }
            androidx.core.view.WindowCompat.getInsetsController(a.window,a.window.decorView).apply {
                isAppearanceLightStatusBars=opaquePage&&!darkAppearance
                isAppearanceLightNavigationBars=opaquePage&&!darkAppearance
            }
        }
        val density = LocalDensity.current
        val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

        LaunchedEffect(a.fileRoots.toList(), a.fileIndexVersion) {
            FileSearchIndex.loading = true
            try {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { FileSearchIndex.scan(context, a.fileRoots.toList()) }
                FileSearchIndex.entries = result.first; FileSearchIndex.limited = result.second; FileSearchIndex.failedRoots = result.third
            } finally { FileSearchIndex.loading = false }
        }
        val weatherWidgets = a.items.mapNotNull { item ->
            when (item.kind) {
                "clock" -> a.clockWidgetSettings(item).takeIf { it.config.showWeather }
                    ?.let { Triple(item.id, it.source, it.place) }
                "weather" -> a.weatherWidgetSettings(item).let { Triple(item.id, it.source, it.place) }
                else -> null
            }
        }
        LaunchedEffect(a.onboarded, a.weatherPlace, a.weatherSource, a.clockConfig.showWeather, weatherWidgets, a.weatherRefreshMinutes, a.weatherRefreshRequest) {
            val activeIds = weatherWidgets.map { it.first }.toSet()
            (a.widgetWeather.keys - activeIds).forEach { a.widgetWeather.remove(it) }
            (a.widgetWeatherError.keys - activeIds).forEach { a.widgetWeatherError.remove(it) }
            if (!a.onboarded) return@LaunchedEffect
            val globalEnabled = a.clockConfig.showWeather && (a.weatherSource == "auto" || a.weatherPlace != null)
            val refreshMillis = a.weatherRefreshMinutes * 60_000L
            val useDeviceLocation = (globalEnabled && a.weatherSource == "auto") || weatherWidgets.any { it.second == "auto" }
            a.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    if (useDeviceLocation) {
                        if (!hasWeatherLocationPermission(context)) a.deviceWeatherPlace = null
                        else DeviceWeatherLocation.resolve(context, refreshMillis)?.let { a.deviceWeatherPlace = it }
                    }
                    val devicePlace = a.deviceWeatherPlace
                    val globalPlace = if (!globalEnabled) null else if (a.weatherSource == "auto") devicePlace ?: a.weatherPlace else a.weatherPlace
                    val widgetPlaces = weatherWidgets.associate { (id, source, manualPlace) ->
                        id to if (source == "auto") devicePlace ?: manualPlace else manualPlace
                    }
                    val forecastPoints = (widgetPlaces.values + globalPlace).filterNotNull().distinct()
                    val readings = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        forecastPoints.associateWith { WeatherService.current(context, it, refreshMillis) }
                    }
                    fun isStale(reading: WeatherReading?) = reading == null ||
                        System.currentTimeMillis() - reading.updated > 60 * 60_000L
                    a.weather = globalPlace?.let { readings[it] }
                    a.weatherError = globalEnabled && isStale(a.weather)
                    widgetPlaces.forEach { (id, place) ->
                        val reading = place?.let { readings[it] }
                        if (reading == null) a.widgetWeather.remove(id) else a.widgetWeather[id] = reading
                        a.widgetWeatherError[id] = isStale(reading)
                    }
                    delay(refreshMillis)
                }
            }
        }
        LaunchedEffect(a) { HomeModeSwitchState.switchingToName = null }
        LaunchedEffect(a.apps) { a.initialize(); a.sanitizeWorkspace() }
        var observedHomeSignal by remember{mutableIntStateOf(a.homeSignal)}
        LaunchedEffect(a.homeSignal,a.onboarded) {
            if(observedHomeSignal!=a.homeSignal){observedHomeSignal=a.homeSignal;widgetMenuId=null;widgetSettingsId=null;menu=null;openFolder = null; folderEditor = false; drawerSettle?.cancel(); drawerProgress = 0f; screen = LauncherDestination.HOME; editing = false; selected = null; searchSettle?.cancel(); searchProgress = 0f; setupReturnsToHomeModes = false}
        }
        LaunchedEffect(screen, editing, drawerVisible, searchVisible, openFolder, folderEditor, menu, widgetMenuId, widgetSettingsId, a.onboarded, a.pendingScheduledModeId) {
            a.homeInteractionActive = screen != LauncherDestination.HOME || !a.onboarded || editing || drawerVisible || searchVisible || openFolder != null || folderEditor || menu != null || widgetMenuId != null || widgetSettingsId != null
            if (!a.homeInteractionActive) a.applyPendingScheduledMode()
        }
        BackHandler(screen != LauncherDestination.HOME || editing || drawerVisible || searchVisible || todayPageActive) {
            when {
                searchVisible -> settleSearch(false)
                drawerVisible -> settleDrawer(false) // Keep edit mode if the tray opened Apps.
                editing -> {
                    compactBlankDock(); if (a.dock.isEmpty()) a.save()
                    editing = false; selected = null
                }
                todayPageActive -> scope.launch { if (a.reducedMotion) pager.scrollToPage(1) else pager.animateScrollToPage(1) }
                else -> { screen = LauncherDestination.HOME; selected = null }
            }
        }

        Surface(color = Color.Transparent, contentColor = Color.White) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .15f), Color.Black.copy(alpha = .40f))))) {
                PowerBackdrop(
                    a,
                    animate=a.onboarded && screen==LauncherDestination.HOME && !todayPageActive && !searchVisible && !drawerVisible && !editing,
                    modifier = Modifier.graphicsLayer {
                        translationX = if (!a.reducedMotion && screen == LauncherDestination.HOME) {
                            -((pager.currentPage + pager.currentPageOffsetFraction - 1f) * 14.dp.toPx())
                        } else 0f
                    }
                )
                if (screen == LauncherDestination.HOME && a.isKabirUiModuleInstalled("today_page")) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        alpha = (1f - pager.currentPage - pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    }.background(googleNewsBackground))
                }

                Column(Modifier.fillMaxSize()) {

                    Box(Modifier.weight(1f)) {
                        if (AppCatalog.isError && a.apps.isEmpty()) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(uiString(R.string.apps_couldn_t_load), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Text(uiString(R.string.we_couldnt_load_your_apps), color = Color.White.copy(alpha = 0.6f))
                                Spacer(Modifier.height(24.dp))
                                Button(onClick = { AppCatalog.load(context, force = true) }) {
                                    Text(uiString(R.string.retry))
                                }
                            }
                        } else if (!a.onboarded) {
                            Intro(a)
                        } else {
                            val isOverlayOpen = screen != LauncherDestination.HOME && screen != LauncherDestination.DRAWER && screen != LauncherDestination.SEARCH
                            val visual = a.visualQuality
                            val homeScale by animateFloatAsState(if (isOverlayOpen) 1f-visual.overlayScaleAmount*a.motionIntensity else 1f, tween(a.motionDuration(200)))
                            val homeRadius by animateFloatAsState(if (isOverlayOpen) with(density) { 24.dp.toPx() } else 0f, tween(a.motionDuration(200)))

                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxSize().graphicsLayer {
                                    scaleX = homeScale; scaleY = homeScale; clip = homeRadius > 0f; shape = RoundedCornerShape(homeRadius)
                                    val frostDrawer = visual.allowBlur && drawerVisible && drawerProgress > .94f
                                    val frostSearch = visual.allowBlur && a.searchFrosted && searchVisible && searchProgress > .94f
                                    renderEffect = if ((frostDrawer || frostSearch) && android.os.Build.VERSION.SDK_INT >= 31) {
                                        val amount = visual.blurPx.coerceIn(2f, 30f)
                                        androidx.compose.ui.graphics.BlurEffect(amount, amount)
                                    } else null
                                    alpha = if (frostDrawer) (1f - .12f * drawerProgress * visual.glassEdgeFactor.coerceIn(.5f, 1.2f)) else 1f
                                }) {
                                    val gestureModifier = Modifier.pointerInput(editing, screen, todayPageActive, a.swipeDownAction, a.swipeUpAction) {
                                        if (!editing && screen == LauncherDestination.HOME && !todayPageActive) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial
                                                )
                                                var previous = down.position
                                                var totalX = 0f
                                                var totalY = 0f
                                                var dragging = false
                                                var lastDy = 0f
                                                while (true) {
                                                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed) break
                                                    val dx = change.position.x - previous.x
                                                    val dy = change.position.y - previous.y
                                                    previous = change.position
                                                    totalX += dx
                                                    totalY += dy
                                                    if (!dragging && kotlin.math.abs(totalY) > viewConfiguration.touchSlop * 1.4f &&
                                                        kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.25f
                                                    ) {
                                                        dragging = true
                                                        drawerSettle?.cancel()
                                                        searchSettle?.cancel()
                                                    }
                                                    if (dragging) {
                                                        change.consume()
                                                        lastDy = dy
                                                        when {
                                                            drawerProgress > 0f -> drawerProgress = (drawerProgress - dy / (screenHeightPx * .24f)).coerceIn(0f, 1f)
                                                            searchProgress > 0f -> searchProgress = (searchProgress + dy / (screenHeightPx * .20f)).coerceIn(0f, 1f)
                                                            dy < 0f -> when (configuredHomeSwipeAction(true, a.swipeUpAction, a.swipeDownAction)) {
                                                                "search" -> searchProgress = (searchProgress - dy / (screenHeightPx * .20f)).coerceIn(0f, 1f)
                                                                "drawer" -> drawerProgress = (drawerProgress - dy / (screenHeightPx * .28f)).coerceIn(0f, 1f)
                                                            }
                                                            dy > 0f -> when (configuredHomeSwipeAction(false, a.swipeUpAction, a.swipeDownAction)) {
                                                                "search" -> searchProgress = (searchProgress + dy / (screenHeightPx * .20f)).coerceIn(0f, 1f)
                                                                "drawer" -> drawerProgress = (drawerProgress + dy / (screenHeightPx * .24f)).coerceIn(0f, 1f)
                                                            }
                                                        }
                                                    }
                                                }
                                                if (dragging) {
                                                    if (drawerProgress > 0f) settleDrawer(drawerProgress > .20f || lastDy < -6f)
                                                    else if (searchProgress > 0f) settleSearch(searchProgress > .14f || lastDy > 5f)
                                                }
                                            }
                                        }
                                    }
                                    CompositionLocalProvider(LocalHomeEditing provides editing) {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .then(gestureModifier)
                                            .graphicsLayer {
                                                val p = drawerProgress
                                                alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
                                                val s = 1f - p * 0.08f
                                                scaleX = s
                                                scaleY = s
                                                translationY = -p * screenHeightPx * 0.14f
                                            }
                                            .systemBarsPadding()
                                    ) {
                                            // Edit miniaturizes the home as one piece (scale) â€” layout size stays full so the grid
                                            // keeps its real proportions. Tray/actions overlay the free space below.
                                            val editMini by animateFloatAsState(
                                                targetValue = if (editing && !todayPageActive) .82f else 1f,
                                                animationSpec = if (a.reducedMotion) snap() else tween(a.motionDuration(240), easing = FastOutSlowInEasing),
                                                label = "edit_home_mini"
                                            )
                                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                            Box(
                                                Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = editMini
                                                        scaleY = editMini
                                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                                    }
                                            ) {
                                            HorizontalPager(
                                                pager,
                                                Modifier.fillMaxSize(),
                                                userScrollEnabled = dragSourcePage == null,
                                                flingBehavior = pagerFlingBehavior,
                                                beyondViewportPageCount = if (dragSourcePage != null) (kotlin.math.abs(pager.currentPage - dragSourcePage!!) + 1).coerceAtMost(8) else 0
                                            ) { page ->
                                                if (page > a.homePageCount) {
                                                    Column(
                                                        Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 32.dp),
                                                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Text(
                                                            uiString(R.string.add_page),
                                                            fontSize = 20.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        PremiumButton(
                                                            uiString(R.string.create),
                                                            onClick = { a.addHomePage() },
                                                            modifier = Modifier.widthIn(max = 260.dp)
                                                        )
                                                    }
                                                    return@HorizontalPager
                                                }
                                                if (page == 0) {
                                                    if(a.isKabirUiModuleInstalled("today_page")) GoogleFeedPage(a, onOpenNewsSettings = { openSettings(SettingsPage.TODAY) })
                                                    else TodayModuleUnavailable(onFeatures={openFeatures(LauncherDestination.HOME)})
                                                    return@HorizontalPager
                                                }
                                                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                                                Spacer(Modifier.height(when {
                                                    !editing && a.isKabirUiModuleInstalled("home_modes") -> 48.dp
                                                    else -> 8.dp
                                                }))

                                                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().zIndex(if(dragSourcePage==page)10f else 0f)
                                                    .pointerInput(editing, activeDragId) {
                                                        if (editing && activeDragId == null) {
                                                            awaitEachGesture {
                                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                                var totalY = 0f
                                                                var totalX = 0f
                                                                var prev = down.position
                                                                while (true) {
                                                                    val ev = awaitPointerEvent()
                                                                    if (ev.changes.size > 1) break
                                                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                                    if (!ch.pressed) break
                                                                    totalX += ch.position.x - prev.x
                                                                    totalY += ch.position.y - prev.y
                                                                    prev = ch.position
                                                                    if (totalY > with(density) { 64.dp.toPx() } && totalY > kotlin.math.abs(totalX) * 1.4f && activeDragId == null) {
                                                                        ch.consume()
                                                                        exitEditMode()
                                                                        break
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .pointerInput(a.locked,a.doubleTapAction,editing) {
                                                    detectTapGestures(onLongPress = {
                                                        if (!a.locked && page != 0) {
                                                            editing = true
                                                            performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.LongPress)
                                                        }
                                                    }, onTap = {
                                                        if (editing) exitEditMode() else selected = null
                                                    }, onDoubleTap={
                                                        if(!editing && screen==LauncherDestination.HOME)when(a.doubleTapAction){
                                                            "search"->settleSearch(true)
                                                            "drawer"->settleDrawer(true)
                                                            "settings"->openSettings()
                                                            "lock"->a.lockPhoneScreen()
                                                            "edit"->if(!a.locked){
                                                                editing=true
                                                                performLauncherHaptic(launcherHaptic, a, HapticFeedbackType.LongPress)
                                                            }
                                                        }
                                                    })
                                                }) {
                                                    val cw = maxWidth / a.columns
                                                    val ch = maxHeight / a.rows
                                                    val cellX = with(density) { cw.toPx() }
                                                    val cellY = with(density) { ch.toPx() }

                                                    if (editing && !a.freePlacementEnabled) Canvas(Modifier.fillMaxSize()) {
                                                        val grid = Color.White.copy(alpha = .07f)
                                                        for (y in 0..a.rows) drawLine(grid, Offset(0f, y * cellY), Offset(size.width, y * cellY), strokeWidth = 1.dp.toPx())
                                                        for (x in 0..a.columns) drawLine(grid, Offset(x * cellX, 0f), Offset(x * cellX, size.height), strokeWidth = 1.dp.toPx())
                                                    }

                                                    val pageItems = a.items.filter { it.page == page - 1 }

                                                    pageItems.forEach { savedItem ->
                                                        val stackMembers = widgetStackMembers(a.items, savedItem)
                                                        if (visibleWidgetStackMember(a.items, savedItem).id != savedItem.id) return@forEach
                                                        key(savedItem.id) {
                                                            var resizePreview by remember { mutableStateOf<HomeItem?>(null) }
                                                            val previewItem = if (activeDragId != null && activeDragId != savedItem.id) {
                                                                liveGridPreview?.find { it.id == savedItem.id }
                                                            } else null
                                                            val item = resizePreview ?: previewItem ?: savedItem
                                                            val stackMemberIds = stackMembers.map { it.id }
                                                            val stackKey = savedItem.stackId.ifBlank { savedItem.id }
                                                            val stackSwipeThreshold = with(density) { 48.dp.toPx() }
                                                            val resizeSpec: AnimationSpec<Dp> = if(a.reducedMotion || item.kind in listOf("app", "app_shortcut", "folder")) snap() else tween(a.motionDuration(140), easing = FastOutSlowInEasing)
                                                            val moveSpec: AnimationSpec<Dp> = if (a.reducedMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 480f)
                                                            val freeX = FreeWorkspace.x(item,a.columns)
                                                            val freeY = FreeWorkspace.y(item,a.rows)
                                                            val displayX by animateDpAsState(if(a.freePlacementEnabled)maxWidth*freeX else cw*item.x, if(resizePreview!=null) resizeSpec else if (activeDragId != null) moveSpec else snap(), label = "widget_x")
                                                            val displayY by animateDpAsState(if(a.freePlacementEnabled)maxHeight*freeY else ch*item.y, if(resizePreview!=null) resizeSpec else if (activeDragId != null) moveSpec else snap(), label = "widget_y")
                                                            val displayWidth by animateDpAsState(cw * item.w, resizeSpec, label = "widget_width")
                                                            val displayHeight by animateDpAsState(ch * item.h, resizeSpec, label = "widget_height")
                                                            var drag by remember { mutableStateOf(Offset.Zero) }
                                                            var dragging by remember { mutableStateOf(false) }
                                                            var settling by remember { mutableStateOf(false) }
                                                            var itemBounds by remember { mutableStateOf(Rect.Zero) }
                                                            var editAtPress by remember { mutableStateOf(false) }
                                                            val haptic = LocalHapticFeedback.current
                                                            val viewConfiguration=LocalViewConfiguration.current
                                                            val scale by animateFloatAsState(
                                                                targetValue = if (dragging) 1.14f else 1f,
                                                                animationSpec = if (a.reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 520f),
                                                                label = "scale"
                                                            )
                                                            var edge by remember { mutableIntStateOf(0) }
                                                            var touchX by remember { mutableFloatStateOf(0f) }
                                                            fun startDrag(positionX:Float=cellX*item.w/2){
                                                                if(a.locked || settling || (dragSourcePage!=null && !dragging))return
                                                                if(item.positionLocked){
                                                                    editing=true;selected=item.id;selectedItemBounds=itemBounds
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    return
                                                                }
                                                                editing=true;selected=item.id;selectedItemBounds=itemBounds;dragging=true;dragSourcePage=page;touchX=positionX
                                                                activeDragId=item.id
                                                                lastHoveredCell=Triple((page-1).coerceAtLeast(0),item.x,item.y)
                                                                liveGridPreview=null
                                                                dockDragOver=false
                                                                trashDragOver=false
                                                                performLauncherHaptic(haptic,a,HapticFeedbackType.LongPress)
                                                            }
                                                            fun updateDrag(delta:Offset){
                                                                if(!dragging)return
                                                                drag+=delta
                                                                val fingerX=(if(a.freePlacementEnabled)freeX*cellX*a.columns else item.x*cellX)+touchX+drag.x
                                                                val fingerY=(if(a.freePlacementEnabled)freeY*cellY*a.rows else item.y*cellY)+cellY*0.5f+drag.y
                                                                val margin=with(density){32.dp.toPx()}
                                                                edge=when{fingerX<margin && pager.currentPage>1 -> -1;fingerX>cellX*a.columns-margin && pager.currentPage<8 -> 1;else -> 0}
                                                                dragEdge=edge
                                                                val overTrash=fingerY<-with(density){12.dp.toPx()} && fingerX in (cellX*a.columns*0.18f)..(cellX*a.columns*0.82f)
                                                                if(overTrash!=trashDragOver){
                                                                    trashDragOver=overTrash
                                                                    if(overTrash) performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
                                                                }
                                                                val overDock=!overTrash && item.kind=="app" && fingerY>cellY*a.rows+with(density){10.dp.toPx()} && a.dock.count{it.isNotBlank()}<a.dockSlots
                                                                if(overDock!=dockDragOver){
                                                                    dockDragOver=overDock
                                                                    if(overDock){ editing=true; performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove) }
                                                                }
                                                                if(overTrash || overDock){
                                                                    liveGridPreview=null
                                                                }else if(!a.freePlacementEnabled && cellX>0f && cellY>0f){
                                                                    val destSavedPage=((pageSlideTarget ?: pager.currentPage)-1).coerceAtLeast(0)
                                                                    val hx=(item.x+(drag.x/cellX).roundToInt()).coerceIn(0,(a.columns-item.w).coerceAtLeast(0))
                                                                    val hy=(item.y+(drag.y/cellY).roundToInt()).coerceIn(0,(a.rows-item.h).coerceAtLeast(0))
                                                                    val cell=Triple(destSavedPage,hx,hy)
                                                                    if(cell!=lastHoveredCell){
                                                                        lastHoveredCell=cell
                                                                        performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
                                                                        liveGridPreview=moveGridItemWithWidgetStacks(a.items.toList(),item.id,destSavedPage,hx,hy,a.columns,a.rows)
                                                                    }
                                                                }
                                                            }
                                                            fun finishDrag(cancel:Boolean){
                                                                if(!dragging)return
                                                                if(!cancel && trashDragOver){
                                                                    a.remove(item.id)
                                                                    performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
                                                                    drag=Offset.Zero;dragging=false;edge=0;dragEdge=0;dragSourcePage=null
                                                                    dockDragOver=false;trashDragOver=false;liveGridPreview=null;activeDragId=null;lastHoveredCell=null;selected=null
                                                                    return
                                                                }
                                                                if(!cancel && dockDragOver && item.kind=="app" && a.dock.count{it.isNotBlank()}<a.dockSlots){
                                                                    if(item.key !in a.dock){
                                                                        val blankIdx=a.dock.indexOfFirst{it.isBlank()}
                                                                        if(blankIdx>=0)a.dock[blankIdx]=item.key else a.dock.add(item.key)
                                                                    }
                                                                    a.items.removeAll{it.id==item.id}
                                                                    compactBlankDock()
                                                                    a.save()
                                                                    performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
                                                                    drag=Offset.Zero;dragging=false;edge=0;dragEdge=0;dragSourcePage=null
                                                                    dockDragOver=false;trashDragOver=false;liveGridPreview=null;activeDragId=null;lastHoveredCell=null;selected=null
                                                                    return
                                                                }
                                                                dockDragOver=false
                                                                trashDragOver=false
                                                                liveGridPreview=null
                                                                activeDragId=null
                                                                lastHoveredCell=null
                                                                if(!cancel && drag.getDistance()<viewConfiguration.touchSlop && pageSlideTarget==null && item.kind in (listOf("clock","battery","weather","music","timer","countdown","quick_note","changelog","widget"))){
                                                                    var opened=false
                                                                    if(item.kind in (listOf("clock","battery","weather","music","timer","countdown","quick_note"))) {widgetSettingsId=item.id;screen=LauncherDestination.WIDGET_SETTINGS;editing=false;selected=null;opened=true}
                                                                    else if(item.kind=="changelog"){changelogReturnScreen=LauncherDestination.HOME;screen=LauncherDestination.CHANGELOG;editing=false;selected=null;opened=true}
                                                                    else {editing=false;selected=null;opened=a.editWidget(item.widgetId)}
                                                                    drag=Offset.Zero;dragging=false;edge=0;dragEdge=0;dragSourcePage=null
                                                                    if(opened)return
                                                                    widgetMenuAnchor=itemBounds;widgetMenuId=item.id
                                                                    return
                                                                }
                                                                val destinationUiPage=pageSlideTarget ?: pager.currentPage
                                                                val destinationPage=(destinationUiPage-1).coerceAtLeast(0)
                                                                val workspaceWidth=(cellX*a.columns).coerceAtLeast(1f)
                                                                val workspaceHeight=(cellY*a.rows).coerceAtLeast(1f)
                                                                val safeCellX=cellX.coerceAtLeast(1f)
                                                                val safeCellY=cellY.coerceAtLeast(1f)
                                                                val requestedFreeX=freeX+drag.x/workspaceWidth
                                                                val requestedFreeY=freeY+drag.y/workspaceHeight
                                                                val targetX=(item.x+(drag.x/safeCellX).roundToInt()).coerceIn(0,(a.columns-item.w).coerceAtLeast(0))
                                                                val targetY=(item.y+(drag.y/safeCellY).roundToInt()).coerceIn(0,(a.rows-item.h).coerceAtLeast(0))
                                                                val freeTarget=if(!cancel&&a.freePlacementEnabled)moveFreeItemWithWidgetStacks(a.items,item.id,destinationPage,requestedFreeX,requestedFreeY,a.columns,a.rows)else null
                                                                val gridTarget=if(!cancel&&!a.freePlacementEnabled)moveGridItemWithWidgetStacks(a.items,item.id,destinationPage,targetX,targetY,a.columns,a.rows)else null
                                                                val canDrop=if(a.freePlacementEnabled)freeTarget!=null else gridTarget!=null
                                                                val proposedItem=if(a.freePlacementEnabled)freeTarget?.find{it.id==item.id}else gridTarget?.find{it.id==item.id}
                                                                val finalPage=if(canDrop)(proposedItem?.page?.plus(1)?:destinationUiPage)else page
                                                                val finalSavedPage=if(canDrop)(proposedItem?.page?:destinationPage)else (page-1).coerceAtLeast(0)
                                                                val finalX=if(canDrop)(proposedItem?.x?:targetX)else item.x
                                                                val finalY=if(canDrop)(proposedItem?.y?:targetY)else item.y
                                                                val finalFreeX=if(a.freePlacementEnabled&&canDrop)proposedItem?.let{FreeWorkspace.x(it,a.columns)}?:requestedFreeX else freeX
                                                                val finalFreeY=if(a.freePlacementEnabled&&canDrop)proposedItem?.let{FreeWorkspace.y(it,a.rows)}?:requestedFreeY else freeY
                                                                // Keep the source view alive until its visual position reaches the destination.
                                                                val start=drag+Offset((pager.currentPage-page+pager.currentPageOffsetFraction)*pager.layoutInfo.pageSize,0f)
                                                                val end=if(a.freePlacementEnabled)Offset((finalPage-page)*pager.layoutInfo.pageSize+(finalFreeX-freeX)*workspaceWidth,(finalFreeY-freeY)*workspaceHeight)else Offset((finalPage-page)*pager.layoutInfo.pageSize+(finalX-item.x)*cellX,(finalY-item.y)*cellY)
                                                                dragging=false;settling=true;edge=0;dragEdge=0;drag=start
                                                                scope.launch {
                                                                    try {
                                                                        if(!canDrop){
                                                                            pageSlideJob?.join()
                                                                            launch { pager.animateScrollToPage(page,animationSpec=tween(a.motionDuration(280),easing=FastOutSlowInEasing)) }
                                                                        }
                                                                        val position=Animatable(start,Offset.VectorConverter)
                                                                        position.animateTo(end,if(a.reducedMotion)snap() else spring(dampingRatio=0.82f,stiffness=540f)){drag=value}
                                                                         if(canDrop){
                                                                             a.moveHomeItemWithStacks(item.id,finalSavedPage,finalX,finalY,finalFreeX,finalFreeY,a.freePlacementEnabled)
                                                                             performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
                                                                         }
                                                                         else if(!cancel && !item.positionLocked)a.message(uiString(R.string.that_spot_is_already_in_use))
                                                                    } finally {
                                                                        drag=Offset.Zero;settling=false;dragSourcePage=null
                                                                    }
                                                                }
                                                            }
                                                            LaunchedEffect(dragging,edge){
                                                                while(dragging && edge!=0){
                                                                    delay(500)
                                                                    // An edge change cancels this timer, but must not cancel a page already sliding.
                                                                    if(pageSlideJob?.isActive==true){pageSlideJob?.join();continue}
                                                                    val target=pager.currentPage+edge
                                                                    if(target !in 1..a.homePageCount)break
                                                                    pageSlideTarget=target
                                                                    val slide=scope.launch {
                                                                        try {
                                                                            pager.animateScrollToPage(target, animationSpec=tween(a.motionDuration(280),easing=FastOutSlowInEasing))
                                                                        } finally { pageSlideTarget=null }
                                                                    }
                                                                    pageSlideJob=slide
                                                                    slide.join()
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    if(target==1 || target==a.homePageCount){edge=0;dragEdge=0}
                                                                }
                                                            }
                                                            val currentDragStart=rememberUpdatedState<(Offset)->Unit>({startDrag(it.x)})
                                                            val currentDragUpdate=rememberUpdatedState<(Offset)->Unit>({updateDrag(it)})
                                                            val currentDragFinish=rememberUpdatedState<(Boolean)->Unit>({finishDrag(it)})
                                                            val currentDragging=rememberUpdatedState(dragging)
                                                            // Entering edit mode changes grid dimensions; keep the active hold alive.
                                                            val gesture = Modifier.pointerInput(item.id,a.locked) {
                                                                detectDragGesturesAfterLongPress(
                                                                    onDragStart = { currentDragStart.value(it) },
                                                                    onDrag = { change, delta -> if(currentDragging.value){change.consume();currentDragUpdate.value(delta)} },
                                                                    onDragEnd = {currentDragFinish.value(false)},
                                                                    onDragCancel = {currentDragFinish.value(true)}
                                                                )
                                                            }
                                                            val stackSwipe = Modifier.widgetStackSwipe(
                                                                stackKey = "$stackKey|${stackMemberIds.joinToString("|")}",
                                                                enabled = stackMemberIds.size > 1 && !editing && item.canJoinWidgetStack() && item.kind !in setOf("widget", "music", "quick_note", "quick_apps"),
                                                                threshold = stackSwipeThreshold,
                                                                onSwipe = { direction -> a.stepWidgetStack(item.id, direction) }
                                                            )


                                                            Box(
                                                                Modifier
                                                                    .graphicsLayer {
                                                                        scaleX = scale
                                                                        scaleY = scale
                                                                        shadowElevation = if (dragging) 18.dp.toPx() else 0f
                                                                        shape = KabirDesign.shape(KabirDesign.Radii.tile)
                                                                    }
                                                                    .offset { IntOffset(with(density) { displayX.roundToPx() } + drag.x.roundToInt() + (if(dragging)((pager.currentPage-page+pager.currentPageOffsetFraction)*pager.layoutInfo.pageSize).roundToInt() else 0), with(density) { displayY.roundToPx() } + drag.y.roundToInt()) }
                                                                    .size(displayWidth, displayHeight)
                                                                    .onGloballyPositioned { itemBounds=it.boundsInWindow() }
                                                                    .testTag("home_item_${item.id}")
                                                                    .zIndex(if (dragging || settling) 5f else 0f)
                                                                    .padding(4.dp)
                                                                    .then(if(item.kind=="app")Modifier.pointerInput(item.id){
                                                                        awaitEachGesture {
                                                                            awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                                                                            editAtPress=editing
                                                                            do { val event=awaitPointerEvent(PointerEventPass.Initial) } while(event.changes.any{it.pressed})
                                                                        }
                                                                    }else Modifier)
                                                                    .then(if (item.kind != "widget") gesture else Modifier)
                                                                    .then(if (selected == item.id && editing) Modifier.border(1.5.dp, Color.White.copy(alpha = .50f), KabirDesign.shape(KabirDesign.Radii.tile)) else Modifier)
                                                                    .then(stackSwipe)
                                                            ) {
                                                                when (item.kind) {
                                                                    "folder" -> FolderTile(a, item, Modifier.fillMaxSize()) { if(editing) selected = item.id else openFolder = item.id }
                                                                    "clock" -> {val settings=a.clockWidgetSettings(item);Box(Modifier.fillMaxSize().clickable { if (editing) selected = item.id else a.openClockApp() }, contentAlignment = Alignment.CenterStart) { Clock(item.style,settings.config,a.widgetWeather[item.id],if(settings.source=="auto")a.deviceWeatherPlace?:settings.place else settings.place,a.widgetWeatherError[item.id]?:false,true) }}
                                                                    "battery" -> Box(Modifier.fillMaxSize().clickable { if (editing) selected = item.id else a.openBatterySettings() }) {
                                                                        val settings = a.batteryWidgetSettings(item)
                                                                        BatteryWidget(a.reducedMotion, item.style, accent = settings.accent,
                                                                            showPercentage = settings.showPercentage, showStatus = settings.showStatus,
                                                                            showChargingIndicator = settings.showChargingIndicator,
                                                                            surfaceAlpha = settings.surfaceAlpha)
                                                                    }
                                                                    "weather" -> {val settings=a.weatherWidgetSettings(item);WeatherWidget(a.widgetWeather[item.id],settings.copy(place=if(settings.source=="auto")a.deviceWeatherPlace?:settings.place else settings.place), a.widgetWeatherError[item.id]?:false,a.reducedMotion,Modifier.fillMaxSize().clickable { if(editing)selected=item.id else a.openWeatherApp() })}
                                                                    "music" -> MusicWidget(a,item,modifier=Modifier.fillMaxSize())
                                                                    "timer" -> TimerWidget(TimerWidgetSettings.fromJson(item.settingsJson),{a.updateProductivityWidgetSettings(item.id,"timer",it.toJson().toString())},{widgetSettingsId=item.id;screen=LauncherDestination.WIDGET_SETTINGS},Modifier.fillMaxSize())
                                                                    "countdown" -> CountdownWidget(CountdownWidgetSettings.fromJson(item.settingsJson),{widgetSettingsId=item.id;screen=LauncherDestination.WIDGET_SETTINGS},Modifier.fillMaxSize())
                                                                    "quick_note" -> QuickNoteWidget(QuickNoteWidgetSettings.fromJson(item.settingsJson),{a.updateProductivityWidgetSettings(item.id,"quick_note",it.toJson().toString())},{widgetSettingsId=item.id;screen=LauncherDestination.WIDGET_SETTINGS},{a.message(uiString(R.string.voice_input_is_unavailable_here_you_can_still_type_your_note))},Modifier.fillMaxSize())
                                                                    "changelog" -> WhatsNewWidget(a.changelogVersionName,Modifier.fillMaxSize()){changelogReturnScreen=LauncherDestination.HOME;screen=LauncherDestination.CHANGELOG}
                                                                    "search_bar" -> Box(Modifier.fillMaxSize().clickable { if (editing) selected = item.id else settleSearch(true) }) { SearchWidget() }
                                                                    "quick_apps" -> Box(Modifier.fillMaxSize().clickable { if (editing) selected = item.id }) { QuickAppsWidget(a) }
                                                                    "import_widget" -> {
                                                                        Surface(
                                                                            shape = KabirDesign.shape(KabirDesign.Radii.md),
                                                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                                                            modifier = Modifier.fillMaxSize().clickable {
                                                                                if (editing) selected = item.id else {
                                                                                    importWidgetId = item.id
                                                                                    widgetPickerReturnScreen = LauncherDestination.HOME
                                                                                    screen = LauncherDestination.WIDGETS
                                                                                }
                                                                            }
                                                                        ) {
                                                                            Column(
                                                                                Modifier.padding(8.dp),
                                                                                verticalArrangement = Arrangement.Center,
                                                                                horizontalAlignment = Alignment.CenterHorizontally
                                                                            ) {
                                                                                if (item.title.isNotBlank()) Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                                                                                Text(uiString(R.string.import_setup_widget), maxLines = 2, style = MaterialTheme.typography.labelSmall)
                                                                            }
                                                                        }
                                                                    }
                                                                    "widget" -> {
                                                                        AndroidView(
                                                                            factory = { ctx -> AppWidgetManager.getInstance(ctx).getAppWidgetInfo(item.widgetId)?.let{a.widgetHost.createView(ctx,item.widgetId,it)} ?: EditableWidgetView(ctx).apply{addView(android.widget.TextView(ctx).apply{text=ctx.getString(R.string.app_widget_unavailable);setTextColor(android.graphics.Color.WHITE)})} },
                                                                            update = { view ->
                                                                                (view as? EditableWidgetView)?.apply {
                                                                                    canEdit={ !a.locked }
                                                                                    startEdit={x->startDrag(x)}
                                                                                    moveEdit={x,y->updateDrag(Offset(x,y))}
                                                                                    finishEdit={cancel->finishDrag(cancel)}
                                                                                }
                                                                                val dimensions = Pair(((cw * item.w) - 8.dp).value.coerceAtLeast(1f), ((ch * item.h) - 8.dp).value.coerceAtLeast(1f))
                                                                                if (view.tag != dimensions) {
                                                                                    view.tag = dimensions
                                                                                    val opts = android.os.Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) }
                                                                                    if(android.os.Build.VERSION.SDK_INT >= 31) {
                                                                                        view.updateAppWidgetSize(opts, listOf(android.util.SizeF(dimensions.first, dimensions.second)))
                                                                                    } else {
                                                                                        @Suppress("DEPRECATION")
                                                                                        view.updateAppWidgetSize(opts, dimensions.first.toInt(), dimensions.second.toInt(), dimensions.first.toInt(), dimensions.second.toInt())
                                                                                    }
                                                                                }
                                                                            },
                                                                            modifier = Modifier.fillMaxSize()
                                                                        )

                                                                    }
                                                                    "app_shortcut" -> {
                                                                        val parentApp = a.apps.firstOrNull { it.key.substringBefore('/') == item.key }
                                                                        val tileApp = parentApp ?: DeviceApp(key = item.key, label = item.title)
                                                                        AppTile(tileApp, a.labels, a.round, Modifier.fillMaxSize(), labelOverride = item.title, onClick = {
                                                                            if (editing) {
                                                                                selected = item.id
                                                                                selectedItemBounds = itemBounds
                                                                            } else if (!LauncherShortcutPlatform.start(a, item.key, item.settingsJson, a.appLaunchOptions())) {
                                                                                a.message(uiText("This app shortcut is no longer available or launcher access was revoked."))
                                                                            }
                                                                        })
                                                                    }
                                                                    else -> {
                                                                        // Fast path: Attempt to find the app in the catalog.
                                                                        // If it's not in the catalog (e.g. catalog is still loading), 
                                                                        // use a placeholder or fallback.
                                                                        val app = launcherApp(item.key)
                                                                        if (app != null) {
                                                                             AppTile(app, a.labels, a.round, Modifier.fillMaxSize(), onClick = { if (editing) { selected = item.id; selectedItemBounds = itemBounds } else launchLauncherApp(app) })
                                                                        } else {
                                                                            // Instead of a skeleton, we can construct a dummy DeviceApp to show immediately
                                                                            // if we know its key, using the key as a temporary label.
                                                                            // The AppIcon component already caches and loads the icon asynchronously by key!
                                                                            val tempLabel = item.key.substringAfterLast('.').replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                                                                            val tempApp = DeviceApp(key = item.key, label = tempLabel)
                                                                             AppTile(tempApp, a.labels, a.round, Modifier.fillMaxSize(), onClick = { if (editing) { selected = item.id; selectedItemBounds = itemBounds } else a.open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(android.content.ComponentName.unflattenFromString(tempApp.key)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) })
                                                                        }
                                                                    }
                                                                }

                                                                if (editing && item.kind !in listOf("app", "app_shortcut", "folder") && stackMembers.none { it.positionLocked } && !item.positionLocked && !a.locked && !a.freePlacementEnabled) {
                                                                    val stackProviders = stackMembers.mapNotNull { member -> if(member.kind == "widget") AppWidgetManager.getInstance(context).getAppWidgetInfo(member.widgetId) else null }
                                                                    val rawMinW = stackProviders.maxOfOrNull { provider -> kotlin.math.ceil(with(density) { (provider.minResizeWidth.takeIf { n -> n > 0 } ?: provider.minWidth).toDp().value } / cw.value).toInt().coerceAtLeast(1) } ?: 1
                                                                    val rawMinH = stackProviders.maxOfOrNull { provider -> kotlin.math.ceil(with(density) { (provider.minResizeHeight.takeIf { n -> n > 0 } ?: provider.minHeight).toDp().value } / ch.value).toInt().coerceAtLeast(1) } ?: 1
                                                                    val minW = rawMinW.coerceIn(1, savedItem.w.coerceAtLeast(1))
                                                                    val minH = rawMinH.coerceIn(1, savedItem.h.coerceAtLeast(1))
                                                                    val maxW = (stackProviders.map { provider -> if(android.os.Build.VERSION.SDK_INT >= 31 && provider.maxResizeWidth > 0) kotlin.math.floor(with(density) { provider.maxResizeWidth.toDp().value } / cw.value).toInt().coerceAtLeast(1) else a.columns }.minOrNull() ?: a.columns).coerceAtLeast(minW)
                                                                    val maxH = (stackProviders.map { provider -> if(android.os.Build.VERSION.SDK_INT >= 31 && provider.maxResizeHeight > 0) kotlin.math.floor(with(density) { provider.maxResizeHeight.toDp().value } / ch.value).toInt().coerceAtLeast(1) else a.rows }.minOrNull() ?: a.rows).coerceAtLeast(minH)
                                                                    val horizontal = stackProviders.isEmpty() || stackProviders.all { it.resizeMode and android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0 }
                                                                    val vertical = stackProviders.isEmpty() || stackProviders.all { it.resizeMode and android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL != 0 }
                                                                    if (horizontal || vertical) {
                                                                        val cwPx = with(density) { cw.toPx() }.coerceAtLeast(1f)
                                                                        val chPx = with(density) { ch.toPx() }.coerceAtLeast(1f)
                                                                        Box(
                                                                            Modifier.fillMaxSize().zIndex(10f)
                                                                                .pointerInput(savedItem, minW, minH, maxW, maxH, horizontal, vertical) {
                                                                                    awaitEachGesture {
                                                                                        awaitFirstDown(requireUnconsumed = false)
                                                                                        var pinching = false
                                                                                        var totalZoomX = 1f
                                                                                        var totalZoomY = 1f
                                                                                        var prevSpanX = 0f
                                                                                        var prevSpanY = 0f
                                                                                        while (true) {
                                                                                            val event = awaitPointerEvent()
                                                                                            val pressed = event.changes.filter { it.pressed }
                                                                                            if (pressed.size >= 2) {
                                                                                                val p0 = pressed[0].position
                                                                                                val p1 = pressed[1].position
                                                                                                val spanX = kotlin.math.abs(p0.x - p1.x).coerceAtLeast(24f)
                                                                                                val spanY = kotlin.math.abs(p0.y - p1.y).coerceAtLeast(24f)
                                                                                                if (!pinching) {
                                                                                                    pinching = true
                                                                                                    prevSpanX = spanX
                                                                                                    prevSpanY = spanY
                                                                                                    totalZoomX = 1f
                                                                                                    totalZoomY = 1f
                                                                                                } else {
                                                                                                    totalZoomX *= (spanX / prevSpanX)
                                                                                                    totalZoomY *= (spanY / prevSpanY)
                                                                                                    prevSpanX = spanX
                                                                                                    prevSpanY = spanY
                                                                                                    val newW = if (horizontal) (savedItem.w * totalZoomX).roundToInt().coerceIn(minW, maxW) else savedItem.w
                                                                                                    val newH = if (vertical) (savedItem.h * totalZoomY).roundToInt().coerceIn(minH, maxH) else savedItem.h
                                                                                                    val next = savedItem.copy(
                                                                                                        w = newW.coerceAtMost(a.columns - savedItem.x),
                                                                                                        h = newH.coerceAtMost(a.rows - savedItem.y)
                                                                                                    )
                                                                                                    if (stackAwareGridFits(next, a.items, a.columns, a.rows)) {
                                                                                                        resizePreview = next
                                                                                                    }
                                                                                                }
                                                                                                pressed.forEach { it.consume() }
                                                                                            } else if (pinching) {
                                                                                                resizePreview?.let { a.resizeHomeWidgetStack(it) }
                                                                                                resizePreview = null
                                                                                                break
                                                                                            } else if (pressed.isEmpty()) {
                                                                                                break
                                                                                            }
                                                                                        }
                                                                                    }
                                                                                }
                                                                        ) {
                                                                            if (selected == item.id) {
                                                                                @Composable
                                                                                fun ResizeEdgeHandle(alignment: Alignment, edge: String) {
                                                                                    Box(
                                                                                        Modifier
                                                                                            .align(alignment)
                                                                                            .size(28.dp)
                                                                                            .zIndex(12f)
                                                                                            .testTag("resize_${item.id}_$edge")
                                                                                            .pointerInput(savedItem, edge, minW, minH, maxW, maxH, cwPx, chPx) {
                                                                                                var dragDelta = Offset.Zero
                                                                                                detectDragGestures(
                                                                                                    onDragStart = { dragDelta = Offset.Zero },
                                                                                                    onDrag = { change, amount ->
                                                                                                        change.consume()
                                                                                                        dragDelta += amount
                                                                                                        val dxCells = (dragDelta.x / cwPx).roundToInt()
                                                                                                        val dyCells = (dragDelta.y / chPx).roundToInt()
                                                                                                        val next = when (edge) {
                                                                                                            "right" -> savedItem.copy(w = (savedItem.w + dxCells).coerceIn(minW, minOf(maxW, (a.columns - savedItem.x).coerceAtLeast(minW))))
                                                                                                            "bottom" -> savedItem.copy(h = (savedItem.h + dyCells).coerceIn(minH, minOf(maxH, (a.rows - savedItem.y).coerceAtLeast(minH))))
                                                                                                            "left" -> {
                                                                                                                val rightEdge = savedItem.x + savedItem.w
                                                                                                                val minX = (rightEdge - maxW).coerceAtLeast(0); val newX = (savedItem.x + dxCells).coerceIn(minX, (rightEdge - minW).coerceAtLeast(minX))
                                                                                                                savedItem.copy(x = newX, w = rightEdge - newX)
                                                                                                            }
                                                                                                            "top" -> {
                                                                                                                val bottomEdge = savedItem.y + savedItem.h
                                                                                                                val minY = (bottomEdge - maxH).coerceAtLeast(0); val newY = (savedItem.y + dyCells).coerceIn(minY, (bottomEdge - minH).coerceAtLeast(minY))
                                                                                                                savedItem.copy(y = newY, h = bottomEdge - newY)
                                                                                                            }
                                                                                                            else -> savedItem
                                                                                                        }
                                                                                                        if (stackAwareGridFits(next, a.items, a.columns, a.rows)) {
                                                                                                            resizePreview = next
                                                                                                        }
                                                                                                    },
                                                                                                    onDragEnd = {
                                                                                                        resizePreview?.let { a.resizeHomeWidgetStack(it) }
                                                                                                        resizePreview = null
                                                                                                    },
                                                                                                    onDragCancel = { resizePreview = null }
                                                                                                )
                                                                                            },
                                                                                        contentAlignment = Alignment.Center
                                                                                    ) {
                                                                                        Box(
                                                                                            Modifier
                                                                                                .size(10.dp)
                                                                                                .clip(CircleShape)
                                                                                                .background(Color.White)
                                                                                                .border(1.5.dp, Color.Black.copy(alpha = 0.55f), CircleShape)
                                                                                        )
                                                                                    }
                                                                                }
                                                                                if (horizontal) {
                                                                                    ResizeEdgeHandle(Alignment.CenterStart, "left")
                                                                                    ResizeEdgeHandle(Alignment.CenterEnd, "right")
                                                                                }
                                                                                if (vertical) {
                                                                                    ResizeEdgeHandle(Alignment.TopCenter, "top")
                                                                                    ResizeEdgeHandle(Alignment.BottomCenter, "bottom")
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            if (stackMemberIds.size > 1 && !editing) {
                                                                WidgetStackIndicator(
                                                                    memberIds = stackMemberIds,
                                                                    activeId = item.id,
                                                                    onSelect = { memberId -> a.activateWidgetStackMember(stackKey, memberId) },
                                                                    onSwipe = { direction -> a.stepWidgetStack(item.id, direction) },
                                                                    threshold = stackSwipeThreshold,
                                                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).zIndex(15f)
                                                                )
                                                            }
                                                            }
                                                        }
                                                    }
                                                }

                                                Spacer(Modifier.height(114.dp))
                                                } // Home page
                                            } // HorizontalPager
                                            if (!editing && screen == LauncherDestination.HOME && !drawerVisible && !searchVisible && (pager.currentPage > 0 || clickerDragActive) && a.isKabirUiModuleInstalled("home_modes")) {
                                                HomeModeSwitchControl(
                                                    a,
                                                    Modifier.align(Alignment.TopStart).padding(horizontal = 16.dp).zIndex(16f),
                                                    scrolling = pager.isScrollInProgress || clickerDragActive,
                                                    clickerSwipe = Modifier.draggable(
                                                        state = clickerDragState,
                                                        orientation = Orientation.Horizontal,
                                                        reverseDirection = LocalLayoutDirection.current == LayoutDirection.Ltr,
                                                        onDragStarted = { clickerDragActive = true },
                                                        onDragStopped = { velocity ->
                                                            try {
                                                                pager.scroll { with(pagerFlingBehavior) { performFling(velocity) } }
                                                                if (kotlin.math.abs(pager.currentPageOffsetFraction) > 0.01f) {
                                                                    pager.animateScrollToPage(pager.currentPage.coerceIn(0, pager.pageCount - 1))
                                                                }
                                                            } finally {
                                                                clickerDragActive = false
                                                            }
                                                        }
                                                    ),
                                                    onManage = { openFeatureApp("home_modes", LauncherDestination.HOME) }
                                                )
                                            }
                                            if ((pager.currentPage <= a.homePageCount || (editing && pager.currentPage < pager.pageCount)) && workspacePageProgress > .001f) {
                                                KabirPageIndicators(
                                                    count = pager.pageCount,
                                                    selected = pager.currentPage,
                                                    accent = accent,
                                                    todayIndex = 0,
                                                    reducedMotion = a.reducedMotion,
                                                    onSelect = { i -> scope.launch { if (a.reducedMotion) pager.scrollToPage(i) else pager.animateScrollToPage(i) } },
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .padding(bottom = 92.dp)
                                                        .graphicsLayer { alpha = workspacePageProgress }
                                                        .zIndex(16f)
                                                )
                                            }
                                            if (pager.currentPage <= a.homePageCount && (workspacePageProgress > .001f || dockDragActive || pager.isScrollInProgress)) {
                                                Box(
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp)
                                                        .height(92.dp)
                                                        .graphicsLayer { alpha = workspacePageProgress }
                                                        .zIndex(16f)
                                                        .draggable(
                                                            state = dockDragState,
                                                            orientation = Orientation.Horizontal,
                                                            enabled = dragSourcePage == null,
                                                            reverseDirection = LocalLayoutDirection.current == LayoutDirection.Ltr,
                                                            onDragStarted = { dockDragActive = true },
                                                            onDragStopped = { velocity ->
                                                                try {
                                                                    pager.scroll { with(pagerFlingBehavior) { performFling(velocity * 2.2f) } }
                                                                    if (kotlin.math.abs(pager.currentPageOffsetFraction) > 0.01f) {
                                                                        pager.animateScrollToPage(pager.currentPage.coerceIn(0, pager.pageCount - 1))
                                                                    }
                                                                } finally {
                                                                    dockDragActive = false
                                                                }
                                                            }
                                                        ),
                                                    content = { dockContent() }
                                                )
                                            }
                                            } // miniaturized home Box

                                            if (editing && (activeDragId != null || dockDragging)) {
                                                Box(
                                                    Modifier
                                                        .align(Alignment.TopCenter)
                                                        .padding(top = 12.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(if (trashDragOver) Color.White else Color(0xFF0A0A0A))
                                                        .border(
                                                            width = if (trashDragOver) 1.5.dp else 1.dp,
                                                            color = Color.White.copy(alpha = if (trashDragOver) 1f else 0.45f),
                                                            shape = RoundedCornerShape(999.dp)
                                                        )
                                                        .padding(horizontal = 22.dp, vertical = 10.dp)
                                                        .zIndex(25f)
                                                ) {
                                                    Text(
                                                        uiString(R.string.remove),
                                                        color = if (trashDragOver) Color.Black else Color.White,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                            if (editing && !todayPageActive) {
                                                Row(
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 14.dp)
                                                        .zIndex(20f),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (pager.currentPage <= a.homePageCount) {
                                                        Box(
                                                            Modifier
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(Color(0xFF0A0A0A))
                                                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                                                .clickable {
                                                                    importWidgetId = null
                                                                    widgetPickerReturnScreen = LauncherDestination.HOME
                                                                    screen = LauncherDestination.WIDGETS
                                                                }
                                                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                                        ) {
                                                            Text(
                                                                uiString(R.string.widgets),
                                                                color = Color.White,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        Modifier
                                                            .clip(RoundedCornerShape(999.dp))
                                                            .background(Color(0xFF0A0A0A))
                                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                                            .clickable {
                                                                wallpaperHubReturnScreen = LauncherDestination.HOME
                                                                screen = LauncherDestination.WALLPAPERS
                                                            }
                                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                                    ) {
                                                        Text(
                                                            uiString(R.string.settings_wallpapers),
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Box(
                                                        Modifier
                                                            .clip(RoundedCornerShape(999.dp))
                                                            .background(Color(0xFF0A0A0A))
                                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                                            .clickable { openSettings() }
                                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                                    ) {
                                                        Text(
                                                            uiString(R.string.settings),
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    val doneLabel = uiString(R.string.done)
                                                    Box(
                                                        Modifier
                                                            .clip(RoundedCornerShape(999.dp))
                                                            .background(Color(0xFF0A0A0A))
                                                            .border(1.dp, Color.White.copy(alpha = 0.70f), RoundedCornerShape(999.dp))
                                                            .clickable { exitEditMode() }
                                                            .semantics { contentDescription = doneLabel }
                                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                                                            val path = androidx.compose.ui.graphics.Path().apply {
                                                                moveTo(size.width * 0.18f, size.height * 0.52f)
                                                                lineTo(size.width * 0.42f, size.height * 0.76f)
                                                                lineTo(size.width * 0.84f, size.height * 0.26f)
                                                            }
                                                            drawPath(
                                                                path = path,
                                                                color = Color.White,
                                                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                                    width = 2.2.dp.toPx(),
                                                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                                                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            } // edit Box
                                    } // LocalHomeEditing
                                        }

                                        if (
                                            screen == LauncherDestination.HOME && !editing && !emptyModeIntroDismissed &&
                                            a.activeHomeModeId != HomeModeRepository.EVERYDAY_ID && a.homeModes.size > 1 &&
                                            a.items.isEmpty() && a.dock.isEmpty()
                                        ) {
                                            EmptyHomeModeWelcome(
                                                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp).zIndex(20f),
                                                onSetup = { emptyModeAppSetupOpen = true },
                                                onDismiss = {
                                                    emptyModeIntroDismissed = true
                                                    a.getSharedPreferences("launcher", 0).edit().putBoolean(emptyModeIntroPrefKey, true).apply()
                                                    editing = true
                                                    selected = null
                                                }
                                            )
                                            if (emptyModeAppSetupOpen) HomeModeAppSetupDialog(
                                                a = a,
                                                creatingMode = false,
                                                onDismiss = { emptyModeAppSetupOpen = false },
                                                onFinish = { _, appKeys ->
                                                    a.applyAppsToActiveHomeMode(appKeys).also { error ->
                                                        if (error == null) {
                                                            emptyModeIntroDismissed = true
                                                            a.getSharedPreferences("launcher", 0).edit().putBoolean(emptyModeIntroPrefKey, true).apply()
                                                        }
                                                    }
                                                }
                                            )
                                        }

                                        // Home dimming handled by overlays
                                    }

                                    // OVERLAYS (AnimatedVisibility)
                                    run {
                                        val dismissConnection = remember(screenHeightPx) {
                                            object : NestedScrollConnection {
                                                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                                    if (source == NestedScrollSource.UserInput && drawerProgress < 1f) {
                                                        drawerSettle?.cancel()
                                                        drawerProgress = (drawerProgress - available.y / (screenHeightPx * .18f)).coerceIn(0f, 1f)
                                                        return available
                                                    }
                                                    return Offset.Zero
                                                }
                                                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                                                    if (source == NestedScrollSource.UserInput && available.y > 0f) {
                                                        drawerSettle?.cancel()
                                                        drawerProgress = (drawerProgress - available.y / (screenHeightPx * .18f)).coerceIn(0f, 1f)
                                                        return Offset(0f, available.y)
                                                    }
                                                    return Offset.Zero
                                                }
                                                override suspend fun onPreFling(available: Velocity): Velocity {
                                                    if (drawerProgress < 1f) {
                                                        settleDrawer(if (kotlin.math.abs(available.y) > 220f) available.y < 0f else drawerProgress > .80f)
                                                        return available
                                                    }
                                                    return Velocity.Zero
                                                }
                                            }
                                        }
                                        Box(Modifier.fillMaxSize().graphicsLayer {
                                            translationY = if (!drawerVisible) screenHeightPx * 2f else (1f - drawerProgress) * screenHeightPx * 0.22f
                                            alpha = drawerProgress.coerceIn(0f, 1f)
                                            val s = 0.94f + 0.06f * drawerProgress
                                            scaleX = s
                                            scaleY = s
                                        }.then(if (drawerVisible) Modifier.testTag("app_drawer") else Modifier.clearAndSetSemantics { })
                                            .background(KabirDesign.chromeBackground.copy(alpha = 0.66f * drawerProgress))
                                            .nestedScroll(dismissConnection)) {
                                            Drawer(a, isOpen = drawerVisible, onBack = { settleDrawer(false) }, onLaunch = { a.launch(it) }, onHold = { showAppMenu(it) }, onSearchEverything = { query -> searchHandoff = query; settleDrawer(false); settleSearch(true) }, onOpenSettings = { settleDrawer(false); openSettings(SettingsPage.APP_DRAWER) }, onDrawerDrag = { amount -> drawerSettle?.cancel(); drawerProgress = (drawerProgress - amount / (screenHeightPx * .18f)).coerceIn(0f, 1f) }, onDrawerDragEnd = { settleDrawer(drawerProgress > .80f) }, kabirApps = KabirUiFeatureModules.drawerApps(a.installedKabirUiModules), onKabirApp = { app ->
                                                val id=KabirUiFeatureModules.idForAppKey(app.key)
                                                settleDrawer(false)
                                                if(id!=null)openKabirUiApp(id,LauncherDestination.HOME)
                                            }, onKabirHold = { app -> showAppMenu(app) })
                                        }
                                    }
                                    run {
                                      if(searchVisible){
                                        Box(Modifier.fillMaxSize()
                                            .then(if (searchVisible) Modifier.searchDismissGesture(
                                                onStart = { searchSettle?.cancel() },
                                                onDrag = { amount -> searchProgress = (searchProgress + amount / (screenHeightPx * .28f)).coerceIn(0f, 1f) },
                                                onEnd = { velocity -> settleSearch(if(kotlin.math.abs(velocity) > 600f) velocity > 0f else searchProgress > .9f) }) else Modifier)
                                            .graphicsLayer {
                                                translationY = (1f - searchProgress) * 20.dp.toPx()
                                                scaleX = .88f + .12f * searchProgress; scaleY = scaleX
                                                transformOrigin = TransformOrigin(.5f,.22f)
                                                alpha = searchProgress
                                            }
                                            .then(if (searchVisible) Modifier.testTag("quick_search") else Modifier.clearAndSetSemantics { })) {
                                            Box(Modifier.fillMaxSize().background(
                                                if (a.searchFrosted) KabirDesign.chromeBackground.copy(alpha = a.visualQuality.frostScrimAlpha)
                                                else KabirDesign.glassFill.copy(alpha = .72f)
                                            ))
                                            if(searchVisible)Box(Modifier.fillMaxSize().clickable(interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null){settleSearch(false)})
                                            Column(Modifier.fillMaxSize().imePadding()) {
                                                UniversalSearch(a, onBack = { settleSearch(false) }, onLaunch = { app ->
                                                    val kabirId = KabirUiFeatureModules.idForAppKey(app.key)?.takeIf { KabirUiFeatureModules.isVirtualAppKey(app.key) }
                                                    if (kabirId != null) {
                                                        settleSearch(false)
                                                        openKabirUiApp(kabirId, LauncherDestination.HOME)
                                                    } else a.launch(app)
                                                }, onHold = { showAppMenu(it) },
                                                    onLaunchShortcut = { shortcut ->
                                                        settleSearch(false)
                                                        if (!LauncherShortcutPlatform.start(a, shortcut.packageName, shortcut.id, a.appLaunchOptions())) {
                                                            a.message(uiText("This app shortcut is no longer available or launcher access was revoked."))
                                                        }
                                                    },
                                                    onSaveShortcut = { shortcut ->
                                                        if (a.locked) {
                                                            a.message(uiString(R.string.unlock_your_home_screen_to_make_changes))
                                                        } else if (a.items.any { it.kind == "app_shortcut" && it.key == shortcut.packageName && it.settingsJson == shortcut.id }) {
                                                            a.message(uiText("This shortcut is already on your home screen."))
                                                        } else {
                                                            val oldSize = a.items.size
                                                            val targetPage = (pager.currentPage - 1).coerceIn(0, 7)
                                                            a.place(HomeItem(UUID.randomUUID().toString(), "app_shortcut", key = shortcut.packageName, page = targetPage, title = shortcut.label, settingsJson = shortcut.id), targetPage)
                                                            if (a.items.size > oldSize) {
                                                                a.message(uiText("Added ${shortcut.label} to your home screen."))
                                                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                                                    val pinned = LauncherShortcutPlatform.setPinned(a, shortcut.packageName, shortcut.id, true)
                                                                    if (!pinned) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                                        a.message(uiText("Android could not pin this shortcut. The app may remove it later."))
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    initialQuery = searchHandoff,
                                                    requestFocus = searchReady,
                                                    modifier = Modifier.weight(1f))

                                            }
                                        }
                                    }
                                    }
                                    if(screen==LauncherDestination.WALLPAPERS){WallpaperHub(a,onBack={screen=wallpaperHubReturnScreen})}
                                    if(screen==LauncherDestination.WALLPAPER_MARKET){WallpaperMarketScreen(a,onBack={screen=wallpaperMarketReturnScreen},onApplied={screen=LauncherDestination.HOME})}
                                    val overlayEnter = fadeIn(tween(a.motionDuration(200), easing = FastOutSlowInEasing))
                                    val overlayExit = fadeOut(tween(a.motionDuration(160), easing = FastOutSlowInEasing))
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.CHANGELOG, enter = overlayEnter, exit = overlayExit) {
                                        ChangeLogScreen(a, onBack = { screen = changelogReturnScreen })
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.SETTINGS, enter = overlayEnter, exit = overlayExit) {
                                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f))) {
                                            pageStates.SaveableStateProvider("launcher_settings_${settingsStartPage.name}"){
                                                SettingsScreen(
                                                    a,
                                                    back = { screen = if(settingsReturnScreen==LauncherDestination.SETUP)LauncherDestination.SETUP else settingsReturnScreen },
                                                    onSetup = { screen = LauncherDestination.SETUP },
                                                    onModeSetup = { pageStates.removeState("home_mode_setup"); setupReturnsToHomeModes = true; screen = LauncherDestination.SETUP },
                                                    onIntro = { screen = LauncherDestination.WELCOME },
                                                    onChangelog = { changelogReturnScreen = LauncherDestination.SETTINGS; screen = LauncherDestination.CHANGELOG },
                                                    onClockSettings = { screen = LauncherDestination.CLOCK_SETTINGS },
                                                    onIconSettings = { screen = LauncherDestination.ICON_SETTINGS },
                                                    onWallpapers = { wallpaperHubReturnScreen = LauncherDestination.SETTINGS; screen = LauncherDestination.WALLPAPERS },
                                                    onWallpaperMarket = { wallpaperMarketReturnScreen = LauncherDestination.SETTINGS; screen = LauncherDestination.WALLPAPER_MARKET },
                                                    initialPage = settingsStartPage,
                                                )
                                            }
                                        }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.ICON_SETTINGS, enter = overlayEnter, exit = overlayExit) {
                                        IconSettingsScreen(a, onBack = { openSettings() })
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.CLOCK_SETTINGS, enter = overlayEnter, exit = overlayExit) {
                                        androidx.activity.compose.BackHandler { screen=if(widgetSettingsId!=null)LauncherDestination.WIDGET_SETTINGS else LauncherDestination.HOME }
                                        val item=a.items.find{it.id==widgetSettingsId && it.kind=="clock"}
                                        if(item!=null){val settings=a.clockWidgetSettings(item);ClockSettings(a,onBack={screen=LauncherDestination.WIDGET_SETTINGS},config=settings.config,onConfigChange={a.updateClockWidgetSettings(item.id,settings.copy(config=it))},source=settings.source,place=settings.place,onSelection={mode,city->a.updateClockWidgetSettings(item.id,settings.copy(source=mode,place=city))},weatherOverride=a.widgetWeather[item.id],staleOverride=a.widgetWeatherError[item.id]?:false)}
                                        else ClockSettings(a, onBack = { screen = LauncherDestination.HOME })
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible=screen==LauncherDestination.WIDGET_SETTINGS,enter=overlayEnter,exit=overlayExit){
                                        val widget=a.items.find{it.id==widgetSettingsId}
                                        if(widget==null){
                                            LaunchedEffect(widgetSettingsId){widgetSettingsId=null;screen=LauncherDestination.HOME}
                                        }else{
                                            val back={widgetSettingsId=null;screen=LauncherDestination.HOME}
                                            when(widget.kind){
                                                "timer"->TimerWidgetSettingsPage(a,widget,back)
                                                "countdown"->CountdownWidgetSettingsPage(a,widget,back)
                                                "quick_note"->QuickNoteWidgetSettingsPage(a,widget,back)
                                                else->BuiltInWidgetSettings(a,widget,onBack=back,onClockOptions={screen=LauncherDestination.CLOCK_SETTINGS},clockSettings=if(widget.kind=="clock")a.clockWidgetSettings(widget)else null)
                                            }
                                        }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.FEATURE_APP, enter = overlayEnter, exit = overlayExit) {
                                        pageStates.SaveableStateProvider("kabirui_feature_${activeFeatureId}") {
                                            when {
                                                activeFeatureId in kabirProfileStudioIds && !featureFineTune -> KabirFeatureProfileStudio(a, activeFeatureId, back = { screen = featureReturnScreen }, onFineTune = { featureFineTune = true })
                                                activeFeatureId == "motion_studio" -> MotionStudioScreen(a, back = { screen = featureReturnScreen })
                                                else -> SettingsScreen(a, back = { if (featureFineTune) featureFineTune = false else screen = featureReturnScreen }, onSetup = { screen = LauncherDestination.SETUP }, onIntro = { screen = LauncherDestination.WELCOME }, onChangelog = { changelogReturnScreen = featureReturnScreen; screen = LauncherDestination.CHANGELOG }, initialPage = featureSettingsPage, onModeSetup = { pageStates.removeState("home_mode_setup"); setupReturnsToHomeModes = true; screen = LauncherDestination.SETUP })
                                            }
                                        }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.SETUP || screen == LauncherDestination.WELCOME, enter = overlayEnter, exit = overlayExit) {
                                        pageStates.SaveableStateProvider(if (setupReturnsToHomeModes) "home_mode_setup" else "home_setup") {
                                            key(screen == LauncherDestination.WELCOME) { HomeSetup(a,showIntro=screen==LauncherDestination.WELCOME, creatingMode=setupReturnsToHomeModes, onComplete = {
                                                val completedHomeModeSetup = setupReturnsToHomeModes
                                                setupReturnsToHomeModes = false
                                                screen = LauncherDestination.HOME
                                                editing = false
                                                selected = null
                                                if (!completedHomeModeSetup) a.requireDefaultHome()
                                            }, onCancel = { if(setupReturnsToHomeModes){setupReturnsToHomeModes=false;openSettings(SettingsPage.HOME_MODES)}else openSettings() }) }
                                        }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = screen == LauncherDestination.WIDGETS, enter = overlayEnter, exit = overlayExit) {
                                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f))) {
                                            WidgetsScreen(a, (pager.currentPage-1).coerceAtLeast(0), importWidgetId = importWidgetId) {
                                                importWidgetId = null
                                                screen = widgetPickerReturnScreen
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }

                if(a.setupCelebration)SetupCelebration(a)
                widgetMenuId?.let { id ->
                    a.items.find{it.id==id}?.let{widget->
                        WidgetManagePopup(a,widget,widgetMenuAnchor,onDismiss={widgetMenuId=null},
                            onSettings = { if (widget.kind in configurableBuiltInWidgets) openWidgetSettings(id) else a.editWidget(widget.widgetId) },
                            onResize={editing=true;selected=id},
                            onRemove={a.remove(id);selected=null})
                    }
                }
                openFolder?.let { id ->
                    val folder = a.items.find { it.id == id && it.kind == "folder" }
                    if (folder == null) {
                        LaunchedEffect(id) { openFolder = null }
                    } else {
                        key(id) {
                            FolderPanel(
                                a,
                                folder,
                                onClose = { openFolder = null },
                                onEdit = { editedFolder = id; folderSeedKeys = emptyList(); openFolder = null; folderEditor = true }
                            )
                        }
                    }
                }
                if (folderEditor) {
                    val folder = a.items.find { it.id == editedFolder && it.kind == "folder" }
                    if (editedFolder != null && folder == null) {
                        LaunchedEffect(editedFolder) { folderEditor = false; editedFolder = null; folderSeedKeys = emptyList() }
                    } else {
                        FolderEditor(
                            a,
                            folder,
                            (pager.currentPage - 1).coerceAtLeast(0),
                            seedKeys = folderSeedKeys
                        ) {
                            folderEditor = false
                            editedFolder = null
                            folderSeedKeys = emptyList()
                            // Selected home app may have been moved into the new folder.
                            if (selected != null && a.items.none { it.id == selected }) selected = null
                        }
                    }
                }

                menu?.let { app ->
                    key(app.key,menuAnchor){AppManagePopup(a,app,menuAnchor,onDismiss={menu=null},
                        homeItemId=menuHomeId,
                        onHome={
                            if(menuHomeId!=null){a.remove(menuHomeId!!);selected=null}
                            else {
                                a.addApp(app,(pager.currentPage-1).coerceAtLeast(0))
                                if(drawerVisible) settleDrawer(false)
                                if(searchVisible) settleSearch(false)
                            }
                        },
                        onDock={
                            val adding = !a.dock.contains(app.key)
                            if(!adding) {
                                a.dock[a.dock.indexOf(app.key)] = ""
                                compactBlankDock()
                            } else {
                                // Empty dock in edit shows 4 slots — seed blanks so Add to dock fills a slot, not shrinks to 1.
                                if (a.dock.isEmpty()) repeat(a.dockSlots) { a.dock.add("") }
                                var added = false
                                when {
                                    a.dock.any { it.isBlank() } -> { a.dock[a.dock.indexOfFirst { it.isBlank() }] = app.key; added = true }
                                    a.dock.size < a.dockSlots -> { a.dock.add(app.key); added = true }
                                    else -> a.message(uiString(R.string.remove_a_dock_app_first))
                                }
                                if (added) {
                                    if(drawerVisible) settleDrawer(false)
                                    if(searchVisible) settleSearch(false)
                                }
                            }
                            a.save()
                        },
                        onKabirOpen={id -> settleDrawer(false);openKabirUiApp(id,LauncherDestination.HOME)},
                        onKabirManage={id -> settleDrawer(false); when(id){
                            KabirUiFeatureModules.SETTINGS_ID->openSettings()
                            KabirUiFeatureModules.WALLPAPER_MARKET_ID->screen=LauncherDestination.WALLPAPER_MARKET
                            else->{
                                val page=KabirUiFeatureModules.settingsPageFor(id)
                                if(id in KabirUiFeatureModules.optionalFeatureIds && page!=null) openSettings(page)
                                else openFeatures(LauncherDestination.HOME)
                            }
                        }})}
                }
                if (showHomeLayoutEditor && editing && screen == LauncherDestination.HOME) {
                    HomeLayoutEditor(
                        a = a,
                        minimumPageCount = maxOf(1, pager.currentPage),
                        onDismiss = { showHomeLayoutEditor = false },
                        onDeletePage = if (pager.currentPage in 1..a.homePageCount && a.homePageCount > 1) {
                            { if (a.deleteHomePage(pager.currentPage - 1)) showHomeLayoutEditor = false }
                        } else null,
                        onApply = { columns, rows, iconScale, labels, dockSlots, homePages ->
                            a.applyHomeLayout(columns, rows, iconScale, labels, dockSlots, homePages)
                        }
                    )
                }
                val updateRelease = a.availableLauncherUpdate
                val updateUiVisible = screen == LauncherDestination.HOME && a.onboarded && !editing && !a.defaultLauncherGatePending && !drawerVisible && !searchVisible && !a.setupCelebration
                // One banner at a time so the home grid stays the visual anchor.
                val showUpdateBanner = updateUiVisible && updateRelease != null && !a.updateBannerDismissed
                val showKofiCard = updateUiVisible && !showUpdateBanner && !a.kofiCardDismissed
                val showWhatsNewBanner = updateUiVisible && !showUpdateBanner && !showKofiCard && !a.whatsNewBannerDismissed
                if (showUpdateBanner || showKofiCard || showWhatsNewBanner) {
                    Column(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) {
                        if (showUpdateBanner && updateRelease != null) {
                            LauncherUpdateBanner(
                                release = updateRelease,
                                modifier = Modifier.fillMaxWidth(),
                                onUpdate = a::openLauncherUpdate,
                                onDismiss = a::dismissLauncherUpdateBanner
                            )
                        } else if (showKofiCard) {
                            KofiHomeBanner(
                                onOpen = { a.dismissKofiCard(); a.openKofi() },
                                onDismiss = a::dismissKofiCard
                            )
                        } else if (showWhatsNewBanner) {
                            WhatsNewBanner(
                                versionName = a.changelogVersionName,
                                summary = KabirUIChangelog.bannerSummary(a.changelogChanges),
                                onOpen = { a.dismissWhatsNewBanner(); changelogReturnScreen = LauncherDestination.HOME; screen = LauncherDestination.CHANGELOG },
                                onDismiss = a::dismissWhatsNewBanner
                            )
                        }
                    }
                }
                if (updateUiVisible && updateRelease != null && a.showImportantUpdatePopup) {
                    LauncherImportantUpdateDialog(
                        release = updateRelease,
                        onUpdate = a::openLauncherUpdate,
                        onLater = a::deferImportantLauncherUpdate
                    )
                }
                if(a.defaultLauncherGatePending && !a.setupCelebration)DefaultLauncherGate(a)
                var showStartupLoading by remember { mutableStateOf(!startupLoadingShown) }
                if (showStartupLoading) {
                    StartupLoadingOverlay(onFinished = {
                        startupLoadingShown = true
                        showStartupLoading = false
                    })
                }
                if (screen == LauncherDestination.HOME && HomeModeSwitchState.switchingToName == null && !a.setupCelebration) {
                    val undoRevision = a.homeModeRevision
                    val undoTarget = remember(undoRevision, a.activeHomeModeId) { a.undoHomeModeTarget }
                    if (undoTarget != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 8.dp)
                                .zIndex(30f)
                                .testTag("home_screen_mode_undo"),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xE6141414),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    uiFormat(R.string.mode_badge_label, "name" to a.activeHomeModeName),
                                    fontSize = 12.5.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium
                                )
                                TextButton(
                                    onClick = { a.undoHomeModeSwitch() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.heightIn(min = 32.dp).testTag("home_screen_mode_undo_button")
                                ) {
                                    Text(uiFormat(R.string.undo_to_mode, "name" to undoTarget.name), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    onClick = { a.dismissHomeModeUndo() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.heightIn(min = 32.dp)
                                ) {
                                    Text(uiText("×"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                }
                HomeModeSwitchState.switchingToName?.let { targetModeName ->
                    HomeModeSwitchingSkeleton(
                        modeName = targetModeName,
                        columns = a.columns,
                        dockSlots = a.dockSlots
                    )
                }
            }
        }
      }
    }
}

private var startupLoadingShown = false

@Composable
private fun HomeModeSwitchingSkeleton(modeName: String, columns: Int, dockSlots: Int) {
    val label = uiFormat(R.string.switching_home_mode, "name" to modeName)
    val surfaceColor = Color(0xFF141414)
    val innerBlockColor = Color(0xFF1E1E1E)
    val hairlineBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    val gridColumns = columns.coerceIn(4, 5)
    val dockCount = dockSlots.coerceIn(3, 5)

    LaunchedEffect(modeName) {
        delay(4000L)
        if (HomeModeSwitchState.switchingToName == modeName) {
            HomeModeSwitchState.switchingToName = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .background(Color.Black)
            .testTag("home_mode_switching_skeleton")
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().height(112.dp),
                shape = RoundedCornerShape(20.dp),
                color = surfaceColor,
                border = hairlineBorder
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                ) {
                    Box(
                        Modifier
                            .width(120.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(innerBlockColor)
                    )
                    Box(
                        Modifier
                            .width(168.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(innerBlockColor)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                repeat(2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(gridColumns) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = surfaceColor,
                                    border = hairlineBorder
                                ) {}
                                Box(
                                    Modifier
                                        .width(36.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(surfaceColor)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth().height(88.dp),
                shape = RoundedCornerShape(24.dp),
                color = surfaceColor,
                border = hairlineBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(dockCount) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(innerBlockColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable private fun Intro(a:MainActivity){HomeSetup(a,onComplete={a.requireDefaultHome()},onCancel={a.startManualHome();a.requireDefaultHome()})}

@Composable internal fun SettingsSection(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 28.dp, bottom = 16.dp))
}

@Composable internal fun SettingToggle(title:String,subtitle:String,value:Boolean,change:(Boolean)->Unit){FocusToggle(title,value,subtitle,onChange=change)}

@Composable internal fun SettingsChoice(title:String,options:List<Pair<String,String>>,selected:String,onSelect:(String)->Unit){
 var expanded by remember(title){mutableStateOf(false)}
 val label=options.firstOrNull{it.first==selected}?.second?:options.first().second
 Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Text(uiText(title),modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge);Box{
  OutlinedButton(onClick={expanded=true}){Text(uiText(label))}
  DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){options.forEach{(value,text)->DropdownMenuItem(text={Text(uiText(text))},onClick={expanded=false;onSelect(value)})}}
 }}
}
