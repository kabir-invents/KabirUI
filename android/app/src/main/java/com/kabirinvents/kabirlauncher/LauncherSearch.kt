package com.kabirinvents.kabirlauncher

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.material3.OutlinedTextField as MaterialOutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Job
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@Composable internal fun Modifier.searchDismissGesture(
    canDismiss: () -> Boolean = { true },
    onStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onEnd: (Float) -> Unit,
): Modifier {
    val allow by rememberUpdatedState(canDismiss)
    val start by rememberUpdatedState(onStart)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Choose the gesture owner at touch-down. A fling that reaches the
            // last result should not suddenly turn into a close gesture.
            if (!allow()) return@awaitEachGesture
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var previous = down.position
            var total = Offset.Zero
            var dismissing = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                tracker.addPosition(change.uptimeMillis, change.position)
                val delta = change.position - previous
                previous = change.position
                total += delta
                if(!dismissing && total.y < -viewConfiguration.touchSlop && kotlin.math.abs(total.y) > kotlin.math.abs(total.x)) {
                    dismissing = true; start(); drag(total.y + viewConfiguration.touchSlop)
                } else if(dismissing) drag(delta.y)
                if(dismissing) change.consume()
                if(!change.pressed) break
            } while(true)
            if(dismissing) end(tracker.calculateVelocity().y)
        }
    }
}

private val searchSidePadding = 16.dp
private val searchTrayShape = RoundedCornerShape(26.dp)
private val searchItemShape = RoundedCornerShape(12.dp)

@Composable
private fun SearchRowDivider(contrast: Boolean) {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp, end = 4.dp),
        color = Color.White.copy(alpha = if (contrast) .48f else .16f),
    )
}

@Composable
private fun SearchAppRow(app: DeviceApp, tag: String, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit) {
    val activity = LocalActivity.current as? MainActivity
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val contrast = activity?.highContrast == true
    val larger = activity?.largeTouchTargets == true
    val appLabel = activity?.appLabel(app) ?: app.label
    val openActions = { activity?.appMenuAnchor = anchor; onHold(app) }
    val actionsLabel = uiFormat(R.string.actions_for_applabel, "appLabel" to appLabel)
    val iconAnchor = remember(app.key) { LaunchIconAnchor() }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (larger) 68.dp else 56.dp)
                .onGloballyPositioned { anchor = it.boundsInWindow() }.testTag(tag).clip(searchItemShape)
                .combinedClickable(role = Role.Button, onClick = { iconAnchor.capture(activity); onLaunch(app) },
                    onLongClickLabel = actionsLabel, onLongClick = openActions)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app, activity?.round ?: true, Modifier.size(40.dp).onGloballyPositioned { iconAnchor.coordinates = it })
            Text(appLabel, modifier = Modifier.padding(start = 12.dp).weight(1f), maxLines = 1,
                color = Color.White, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = openActions, modifier = Modifier.size(48.dp)
                .semantics { contentDescription = actionsLabel }.testTag("search_app_actions_${app.key}")) {
                MoreVertGlyph(color = Color.White.copy(alpha = if (contrast) .98f else .78f), size = 18.dp)
            }
        }
        SearchRowDivider(contrast)
    }
}

