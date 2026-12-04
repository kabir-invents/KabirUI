package com.kabirinvents.kabirlauncher

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

internal data class SavedKabirProfile(val name: String, val config: String, val savedAt: Long)

/** Small, bounded profile store for reusable customization snapshots. */
internal object KabirFeatureProfileStore {
    const val MAX_PROFILES_PER_APP = 8
    const val MAX_NAME_LENGTH = 32
    const val MAX_CONFIG_LENGTH = 512 * 1024

    fun encode(profiles: List<SavedKabirProfile>): String = JSONArray().also { array ->
        profiles.take(MAX_PROFILES_PER_APP).forEach { profile ->
            array.put(JSONObject().put("name", profile.name.take(MAX_NAME_LENGTH))
                .put("config", profile.config.take(MAX_CONFIG_LENGTH)).put("savedAt", profile.savedAt))
        }
    }.toString()

    fun decode(raw: String?): List<SavedKabirProfile> = runCatching {
        if (raw.isNullOrBlank() || raw.length > MAX_PROFILES_PER_APP * (MAX_CONFIG_LENGTH + 256)) return emptyList()
        val array = JSONArray(raw)
        val decoded = mutableListOf<SavedKabirProfile>()
        for (i in 0 until array.length().coerceAtMost(MAX_PROFILES_PER_APP)) {
            val row = array.optJSONObject(i) ?: continue
            val name = row.optString("name").trim().take(MAX_NAME_LENGTH)
            val config = row.optString("config").take(MAX_CONFIG_LENGTH)
            if (name.isBlank() || config.isBlank() || runCatching { JSONObject(config) }.isFailure) continue
            if (decoded.none { saved -> saved.name.equals(name, ignoreCase = true) }) decoded += SavedKabirProfile(name, config, row.optLong("savedAt").coerceAtLeast(0L))
        }
        decoded
    }.getOrDefault(emptyList())

    fun upsert(profiles: List<SavedKabirProfile>, name: String, config: String, savedAt: Long): List<SavedKabirProfile> {
        val safeName = name.trim().take(MAX_NAME_LENGTH)
        require(safeName.isNotBlank()) { "Give this profile a name." }
        require(config.length <= MAX_CONFIG_LENGTH && runCatching { JSONObject(config) }.isSuccess) { "This setup could not be saved." }
        val existing = profiles.filterNot { it.name.equals(safeName, ignoreCase = true) }
        require(existing.size < MAX_PROFILES_PER_APP) { "You can save up to $MAX_PROFILES_PER_APP profiles here." }
        return listOf(SavedKabirProfile(safeName, config, savedAt.coerceAtLeast(0L))) + existing
    }

    fun copy(profiles: List<SavedKabirProfile>, sourceName: String, name: String, savedAt: Long): List<SavedKabirProfile> {
        val source = profiles.firstOrNull { it.name.equals(sourceName, ignoreCase = true) }
            ?: throw IllegalArgumentException("That saved style is no longer available.")
        return upsert(profiles, name, source.config, savedAt)
    }

    fun remove(profiles: List<SavedKabirProfile>, name: String): List<SavedKabirProfile> = profiles.filterNot { it.name == name }
}

internal data class ProfileImportResult(
    val profiles: List<SavedKabirProfile>,
    val added: Int,
    val replaced: Int,
    val skipped: Int
)

/** Portable, bounded style packs. Each pack belongs to one studio and contains no app-private identifiers. */
internal object KabirFeatureProfileBundle {
    private const val FORMAT = "kabirui-style-pack"
    private const val VERSION = 1
    const val MAX_BUNDLE_LENGTH = KabirFeatureProfileStore.MAX_PROFILES_PER_APP * (KabirFeatureProfileStore.MAX_CONFIG_LENGTH + 256) + 512

    fun encode(featureId: String, profiles: List<SavedKabirProfile>): String {
        require(featureId in kabirProfileStudioIds) { "This style category is unavailable." }
        require(profiles.isNotEmpty()) { "Save a style before exporting." }
        val raw = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("featureId", featureId)
            .put("profiles", JSONArray(KabirFeatureProfileStore.encode(profiles)))
            .toString(2)
        require(raw.length <= MAX_BUNDLE_LENGTH) { "This style pack is too large." }
        return raw
    }

