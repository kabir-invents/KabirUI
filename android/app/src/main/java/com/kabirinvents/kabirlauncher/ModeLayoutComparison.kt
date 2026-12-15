package com.kabirinvents.kabirlauncher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray

internal val LocalModePreviewCustomizations = staticCompositionLocalOf<Map<String,AppCustomization>?> { null }

@Composable
internal fun LiveHomeModePreview(
    a: MainActivity,
    mode: HomeMode,
    height: androidx.compose.ui.unit.Dp = 160.dp,
    page: Int = 0,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val lockedPrivate = mode.isPrivate && !PrivateModeWallpapers.isUnlocked(mode.id)
    val settings = remember(mode.snapshot, lockedPrivate) {
        if (lockedPrivate) JSONObject()
        else runCatching {
            if (mode.isPrivate) PrivateModeCipher.open(mode.id, JSONObject(mode.snapshot))
            else JSONObject(mode.snapshot)
        }.getOrElse { JSONObject() }
    }
    val items = remember(settings) {
        LauncherWorkspaceStore.decodeWorkspace(settings.optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY), settings.optString("clock_config"))
    }
    val dock = remember(settings) { LauncherWorkspaceStore.decodeDock(settings.optString(LauncherWorkspaceStore.DOCK_PREF_KEY)) }
    val iconConfig = remember(settings) { runCatching { IconConfig.fromJson(JSONObject(settings.getString("icon_config"))) }.getOrDefault(IconConfig()) }
    val badgeConfig = remember(settings) { runCatching { BadgeConfig.fromJson(JSONObject(settings.getString("badge_config"))) }.getOrDefault(BadgeConfig()) }
    val customizations = remember(settings) {
        val rows = runCatching { JSONArray(settings.optString("app_customizations")) }.getOrDefault(JSONArray())
        buildMap {
            repeat(rows.length()) { index ->
                val row = rows.optJSONObject(index) ?: return@repeat
                put(row.optString("key"), AppCustomization(row.optString("label"), row.optBoolean("showLabel", true),
                    row.optString("iconUri"), row.optInt("shape", -1), row.optDouble("scale", 1.0).toFloat()))
            }
        }
    }
    val apps = remember(a.apps, a.installedKabirUiModules) {
        (a.apps + KabirUiFeatureModules.drawerApps(a.installedKabirUiModules)).associateBy { it.key }
    }
    val count = maxOf(settings.optInt("home_page_count", 1), (items.maxOfOrNull { it.page } ?: 0) + 1).coerceIn(1, 8)
    val wallpaper by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, mode.snapshot, mode.id, lockedPrivate) {
        value = null
        if (lockedPrivate) return@produceState
        value = withContext(Dispatchers.IO) {
            val style = settings.optInt("wallpaper_style", -1)
            runCatching {
                when {
                    style == 0 -> LauncherWallpapers.bitmap(a, 0, 400, 720)
                    style == -1 -> null
                    mode.isPrivate -> PrivateModeWallpapers.readWallpaper(a, mode.id)
                        ?.let { PersonalWallpaper.decodePreviewBytes(it) }
                        ?: if (style > 0) {
                            if (RemoteWallpapers.entries.isEmpty()) RemoteWallpapers.restoreCache(a)
                            if (RemoteWallpapers.entries.none { it.id == style }) RemoteWallpapers.loadCatalog(a)
                            RemoteWallpapers.preview(a, style)
                        } else null
                    else -> PersonalWallpaper.decodePreview(HomeModeRepository.modeWallpaperFile(a, mode.id))
                        ?: if (style > 0) {
                            if (RemoteWallpapers.entries.isEmpty()) RemoteWallpapers.restoreCache(a)
                            if (RemoteWallpapers.entries.none { it.id == style }) RemoteWallpapers.loadCatalog(a)
                            RemoteWallpapers.preview(a, style)
                        } else null
                }?.asImageBitmap()
            }.getOrNull()
        }
    }
    CompositionLocalProvider(
        LocalPreviewPack provides settings.optString("icon_pack"),
        LocalPreviewIcons provides iconConfig,
        LocalPreviewBadges provides badgeConfig,
        LocalModePreviewCustomizations provides customizations
    ) {
        val description = uiString(R.string.home_screen_preview) + ", " + mode.name + ", " + (page + 1) + " / " + count
        Box(
            modifier
                .height(height)
                .aspectRatio(.53f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.DarkGray)
                .let { if (onClick != null) it.clickable(onClick = onClick) else it }
                .clearAndSetSemantics { contentDescription = description }
        ) {
            wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Column(Modifier.fillMaxSize().padding(5.dp)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val cols = settings.optInt("columns", 4).coerceIn(1, 20)
                    val rows = settings.optInt("rows", 6).coerceIn(1, 20)
                    val free = settings.optBoolean("free_placement_enabled")
                    val scale = (maxWidth.value / LocalConfiguration.current.screenWidthDp.coerceAtLeast(1)).coerceIn(.1f, 1f)
                    val density = LocalDensity.current
                    for (item in items.filter { it.page == page && (it.stackId.isBlank() || it.stackActive) }) {
                        val x = if (free) FreeWorkspace.x(item, cols) else item.x.toFloat() / cols
                        val y = if (free) FreeWorkspace.y(item, rows) else item.y.toFloat() / rows
                        Box(
                            Modifier.offset(maxWidth * x, maxHeight * y)
                                .size(maxWidth / cols * item.w.coerceIn(1, cols), maxHeight / rows * item.h.coerceIn(1, rows))
                                .clip(RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
                                ModeItemPreview(a, item, settings, apps, dock, items, customizations)
                            }
                        }
                    }
                }
                Row(Modifier.height(27.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    repeat(settings.optInt("dock_slots", 4).coerceIn(1, 12)) { index ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            apps[dock.getOrNull(index)]?.let { AppIcon(it, settings.optBoolean("round", true), Modifier.size(20.dp)) }
                        }
                    }
                }
            }
            if (onClick == null) {
                Spacer(Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                })
            }
        }
    }
}