@Composable
private fun SearchAppTray(
    a: MainActivity,
    apps: List<DeviceApp>,
    columns: Int,
    heading: String,
    trayTag: String,
    itemPrefix: String,
    showMore: Boolean? = null,
    onToggle: (() -> Unit)? = null,
    onLaunch: (DeviceApp) -> Unit,
    onHold: (DeviceApp) -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag(trayTag)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchSectionHeading(heading, Modifier.weight(1f))
            if (onToggle != null && showMore != null) {
                val state = uiString(if (showMore) R.string.quick_search_expanded else R.string.quick_search_collapsed)
                TextButton(
                    onClick = onToggle,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("search_show_more")
                        .semantics { stateDescription = state },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(uiString(if (showMore) R.string.quick_search_show_less else R.string.quick_search_show_more),
                        color = if (a.highContrast) Color.White else Color(0xFFBFE5F0),
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Surface(shape = searchTrayShape, color = if (a.highContrast) Color(0xFF202631) else Color.White.copy(alpha = .11f)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                apps.take(columns).forEach { app ->
                    key(app.key) {
                        var anchor by remember { mutableStateOf(Rect.Zero) }
                        val launchAnchor = remember { LaunchIconAnchor() }
                        val name = a.appLabel(app)
                        val actionsLabel = uiFormat(R.string.actions_for_applabel, "appLabel" to name)
                        val openActions = { a.appMenuAnchor = anchor; onHold(app) }
                        Column(
                            Modifier.weight(1f).clip(searchItemShape).heightIn(min = 72.dp)
                                .onGloballyPositioned { anchor = it.boundsInWindow() }
                                .testTag("$itemPrefix${app.key}").combinedClickable(
                                    role = Role.Button,
                                    onClick = { launchAnchor.capture(a); onLaunch(app) },
                                    onLongClickLabel = actionsLabel,
                                    onLongClick = openActions,
                                )
                                .padding(horizontal = 2.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIcon(app, a.round, Modifier.size(if (columns < 4) 42.dp else 46.dp)
                                .onGloballyPositioned { launchAnchor.coordinates = it })
                            Text(name, Modifier.fillMaxWidth().padding(top = 6.dp), color = Color.White,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                repeat((columns - apps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable private fun SearchShortcutIcon(a: MainActivity, shortcut: InstalledAppShortcut) {
    val context = LocalContext.current
    val densityDpi = LocalResources.current.displayMetrics.densityDpi
    var icon by remember(shortcut.favoriteKey) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shortcut.favoriteKey, densityDpi, a.accessVersion) {
        icon = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            LauncherShortcutPlatform.loadIcon(context, shortcut.packageName, shortcut.id, densityDpi)
        }
    }
    if (icon != null) {
        Image(icon!!, contentDescription = null, modifier = Modifier.size(36.dp).clip(KabirDesign.shape(KabirDesign.Radii.sm)))
    } else {
        val app = a.apps.firstOrNull { it.key.substringBefore('/') == shortcut.packageName }
        if (app != null) AppIcon(app, a.round, Modifier.size(36.dp))
        else Box(Modifier.size(36.dp).clip(KabirDesign.shape(KabirDesign.Radii.sm)).background(Color.White.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
            Text(shortcut.label.take(1), color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable private fun SearchShortcutRow(
    a: MainActivity,
    shortcut: InstalledAppShortcut,
    favorite: Boolean,
    onLaunch: (InstalledAppShortcut) -> Unit,
    onFavorite: (InstalledAppShortcut) -> Unit,
    onSaveToHome: (InstalledAppShortcut) -> Unit
) {
    val contrast = a.highContrast
    val larger = a.largeTouchTargets
    val safeTag = shortcut.favoriteKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (larger) 68.dp else 58.dp)
                .testTag("search_shortcut_$safeTag").clip(searchItemShape)
                .clickable(role = Role.Button) { onLaunch(shortcut) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { SearchShortcutIcon(a, shortcut) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White,
                    style = MaterialTheme.typography.titleSmall)
                Text(if (shortcut.pinned) "${shortcut.appLabel} · ${uiString(R.string.pinned)}" else shortcut.appLabel,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = if (contrast) .96f else .78f),
                    style = MaterialTheme.typography.bodySmall)
            }
            IconButton(
                onClick = { onFavorite(shortcut) },
                modifier = Modifier.size(48.dp).semantics { contentDescription = uiFormat(if (favorite) R.string.remove_wallpaper_favorite else R.string.save_wallpaper_favorite, "name" to shortcut.label) }
                    .testTag("search_shortcut_favorite_$safeTag")
            ) { HeartGlyph(color = if (favorite) KabirDesign.chromeAccent else Color.White.copy(alpha = .78f), size = 18.dp) }
            IconButton(
                onClick = { onSaveToHome(shortcut) },
                modifier = Modifier.size(48.dp).semantics { contentDescription = uiFormat(R.string.shortcut_add_named_to_home, "name" to shortcut.label) }
                    .testTag("search_shortcut_add_home_$safeTag")
            ) { SettingsNavGlyph(SettingsNavIcon.HOME, if (contrast) Color.White else Color.White.copy(alpha = .84f), Modifier.size(18.dp)) }
        }
        SearchRowDivider(contrast)
    }
}

@Composable private fun SearchAction(
    title: String,
    subtitle: String,
    tag: String,
    icon: @Composable () -> Unit = { IconSearch(color = KabirDesign.chromeAccent) },
    external: Boolean = false,
    onClick: () -> Unit,
) {
    val activity = LocalActivity.current as? MainActivity
    val contrast = activity?.highContrast == true
    val larger = activity?.largeTouchTargets == true
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (larger) 68.dp else 56.dp).testTag(tag)
                .clip(searchItemShape).clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
            Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
                Text(uiText(title), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(uiText(subtitle), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = Color.White.copy(alpha = if (contrast) .96f else .78f), style = MaterialTheme.typography.bodySmall)
                }
            }
            Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                val ink = Color.White.copy(alpha = if (contrast) 1f else .76f)
                if (external) {
                    Canvas(Modifier.size(16.dp)) {
                        val start = Offset(size.width * .23f, size.height * .77f)
                        val end = Offset(size.width * .77f, size.height * .23f)
                        val stroke = 1.7.dp.toPx()
                        drawLine(ink, start, end, stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .36f, end.y), end, stroke, StrokeCap.Round)
                        drawLine(ink, end, Offset(end.x, size.height * .64f), stroke, StrokeCap.Round)
                    }
                } else Chevron(color = ink)
            }
        }
        SearchRowDivider(contrast)
    }
}

@Composable
private fun SearchDestination(title: String, query: String, engine: LauncherSearchEngine?, onClick: () -> Unit) {
    SearchAction(title, query, tag = if (engine != null) "search_google" else "search_play_store",
        icon = { SearchProviderMark(engine) }, external = true, onClick = onClick)
}

@Composable
private fun SearchStatus(message: String) {
    Text(uiText(message), color = Color.White.copy(alpha = .86f), style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
}

@Composable
private fun SearchSectionHeading(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier = modifier.padding(top = 10.dp, bottom = 5.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun UniversalSearch(a: MainActivity, onBack: () -> Unit, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit,
    onLaunchShortcut: (InstalledAppShortcut) -> Unit, onSaveShortcut: (InstalledAppShortcut) -> Unit,
    initialQuery: String = "", requestFocus: Boolean = true, modifier: Modifier = Modifier,
    expandPill: Boolean = requestFocus || initialQuery.isNotBlank(),
    onDismissStart: () -> Unit = {},
    onDismissDrag: (Float) -> Unit = {},
    onDismissEnd: (Float) -> Unit = {},
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val focusRequester = remember { FocusRequester() }
    var inputFocused by remember { mutableStateOf(false) }
    var showAllApps by rememberSaveable { mutableStateOf(false) }
    val searchFieldShape = RoundedCornerShape(50)
    val searchInputLabel = uiString(R.string.search)
    val searchWallpaper = rememberControlLensWallpaper(a)
    val hasQuery = query.isNotEmpty()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var favoriteShortcutKeys by remember(context) { mutableStateOf(ShortcutFavoriteStore.read(context)) }
    var shortcutResults by remember { mutableStateOf<List<InstalledAppShortcut>>(emptyList()) }
    var shortcutAccessAvailable by remember { mutableStateOf(false) }

    // Recent searches state (stored in SharedPreferences "launcher_search_history")
    val searchHistoryPrefs = remember(context) { context.getSharedPreferences("launcher_search_history", android.content.Context.MODE_PRIVATE) }
    var recentSearches by remember(context) {
        mutableStateOf(
            searchHistoryPrefs.getStringSet("searches", emptySet())?.toList()?.sorted() ?: emptyList()
        )
    }

    fun saveSearchQuery(q: String) {
        val trimmed = q.trim()
        if (trimmed.length < 2) return
        val updated = listOf(trimmed) + recentSearches.filter { !it.equals(trimmed, ignoreCase = true) }
        val limited = updated.take(10)
        recentSearches = limited
        searchHistoryPrefs.edit().putStringSet("searches", limited.toSet()).apply()
    }

    fun clearSearchHistory() {
        recentSearches = emptyList()
        searchHistoryPrefs.edit().remove("searches").apply()
    }

    fun launch(app: DeviceApp) {
        keyboard?.hide()
        focusManager.clearFocus()
        if (query.isNotBlank()) saveSearchQuery(query)
        val countsPrefs = context.getSharedPreferences("launcher_app_launches", android.content.Context.MODE_PRIVATE)
        val currentCount = countsPrefs.getInt(app.key, 0)
        countsPrefs.edit().putInt(app.key, currentCount + 1).apply()
        onLaunch(app)
    }
    fun manage(app:DeviceApp){keyboard?.hide();focusManager.clearFocus();onHold(app)}
    fun launchShortcut(shortcut: InstalledAppShortcut) { keyboard?.hide(); focusManager.clearFocus(); if (query.isNotBlank()) saveSearchQuery(query); onLaunchShortcut(shortcut) }
    fun toggleShortcutFavorite(shortcut: InstalledAppShortcut) {
        val wasFavorite = shortcut.favoriteKey in favoriteShortcutKeys
        val next = favoriteShortcutKeys.toMutableSet().apply {
            if (wasFavorite) remove(shortcut.favoriteKey) else add(shortcut.favoriteKey)
        }.toSet()
        favoriteShortcutKeys = next
        ShortcutFavoriteStore.write(context, next)
        val remainsOnHome = a.hasShortcutInAnyHomeMode(shortcut.packageName, shortcut.id)
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            LauncherShortcutPlatform.setPinned(context, shortcut.packageName, shortcut.id, !wasFavorite || remainsOnHome)
        }
    }
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    LaunchedEffect(requestFocus, windowInfo) {
        if (requestFocus) {
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            withFrameNanos { }
            focusRequester.requestFocus()
            withFrameNanos { }
            keyboard?.show()
        } else if (inputFocused) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    val hasContactsPermission = remember(a.accessVersion) { androidx.core.content.ContextCompat.checkSelfPermission(context,
        android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED }
    val rawQuery=query.trim()
    val commandQuery=rawQuery.lowercase(Locale.ROOT).removePrefix("open ").removePrefix("launch ").removePrefix("start ").removePrefix("apps ").removePrefix("web ").removePrefix("search web ").trim()
    val visibleApps = remember(a.apps, a.hiddenApps.toList()) { a.apps.filter { it.key !in a.hiddenApps } }
    val localAppNames = remember(visibleApps, a.appCustomizations.toMap()) {
        visibleApps.associate { app -> app.key to a.appLabel(app) }
    }
    val browseApps = remember(visibleApps, localAppNames) {
        visibleApps.sortedBy { localAppNames[it.key].orEmpty().lowercase(Locale.ROOT) }
    }

    val appLaunchesPrefs = remember(context) { context.getSharedPreferences("launcher_app_launches", android.content.Context.MODE_PRIVATE) }
    var appLaunchScores by remember(context) { mutableStateOf<Map<String, Long>>(emptyMap()) }
    LaunchedEffect(context, a.accessVersion) {
        appLaunchScores = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val scores = mutableMapOf<String, Long>()
                for ((key, count) in appLaunchesPrefs.all) {
                    if (count is Number) scores[key] = count.toLong()
                }
                if (a.hasUsageAccess()) {
                    val now = System.currentTimeMillis()
                    val stats = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
                        ?.queryAndAggregateUsageStats(now - 7L * 86400000, now).orEmpty()
                    for ((pkg, stat) in stats) {
                        val foreground = stat.totalTimeInForeground
                        if (foreground > 0) scores[pkg] = (scores[pkg] ?: 0L) + (foreground / 1000)
                    }
                }
                scores
            }.getOrDefault(emptyMap())
        }
    }

    val matchingApps = remember(commandQuery, a.searchAppsEnabled, visibleApps, localAppNames, a.installedKabirUiModules, appLaunchScores) {
        if (commandQuery.isEmpty() || !a.searchAppsEnabled) emptyList()
        else {
            val kabirApps = KabirUiFeatureModules.searchableApps(a.installedKabirUiModules, commandQuery, a::appLabel)
                .filter { it.key !in a.hiddenApps }
            (visibleApps + kabirApps).asSequence().distinctBy { it.key }
                .mapNotNull { app ->
                    val label = localAppNames[app.key] ?: a.appLabel(app)
                    val rank = quickSearchLabelRank(app.label, label, commandQuery) ?: return@mapNotNull null
                    Triple(app, label, rank)
                }
                .sortedWith(compareBy<Triple<DeviceApp, String, Int>> { it.third }
                    .thenByDescending { (app) -> appLaunchScores[app.key] ?: appLaunchScores[app.key.substringBefore('/')] ?: 0L }
                    .thenBy { it.second.lowercase(Locale.ROOT) }
                    .thenBy { it.first.key })
                .map { it.first }
                .toList()
        }
    }
    val hiddenShortcutPackages = remember(a.hiddenApps.toList()) { a.hiddenApps.map { it.substringBefore('/') }.toSet() }
    LaunchedEffect(commandQuery, a.searchAppsEnabled, favoriteShortcutKeys, a.accessVersion, hiddenShortcutPackages) {
        shortcutResults = emptyList()
        if (!a.searchAppsEnabled || (commandQuery.isNotBlank() && commandQuery.length < 2)) return@LaunchedEffect
        if (commandQuery.isNotBlank()) delay(140)
        shortcutAccessAvailable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            LauncherShortcutPlatform.hasHostPermission(context)
        }
        val available = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            LauncherShortcutPlatform.search(context, commandQuery)
        }.filterNot { it.packageName in hiddenShortcutPackages }
        shortcutResults = if (commandQuery.isBlank()) {
            available.filter { it.pinned || it.favoriteKey in favoriteShortcutKeys }
        } else available.take(20)
    }
    val contactMode=when{
        query.trim().startsWith("call ",true)->"call"
        query.trim().startsWith("text ",true)||query.trim().startsWith("message ",true)->"message"
        else->"both"
    }
    val contactQuery=when(contactMode){"call"->query.trim().drop(5);"message"->query.trim().substringAfter(' ').trim();else->query.trim()}
    var smartPicks by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(query.isBlank(), a.accessVersion, a.recentApps.toList(), a.hiddenApps.toList(), a.smartSuggestions, a.apps) {
        if (query.isBlank() && a.smartSuggestions) {
            val available = a.apps.filter { it.key !in a.hiddenApps }
            smartPicks = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                a.suggestApps(available, 8)
            }
        } else smartPicks = emptyList()
    }
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var files by remember { mutableStateOf<List<SearchFile>>(emptyList()) }
    val settingsQuery=query.trim().lowercase().removePrefix("open ").removePrefix("settings ").removePrefix("setting ").trim()
    val settingsMatches = remember(settingsQuery) { matchDeviceSettings(settingsQuery) }
    val playCommand = rawQuery.startsWith("play ", ignoreCase = true)
    val webCommand = rawQuery.startsWith("web ", ignoreCase = true) ||
        rawQuery.startsWith("search web ", ignoreCase = true)
    val showWebFirst = a.webFirst || webCommand
    val playQuery=when {
        rawQuery.startsWith("play store ",true)->rawQuery.drop("play store ".length).trim()
        playCommand->rawQuery.drop("play ".length).trim()
        else->""
    }
    val webQuery=when {
        rawQuery.startsWith("search web ",true)->rawQuery.drop("search web ".length).trim()
        rawQuery.startsWith("web ",true)->rawQuery.drop("web ".length).trim()
        playCommand->""
        else->rawQuery
    }
    val calculatorResult=if(webCommand||playCommand) null else SafeCalculator.evaluate(rawQuery)
    var webPicks by remember { mutableStateOf<List<String>>(emptyList()) }
    val webEngine = a.webSearchEngine
    val searchWebLabel = if (webEngine == LauncherSearchEngine.GOOGLE) uiString(R.string.search_google)
        else uiFormat(R.string.search_with_engine, "engine" to webEngine.label)
    LaunchedEffect(webQuery, a.searchWebEnabled, webCommand, webEngine) {
        webPicks=emptyList()
        if(a.searchWebEnabled && webCommand && webQuery.length>=2 && webEngine == LauncherSearchEngine.GOOGLE) {
            delay(280)
            webPicks=a.webSuggestions(webQuery)
        }
    }
    LaunchedEffect(query, FileSearchIndex.entries) {
        files = emptyList()
        if(query.trim().length >= 2) {
            delay(180)
            val index = FileSearchIndex.entries; val needle = query.trim()
            files = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { index.filter { it.name.contains(needle, ignoreCase = true) }.take(20) }
        }
    }
    LaunchedEffect(contactQuery, hasContactsPermission, a.searchContactsEnabled) {
        contacts = emptyList()
        if(contactQuery.isNotBlank() && hasContactsPermission && a.searchContactsEnabled) {
            delay(150)
            contacts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { a.queryContacts(contactQuery).distinctBy { it.name to it.number } }
        }
    }
    val showMatches = query.isNotBlank()
    val resultsEntrance = remember { Animatable(1f) }
    LaunchedEffect(showMatches, a.reducedMotion) {
        if (showMatches && !a.reducedMotion) {
            resultsEntrance.snapTo(.82f)
            resultsEntrance.animateTo(1f, tween(a.motionDuration(150), easing = FastOutSlowInEasing))
        } else resultsEntrance.snapTo(1f)
    }
    fun copyCalculation(result:String) {
        context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("KabirUI",result))
        a.message(uiString(R.string.copied))
    }
    val suggestedApps = remember(a.smartSuggestions, a.searchAppsEnabled, smartPicks, visibleApps) {
        if (!a.smartSuggestions || !a.searchAppsEnabled) emptyList()
        else (smartPicks.mapNotNull { key -> visibleApps.firstOrNull { it.key == key } } + visibleApps)
            .distinctBy { it.key }.take(4)
    }
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(rawQuery, showAllApps) { searchListState.scrollToItem(0) }
    BoxWithConstraints(modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        val columns = quickSearchTrayColumns((maxWidth - searchSidePadding * 2).value, LocalDensity.current.fontScale, a.largeTouchTargets)
        val suggestedTray = suggestedApps.take(columns)
        val appTray = matchingApps.take(columns)
        val suggestedKeys = remember(suggestedTray) { suggestedTray.map { it.key }.toSet() }
        val featuredKeys = remember(appTray) { appTray.map { it.key }.toSet() }
        val browse = remember(browseApps, suggestedKeys) { browseApps.filterNot { it.key in suggestedKeys } }
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth()
                    .searchDismissGesture(canDismiss = { (!showAllApps || query.isNotBlank()) && !searchListState.canScrollForward },
                        onStart = onDismissStart, onDrag = onDismissDrag, onEnd = onDismissEnd)
                    .graphicsLayer {
                        alpha = resultsEntrance.value
                        translationY = 10.dp.toPx() * (1f - resultsEntrance.value)
                    }
                    .testTag("search_results"),
                state = searchListState,
                contentPadding = PaddingValues(start = searchSidePadding, end = searchSidePadding, top = 6.dp, bottom = 12.dp),
            ) {
                if (query.isBlank()) {
                    if (suggestedTray.isNotEmpty()) {
                        item("suggested_apps_card") {
                            SearchAppTray(a, suggestedTray, columns, uiString(R.string.quick_search_suggestions), "smart_icons",
                                itemPrefix = "smart_icons_", showMore = showAllApps.takeIf { browse.isNotEmpty() }, onToggle = {
                                    showAllApps = !showAllApps
                                    if (showAllApps) { keyboard?.hide(); focusManager.clearFocus() }
                                }, onLaunch = ::launch, onHold = ::manage)
                        }
                    }
                    if (showAllApps && suggestedTray.isNotEmpty() && browse.isNotEmpty()) {
                        item("browse_apps_heading") {
                            Box(Modifier.testTag("quick_search_all_apps")
                                .animateItem(fadeInSpec = if (a.reducedMotion) null else tween(a.motionDuration(150)),
                                    placementSpec = null, fadeOutSpec = null)) {
                                SearchSectionHeading(uiString(R.string.apps))
                            }
                        }
                        items(browse, key = { "browse_${it.key}" }) { app ->
                            Box(Modifier.animateItem(fadeInSpec = if (a.reducedMotion) null else tween(a.motionDuration(150)),
                                placementSpec = null, fadeOutSpec = null)) {
                                SearchAppRow(app, "search_browse_${app.key}", ::launch, ::manage)
                            }
                        }
                    }
                    if (recentSearches.isNotEmpty()) {
                        item("recent_searches_section") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = uiText("Recent searches"),
                                        modifier = Modifier.semantics { heading() },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    TextButton(onClick = { clearSearchHistory() }, modifier = Modifier.testTag("search_history_clear")) {
                                        Text(
                                            text = uiString(R.string.clear),
                                            fontSize = 12.sp,
                                            color = KabirDesign.chromeAccent
                                        )
                                    }
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(recentSearches, key = { "recent_$it" }) { item ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White.copy(alpha = .10f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                            modifier = Modifier.heightIn(min = 48.dp).clickable { query = item }.testTag("recent_search_chip_$item")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                IconSearch(color = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = item,
                                                    fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 168.dp), color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (shortcutResults.isNotEmpty()) {
                        item("favorite_shortcuts_heading") { SearchSectionHeading(uiString(R.string.favorites_2)) }
                        items(shortcutResults, key = { "favorite_${it.favoriteKey}" }) { shortcut ->
                            SearchShortcutRow(a, shortcut, shortcut.favoriteKey in favoriteShortcutKeys,
                                onLaunch = ::launchShortcut, onFavorite = ::toggleShortcutFavorite, onSaveToHome = onSaveShortcut)
                        }
                    }
                    val visibleSavedFavorites = favoriteShortcutKeys.filter { it.substringBefore('\u001f') !in hiddenShortcutPackages }.toSet()
                    val availableSavedFavorites = shortcutResults.map { it.favoriteKey }.toSet()
                    if (a.searchAppsEnabled && visibleSavedFavorites.isNotEmpty()) {
                        if (!shortcutAccessAvailable) item("shortcut_access_unavailable") { SearchStatus(uiString(R.string.shortcut_access_unavailable)) }
                        else if (visibleSavedFavorites.any { it !in availableSavedFavorites }) item("shortcut_saved_unavailable") { SearchStatus(uiString(R.string.shortcut_saved_unavailable)) }
                    }
                } else {
                    fun addWebResults() {
                        if (a.searchWebEnabled && webQuery.isNotBlank()) {
                            if(webCommand) items(webPicks, key = { "web_suggestion_$it" }) { suggestion ->
                                SearchAction(suggestion, searchWebLabel, "web_suggestion_$suggestion", icon = { SearchProviderMark(webEngine) }, external = true) {
                                    a.searchWeb(suggestion)
                                }
                            }
                            item("google") {
                                SearchDestination(searchWebLabel, webQuery, webEngine) { a.searchWeb(webQuery) }
                            }
                        }
                    }

                    val storeQuery = if (playCommand) playQuery else webQuery
                    fun addStoreResult() {
                        if (a.searchPlayStoreEnabled && storeQuery.isNotBlank()) item("play_store") {
                            SearchDestination(uiString(R.string.search_play_store), storeQuery, null) { a.searchPlayStore(storeQuery) }
                        }
                    }
                    if(a.searchAppsEnabled && matchingApps.isEmpty() && !playCommand && !webCommand &&
                        (a.searchWebEnabled || a.searchPlayStoreEnabled)){
                        item("no_matching_apps"){SearchSectionHeading(uiString(R.string.quick_no_apps))}
                    }
                    if (playCommand) addStoreResult()
                    if(calculatorResult!=null) item("calculation") {
                        SearchAction("$rawQuery = $calculatorResult", uiString(R.string.copy), "search_calculation") { copyCalculation(calculatorResult) }
                    }
                    if (showWebFirst) addWebResults()
                    if (a.searchAppsEnabled && appTray.isNotEmpty()) {
                        item("featured_search_apps") {
                            SearchAppTray(a, appTray, columns, uiString(R.string.quick_search_top_matches), "search_apps",
                                itemPrefix = "search_app_", onLaunch = ::launch, onHold = ::manage)
                        }
                        val remaining = matchingApps.filterNot { it.key in featuredKeys }
                        if (remaining.isNotEmpty()) {
                            item("other_search_apps") { SearchSectionHeading(uiString(R.string.quick_installed_apps)) }
                            items(remaining, key = { "app_${it.key}" }) { app ->
                                SearchAppRow(app, "search_app_${app.key}", ::launch, ::manage)
                            }
                        }
                    }
                    if (a.searchAppsEnabled && shortcutResults.isNotEmpty()) {
                        item("shortcuts_heading") {
                            SearchSectionHeading(uiString(R.string.app_shortcuts), Modifier.testTag("search_shortcuts"))
                        }
                        items(shortcutResults, key = { "shortcut_${it.favoriteKey}" }) { shortcut ->
                            SearchShortcutRow(
                                a, shortcut, shortcut.favoriteKey in favoriteShortcutKeys,
                                onLaunch = ::launchShortcut,
                                onFavorite = ::toggleShortcutFavorite,
                                onSaveToHome = onSaveShortcut
                            )
                        }
                    }
                    if (!showWebFirst) addWebResults()
                    if (!playCommand && a.webFirst) addStoreResult()

                    if (a.searchContactsEnabled && hasContactsPermission && contacts.isNotEmpty()) {
                        item("contacts_heading") {
                            SearchSectionHeading(uiString(R.string.contacts), Modifier.testTag("search_contacts"))
                        }
                        contacts.forEach { contact ->
                            val contactKey = "${contact.name}_${contact.number}"
                            if (contactMode != "message") item("contact_call_$contactKey") {
                                SearchAction("Call ${contact.name}", contact.number, "search_contact_call_$contactKey") { a.dialPhone(contact.number) }
                            }
                            if (contactMode != "call") item("contact_message_$contactKey") {
                                SearchAction("Message ${contact.name}", contact.number, "search_contact_message_$contactKey") { a.messageContact(contact.number) }
                            }
                        }
                    }
                    val dialQuery=if(contactMode=="call")contactQuery else query
                    val showDialAction=a.searchContactsEnabled && !webCommand && !playCommand && calculatorResult==null && contactMode!="message" && dialQuery.trim().matches(Regex("^\\+?[0-9][0-9 ()-]{2,}$"))
                    if(showDialAction) item("dial") { SearchAction("Call this number", dialQuery, "search_dial") { a.dialPhone(dialQuery) } }
                    if(a.searchSettingsEnabled && settingsMatches.isNotEmpty()) {
                        item("settings_heading") { SearchSectionHeading(uiString(R.string.device_settings)) }
                        items(settingsMatches, key = { "device_setting_${it.action}" }) { setting ->
                            SearchAction(setting.localizedName(), "Open this setting", "device_setting_${setting.name}") { a.openDeviceSetting(setting.action) }
                        }
                    }
                    if (a.searchFilesEnabled && files.isNotEmpty()) {
                        item("files_heading") {
                            SearchSectionHeading(uiString(R.string.files))
                        }
                        items(files, key = { "file_${it.uri}" }) { file ->
                            SearchAction(file.name, file.path.ifBlank { file.mime }, "search_file_${file.uri}") { a.openSearchFile(file) }
                        }
                    }
                    if (!playCommand && !a.webFirst) addStoreResult()
                    val hasResult =
                        (a.searchAppsEnabled && matchingApps.isNotEmpty()) ||
                        (a.searchAppsEnabled && shortcutResults.isNotEmpty()) ||
                        calculatorResult != null ||
                        (a.searchWebEnabled && webQuery.isNotBlank()) ||
                        (a.searchContactsEnabled && ((hasContactsPermission && contacts.isNotEmpty()) || showDialAction)) ||
                        (a.searchSettingsEnabled && settingsMatches.isNotEmpty()) ||
                        (a.searchFilesEnabled && files.isNotEmpty()) ||
                        (a.searchPlayStoreEnabled && storeQuery.isNotBlank())
                    if (!hasResult) item("no_results") { SearchStatus(uiString(R.string.quick_search_no_results)) }
                }
            }

            Box(
                Modifier.fillMaxWidth().padding(start = searchSidePadding, end = searchSidePadding, top = 6.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                MaterialOutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(uiString(R.string.search), color = Color.White.copy(alpha = if (a.highContrast) .90f else .72f)) },
                    singleLine = true,
                    leadingIcon = { IconSearch(color = Color.White.copy(alpha = if (inputFocused || a.highContrast) .95f else .78f), modifier = Modifier.size(20.dp)) },
                    shape = searchFieldShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = submit@{
                        if (rawQuery.isBlank()) return@submit
                        keyboard?.hide(); focusManager.clearFocus()
                        when {
                            playCommand && a.searchPlayStoreEnabled && playQuery.isNotBlank() -> a.searchPlayStore(playQuery)
                            webCommand && a.searchWebEnabled && webQuery.isNotBlank() -> a.searchWeb(webQuery)
                            calculatorResult != null -> copyCalculation(calculatorResult)
                            showWebFirst && a.searchWebEnabled && webQuery.isNotBlank() -> a.searchWeb(webQuery)
                            a.searchAppsEnabled && matchingApps.isNotEmpty() -> launch(matchingApps.first())
                            a.searchAppsEnabled && shortcutResults.isNotEmpty() -> launchShortcut(shortcutResults.first())
                            a.searchSettingsEnabled && settingsMatches.isNotEmpty() -> a.openDeviceSetting(settingsMatches.first().action)
                            a.searchWebEnabled && webQuery.isNotBlank() -> a.searchWeb(webQuery)
                            a.searchPlayStoreEnabled && rawQuery.isNotBlank() -> a.searchPlayStore(rawQuery)
                        }
                    }),
                    trailingIcon = {
                        val actionLabel = uiString(if (hasQuery) R.string.clear_search else R.string.close_search)
                        IconButton(
                            onClick = {
                                if (hasQuery) {
                                    query = ""
                                    focusRequester.requestFocus()
                                    keyboard?.show()
                                } else onBack()
                            },
                            modifier = Modifier.size(48.dp).testTag("quick_search_clear_or_close").semantics {
                                contentDescription = actionLabel
                            }
                        ) {
                            Box(
                                modifier = Modifier.size(28.dp).background(
                                    Color.White.copy(alpha = if (hasQuery) .16f else .09f),
                                    CircleShape
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                CloseGlyph(color = Color.White.copy(alpha = .9f), size = 14.dp)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = KabirDesign.chromeAccent
                    ),
                    modifier = Modifier
                        .searchDismissGesture(onStart = onDismissStart, onDrag = onDismissDrag, onEnd = onDismissEnd)
                        .launcherSearchPill(expandPill || inputFocused, inputFocused, a.highContrast,
                            a.reducedMotion, quickSearch = true, wallpaper = searchWallpaper)
                        .heightIn(min = if (a.largeTouchTargets) 64.dp else 58.dp)
                        .semantics { contentDescription = searchInputLabel }
                        .focusRequester(focusRequester)
                        .onFocusChanged { inputFocused = it.isFocused }
                        .testTag("search_input")
                )
            }
        }
    }
}