    fun decode(raw: String, expectedFeatureId: String): List<SavedKabirProfile> {
        require(expectedFeatureId in kabirProfileStudioIds) { "This style category is unavailable." }
        require(raw.isNotBlank() && raw.length <= MAX_BUNDLE_LENGTH) { "This style pack is empty or too large." }
        val root = JSONObject(raw)
        require(root.optString("format") == FORMAT && root.optInt("version") == VERSION) { "Unsupported style pack." }
        require(root.optString("featureId") == expectedFeatureId) { "This style pack belongs to another studio." }
        val rows = root.optJSONArray("profiles") ?: throw IllegalArgumentException("The style pack has no profiles.")
        require(rows.length() in 1..KabirFeatureProfileStore.MAX_PROFILES_PER_APP) { "The style pack has an invalid number of profiles." }
        val profiles = KabirFeatureProfileStore.decode(rows.toString())
        require(profiles.size == rows.length()) { "The style pack contains an invalid profile." }
        return profiles
    }

    fun merge(existing: List<SavedKabirProfile>, incoming: List<SavedKabirProfile>): ProfileImportResult {
        var merged = existing.take(KabirFeatureProfileStore.MAX_PROFILES_PER_APP)
        var added = 0
        var replaced = 0
        var skipped = 0
        incoming.take(KabirFeatureProfileStore.MAX_PROFILES_PER_APP).forEach { profile ->
            val existed = merged.any { it.name.equals(profile.name, ignoreCase = true) }
            if (existed || merged.size < KabirFeatureProfileStore.MAX_PROFILES_PER_APP) {
                merged = KabirFeatureProfileStore.upsert(merged, profile.name, profile.config, profile.savedAt)
                if (existed) replaced++ else added++
            } else skipped++
        }
        return ProfileImportResult(merged, added, replaced, skipped)
    }
}

internal val kabirProfileStudioIds = setOf(
    "layout_studio", "drawer_studio", "icon_studio", "search_studio", "gesture_studio", "accessibility_kit"
)

private data class StudioPreset(val name: String, val description: String, val config: JSONObject)

private fun preset(name: String, description: String, config: JSONObject) = StudioPreset(name, description, config)

