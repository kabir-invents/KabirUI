package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

internal data class KabirFeatureEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String
) {
    /** Localize catalog English fields for display (English remains the stable lookup key). */
    fun localized() = copy(
        title = uiText(title),
        subtitle = uiText(subtitle),
        description = uiText(description),
    )
}

internal object KabirUiFeatureCatalog {
    private val defaults = listOf(
        KabirFeatureEntry("today_page", "Google News", "Headlines beside home", "A left-of-home Google News feed with topic chips. Tap any story to open it in your browser."),
        KabirFeatureEntry("home_modes", "Home Modes", "Multiple home layouts and schedules", "Save separate layouts, docks, and wallpapers for work, study, or downtime. Switch manually or set a weekly schedule."),
        KabirFeatureEntry("universal_font", "Universal Font", "Custom font across KabirUI", "Apply one font across KabirUI screens, built-in widgets, and app labels."),
    )
    /** Definitions used by the built-in feature settings and profile studios. */
    private val toolApps = listOf(
        KabirFeatureEntry("layout_studio", "Home layout", "Shape your home screen", "Make a home layout from flexible presets, then save, switch, copy, or move your styles between devices."),
        KabirFeatureEntry("drawer_studio", "App drawer", "Tune your app library", "Build a drawer style from grid, list, density, and sorting presets. Save libraries and transfer your styles."),
        KabirFeatureEntry("icon_studio", "Icons", "Make app icons yours", "Set icon shape and size, labels, icon packs, and badges, then save or export icon profiles."),
        KabirFeatureEntry("search_studio", "Quick search", "Choose what Quick Search finds", "Create local-first, private, or discovery search setups. Save, share, and restore your source mix."),
        KabirFeatureEntry("gesture_studio", "Gestures", "Make swipes work your way", "Choose double-tap and swipe actions, save gesture profiles, and transfer your favorite routines."),
        KabirFeatureEntry("accessibility_kit", "Accessibility", "Make KabirUI easier to use", "Adjust text size, contrast, and touch targets. Save and export comfortable profiles for different needs."),
        KabirFeatureEntry("motion_studio", "Motion", "Choose how KabirUI moves", "Pick from ten motion presets, preview how each feels, and tune launcher transitions while honoring your device’s performance and reduced-motion settings."),
    )
    fun optionalEntries(): List<KabirFeatureEntry> = defaults.filter { it.id in KabirUiFeatureModules.optionalFeatureIds }
    fun nativeEntries(): List<KabirFeatureEntry> = (defaults + toolApps).filter { it.id in KabirUiFeatureModules.nativeIds }
    fun definitionFor(id: String): KabirFeatureEntry? = (defaults + toolApps).firstOrNull { it.id == id }
    fun appEntries(): List<KabirFeatureEntry> = optionalEntries()
}

