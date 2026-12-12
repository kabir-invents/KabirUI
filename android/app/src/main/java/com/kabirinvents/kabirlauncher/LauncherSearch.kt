package com.kabirinvents.kabirlauncher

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
import androidx.compose.ui.draw.clipToBounds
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

@Composable internal fun Modifier.searchDismissGesture(onStart: () -> Unit, onDrag: (Float) -> Unit, onEnd: (Float) -> Unit): Modifier {
    val start by rememberUpdatedState(onStart)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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

@Composable private fun SearchAppRow(app: DeviceApp, tag: String, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit) {
    val activity=androidx.activity.compose.LocalActivity.current as? MainActivity
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val contrast=activity?.highContrast==true
    val larger=activity?.largeTouchTargets==true
    val appLabel=activity?.appLabel(app)?:app.label
    val openActions:()->Unit={activity?.appMenuAnchor=anchor;onHold(app)}
    val iconAnchor=remember(app.key){LaunchIconAnchor()}
    Surface(shape = RoundedCornerShape(14.dp), color = if (contrast) Color(0xFF222224) else Color(0xE51B1B1D),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight=if(larger)68.dp else 60.dp).onGloballyPositioned{anchor=it.boundsInWindow()}.testTag(tag).combinedClickable(onClick = { iconAnchor.capture(activity);onLaunch(app) }, onLongClick = openActions)) {
        Row(Modifier.padding(start = if(larger)14.dp else 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, true, Modifier.size(if(larger)48.dp else 42.dp).onGloballyPositioned{iconAnchor.coordinates=it})
            Text(appLabel, modifier = Modifier.padding(start = if(larger)12.dp else 10.dp).weight(1f), maxLines = 1,color=Color.White,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
            IconButton(onClick=openActions,modifier=Modifier.size(48.dp).semantics{contentDescription=uiFormat(R.string.actions_for_applabel, "appLabel" to appLabel)}.testTag("search_app_actions_${app.key}")) {
                MoreVertGlyph(color=Color.White.copy(alpha=if(contrast).92f else .72f),size=18.dp)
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
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = KabirDesign.chromeSurface.copy(alpha = if (contrast) .94f else .78f),
        border = BorderStroke(if (contrast) 1.5.dp else 1.dp, Color.White.copy(alpha = if (contrast) .28f else .10f)),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = if (larger) 68.dp else 56.dp)
            .testTag("search_shortcut_$safeTag").clickable { onLaunch(shortcut) }
    ) {
        Row(Modifier.padding(horizontal = if (larger) 12.dp else 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchShortcutIcon(a, shortcut)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (shortcut.pinned) "${shortcut.appLabel} · ${uiString(R.string.pinned)}" else shortcut.appLabel,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = Color.White.copy(alpha = if (contrast) .94f else .72f), style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(
                onClick = { onFavorite(shortcut) },
                modifier = Modifier.size(40.dp).semantics { contentDescription = uiFormat(if (favorite) R.string.remove_wallpaper_favorite else R.string.save_wallpaper_favorite, "name" to shortcut.label) }
                    .testTag("search_shortcut_favorite_$safeTag")
            ) { HeartGlyph(color = if (favorite) KabirDesign.chromeAccent else Color.White.copy(alpha = .72f), size = 18.dp) }
            PineGlassIconButton(
                onClick = { onSaveToHome(shortcut) },
                modifier = Modifier.size(40.dp).semantics { contentDescription = uiFormat(R.string.shortcut_add_named_to_home, "name" to shortcut.label) }
                    .testTag("search_shortcut_add_home_$safeTag")
            ) { SettingsNavGlyph(SettingsNavIcon.HOME, if (contrast) Color.White else Color.White.copy(alpha = .84f), Modifier.size(18.dp)) }
        }
    }
}

@Composable private fun SearchAction(
    title: String,
    subtitle: String,
    tag: String,
    icon: @Composable () -> Unit = { IconSearch(color = KabirDesign.chromeAccent) },
    onClick: () -> Unit,
) {
    val activity=androidx.activity.compose.LocalActivity.current as? MainActivity
    val contrast=activity?.highContrast==true
    val larger=activity?.largeTouchTargets==true
    Surface(shape = RoundedCornerShape(24.dp), color = KabirDesign.chromeSurface.copy(alpha = if (contrast) .94f else .78f),
        border = BorderStroke(if(contrast)1.5.dp else 1.dp,Color.White.copy(alpha=if(contrast).28f else .10f)),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight=if(larger)68.dp else 52.dp).testTag(tag).clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = if(larger)14.dp else 12.dp, vertical = if(larger)12.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Column(Modifier.padding(start = if(larger)12.dp else 10.dp).weight(1f)) {
                Text(uiText(title), color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text(uiText(subtitle), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = if (contrast) .94f else .78f), style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable private fun SearchDestination(title:String, query:String, engine:LauncherSearchEngine?, onClick:()->Unit){
    val web = engine != null
    val shape = RoundedCornerShape(if(web) 18.dp else 12.dp)
    Surface(onClick=onClick, shape=shape,
        color=if(web) Color(0xFF233C33) else Color(0xF01A201E),
        border=BorderStroke(1.dp,if(web) Color(0xFF4D695A) else Color(0xFF46504A)),
        modifier=Modifier.fillMaxWidth().testTag(if(web) "search_google" else "search_play_store")){
        Row(Modifier.heightIn(min=if(web) 62.dp else 48.dp).padding(horizontal=14.dp, vertical=8.dp),
            horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(if(web) 36.dp else 28.dp),contentAlignment=Alignment.Center){SearchProviderMark(engine)}
            if(web)Column(Modifier.weight(1f)){
                Text(title,color=Color.White,style=MaterialTheme.typography.titleSmall)
                Text(query,color=Color(0xFFD0DFD3),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
            }else Text(title,Modifier.weight(1f),color=Color.White,style=MaterialTheme.typography.labelLarge)
            Text(if(web) "↗" else "›",Modifier.clearAndSetSemantics{},color=Color(0xFFBBCFC2),fontSize=19.sp)
        }
    }
}

@Composable private fun SearchStatus(message:String){
 val activity=androidx.activity.compose.LocalActivity.current as? MainActivity
 val contrast=activity?.highContrast==true
 Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),color=KabirDesign.chromeSurface.copy(alpha = if (contrast) .94f else .78f),border=BorderStroke(1.dp,Color.White.copy(alpha=if(contrast).28f else .12f))){
  Text(uiText(message),color=Color.White.copy(alpha=if(contrast).96f else .75f),fontSize=13.sp,modifier=Modifier.padding(horizontal=14.dp,vertical=10.dp))
 }
}

@Composable
private fun SearchSectionHeading(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp)
            .semantics { heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = .86f),
        )
        HorizontalDivider(Modifier.weight(1f), color = Color.White.copy(alpha = .16f))
    }
}

internal fun quickSearchMatchRank(query: String, raw: String, display: String): Int {
    if (query.isEmpty()) return 0
    return listOf(raw, display).minOf { label ->
        when {
            label == query -> 0
            label.startsWith(query) -> 1
            label.split(' ', '-', '_').any { it.startsWith(query) } -> 2
            else -> 3
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun UniversalSearch(a: MainActivity, onBack: () -> Unit, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit,
    onLaunchShortcut: (InstalledAppShortcut) -> Unit, onSaveShortcut: (InstalledAppShortcut) -> Unit,
    initialQuery: String = "", requestFocus: Boolean = true, modifier: Modifier = Modifier,
    inputGesture: Modifier = Modifier) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val focusRequester = remember { FocusRequester() }
    var inputFocused by remember { mutableStateOf(false) }
    val searchFieldShape = RoundedCornerShape(50)
    val hasQuery = query.isNotEmpty()
    var showAllApps by remember { mutableStateOf(false) }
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
    val commandQuery=rawQuery.lowercase().removePrefix("open ").removePrefix("launch ").removePrefix("start ").removePrefix("apps ").removePrefix("web ").removePrefix("search web ").trim()
    val indexedApps = remember(a.apps, a.hiddenApps.toList(), a.appCustomizations.toMap()) {
        a.apps.asSequence()
            .filter { it.key !in a.hiddenApps }
            .map { Triple(it, it.label.lowercase(java.util.Locale.ROOT), a.appLabel(it).lowercase(java.util.Locale.ROOT)) }
            .toList()
    }

    val appLaunchesPrefs = remember(context) { context.getSharedPreferences("launcher_app_launches", android.content.Context.MODE_PRIVATE) }
    var appLaunchScores by remember(context, a.accessVersion) {
        mutableStateOf(
            runCatching {
                val map = mutableMapOf<String, Long>()
                val counts = appLaunchesPrefs.all
                for ((k, v) in counts) {
                    if (v is Number) map[k] = v.toLong()
                }
                if (a.hasUsageAccess()) {
                    val now = System.currentTimeMillis()
                    val stats = (context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as? android.app.usage.UsageStatsManager)
                        ?.queryAndAggregateUsageStats(now - 7L * 86400000, now) ?: emptyMap()
                    for ((pkg, stat) in stats) {
                        val fgTime = stat.totalTimeInForeground
                        if (fgTime > 0) {
                            map[pkg] = (map[pkg] ?: 0L) + (fgTime / 1000)
                        }
                    }
                }
                map
            }.getOrDefault(emptyMap())
        )
    }

    val matchingApps = remember(commandQuery, indexedApps, a.installedKabirUiModules, appLaunchScores) {
        val baseFiltered = indexedApps.filter { (_, rawLower, customLower) ->
            rawLower.contains(commandQuery) || customLower.contains(commandQuery)
        }
        val sortedApps = baseFiltered.sortedWith(
            compareBy<Triple<DeviceApp, String, String>> { (_, raw, display) -> quickSearchMatchRank(commandQuery, raw, display) }
                .thenByDescending { (app, _, _) -> appLaunchScores[app.key] ?: appLaunchScores[app.key.substringBefore('/')] ?: 0L }
                .thenBy { it.third }
        ).map { it.first }
        val kabirApps = KabirUiFeatureModules.searchableApps(a.installedKabirUiModules, commandQuery, a::appLabel)
            .filter { it.key !in a.hiddenApps }
        sortedApps + kabirApps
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
    val resultsEntrance=remember{Animatable(1f)}
    LaunchedEffect(query.isNotBlank()){
        if(query.isNotBlank() && !a.reducedMotion){resultsEntrance.snapTo(0f);resultsEntrance.animateTo(1f,tween(a.motionDuration(240),easing=FastOutSlowInEasing))}else resultsEntrance.snapTo(1f)
    }
    fun copyCalculation(result:String) {
        context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("KabirUI",result))
        a.message(uiString(R.string.copied))
    }
    val visibleApps = remember(a.apps, a.hiddenApps.toList()) { a.apps.filter { it.key !in a.hiddenApps } }
    val suggestedApps = remember(a.smartSuggestions, a.searchAppsEnabled, smartPicks, visibleApps) {
        if (!a.smartSuggestions || !a.searchAppsEnabled) return@remember emptyList<DeviceApp>()
        val picked = smartPicks.mapNotNull { key -> visibleApps.find { it.key == key } }
        if (picked.isNotEmpty()) {
            val pickedKeys = picked.map { it.key }.toSet()
            (picked + visibleApps.filterNot { it.key in pickedKeys }).take(8)
        } else {
            visibleApps.take(8)
        }
    }
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(rawQuery, showAllApps) { searchListState.scrollToItem(0) }
    Column(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).graphicsLayer{
            alpha=resultsEntrance.value;translationY=14.dp.toPx()*(1f-resultsEntrance.value)
            scaleX=.98f+.02f*resultsEntrance.value;scaleY=scaleX;transformOrigin=TransformOrigin(.5f,1f)
        }.clipToBounds().testTag("search_results"),
            state = searchListState,
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if(query.isBlank()) {
                if (suggestedApps.isNotEmpty()) {
                    item("suggested_apps_card") {
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("smart_icons"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(uiString(R.string.app_library_suggestions), Modifier.weight(1f).semantics { heading() },
                                    fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                androidx.compose.material3.TextButton(onClick = { showAllApps = !showAllApps },
                                    modifier = Modifier.testTag("search_show_more")) {
                                    Text(uiString(if (showAllApps) R.string.quick_show_less else R.string.quick_show_more),
                                        color = Color.White.copy(alpha = .92f), fontWeight = FontWeight.SemiBold)
                                }
                            }
                            val panelShape = RoundedCornerShape(27.dp)
                            Box(
                                Modifier.fillMaxWidth().opticalChrome(panelShape,
                                    if (a.highContrast) Color(0xFF222224) else Color.White.copy(alpha = .16f),
                                    tintAlpha = .34f, radius = 27.dp)
                            ) {
                                Box(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                                        val columns = if (maxWidth < 265.dp || a.largeTouchTargets) 3 else 4
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            suggestedApps.take(columns).chunked(columns).forEach { rowApps ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    rowApps.forEach { app ->
                                                        var anchor by remember(app.key) { mutableStateOf(Rect.Zero) }
                                                        val iconAnchor = remember(app.key) { LaunchIconAnchor() }
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(16.dp))
                                                                .onGloballyPositioned { anchor = it.boundsInWindow() }
                                                                .combinedClickable(
                                                                    onClick = { iconAnchor.capture(a);launch(app) },
                                                                    onLongClick = { a.appMenuAnchor = anchor; manage(app) }
                                                                )
                                                                .padding(vertical = 4.dp)
                                                                .testTag("smart_icons_${app.key}")
                                                        ) {
                                                            AppIcon(app, a.round, Modifier.size(if (a.largeTouchTargets) 49.dp else 48.dp)
                                                                .onGloballyPositioned{iconAnchor.coordinates=it})
                                                            Text(
                                                                text = a.appLabel(app),
                                                                fontSize = 12.sp,
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                textAlign = TextAlign.Center,
                                                                modifier = Modifier.padding(top = 6.dp).fillMaxWidth()
                                                            )
                                                        }
                                                    }
                                                    repeat(columns - rowApps.size) {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (showAllApps && a.searchAppsEnabled) {
                    item("all_apps_heading") { SearchSectionHeading(uiString(R.string.all_apps)) }
                    items(visibleApps.sortedBy { a.appLabel(it).lowercase(java.util.Locale.ROOT) }, key = { "all_app_${it.key}" }) { app ->
                        SearchAppRow(app, "search_all_app_${app.key}", { found -> launch(found) }, ::manage)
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
                                TextButton(onClick = { clearSearchHistory() }) {
                                    Text(
                                        text = "Clear",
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
                                        color = KabirDesign.chromeSurface.copy(alpha = 0.82f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                        modifier = Modifier.clickable { query = item }.testTag("recent_search_chip_$item")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            IconSearch(color = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                                            Text(
                                                text = item,
                                                fontSize = 13.sp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (shortcutResults.isNotEmpty()) {
                    item("favorite_shortcuts_card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = KabirDesign.chromeSurface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = uiString(R.string.favorites_2),
                                    modifier = Modifier.semantics { heading() },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                shortcutResults.forEach { shortcut ->
                                    SearchShortcutRow(
                                        a, shortcut, shortcut.favoriteKey in favoriteShortcutKeys,
                                        onLaunch = ::launchShortcut,
                                        onFavorite = ::toggleShortcutFavorite,
                                        onSaveToHome = onSaveShortcut
                                    )
                                }
                            }
                        }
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
                            SearchAction(suggestion, searchWebLabel, "web_suggestion_$suggestion", icon = { SearchProviderMark(webEngine) }) {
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
                if (a.searchAppsEnabled && matchingApps.isNotEmpty()) {
                    item("apps_heading") {
                        SearchSectionHeading(uiString(R.string.quick_installed_apps), Modifier.testTag("search_apps"))
                    }
                    items(matchingApps, key = { "app_${it.key}" }) { app ->
                        SearchAppRow(app, "search_app_${app.key}", { found -> launch(found) }, ::manage)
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
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            OutlinedTextField(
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
                    IconButton(
                        onClick = {
                            if (hasQuery) {
                                query = ""
                                focusRequester.requestFocus()
                                keyboard?.show()
                            } else onBack()
                        },
                        modifier = Modifier.semantics {
                            contentDescription = if (hasQuery) uiString(R.string.clear_search) else uiString(R.string.close_search)
                        }
                    ) {
                        Box(
                            modifier = Modifier.size(25.dp).background(
                                Color.White.copy(alpha = if (a.highContrast) 1f else .95f),
                                CircleShape
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            CloseGlyph(color = Color(0xFF2A2A2B), size = 13.dp)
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
                modifier = Modifier.then(inputGesture)
                    .launcherSearchPill(requestFocus || inputFocused || hasQuery, inputFocused, a.highContrast, a.reducedMotion, quickSearch = true)
                    .heightIn(min = if (a.largeTouchTargets) 64.dp else 58.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { inputFocused = it.isFocused }
                    .testTag("search_input")
            )
        }
    }
}