private fun studioPresets(id: String): List<StudioPreset> = when (id) {
    "layout_studio" -> listOf(
        preset("Balanced", "A familiar 4 × 6 home with wallpaper-matched color.", JSONObject().put("columns", 4).put("rows", 6).put("palette", 0).put("dynamic", true).put("free", false).put("locked", false)),
        preset("Open space", "Keep the home airy with a 4 × 5 grid and lavender accent.", JSONObject().put("columns", 4).put("rows", 5).put("palette", 1).put("dynamic", false).put("free", false).put("locked", false)),
        preset("More room", "Fit more shortcuts with a 5 × 7 grid.", JSONObject().put("columns", 5).put("rows", 7).put("palette", 2).put("dynamic", false).put("free", false).put("locked", false)),
        preset("Hands-off", "Use a 4 × 6 grid and lock accidental home edits.", JSONObject().put("columns", 4).put("rows", 6).put("palette", 0).put("dynamic", true).put("free", false).put("locked", true)),
        preset("Free placement", "Move and resize home items without grid snapping.", JSONObject().put("columns", 4).put("rows", 6).put("palette", 2).put("dynamic", false).put("free", true).put("locked", false))
    )
    "drawer_studio" -> listOf(
        preset("Comfortable grid", "Balanced icons with apps sorted A to Z.", drawerPreset(AppDrawerConfig())),
        preset("Compact list", "A tighter list for quickly scanning long libraries.", drawerPreset(AppDrawerConfig(viewMode = DrawerViewMode.LIST, density = DrawerDensity.COMPACT))),
        preset("Large icons", "Roomier touch targets and large app icons.", drawerPreset(AppDrawerConfig(viewMode = DrawerViewMode.GRID, density = DrawerDensity.LARGE))),
        preset("Recently added", "Put newly installed apps at the top.", drawerPreset(AppDrawerConfig(sortMode = DrawerSortMode.NEWEST)))
    )
    "icon_studio" -> listOf(
        preset("Soft circle", "Round icons, comfortable labels, and badges.", JSONObject().put("shape", 1).put("scale", 1.02).put("textScale", 1.0).put("labels", true).put("badgeEnabled", true).put("badgeCounts", false)),
        preset("Continuous", "Smooth continuous corners with slightly larger icons.", JSONObject().put("shape", 5).put("scale", 1.08).put("textScale", 1.0).put("labels", true).put("badgeEnabled", true).put("badgeCounts", false)),
        preset("Soft squircle", "A soft-square silhouette with rounded corners.", JSONObject().put("shape", 2).put("scale", 1.12).put("textScale", 1.0).put("labels", true).put("badgeEnabled", true).put("badgeCounts", false)),
        preset("Minimal", "Smaller icons, no labels, and quiet badge dots.", JSONObject().put("shape", 4).put("scale", .94).put("textScale", .9).put("labels", false).put("badgeEnabled", true).put("badgeCounts", false)),
        preset("Bold labels", "Larger icons and more readable app names.", JSONObject().put("shape", 3).put("scale", 1.18).put("textScale", 1.2).put("labels", true).put("badgeEnabled", true).put("badgeCounts", true))
    )
    "search_studio" -> listOf(
        preset("Everyday", "Apps, contacts, settings, files, web, and Play Store.", JSONObject().put("apps", true).put("contacts", true).put("settings", true).put("files", true).put("web", true).put("play", true).put("webFirst", false).put("frosted", true)),
        preset("App first", "Keep local apps and device settings at the top.", JSONObject().put("apps", true).put("contacts", true).put("settings", true).put("files", false).put("web", true).put("play", true).put("webFirst", false).put("frosted", true)),
        preset("Private", "Search on-device apps and settings without online suggestions.", JSONObject().put("apps", true).put("contacts", false).put("settings", true).put("files", false).put("web", false).put("play", false).put("webFirst", false).put("frosted", true)),
        preset("Discover", "Place web suggestions first and keep every source enabled.", JSONObject().put("apps", true).put("contacts", true).put("settings", true).put("files", true).put("web", true).put("play", true).put("webFirst", true).put("frosted", false))
    )
    "gesture_studio" -> listOf(
        preset("Search first", "Double-tap or swipe down for Quick Search.", JSONObject().put("double", "search").put("down", "search").put("up", "drawer")),
        preset("One hand", "Use a home-screen swipe for Search and keep the drawer on swipe up.", JSONObject().put("double", "drawer").put("down", "search").put("up", "drawer")),
        preset("Edit friendly", "Double-tap to edit and swipe up for the drawer.", JSONObject().put("double", "edit").put("down", "drawer").put("up", "drawer")),
        preset("Quiet home", "Turn off double-tap and swipe down; swipe up still opens apps.", JSONObject().put("double", "none").put("down", "drawer").put("up", "drawer"))
    )
    "accessibility_kit" -> listOf(
        preset("Comfortable", "Standard text and spacing with the current contrast.", JSONObject().put("scale", 1.0).put("targets", false).put("contrast", false)),
        preset("Large text", "Larger interface text and easier-to-hit controls.", JSONObject().put("scale", 1.2).put("targets", true).put("contrast", false)),
        preset("High contrast", "Stronger borders and more distinct controls.", JSONObject().put("scale", 1.05).put("targets", true).put("contrast", true)),
        preset("Extra readable", "The largest supported text and touch controls.", JSONObject().put("scale", 1.35).put("targets", true).put("contrast", true))
    )
    else -> emptyList()
}

private fun drawerPreset(config: AppDrawerConfig) = JSONObject().put("drawer", AppDrawerStore.encode(config)).put("keepCategories", true)

internal fun mergeDrawerStudioPreset(preset: AppDrawerConfig, current: AppDrawerConfig): AppDrawerConfig = AppDrawerStore.normalize(
    preset.copy(customCategories = current.customCategories, pageOrder = current.pageOrder, categoryOverrides = current.categoryOverrides)
)