/** App drawer entries are virtual KabirUI destinations, never Android packages or APK downloads. */
internal object KabirUiFeatureModules {
    const val PREF_KEY = "kabirui_feature_modules_opt_in_v1"
    const val KEY_PREFIX = "kabirui://"
    const val MARKET_ID = "market"
    const val MARKET_KEY = "${KEY_PREFIX}market"
    const val WALLPAPER_MARKET_ID = "wallpaper_market"
    const val WALLPAPER_MARKET_KEY = "${KEY_PREFIX}wallpaper_market"
    const val SETTINGS_ID = "settings"
    const val SETTINGS_KEY = "${KEY_PREFIX}settings"
    /** Always-present drawer shortcuts. */
    val coreAppIds = listOf(SETTINGS_ID, WALLPAPER_MARKET_ID)
    val optionalFeatureIds = listOf("today_page", "home_modes", "universal_font")
    val nativeSettingsIds = setOf("layout_studio", "drawer_studio", "icon_studio", "search_studio", "gesture_studio", "accessibility_kit", "motion_studio")
    val retiredCollectionWidgetKinds = setOf("habit_tracker", "shopping_list", "daily_checkin", "countdown_board", "focus_sessions", "text_snippets", "quick_notes", "link_board", "app_stacks")
    val retiredWidgetKinds = retiredCollectionWidgetKinds + setOf("battery_trio", "quick_apps", "search_bar", "timer", "countdown", "quick_note", "music")
    val retiredAppIds = nativeSettingsIds + retiredWidgetKinds + setOf(MARKET_ID, "automation_studio", "widget_studio", "power_pulse", "launcher_setup", "backup_vault", "optimized_widgets", "kabir_connect", "app_pairs", "adaptive_home", "charging_screen_saver", "browser")
    val drawerShortcutIds = emptyList<String>()
    val ids = optionalFeatureIds + drawerShortcutIds
    val nativeIds = drawerShortcutIds.toSet() + nativeSettingsIds
    fun isAlwaysIncluded(id: String): Boolean = id == WALLPAPER_MARKET_ID
    fun isOptionalFeature(id: String): Boolean = id in optionalFeatureIds
    fun isDrawerShortcut(id: String): Boolean = id in drawerShortcutIds

