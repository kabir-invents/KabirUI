package com.kabirinvents.kabirlauncher

import org.json.JSONObject
import java.util.UUID

internal data class HomeModePresetSpec(
    val index: Int,
    val id: String,
    val name: String,
    val nameRes: Int,
    val descriptionRes: Int,
    val columns: Int,
    val rows: Int,
    val dockSlots: Int,
    val wallpaperId: Int,
    val clock: Boolean,
    val clockStyle: Int,
    val clockWidth: Int,
    val clockHeight: Int,
    val battery: Boolean,
    val batteryStyle: Int,
    val batteryWidth: Int,
    val batteryHeight: Int,
    val weather: Boolean,
    val weatherWidth: Int,
    val weatherHeight: Int,
    val searchBar: Boolean,
    val quickApps: Boolean,
    val appQueries: List<String>
)

internal object HomeModePresets {
    val all: List<HomeModePresetSpec> = listOf(
        HomeModePresetSpec(
            index = 0,
            id = HomeModeRepository.EVERYDAY_ID,
            name = "Everyday",
            nameRes = R.string.everyday,
            descriptionRes = R.string.everyday_mode_desc,
            columns = 4,
            rows = 6,
            dockSlots = 4,
            wallpaperId = -1,
            clock = true,
            clockStyle = 0,
            clockWidth = 4,
            clockHeight = 2,
            battery = true,
            batteryStyle = 0,
            batteryWidth = 2,
            batteryHeight = 1,
            weather = true,
            weatherWidth = 2,
            weatherHeight = 1,
            searchBar = false,
            quickApps = false,
            appQueries = listOf(
                "phone", "messages", "camera", "calendar", "chrome", "clock",
                "settings", "files", "contacts", "drive", "gmail", "maps", "photos", "calculator"
            )
        ),
        HomeModePresetSpec(
            index = 1,
            id = "social",
            name = "Social",
            nameRes = R.string.social_mode_name,
            descriptionRes = R.string.social_mode_desc,
            columns = 5,
            rows = 6,
            dockSlots = 5,
            wallpaperId = -1,
            clock = true,
            clockStyle = 0,
            clockWidth = 3,
            clockHeight = 2,
            battery = true,
            batteryStyle = 0,
            batteryWidth = 2,
            batteryHeight = 2,
            weather = true,
            weatherWidth = 2,
            weatherHeight = 1,
            searchBar = true,
            quickApps = false,
            appQueries = listOf(
                "whatsapp", "instagram", "messages", "telegram", "discord", "messenger",
                "gmail", "contacts", "phone", "chrome", "calendar", "drive", "files", "camera"
            )
        ),
        HomeModePresetSpec(
            index = 2,
            id = "photos",
            name = "Photos",
            nameRes = R.string.photos_mode_name,
            descriptionRes = R.string.photos_mode_desc,
            columns = 3,
            rows = 5,
            dockSlots = 3,
            wallpaperId = -1,
            clock = true,
            clockStyle = 0,
            clockWidth = 3,
            clockHeight = 1,
            battery = true,
            batteryStyle = 0,
            batteryWidth = 2,
            batteryHeight = 1,
            weather = true,
            weatherWidth = 3,
            weatherHeight = 2,
            searchBar = false,
            quickApps = false,
            appQueries = listOf(
                "camera", "photos", "gallery", "youtube", "music", "files",
                "recorder", "drive", "chrome", "clock", "calendar", "settings", "messages", "phone"
            )
        )
    )

    fun byIndex(index: Int): HomeModePresetSpec = all[index.coerceIn(0, all.lastIndex)]

    fun resolveApps(
        apps: List<DeviceApp>,
        preferredKeys: List<String>,
        preset: HomeModePresetSpec,
        appLabel: (DeviceApp) -> String = { it.label }
    ): List<String> {
        val used = HashSet<String>()
        val resolved = mutableListOf<String>()
        val pool = if (preferredKeys.isNotEmpty()) {
            preferredKeys.distinct().mapNotNull { k -> apps.firstOrNull { it.key == k } }
        } else {
            apps
        }
        preset.appQueries.forEach { query ->
            val hit = pool.firstOrNull {
                it.key !in used && (appLabel(it).contains(query, ignoreCase = true) || it.key.contains(query, ignoreCase = true))
            }
            if (hit != null) {
                resolved.add(hit.key)
                used.add(hit.key)
            }
        }
        pool.forEach { app ->
            if (resolved.size < 14 && app.key !in used) {
                resolved.add(app.key)
                used.add(app.key)
            }
        }
        return resolved.take(14)
    }