private fun captureStudioConfig(id: String, a: MainActivity): String = when (id) {
    "layout_studio" -> JSONObject().put("columns", a.columns).put("rows", a.rows).put("palette", a.palette).put("dynamic", a.dynamicTheme).put("free", a.freePlacementEnabled).put("locked", a.locked).toString()
    "drawer_studio" -> JSONObject().put("drawer", AppDrawerStore.encode(a.drawerConfig)).toString()
    "icon_studio" -> JSONObject().put("icon", a.iconConfig.toJson()).put("labels", a.labels).put("pack", a.iconPack).put("badges", a.badgeConfig.toJson()).toString()
    "search_studio" -> JSONObject().put("apps", a.searchAppsEnabled).put("contacts", a.searchContactsEnabled).put("settings", a.searchSettingsEnabled).put("files", a.searchFilesEnabled).put("web", a.searchWebEnabled).put("play", a.searchPlayStoreEnabled).put("webFirst", a.webFirst).put("frosted", a.searchFrosted).put("recentCount", a.recentAppCount).put("recentIcons", a.recentAppsAsIcons).toString()
    "gesture_studio" -> JSONObject().put("double", a.doubleTapAction).put("down", a.swipeDownAction).put("up", a.swipeUpAction).toString()
    "accessibility_kit" -> JSONObject().put("scale", a.accessibilityTextScale).put("targets", a.largeTouchTargets).put("contrast", a.highContrast).toString()
    else -> "{}"
}

private fun applyStudioConfig(id: String, raw: String, a: MainActivity): Boolean {
    val json = JSONObject(raw)
    return when (id) {
        "layout_studio" -> {
            val targetFree = json.optBoolean("free", false)
            val targetColumns = json.optInt("columns", 4).coerceIn(4, 6)
            val targetRows = json.optInt("rows", 6).coerceIn(4, 7)
            if (targetFree) {
                if (!a.freePlacementEnabled) {
                    val placed = FreeWorkspace.enable(a.items.toList(), a.columns, a.rows)
                    a.items.clear(); a.items.addAll(placed)
                }
                a.freePlacementEnabled = true
                a.columns = targetColumns
                a.rows = targetRows
            } else {
                val snapped = if (a.freePlacementEnabled) FreeWorkspace.snapToGrid(a.items.toList(), a.columns, a.rows) ?: return false else a.items.toList()
                val reflowed = WorkspaceGrid.reflow(snapped, targetColumns, targetRows) ?: return false
                a.items.clear(); a.items.addAll(reflowed)
                a.freePlacementEnabled = false
                a.columns = targetColumns
                a.rows = targetRows
            }
            a.palette = json.optInt("palette", 0).coerceIn(0, 3)
            a.dynamicTheme = json.optBoolean("dynamic", true)
            a.locked = json.optBoolean("locked", false)
            a.save()
            true
        }
        "drawer_studio" -> {
            val decoded = AppDrawerStore.decode(json.optString("drawer"))
            val config = if (json.optBoolean("keepCategories")) mergeDrawerStudioPreset(decoded, a.drawerConfig) else decoded
            a.drawerConfig = config
            a.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().putString(AppDrawerStore.PREF_KEY, AppDrawerStore.encode(config)).apply()
            true
        }
        "icon_studio" -> {
            a.updateIcons(IconConfig.fromJson(json.optJSONObject("icon") ?: json))
            a.labels = json.optBoolean("labels", true)
            a.iconPack = json.optString("pack")
            val badges = json.optJSONObject("badges")?.let(BadgeConfig::fromJson)
                ?: a.badgeConfig.copy(enabled = json.optBoolean("badgeEnabled", a.badgeConfig.enabled), counts = json.optBoolean("badgeCounts", false))
            a.updateBadges(badges)
            a.save()
            true
        }
        "search_studio" -> {
            a.searchAppsEnabled = json.optBoolean("apps", true); a.searchContactsEnabled = json.optBoolean("contacts", true)
            a.searchSettingsEnabled = json.optBoolean("settings", true); a.searchFilesEnabled = json.optBoolean("files", true)
            a.searchWebEnabled = json.optBoolean("web", true); a.searchPlayStoreEnabled = json.optBoolean("play", true)
            a.webFirst = json.optBoolean("webFirst", false); a.searchFrosted = json.optBoolean("frosted", true)
            a.recentAppCount = json.optInt("recentCount", a.recentAppCount).coerceIn(1, 5)
            a.recentAppsAsIcons = json.optBoolean("recentIcons", false); a.save()
            true
        }
        "gesture_studio" -> {
            a.doubleTapAction = json.optString("double", "search").takeIf { it in setOf("search", "drawer", "settings", "edit", "none") } ?: "search"
            a.swipeDownAction = json.optString("down", "search").takeIf { it in setOf("search", "drawer") } ?: "search"
            a.swipeUpAction = json.optString("up", "drawer").takeIf { it in setOf("search", "drawer", "none") } ?: "drawer"
            a.save()
            true
        }
        "accessibility_kit" -> {
            a.accessibilityTextScale = json.optDouble("scale", 1.0).toFloat().coerceIn(.85f, 1.35f)
            a.largeTouchTargets = json.optBoolean("targets", false); a.highContrast = json.optBoolean("contrast", false); a.save()
            true
        }
        else -> false
    }
}