    fun decode(raw: String?): Set<String> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).map { array.optString(it) }.filter { it in ids }.toSet()
    }.getOrDefault(emptySet())

    fun encode(installed: Set<String>): String = JSONArray(ids.filter { it in installed }).toString()
    fun install(installed: Set<String>, id: String): Set<String> = if (id in ids) installed + id else installed
    fun uninstall(installed: Set<String>, id: String): Set<String> = if (id in ids && !isAlwaysIncluded(id)) installed - id else installed
    fun appKey(id: String) = "$KEY_PREFIX$id"
    fun idForAppKey(key: String): String? {
        if (!key.startsWith(KEY_PREFIX)) return null
        val rest = key.removePrefix(KEY_PREFIX)
        val id = rest.substringBefore('?').substringBefore('#')
        return id.takeIf { it in coreAppIds || it in ids || it in retiredAppIds }
    }
    fun isVirtualAppKey(key: String): Boolean {
        val id = idForAppKey(key) ?: return false
        return id in coreAppIds || id in ids
    }
    fun isCoreApp(id: String): Boolean = id in coreAppIds
    /** Legacy pinned KabirUI Browser home shortcuts — open externally after Browser retirement. */
    fun browserUrlFromKey(key: String): String? {
        if (!key.startsWith("${KEY_PREFIX}browser")) return null
        val rest = key.removePrefix("${KEY_PREFIX}browser")
        return when {
            rest.startsWith("#") -> android.net.Uri.decode(rest.removePrefix("#")).takeIf { it.startsWith("http") }
            rest.startsWith("?u=") -> android.net.Uri.decode(rest.removePrefix("?u=")).takeIf { it.startsWith("http") }
            else -> null
        }
    }
    fun hostLabel(url: String): String = runCatching {
        android.net.Uri.parse(url).host?.removePrefix("www.")?.ifBlank { null }
    }.getOrNull() ?: url.take(24)
    fun featureFor(id: String): KabirFeatureEntry? = KabirUiFeatureCatalog.appEntries().firstOrNull { it.id == id }
    /** Put the distinctive, everyday features first and leave the general collection tools after them. */
    val featuredDrawerIds = listOf("today_page", "home_modes", "universal_font")
    val everydayDrawerIds = emptyList<String>()
    fun drawerApps(installed: Set<String>): List<DeviceApp> {
        val entries = KabirUiFeatureCatalog.appEntries().filter { it.id in installed }.associateBy { it.id }
        val orderedIds = (featuredDrawerIds + everydayDrawerIds + KabirUiFeatureCatalog.appEntries().map { it.id }).distinct()
        val features = orderedIds.mapNotNull { id -> entries[id]?.let { DeviceApp(appKey(id), uiText(it.title)) } }
        val coreApps = listOf(
            DeviceApp(SETTINGS_KEY, uiText("KabirUI Settings")),
            DeviceApp(WALLPAPER_MARKET_KEY, uiText("Wallpaper Market")),
        )
        return features + coreApps
    }

    fun settingsPageFor(id: String): SettingsPage? = when (id) {
        "today_page" -> SettingsPage.TODAY
        "home_modes" -> SettingsPage.HOME_MODES
        "universal_font" -> SettingsPage.UNIVERSAL_FONT
        "layout_studio" -> SettingsPage.HOME
        "drawer_studio" -> SettingsPage.APP_DRAWER
        "icon_studio" -> SettingsPage.ICONS
        "search_studio" -> SettingsPage.SEARCH
        "gesture_studio" -> SettingsPage.GESTURES
        "accessibility_kit" -> SettingsPage.ACCESSIBILITY
        "motion_studio" -> SettingsPage.MOTION
        else -> null
    }

    fun searchableApps(installed: Set<String>, query: String, label: (DeviceApp) -> String = { it.label }): List<DeviceApp> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() && it != "kabirui" }
        if (tokens.isEmpty()) return if (query.contains("kabirui", ignoreCase = true)) drawerApps(installed) else emptyList()
        return drawerApps(installed).filter { app ->
            val searchableLabel = "${app.label} ${label(app)}".lowercase()
            tokens.all { token -> searchableLabel.contains(token) }
        }
    }

    fun introSummary(id: String): String = uiText(when (id) {
        "today_page" -> "Swipe right from home for Google News headlines. Pick a topic and open stories in your browser."
        "home_modes" -> "Create separate home layouts, docks, and wallpapers, and switch manually or on a weekly schedule."
        "universal_font" -> "Use one font across KabirUI screens, built-in widgets, and app labels."
        "layout_studio" -> "Choose a home layout, tune the details, and save, copy, export, or import named styles."
        "drawer_studio" -> "Build app-library layouts from grid, list, density, and sorting styles. Save and transfer setups."
        "icon_studio" -> "Adjust shapes, sizes, labels, packs, and badges, then save different icon looks as profiles."
        "search_studio" -> "Create a private, everyday, or discovery search profile with your own enabled result sources."
        "gesture_studio" -> "Pair double tap and home swipes with the actions you use, and keep profiles for each routine."
        "accessibility_kit" -> "Create readable text, contrast, and touch-target profiles for different moments."
        "motion_studio" -> "Choose a launcher-wide motion preset, compare its speed and feel, and preview it before you settle on a style."
        "automation_studio" -> "Build routines that switch between your saved home setups on a schedule, when you open selected apps, connect headphones, join Wi-Fi, unlock your phone, turn off the screen, or when battery and power conditions change."
        else -> featureFor(id)?.description.orEmpty()
    })

    fun optInDetails(id: String): String = uiText(when (id) {
        "today_page" -> "Enables the Google News page to the left of home. Choose a default topic anytime from this feature."
        "home_modes" -> "Enables separate home profiles you can switch or schedule. Drawer stays shared."
        "universal_font" -> "Opens Universal Font for this feature. Your selected font stays unchanged until you pick another."
        "layout_studio", "drawer_studio", "icon_studio", "search_studio", "gesture_studio", "accessibility_kit", "motion_studio" ->
            "Built into Settings under Look. Open it to apply presets or save profiles on this phone."
        "automation_studio" -> "Opens Automation controls. Your routines run on this phone and can be paused whenever you want."
        else -> "Turns this on inside KabirUI. Nothing is downloaded separately."
    })

    fun permissionDetails(id: String): String = uiText(when (id) {
        "today_page" -> "No permissions needed. Stories load from Google News over the internet."
        "home_modes" -> "No extra permissions needed."
        "universal_font" -> "No permissions needed. Fonts are built into KabirUI."
        "automation_studio" -> "No permission prompts for event triggers. App, headphone, unlock, screen, Wi-Fi, battery, and power changes are checked while KabirUI is running. Time routines can run in the background. Wi-Fi names are never read."
        else -> "Permissions are only requested when you use a feature that needs them."
    })

    fun dataSummary(id: String): String = uiText(when (id) {
        "today_page" -> "Your default Google News topic preference."
        "home_modes" -> "Extra Home Modes and their schedules. Your current screen stays as Everyday mode."
        "universal_font" -> "Your selected font stays active for KabirUI."
        "motion_studio" -> "Your selected motion preset and tuning stay active in Settings."
        "automation_studio" -> "Your routines stay saved and continue to run."
        "layout_studio", "drawer_studio", "icon_studio", "search_studio", "gesture_studio", "accessibility_kit" ->
            "Your active launcher settings and saved profiles stay on this phone."
        else -> "This KabirUI tool and its saved settings."
    })
}