@Composable
internal fun homeModeSummaryLine(mode: HomeMode): String {
    if (mode.isPrivate && !PrivateModeWallpapers.isUnlocked(mode.id)) return uiString(R.string.private_mode_locked_summary)
    val settings = runCatching {
        if (mode.isPrivate) PrivateModeCipher.open(mode.id, JSONObject(mode.snapshot))
        else JSONObject(mode.snapshot)
    }.getOrElse { return "" }
    val cols = settings.optInt("columns", 4).coerceIn(1, 20)
    val rows = settings.optInt("rows", 6).coerceIn(1, 20)
    val items = LauncherWorkspaceStore.decodeWorkspace(settings.optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY), settings.optString("clock_config"))
    val widgetCount = items.count { it.kind != "app" && it.kind != "folder" && it.kind != "changelog" }
    val wallpaperStyle = settings.optInt("wallpaper_style", -1)
    val wallpaperLabel = if (wallpaperStyle == -1) uiString(R.string.current_wallpaper) else LauncherWallpapers.name(wallpaperStyle)
    return uiFormat(R.string.home_mode_card_summary, "cols" to cols, "rows" to rows, "wallpaper" to wallpaperLabel, "count" to widgetCount)
}

@Composable
internal fun ModeLayoutComparison(a: MainActivity, target: HomeMode, close: () -> Unit) {
    var current by remember(target.id) { mutableStateOf(false) }
    val active = a.homeModes.firstOrNull { it.id == a.activeHomeModeId } ?: return
    val mode = if (current) active else target
    val lockedPrivate = mode.isPrivate && !PrivateModeWallpapers.isUnlocked(mode.id)
    val settings = remember(mode.snapshot, lockedPrivate) {
        if (lockedPrivate) JSONObject()
        else runCatching {
            if (mode.isPrivate) PrivateModeCipher.open(mode.id, JSONObject(mode.snapshot))
            else JSONObject(mode.snapshot)
        }.getOrElse { JSONObject() }
    }
    val items = remember(settings) {
        LauncherWorkspaceStore.decodeWorkspace(settings.optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY), settings.optString("clock_config"))
    }
    val count = maxOf(settings.optInt("home_page_count", 1), (items.maxOfOrNull { it.page } ?: 0) + 1).coerceIn(1,8)
    var page by remember(mode.id) { mutableIntStateOf(0) }
    AlertDialog(onDismissRequest = close, title = { Text(uiString(R.string.home_screen_preview)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(current, { current = true }, { Text(active.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }, Modifier.weight(1f))
                    FilterChip(!current, { current = false }, { Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }, Modifier.weight(1f))
                }
                LiveHomeModePreview(a = a, mode = mode, height = 304.dp, page = page)
                if (settings.optInt("wallpaper_style", -1) == -1) {
                    Text(uiString(R.string.setup_keep_current_wallpaper), style = MaterialTheme.typography.labelSmall)
                }
                if (count > 1) Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton({ page-- }, enabled=page>0) { Text(uiString(R.string.previous)) }
                    Text("${page+1} / $count")
                    TextButton({ page++ }, enabled=page<count-1) { Text(uiString(R.string.action_next)) }
                }
            }
        },
        confirmButton = { PineGlassButton({ close(); a.activateHomeMode(target.id) },enabled=!current) { Text(uiString(R.string.use_this_layout)) } },
        dismissButton = { PineGlassSecondaryButton(close) { Text(uiString(R.string.cancel)) } })
}