private fun profileStore(a: MainActivity) = a.getSharedPreferences("kabirui_feature_profiles_v1", Context.MODE_PRIVATE)

private fun presetGestureActionLabel(action: String): String = when (action) {
    "search" -> uiString(R.string.search)
    "drawer" -> uiString(R.string.settings_app_drawer)
    "settings" -> uiString(R.string.settings)
    "edit" -> uiString(R.string.edit_home)
    "none" -> uiString(R.string.none)
    else -> action
}

private fun presetSummary(id: String, json: JSONObject): String = when (id) {
    "layout_studio" -> "${json.optInt("columns")} × ${json.optInt("rows")} ${uiString(R.string.grid)} · ${uiString(if (json.optBoolean("dynamic")) R.string.wallpaper_colors else R.string.accent_color)}"
    "drawer_studio" -> AppDrawerStore.decode(json.optString("drawer")).let { config ->
        "${uiString(if (config.viewMode == DrawerViewMode.GRID) R.string.grid else R.string.list)} · ${uiText(config.density.name.lowercase().replaceFirstChar { it.uppercase() })} · ${when (config.sortMode) { DrawerSortMode.CUSTOM -> "Custom order"; DrawerSortMode.NAME -> uiString(R.string.sort_a_to_z); DrawerSortMode.NEWEST -> uiString(R.string.recently_added); DrawerSortMode.MOST_USED -> uiString(R.string.most_used) }}"
    }
    "icon_studio" -> "${if (json.optBoolean("labels", true)) uiString(R.string.show_app_labels) else uiString(R.string.studio_minimal_labels)} · ${uiFormat(R.string.icon_size_percent_label, "percent" to ((json.optJSONObject("icon")?.optDouble("scale", 1.0) ?: json.optDouble("scale", 1.0)) * 100).toInt())}"
    "search_studio" -> "${uiFormat(R.string.studio_sources_count, "count" to listOf("apps", "contacts", "settings", "files", "web", "play").count { json.optBoolean(it) })} · ${uiString(if (json.optBoolean("frosted", true)) R.string.frosted_label else R.string.clear)}"
    "gesture_studio" -> "${uiString(R.string.double_tap_empty_space)}: ${presetGestureActionLabel(json.optString("double"))} · ${uiString(R.string.swipe_down_on_home)}: ${presetGestureActionLabel(json.optString("down"))} · ${uiString(R.string.swipe_up_on_home)}: ${presetGestureActionLabel(json.optString("up"))}"
    "accessibility_kit" -> "${(json.optDouble("scale", 1.0) * 100).toInt()}% ${uiString(R.string.text).trim()} · ${if (json.optBoolean("targets")) uiString(R.string.larger_touch_targets) else uiString(R.string.studio_standard_controls)}"
    else -> uiString(R.string.personal_kabirui_setup)
}