/** One restrained neutral treatment shared by feature marks. */
private val kabirLogoAccent = KabirDesign.chromeAccent

@Composable
internal fun KabirFeatureLogo(id: String, modifier: Modifier = Modifier) {
    val accent = kabirLogoAccent
    val ink = KabirDesign.chromeText
    Box(
        modifier
            .clip(RoundedCornerShape(KabirDesign.Radii.iconWell))
            .background(KabirDesign.chromeRaised)
            .border(1.dp, Color.White.copy(alpha = .14f), RoundedCornerShape(KabirDesign.Radii.iconWell)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(11.dp).semantics { contentDescription = "${id.replace('_', ' ')} KabirUI logo" }) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val s = size.minDimension
            val stroke = s * .08f
            val r = androidx.compose.ui.geometry.CornerRadius(stroke * 1.2f)
            fun Sz(w: Float, h: Float) = androidx.compose.ui.geometry.Size(w, h)
            when (id) {
                KabirUiFeatureModules.SETTINGS_ID -> {
                    // Sliders — three quiet rows
                    listOf(-.22f, 0f, .22f).forEachIndexed { i, y ->
                        val yy = cy + s * y
                        drawRoundRect(ink.copy(alpha = .35f), Offset(cx - s * .32f, yy - stroke * .35f), Sz(s * .64f, stroke * .7f), r)
                        val knobX = cx + s * (if (i == 1) .14f else if (i == 0) -.12f else .06f)
                        drawCircle(ink, stroke * 1.05f, Offset(knobX, yy))
                    }
                }
                KabirUiFeatureModules.WALLPAPER_MARKET_ID -> {
                    val frame = Sz(s * .62f, s * .48f)
                    val topLeft = Offset(cx - frame.width / 2f, cy - frame.height / 2f)
                    drawRoundRect(ink, topLeft, frame, r, style = Stroke(stroke))
                    drawCircle(accent, s * .055f, Offset(cx + s * .14f, cy - s * .10f))
                    drawLine(ink, Offset(cx - s * .22f, cy + s * .14f), Offset(cx - s * .04f, cy - s * .04f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx - s * .04f, cy - s * .04f), Offset(cx + s * .08f, cy + s * .08f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx + s * .08f, cy + s * .08f), Offset(cx + s * .22f, cy - s * .02f), stroke, StrokeCap.Round)
                }
                "today_page" -> {
                    // Layered newspaper front page with masthead bar, photo block, and headline lines
                    val backR = androidx.compose.ui.geometry.CornerRadius(stroke * 1.1f)
                    drawRoundRect(
                        ink.copy(alpha = .28f),
                        Offset(cx - s * .22f, cy - s * .32f),
                        Sz(s * .52f, s * .60f),
                        backR,
                        style = Stroke(stroke * .85f)
                    )
                    val cardLeft = cx - s * .30f
                    val cardTop = cy - s * .24f
                    val cardW = s * .56f
                    val cardH = s * .56f
                    drawRoundRect(KabirDesign.chromeRaised, Offset(cardLeft, cardTop), Sz(cardW, cardH), r)
                    drawRoundRect(ink, Offset(cardLeft, cardTop), Sz(cardW, cardH), r, style = Stroke(stroke))
                    // Masthead bar
                    drawRoundRect(
                        accent,
                        Offset(cardLeft + s * .08f, cardTop + s * .09f),
                        Sz(cardW - s * .16f, stroke * 1.15f),
                        androidx.compose.ui.geometry.CornerRadius(stroke * .5f)
                    )
                    // Photo thumbnail on left
                    drawRoundRect(
                        ink.copy(alpha = .82f),
                        Offset(cardLeft + s * .08f, cardTop + s * .23f),
                        Sz(s * .17f, s * .15f),
                        androidx.compose.ui.geometry.CornerRadius(stroke * .45f)
                    )
                    // Headline lines next to photo
                    drawLine(
                        ink.copy(alpha = .85f),
                        Offset(cardLeft + s * .30f, cardTop + s * .26f),
                        Offset(cardLeft + cardW - s * .08f, cardTop + s * .26f),
                        stroke * .75f,
                        StrokeCap.Round
                    )
                    drawLine(
                        ink.copy(alpha = .55f),
                        Offset(cardLeft + s * .30f, cardTop + s * .35f),
                        Offset(cardLeft + cardW - s * .11f, cardTop + s * .35f),
                        stroke * .75f,
                        StrokeCap.Round
                    )
                    // Bottom summary line
                    drawLine(
                        ink.copy(alpha = .50f),
                        Offset(cardLeft + s * .08f, cardTop + s * .46f),
                        Offset(cardLeft + cardW - s * .08f, cardTop + s * .46f),
                        stroke * .75f,
                        StrokeCap.Round
                    )
                }
                "home_modes" -> {
                    drawRoundRect(ink.copy(alpha = .4f), Offset(cx - s * .30f, cy - s * .18f), Sz(s * .42f, s * .48f), r)
                    drawRoundRect(ink, Offset(cx - s * .12f, cy - s * .28f), Sz(s * .42f, s * .48f), r, style = Stroke(stroke))
                    drawLine(ink, Offset(cx - s * .02f, cy - s * .10f), Offset(cx + s * .18f, cy - s * .10f), stroke * .75f, StrokeCap.Round)
                    drawLine(ink, Offset(cx - s * .02f, cy + s * .04f), Offset(cx + s * .18f, cy + s * .04f), stroke * .75f, StrokeCap.Round)
                }
                "universal_font" -> {
                    val top = Offset(cx, cy - s * .34f)
                    drawLine(ink, top, Offset(cx - s * .28f, cy + s * .30f), stroke, StrokeCap.Round)
                    drawLine(ink, top, Offset(cx + s * .28f, cy + s * .30f), stroke, StrokeCap.Round)
                    drawLine(accent, Offset(cx - s * .14f, cy + s * .02f), Offset(cx + s * .14f, cy + s * .02f), stroke, StrokeCap.Round)
                }
                "layout_studio" -> {
                    val cell = s * .15f
                    val gap = cell * 1.55f
                    for (row in 0..2) for (col in 0..2) {
                        val fill = row == 1 && col == 1
                        drawRoundRect(
                            if (fill) accent else ink,
                            Offset(cx + (col - 1) * gap - cell / 2, cy + (row - 1) * gap - cell / 2),
                            Sz(cell, cell),
                            androidx.compose.ui.geometry.CornerRadius(stroke * .8f),
                            style = if (fill) Fill else Stroke(stroke * .85f),
                        )
                    }
                }
                "drawer_studio" -> {
                    for (row in 0..2) {
                        val y = cy + (row - 1) * s * .22f
                        drawCircle(if (row == 0) accent else ink, stroke, Offset(cx - s * .26f, y))
                        drawRoundRect(ink.copy(alpha = if (row == 0) 1f else .55f), Offset(cx - s * .12f, y - stroke * .35f), Sz(s * .40f, stroke * .7f), r)
                    }
                }
                "icon_studio" -> {
                    val pts = listOf(
                        Offset(cx - s * .18f, cy - s * .18f),
                        Offset(cx + s * .18f, cy - s * .18f),
                        Offset(cx - s * .18f, cy + s * .18f),
                        Offset(cx + s * .18f, cy + s * .18f),
                    )
                    pts.forEachIndexed { i, p ->
                        val rad = s * .11f
                        if (i % 2 == 0) drawCircle(if (i == 0) accent else ink, rad, p, style = Stroke(stroke * .9f))
                        else drawRoundRect(ink, Offset(p.x - rad, p.y - rad), Sz(rad * 2, rad * 2), androidx.compose.ui.geometry.CornerRadius(rad * .4f), style = Stroke(stroke * .9f))
                    }
                }
                "search_studio" -> {
                    drawCircle(ink, s * .22f, Offset(cx - s * .06f, cy - s * .06f), style = Stroke(stroke * 1.15f))
                    drawLine(accent, Offset(cx + s * .10f, cy + s * .10f), Offset(cx + s * .28f, cy + s * .28f), stroke * 1.25f, StrokeCap.Round)
                }
                "gesture_studio" -> {
                    drawCircle(accent, stroke, Offset(cx - s * .18f, cy + s * .18f))
                    drawLine(ink, Offset(cx - s * .16f, cy + s * .10f), Offset(cx - s * .16f, cy - s * .18f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx - s * .16f, cy - s * .18f), Offset(cx + s * .16f, cy - s * .18f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx + s * .16f, cy - s * .18f), Offset(cx + s * .02f, cy - s * .32f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx + s * .16f, cy - s * .18f), Offset(cx + s * .02f, cy - s * .04f), stroke, StrokeCap.Round)
                }
                "accessibility_kit" -> {
                    drawCircle(accent, s * .08f, Offset(cx, cy - s * .26f))
                    drawLine(ink, Offset(cx, cy - s * .15f), Offset(cx, cy + s * .16f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx - s * .24f, cy - s * .04f), Offset(cx + s * .24f, cy - s * .04f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx, cy + s * .14f), Offset(cx - s * .18f, cy + s * .32f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(cx, cy + s * .14f), Offset(cx + s * .18f, cy + s * .32f), stroke, StrokeCap.Round)
                }
                "motion_studio" -> {
                    val orbit = s * .26f
                    drawCircle(ink.copy(alpha = .4f), orbit, Offset(cx, cy), style = Stroke(stroke * .85f))
                    drawCircle(ink, s * .08f, Offset(cx, cy))
                    drawCircle(accent, s * .07f, Offset(cx + orbit, cy))
                    drawCircle(ink.copy(alpha = .7f), s * .055f, Offset(cx - orbit * .7f, cy - orbit * .7f))
                }
                else -> {
                    // Default Kabir tile mark
                    val cell = s * .18f
                    listOf(
                        Offset(cx - s * .18f, cy - s * .18f),
                        Offset(cx + s * .18f, cy - s * .18f),
                        Offset(cx - s * .18f, cy + s * .18f),
                        Offset(cx + s * .18f, cy + s * .18f),
                    ).forEachIndexed { i, p ->
                        drawRoundRect(
                            if (i == 0) accent else ink.copy(alpha = .75f),
                            Offset(p.x - cell / 2, p.y - cell / 2),
                            Sz(cell, cell),
                            androidx.compose.ui.geometry.CornerRadius(stroke),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodayModuleUnavailable(onFeatures: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        KabirFeatureLogo("today_page", Modifier.size(64.dp))
        Text(uiString(R.string.google_news), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(uiString(R.string.google_news_settings_hint), fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 7.dp, bottom = 16.dp))
        PremiumButton(uiString(R.string.open_features), onFeatures, modifier = Modifier.widthIn(max = 260.dp))
    }
}