    fun buildWorkspace(
        slots: List<String?>,
        columns: Int,
        rows: Int,
        dockSlots: Int,
        clockStyle: Int?,
        batteryStyle: Int?,
        searchBar: Boolean,
        quickApps: Boolean,
        clockWidth: Int,
        clockHeight: Int,
        batteryWidth: Int,
        batteryHeight: Int,
        showWeather: Boolean,
        weatherWidth: Int,
        weatherHeight: Int,
        clockConfig: ClockConfig = ClockConfig(),
        weatherSource: String = "manual",
        weatherPlace: WeatherPlace? = null,
        validKeys: Set<String>? = null,
        includeChangelog: Boolean = true,
        placeAllAppsOnHome: Boolean = false,
        defaultGoogleSearchHeight: Int? = null,
        freshEveryday: Boolean = false
    ): AppWorkspaceLayout {
        val cols = columns.coerceIn(3, 6)
        val rws = rows.coerceIn(4, 8)
        val dockCount = dockSlots.coerceIn(3, 6)
        val seen = HashSet<String>()
        val cleaned = slots.take(14).map { key ->
            key?.takeIf { (validKeys == null || it in validKeys) && seen.add(it) }
        }
        val items = mutableListOf<HomeItem>()
        fun addWidget(kind: String, w: Int, h: Int, style: Int = 0) {
            val settings = when (kind) {
                "clock" -> ClockWidgetSettings(clockConfig, weatherSource, weatherPlace).toJson().toString()
                "weather" -> WeatherWidgetSettings(weatherPlace, clockConfig.fahrenheit, source = weatherSource).toJson().toString()
                "battery" -> BatteryWidgetSettings().toJson().toString()
                else -> ""
            }
            val candidate = HomeItem(
                UUID.randomUUID().toString(),
                kind,
                w = w.coerceIn(1, cols),
                h = h.coerceIn(1, rws),
                style = style,
                settingsJson = settings
            )
            WorkspaceGrid.vacant(candidate, items, cols, rws, 0)?.let(items::add)
        }
        if (clockStyle != null) addWidget("clock", clockWidth, clockHeight, clockStyle)
        if (batteryStyle != null) addWidget("battery", batteryWidth, batteryHeight, batteryStyle)
        if (showWeather) {
            val weatherItem = HomeItem(
                UUID.randomUUID().toString(),
                "weather",
                w = weatherWidth.coerceIn(1, cols),
                h = weatherHeight.coerceIn(1, rws),
                settingsJson = WeatherWidgetSettings(weatherPlace, clockConfig.fahrenheit, source = weatherSource).toJson().toString()
            )
            placeSetupWeather(weatherItem, items, cols, rws)?.let(items::add)
        }
        if (searchBar) addWidget("search_bar", cols, 1)
        if (quickApps) addWidget("quick_apps", cols, 1)

        val appKeys = if (placeAllAppsOnHome && !freshEveryday) cleaned.filterNotNull() else cleaned.drop(dockCount)
        val searchHeight = defaultGoogleSearchHeight?.takeIf { it in 1..rws - 2 }
        val splitAt = if (placeAllAppsOnHome && !searchBar && appKeys.size >= cols * 2 && searchHeight != null) {
            val h = searchHeight
            (1 until rws - h)
                .filter { y ->
                    val block = HomeItem("setup-google-probe", "widget", y = y - 1, w = cols, h = h + 2)
                    WorkspaceGrid.fits(block, items, cols, rws)
                }
                .minByOrNull { y -> kotlin.math.abs(2 * y + h - rws) }
        } else null
        val reserved = if (splitAt != null && searchHeight != null) {
            HomeItem("setup-google-reservation", "widget", y = splitAt, w = cols, h = searchHeight).also { items.add(it) }
        } else null
        if (reserved != null) {
            appKeys.take(cols * 2).forEachIndexed { index, key ->
                val row = if (index < cols) reserved.y - 1 else reserved.y + reserved.h
                items.add(HomeItem(UUID.randomUUID().toString(), "app", key = requireNotNull(key), x = index % cols, y = row))
            }
        }
        appKeys.drop(if (reserved != null) cols * 2 else 0).forEachIndexed { index, key ->
            if (key != null) {
                val appItem = HomeItem(UUID.randomUUID().toString(), "app", key = key)
                val placed = if (freshEveryday) {
                    val preferred = appItem.copy(x = index % cols, y = rws - 2)
                    preferred.takeIf { index < cols && WorkspaceGrid.fits(it, items, cols, rws) }
                        ?: WorkspaceGrid.vacant(appItem.copy(page = 1), items, cols, rws, 1)
                } else WorkspaceGrid.vacant(appItem, items, cols, rws, 0)
                    ?: WorkspaceGrid.vacant(appItem.copy(page = 1), items, cols, rws, 1)
                placed?.let(items::add)
            }
        }
        if (includeChangelog) {
            WorkspaceGrid.vacant(HomeItem(UUID.randomUUID().toString(), "changelog", page = 1, w = cols, h = 1), items, cols, rws, 1)?.let(items::add)
        }
        if (reserved != null) items.remove(reserved)
        val dock = if (placeAllAppsOnHome && !freshEveryday) emptyList() else cleaned.take(dockCount).map { it.orEmpty() }
        return AppWorkspaceLayout(items, dock)
    }