@Composable
internal fun KabirFeatureProfileStudio(a: MainActivity, id: String, back: () -> Unit, onFineTune: () -> Unit, previewOnly: Boolean = false) {
    val definition = KabirUiFeatureCatalog.definitionFor(id) ?: return
    val entry = definition.copy(title=when(id){"layout_studio"->"Home layout styles";"drawer_studio"->"App drawer styles";"icon_studio"->"Icon styles";"search_studio"->"Search styles";"gesture_studio"->"Gesture styles";"accessibility_kit"->"Accessibility styles";else->definition.title}, subtitle=when(id){"layout_studio"->"Choose a layout, then adjust grid and colors.";"drawer_studio"->"Choose a drawer layout or adjust individual options.";"icon_studio"->"Choose an icon style, then adjust the details.";"search_studio"->"Choose a search style and the results to include.";"gesture_studio"->"Choose actions for taps and swipes.";"accessibility_kit"->"Adjust readability and touch controls.";else->definition.subtitle})
    val prefs = remember(id) { profileStore(a) }
    var profiles by remember(id) { mutableStateOf(KabirFeatureProfileStore.decode(prefs.getString(id, null))) }
    var undoConfig by remember(id) { mutableStateOf(prefs.getString("$id.undo", null)) }
    var showSave by rememberSaveable(id) { mutableStateOf(false) }
    var profileName by rememberSaveable(id) { mutableStateOf("") }
    var profileError by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var copyingProfile by remember(id) { mutableStateOf<SavedKabirProfile?>(null) }
    fun persist(next: List<SavedKabirProfile>) {
        profiles = next
        prefs.edit().putString(id, KabirFeatureProfileStore.encode(next)).apply()
    }
    var profilePackStatus by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val exportPack = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val data = KabirFeatureProfileBundle.encode(id, profiles)
                a.contentResolver.openOutputStream(uri)?.use { stream -> stream.write(data.toByteArray(Charsets.UTF_8)) }
                    ?: error("The selected file could not be opened.")
            }.onSuccess { profilePackStatus = "Style pack exported" }
                .onFailure { profilePackStatus = it.message ?: "Could not export this style pack." }
        }
    }
    val importPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = a.contentResolver.openInputStream(uri)?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= KabirFeatureProfileBundle.MAX_BUNDLE_LENGTH) { "This style pack is too large." }
                        out.write(buffer, 0, count)
                    }
                    out.toString("UTF-8")
                } ?: error("The selected file could not be opened.")
                val imported = KabirFeatureProfileBundle.decode(text, id)
                KabirFeatureProfileBundle.merge(profiles, imported)
            }.onSuccess { result ->
                persist(result.profiles)
                profilePackStatus = uiFormat(R.string.style_pack_import_summary, "added" to result.added, "replaced" to result.replaced, "skipped" to result.skipped)
            }.onFailure { profilePackStatus = it.message ?: "Could not import this style pack." }
        }
    }
    fun applyTracked(config: String, successMessage: String) {
        if (previewOnly) return
        runCatching {
            val before = captureStudioConfig(id, a)
            if (!applyStudioConfig(id, config, a)) return@runCatching false
            prefs.edit().putString("$id.undo", before).apply()
            undoConfig = before
            true
        }.onSuccess { applied -> a.message(if (applied) successMessage else "There isn’t enough room for that home grid yet") }
            .onFailure { a.message(uiString(R.string.this_style_could_not_be_applied)) }
    }
    FocusedTheme(a) {
        FocusedPage(entry.title, entry.subtitle, onBack = back, embedded = previewOnly, footer = if (previewOnly) null else ({
            PremiumButton(uiString(R.string.adjust_individual_settings), {
                prefs.edit().remove("$id.undo").apply()
                undoConfig = null
                onFineTune()
            }, modifier = Modifier.testTag("studio_fine_tune_$id"))
        })) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("studio_profiles_$id"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ProfileStatusCard(entry.title, presetSummary(id, JSONObject(captureStudioConfig(id, a))))
                undoConfig?.let { previous ->
                    PineGlassSecondaryButton(
                        onClick = {
                            val restored = runCatching { applyStudioConfig(id, previous, a) }.getOrDefault(false)
                            if (restored) {
                                prefs.edit().remove("$id.undo").apply()
                                undoConfig = null
                                a.message(uiString(R.string.previous_style_restored))
                            } else a.message(uiString(R.string.the_previous_style_could_not_be_restored))
                        },
                        enabled = !previewOnly,
                        modifier = Modifier.fillMaxWidth().testTag("studio_undo_$id")
                    ) { Text(uiString(R.string.undo_last_style_change)) }
                }
                Text(uiString(R.string.choose_a_style), fontSize=13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                studioPresets(id).forEach { choice ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !previewOnly) {
                            applyTracked(choice.config.toString(), "${choice.name} applied")
                        }.testTag("studio_preset_${id}_${choice.name.lowercase().replace(' ', '_')}"),
                        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
                    ) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            KabirFeatureLogo(id, Modifier.size(42.dp))
                            Column(Modifier.weight(1f)) {
                                Text(uiText(choice.name), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(uiText(choice.description), fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(uiString(R.string.use), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(uiString(R.string.saved_styles), fontSize=13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(uiFormat(R.string.saved_profiles_count, "count" to profiles.size), fontSize=13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { profileName = ""; profileError = null; showSave = true }, enabled = !previewOnly, modifier = Modifier.testTag("studio_save_current_$id")) { Text(uiString(R.string.save_current)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PineGlassSecondaryButton(
                        onClick = { exportPack.launch("KabirUI-$id-styles.json") },
                        enabled = profiles.isNotEmpty() && !previewOnly, modifier = Modifier.weight(1f).testTag("studio_export_$id")
                    ) { Text(uiString(R.string.export_styles)) }
                    PineGlassSecondaryButton(
                        onClick = { importPack.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                        enabled = !previewOnly, modifier = Modifier.weight(1f).testTag("studio_import_$id")
                    ) { Text(uiString(R.string.import_styles)) }
                }
                profilePackStatus?.let { Text(uiText(it), fontSize=13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("studio_pack_status_$id")) }
                if (profiles.isEmpty()) {
                    Text(uiString(R.string.save_a_setup_after_fine_tuning_it_then_switch_back_to_it_whe), fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else profiles.forEach { saved ->
                    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(saved.name, fontWeight = FontWeight.SemiBold)
                            Text(presetSummary(id, JSONObject(saved.config)), fontSize=13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PineGlassSecondaryButton(onClick = {
                                    applyTracked(saved.config, "${saved.name} applied")
                                }, enabled = !previewOnly, modifier = Modifier.weight(1f).testTag("studio_apply_profile_${id}_${saved.name}")) { Text(uiString(R.string.apply)) }
                                TextButton(onClick = {
                                    copyingProfile = saved
                                    profileName = "${saved.name} copy".take(KabirFeatureProfileStore.MAX_NAME_LENGTH)
                                    profileError = null
                                    showSave = true
                                }, enabled = !previewOnly, modifier = Modifier.testTag("studio_copy_profile_${id}_${saved.name}")) { Text(uiString(R.string.copy)) }
                                TextButton(onClick = { persist(KabirFeatureProfileStore.remove(profiles, saved.name)) }, enabled = !previewOnly, modifier = Modifier.testTag("studio_delete_profile_${id}_${saved.name}")) { Text(uiString(R.string.remove)) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (showSave) AlertDialog(
        onDismissRequest = { showSave = false; copyingProfile = null },
        title = { Text(if (copyingProfile != null) uiString(R.string.copy_saved_style) else uiString(R.string.save_this_style)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = profileName, onValueChange = { profileName = it.take(KabirFeatureProfileStore.MAX_NAME_LENGTH); profileError = null }, label = { Text(uiString(R.string.style_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("studio_profile_name_$id"))
                Text(uiText(profileError ?: if (copyingProfile != null) uiString(R.string.copy_stays_editable_on_this_phone_the_original_s_45a26f9c) else uiString(R.string.saved_only_on_this_phone_you_can_replace_a_style_94c46de8)), fontSize=13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { PineGlassButton(onClick = {
            runCatching {
                val source = copyingProfile
                if (source == null) KabirFeatureProfileStore.upsert(profiles, profileName, captureStudioConfig(id, a), System.currentTimeMillis())
                else KabirFeatureProfileStore.copy(profiles, source.name, profileName, System.currentTimeMillis())
            }
                .onSuccess {
                    val wasCopy = copyingProfile != null
                    persist(it); showSave = false; copyingProfile = null
                    a.message(uiText(if (wasCopy) "Copy saved" else "Style saved"))
                }
                .onFailure { profileError = uiText(it.message ?: "Could not save this style.") }
        }, modifier = Modifier.testTag("studio_profile_save_confirm_$id")) { Text(if (copyingProfile != null) uiString(R.string.copy) else uiString(R.string.save)) } },
        dismissButton = { PineGlassSecondaryButton(onClick = { showSave = false; copyingProfile = null }) { Text(uiString(R.string.cancel)) } }
    )
}

@Composable
private fun ProfileStatusCard(title: String, summary: String) {
    Surface(shape = RoundedCornerShape(21.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .1f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KabirFeatureLogo(title.lowercase().replace(" ", "_"), Modifier.size(44.dp))
            Column {
                Text(uiString(R.string.current_style), fontSize = 13.sp, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(summary, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