@Composable
internal fun ModeItemPreview(
    a: MainActivity,
    item: HomeItem,
    settings: JSONObject,
    apps: Map<String, DeviceApp>,
    dock: List<String>,
    items: List<HomeItem>,
    customizations: Map<String, AppCustomization>,
) {
    val shortcut = item.kind == "app_shortcut"
    val app = if (shortcut) apps.values.firstOrNull { it.key.substringBefore('/') == item.key } else apps[item.key]
    if ((item.kind == "app" || shortcut) && app != null) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            AppIcon(app,settings.optBoolean("round",true),Modifier.size(48.dp))
            val custom = customizations[app.key]
            if (settings.optBoolean("labels",true) && custom?.showLabel != false)
                Text(if (shortcut) item.title else custom?.label?.takeIf(String::isNotBlank) ?: app.label,fontSize=12.sp,color=Color.White,maxLines=1)
        }
    } else if (item.kind == "widget") {
        val provider = remember(item.widgetId) { AppWidgetManager.getInstance(a).getAppWidgetInfo(item.widgetId) }
        if (provider != null) AppWidgetPreview(a,provider,compact=true)
        else Text(uiString(R.string.widget), color=Color.White,fontSize=9.sp)
    } else if (item.kind == "clock") {
        val clock = a.clockWidgetSettings(item)
        Clock(item.style,clock.config,a.widgetWeather[item.id],clock.place,false,true)
    } else if (item.kind == "battery") {
        val battery = a.batteryWidgetSettings(item)
        BatteryWidget(true, item.style, accent=battery.accent, showPercentage=battery.showPercentage,
            showStatus=battery.showStatus, showChargingIndicator=battery.showChargingIndicator,
            surfaceAlpha=battery.surfaceAlpha)
    } else if (item.kind == "weather") {
        WeatherWidget(a.widgetWeather[item.id],a.weatherWidgetSettings(item),false,true)
    } else if (item.kind == "music") {
        MusicWidget(a,item,preview=true)
    } else if (item.kind == "search_bar") {
        SearchWidget()
    } else if (item.kind == "quick_apps") {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            (dock + items.filter { it.kind == "app" }.map { it.key }).distinct()
                .filterNot { it in a.hiddenApps }.mapNotNull(apps::get).take(4)
                .forEach { AppIcon(it,true,Modifier.size(32.dp)) }
        }
    } else if (item.kind == "folder") {
        FolderTile(a,item,Modifier.fillMaxSize()) {}
    } else if (item.kind == "timer") {
        TimerWidget(TimerWidgetSettings.fromJson(item.settingsJson),{}, {},interactive=false)
    } else if (item.kind == "quick_note") {
        QuickNoteWidget(QuickNoteWidgetSettings.fromJson(item.settingsJson),{}, {},{},interactive=false)
    } else if (item.kind == "countdown") {
        CountdownWidget(CountdownWidgetSettings.fromJson(item.settingsJson),{},interactive=false)
    } else if (item.kind == "changelog") {
        WhatsNewWidget()
    } else {
        val label = if (item.kind in setOf("folder","app_shortcut","import_widget")) item.title else uiText(item.kind.replace('_',' ').replaceFirstChar { it.uppercase() })
        Box(Modifier.fillMaxSize().padding(1.dp).background(Color.Black.copy(alpha=.55f)),contentAlignment=Alignment.Center) {
            Text(label,color=Color.White,fontSize=14.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}