    fun buildPresetSnapshot(
        preset: HomeModePresetSpec,
        apps: List<DeviceApp>,
        appLabel: (DeviceApp) -> String = { it.label },
        baseSettings: JSONObject = JSONObject(),
        selectedKeys: List<String> = emptyList()
    ): JSONObject {
        val keys = resolveApps(apps, selectedKeys, preset, appLabel)
        val workspace = buildWorkspace(
            slots = keys,
            columns = preset.columns,
            rows = preset.rows,
            dockSlots = preset.dockSlots,
            clockStyle = if (preset.clock) preset.clockStyle else null,
            batteryStyle = if (preset.battery) preset.batteryStyle else null,
            searchBar = preset.searchBar,
            quickApps = preset.quickApps,
            clockWidth = preset.clockWidth,
            clockHeight = preset.clockHeight,
            batteryWidth = preset.batteryWidth,
            batteryHeight = preset.batteryHeight,
            showWeather = preset.weather,
            weatherWidth = preset.weatherWidth,
            weatherHeight = preset.weatherHeight
        )
        return JSONObject(baseSettings.toString())
            .put("icon_config", baseSettings.optString("icon_config", IconConfig().toJson().toString()))
            .put("badge_config", baseSettings.optString("badge_config", BadgeConfig().toJson().toString()))
            .put("dynamic_theme", false)
            .put("icon_pack", baseSettings.optString("icon_pack", ""))
            .put("app_customizations", baseSettings.optString("app_customizations", "[]"))
            .put("clock_config", baseSettings.optString("clock_config", ClockConfig().toJson().toString()))
            .put("weather_source", baseSettings.optString("weather_source", "manual"))
            .put("wallpaper_style", baseSettings.optInt("wallpaper_style", -1))
            .put("wallpaper_resolution", baseSettings.optInt("wallpaper_resolution", 1))
            .put("wallpaper_studio", baseSettings.optString("wallpaper_studio", WallpaperStudioSettings().toJson().toString()))
            .put(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, LauncherWorkspaceStore.encodeWorkspace(workspace.items))
            .put(LauncherWorkspaceStore.DOCK_PREF_KEY, LauncherWorkspaceStore.encodeDock(workspace.dock))
            .put("universal_font", baseSettings.optInt("universal_font", KABIR_DEFAULT_FONT_INDEX))
            .put("palette", 0)
            .put("labels", baseSettings.optBoolean("labels", true))
            .put("round", baseSettings.optBoolean("round", true))
            .put("columns", preset.columns)
            .put("rows", preset.rows)
            .put("home_page_count", 3)
            .put("dock_slots", preset.dockSlots)
            .put("free_placement_enabled", false)
            .put("locked", false)
    }
}
