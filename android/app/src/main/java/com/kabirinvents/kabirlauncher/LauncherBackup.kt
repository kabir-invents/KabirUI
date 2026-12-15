package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Calendar
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal data class LauncherBackupSummary(
    val modeCount: Int,
    val appWidgetPlacementsSkipped: Int = 0
)

/** Versioned, bounded ZIP backup for the launcher state that can safely move between devices. */
internal object LauncherBackup {
    private const val FORMAT = "kabirui-launcher-backup"
    private const val VERSION = 4
    private const val MANIFEST = "manifest.json"
    private const val MAX_MANIFEST_BYTES = 4L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 256L * 1024 * 1024
    private const val MAX_WALLPAPER_BYTES = 80L * 1024 * 1024
    private const val MAX_ICON_BYTES = 8L * 1024 * 1024
    private const val MAX_ICON_ASSETS = 128
    private const val MAX_ZIP_ENTRIES = 1 + 2 * HomeModeRepository.MAX_MODES + MAX_ICON_ASSETS
    private const val MAX_MODES = HomeModeRepository.MAX_MODES
    private const val MAX_CUSTOMIZATIONS = 128
    private const val MAX_WORKSPACE_ITEMS = 512
    private const val MAX_SCHEDULES = 128
    private const val MAX_WIDGET_ROWS = 4096
    private val SAFE_ID = Regex("^[A-Za-z0-9_-]{1,80}$")
    private val SAFE_WALLPAPER_PATH = Regex("^assets/wallpapers/m([0-7])\\.webp$")
    private val SAFE_WALLPAPER_SOURCE_PATH = Regex("^assets/wallpapers/m([0-7])_source\\.webp$")
    private val SAFE_ICON_PATH = Regex("^assets/icons/m([0-7])_i(0|[1-9][0-9]{0,2})\\.bin$")

    private val discardedSharedSettings = setOf("today_news_topic")
    private val sharedTypes = linkedMapOf(
        AppDrawerStore.PREF_KEY to "string",
        "hidden_v2" to "string",
        "wallpaper_favorites" to "string",
        "recent_app_count" to "int",
        "recent_apps_as_icons" to "boolean",
        "smart_app_suggestions" to "boolean",
        "search_web_enabled" to "boolean",
        "search_apps_enabled" to "boolean",
        "search_contacts_enabled" to "boolean",
        "search_settings_enabled" to "boolean",
        "search_files_enabled" to "boolean",
        "search_play_store_enabled" to "boolean",
        "search_web_first" to "boolean",
        "search_frosted" to "boolean",
        "double_tap_action" to "string",
        "swipe_down_action" to "string",
        "swipe_up_action" to "string",
        "accessibility_text_scale" to "float",
        "large_touch_targets" to "boolean",
        "high_contrast" to "boolean",
        "adaptive_usage_enabled" to "boolean",
        "adaptive_setup_picks" to "string",
        "adaptive_now_opens" to "string",
        KabirUiFeatureModules.PREF_KEY to "string",
        "power" to "int",
        "onboard_v2" to "boolean",
        PocketWidgetLibrary.BACKUP_KEY to "string",
        AutomationRules.PREF_KEY to "string",
        AutomationRules.PAUSED_KEY to "boolean",
        AutomationRules.PAUSED_UNTIL_KEY to "string"
    )

    fun export(
        context: Context,
        prefs: SharedPreferences,
        modes: List<HomeMode>,
        activeModeId: String,
        schedules: List<ModeSchedule>,
        destination: Uri
    ): LauncherBackupSummary {
        val exportModes = modes.filterNot { it.isPrivate }
        val exportActiveId = activeModeId.takeIf { id -> exportModes.any { it.id == id } }
            ?: exportModes.firstOrNull()?.id.orEmpty()
        if (exportModes.isEmpty() || exportModes.size > MAX_MODES) fail("There are no valid home modes to back up.")
        validateModeList(exportModes, exportActiveId)
        val safeSchedules = parseSchedules(schedulesToJson(schedules.filter { schedule -> exportModes.any { it.id == schedule.modeId } }), exportModes.map { it.id }.toSet())
        val output = context.contentResolver.openOutputStream(destination)
            ?: fail("The chosen backup location could not be opened.")
        val total = ByteCounter()
        var widgetRows = 0
        var iconAssetCount = 0
        output.use { raw ->
            ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                val modeRows = JSONArray()
                exportModes.forEachIndexed { modeIndex, mode ->
                    val snapshot = parseSnapshot(mode.snapshot)
                    validateSnapshot(snapshot, allowIconUris = true)
                    widgetRows += stripAppWidgetRows(snapshot)
                    val icons = JSONArray()
                    val customizations = readCustomizations(snapshot, allowIconUris = true)
                    customizations.forEachIndexed { itemIndex, custom ->
                        val iconUri = custom.optString("iconUri")
                        if (iconUri.isNotBlank()) {
                            if (iconAssetCount >= MAX_ICON_ASSETS) fail("This backup has too many custom images to include.")
                            val asset = "assets/icons/m${modeIndex}_i${itemIndex}.bin"
                            val input = openIcon(context, iconUri)
                            try { writeAsset(zip, asset, input, MAX_ICON_BYTES, total) } finally { input.close() }
                            custom.put("iconUri", "")
                            icons.put(JSONObject().put("index", itemIndex).put("asset", asset))
                            iconAssetCount++
                        }
                    }
                    snapshot.put("app_customizations", encodeCustomizations(customizations))
                    val wallpaperStyle = snapshot.optInt("wallpaper_style", 0)
                    val wallpaper = if (mode.id == activeModeId && wallpaperStyle > 0) {
                        File(context.filesDir, "wallpapers/current.webp").takeIf { it.isFile }
                            ?: HomeModeRepository.modeWallpaperFile(context, mode.id)
                    } else HomeModeRepository.modeWallpaperFile(context, mode.id)
                    val wallpaperAsset = if (wallpaperStyle > 0 || wallpaperStyle == PersonalWallpaper.STYLE) {
                        if (!wallpaper.isFile) fail("The saved wallpaper for ${mode.name} is unavailable. Reselect it before creating the backup.")
                        validateImage(wallpaper, requireWebp = true)
                        val asset = "assets/wallpapers/m$modeIndex.webp"
                        FileInputStream(wallpaper).use { writeAsset(zip, asset, it, MAX_WALLPAPER_BYTES, total) }
                        asset
                    } else {
                        null
                    }
                    val sourceWallpaper = PersonalWallpaper.sourceFile(context, mode.id)
                    val sourceWallpaperAsset = if (sourceWallpaper.isFile) {
                        validateImage(sourceWallpaper, requireWebp = true)
                        val asset = "assets/wallpapers/m${modeIndex}_source.webp"
                        FileInputStream(sourceWallpaper).use { writeAsset(zip, asset, it, MAX_WALLPAPER_BYTES, total) }
                        asset
                    } else null
                    val row = JSONObject()
                        .put("id", mode.id)
                        .put("name", mode.name)
                        .put("snapshot", snapshot)
                        .put("icons", icons)
                        .put("wallpaperAsset", wallpaperAsset ?: JSONObject.NULL)
                        .put("sourceWallpaperAsset", sourceWallpaperAsset ?: JSONObject.NULL)
                    modeRows.put(row)
                }
                if (widgetRows > MAX_WIDGET_ROWS) fail("This backup contains too many app widget placements.")
                val manifest = JSONObject()
                    .put("format", FORMAT)
                    .put("version", VERSION)
                    .put("packageName", context.packageName)
                    .put("createdAtMillis", System.currentTimeMillis())
                    .put("activeModeId", exportActiveId)
                    .put("modes", modeRows)
                    .put("schedules", schedulesToJson(safeSchedules))
                    .put("sharedSettings", encodeSharedSettings(prefs).put(PocketWidgetLibrary.BACKUP_KEY,JSONObject().put("type","string").put("value",PocketWidgetLibrary.export(context))))
                    .put("appWidgetPlacementsSkipped", widgetRows)
                val bytes = manifest.toString().toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_MANIFEST_BYTES) fail("The saved launcher setup is too large to back up.")
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(bytes)
                zip.closeEntry()
                zip.finish()
            }
        }
        return LauncherBackupSummary(exportModes.size, widgetRows)
    }

    /** Fully validates and stages the archive before replacing any launcher preferences. */
    fun restore(
        context: Context,
        prefs: SharedPreferences,
        parsed: ParsedBackup
    ): LauncherBackupSummary {
        val token = UUID.randomUUID().toString()
        val iconRoot = File(context.filesDir, "launcher_backup_icons").apply { mkdirs() }
        val iconStage = File(iconRoot, ".stage-$token")
        val iconFinal = File(iconRoot, "backup-$token")
        val wallpaperSwaps = mutableListOf<WallpaperSwap>()
        var iconDirectoryInstalled = false
        var preferencesCommitted = false
        try {
            if (!iconStage.mkdirs()) fail("KabirUI could not prepare space for the restored images.")
            val importedModes = parsed.modes.mapIndexed { modeIndex, row ->
                val snapshot = JSONObject(row.snapshot.toString())
                val customizations = readCustomizations(snapshot, allowIconUris = false)
                val iconRows = row.icons
                iconRows.forEach { (customIndex, assetName) ->
                    val assetFile = parsed.assets[assetName] ?: fail("A custom icon image is missing from this backup.")
                    val finalImage = File(iconStage, "m${modeIndex}_i${customIndex}.bin")
                    copyLimited(assetFile, finalImage, MAX_ICON_BYTES)
                    validateImage(finalImage, requireWebp = false)
                    customizations[customIndex].put("iconUri", Uri.fromFile(File(iconFinal, finalImage.name)).toString())
                }
                snapshot.put("app_customizations", encodeCustomizations(customizations))
                LegacyAssistantRemoval.sanitizeSnapshot(snapshot)
                stripAppWidgetRows(snapshot)
                HomeMode(row.id, row.name, snapshot.toString())
            }
            val retainedIconPaths = importedModes.flatMap { mode ->
                runCatching {
                    val rows = JSONArray(JSONObject(mode.snapshot).optString("app_customizations", "[]"))
                    (0 until rows.length()).mapNotNull { index ->
                        rows.optJSONObject(index)?.optString("iconUri")?.takeIf { it.isNotBlank() }?.let { Uri.parse(it).path }
                    }
                }.getOrDefault(emptyList())
            }.toSet()
            iconStage.listFiles().orEmpty()
                .filter { staged -> File(iconFinal, staged.name).absolutePath !in retainedIconPaths }
                .forEach { staged -> if (staged.exists() && !staged.delete()) fail("KabirUI could not clean an unused restored icon.") }
            if (parsed.widgetPlacementsSkipped > MAX_WIDGET_ROWS) fail("This backup contains too many app widget placements.")

            importedModes.forEachIndexed { index, mode ->
                val target = HomeModeRepository.modeWallpaperFile(context, mode.id)
                val assetName = parsed.modes[index].wallpaperAsset
                val temporary = if (assetName == null) null else {
                    val sourceFile = parsed.assets[assetName] ?: fail("A saved wallpaper is missing from this backup.")
                    val temp = File(target.parentFile, "${target.name}.import-$token")
                    copyLimited(sourceFile, temp, MAX_WALLPAPER_BYTES)
                    validateImage(temp, requireWebp = true)
                    temp
                }
                wallpaperSwaps += WallpaperSwap(target, temporary, File(target.parentFile, "${target.name}.old-$token"))

                val sourceTarget = PersonalWallpaper.sourceFile(context, mode.id)
                val sourceAssetName = parsed.modes[index].sourceWallpaperAsset
                val sourceTemporary = if (sourceAssetName == null) null else {
                    val sourceFile = parsed.assets[sourceAssetName] ?: fail("An original wallpaper photo is missing from this backup.")
                    val temp = File(sourceTarget.parentFile, "${sourceTarget.name}.import-$token")
                    copyLimited(sourceFile, temp, MAX_WALLPAPER_BYTES)
                    validateImage(temp, requireWebp = true)
                    temp
                }
                wallpaperSwaps += WallpaperSwap(sourceTarget, sourceTemporary, File(sourceTarget.parentFile, "${sourceTarget.name}.old-$token"))
            }

            if (iconStage.listFiles().orEmpty().isNotEmpty()) {
                if (!iconStage.renameTo(iconFinal)) fail("KabirUI could not install the restored custom images.")
                iconDirectoryInstalled = true
            } else iconStage.deleteRecursively()

            installWallpaperFiles(wallpaperSwaps)
            val editor = prefs.edit()
            HomeModeRepository.MODE_KEYS.forEach(editor::remove)
            sharedTypes.keys.forEach(editor::remove)
            editor.putString(HomeModeRepository.KEY_MODES, HomeModeRules.encodeModes(importedModes))
                .putString(HomeModeRepository.KEY_ACTIVE, parsed.activeModeId)
                .putString(HomeModeRepository.KEY_SCHEDULES, HomeModeRules.encodeSchedules(parsed.schedules))
                .remove(HomeModeRepository.KEY_PENDING_MODE)
                .remove(AutomationRules.PENDING_AUTOMATION_MODE_KEY)
                .remove(AutomationRules.APP_OPEN_AFTER_RETURN_KEY)
                .putLong(HomeModeRepository.KEY_LAST_SCHEDULE_AT, System.currentTimeMillis())
                .putBoolean("initialized_v2", true)
            importedModes.first { it.id == parsed.activeModeId }.let { mode ->
                val snapshot = JSONObject(mode.snapshot)
                HomeModeRepository.MODE_KEYS.forEach { key ->
                    if (snapshot.has(key) && !snapshot.isNull(key)) putSnapshotValue(editor, key, snapshot.get(key))
                }
            }
            parsed.sharedSettings.forEach { (key, value) -> putPreferenceValue(editor, key, value) }
            val drawerConfig = (parsed.sharedSettings[AppDrawerStore.PREF_KEY] as? String)
                ?.let(AppDrawerStore::decode)
                ?.copy(protectHiddenApps = false)
                ?: AppDrawerConfig()
            editor.putString(AppDrawerStore.PREF_KEY, AppDrawerStore.encode(drawerConfig))
            if (!editor.commit()) fail("KabirUI couldn’t save the restored settings. Your existing launcher setup is still in place.")
            preferencesCommitted = true
            NativeSettingsMigration.apply(context)
            LegacyAssistantRemoval.cleanupLauncherState(context)
            PocketWidgetLibrary.restore(context,parsed.sharedSettings[PocketWidgetLibrary.BACKUP_KEY] as? String)
            prefs.edit().remove(PocketWidgetLibrary.BACKUP_KEY).apply()
            wallpaperSwaps.forEach { it.backup.delete() }
            return LauncherBackupSummary(importedModes.size, parsed.widgetPlacementsSkipped)
        } catch (error: Exception) {
            if (!preferencesCommitted) rollbackWallpaperFiles(wallpaperSwaps)
            if (!preferencesCommitted && iconDirectoryInstalled) iconFinal.deleteRecursively()
            throw if (error is IOException) error else IOException(error.message ?: "This backup could not be restored.", error)
        } finally {
            iconStage.deleteRecursively()
            wallpaperSwaps.forEach { it.temporary?.delete() }
            parsed.stageDirectory.deleteRecursively()
        }
    }

    fun cleanupUnusedBackupIconDirectories(context: Context, usedUris: Set<String>) {
        val root = File(context.filesDir, "launcher_backup_icons")
        root.listFiles()?.filter { it.isDirectory && it.name.startsWith("backup-") }?.forEach { directory ->
            val used = usedUris.any { raw ->
                runCatching { File(Uri.parse(raw).path.orEmpty()).canonicalPath.startsWith(directory.canonicalPath + File.separator) }.getOrDefault(false)
            }
            if (!used) directory.deleteRecursively()
        }
    }

    internal data class ModeRow(
        val id: String,
        val name: String,
        val snapshot: JSONObject,
        val icons: Map<Int, String>,
        val wallpaperAsset: String?,
        val sourceWallpaperAsset: String? = null
    )

    internal data class ParsedBackup(
        val stageDirectory: File,
        val assets: Map<String, File>,
        val modes: List<ModeRow>,
        val activeModeId: String,
        val schedules: List<ModeSchedule>,
        val sharedSettings: Map<String, Any>,
        val widgetPlacementsSkipped: Int
    )

    private data class WallpaperSwap(val target: File, val temporary: File?, val backup: File, var backedUp: Boolean = false, var installed: Boolean = false)
    private class ByteCounter(var value: Long = 0L)

    internal fun readAndValidate(context: Context, source: Uri): ParsedBackup {
        val stage = File(context.cacheDir, "launcher-backup-${UUID.randomUUID()}").apply { mkdirs() }
        val files = linkedMapOf<String, File>()
        val seen = mutableSetOf<String>()
        var totalBytes = 0L
        var entryCount = 0
        try {
            val input = context.contentResolver.openInputStream(source) ?: fail("The selected backup file could not be opened.")
            input.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES || entry.isDirectory || !seen.add(entry.name)) fail("This backup has an unsupported or repeated ZIP entry.")
                        val maxBytes = when {
                            entry.name == MANIFEST -> MAX_MANIFEST_BYTES
                            SAFE_WALLPAPER_PATH.matches(entry.name) -> MAX_WALLPAPER_BYTES
                            SAFE_WALLPAPER_SOURCE_PATH.matches(entry.name) -> MAX_WALLPAPER_BYTES
                            SAFE_ICON_PATH.matches(entry.name) -> MAX_ICON_BYTES
                            else -> fail("This file is not a supported KabirUI backup.")
                        }
                        val file = File(stage, "entry-${files.size}")
                        val written = FileOutputStream(file).use { output -> copyLimited(zip, output, maxBytes, MAX_TOTAL_BYTES - totalBytes) }
                        totalBytes += written
                        files[entry.name] = file
                        zip.closeEntry()
                    }
                }
            }
            val manifestFile = files[MANIFEST] ?: fail("This ZIP does not contain a KabirUI backup manifest.")
            val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
            val rootKeys = setOf("format", "version", "packageName", "createdAtMillis", "activeModeId", "modes", "schedules", "sharedSettings", "appWidgetPlacementsSkipped")
            if (manifest.keys().asSequence().toSet() != rootKeys) fail("This backup has an incomplete or unsupported manifest.")
            if (manifest.optString("format") != FORMAT) fail("This KabirUI backup version is not supported by this app.")
            val backupVersion = exactInt(manifest, "version", 1..VERSION)
            val createdAt = manifest.opt("createdAtMillis")
            if (createdAt !is Number || !createdAt.toDouble().isFinite() || createdAt.toLong() < 0) fail("This backup has an invalid creation time.")
            if (manifest.optString("packageName") != context.packageName) fail("This backup belongs to a different app.")
            val modesJson = manifest.optJSONArray("modes") ?: fail("This backup has no home modes.")
            if (modesJson.length() !in 1..MAX_MODES) fail("This backup has an invalid number of home modes.")
            val parsedModes = (0 until modesJson.length()).map { index ->
                val row = modesJson.optJSONObject(index) ?: fail("A home mode in this backup is invalid.")
                val legacyModeKeys = setOf("id", "name", "snapshot", "icons", "wallpaperAsset")
                val currentModeKeys = legacyModeKeys + "sourceWallpaperAsset"
                val expectedModeKeys = if (backupVersion >= 4) currentModeKeys else legacyModeKeys
                if (row.keys().asSequence().toSet() != expectedModeKeys) fail("A home mode in this backup is incomplete.")
                val id = row.optString("id")
                val name = row.optString("name").trim()
                if (!SAFE_ID.matches(id) || name.isBlank() || name.length > 24) fail("A home mode name or ID in this backup is invalid.")
                val snapshot = row.optJSONObject("snapshot") ?: fail("The saved layout for $name is invalid.")
                validateSnapshot(snapshot, allowIconUris = false)
                val customizations = readCustomizations(snapshot, allowIconUris = false)
                val iconArray = row.optJSONArray("icons") ?: fail("The custom images for $name are invalid.")
                if (iconArray.length() > MAX_CUSTOMIZATIONS) fail("A home mode contains too many custom icons.")
                val iconMap = linkedMapOf<Int, String>()
                for (iconIndex in 0 until iconArray.length()) {
                    val icon = iconArray.optJSONObject(iconIndex) ?: fail("A custom icon entry is invalid.")
                    if (icon.keys().asSequence().toSet() != setOf("index", "asset")) fail("A custom icon entry is incomplete.")
                    val customIndex = exactInt(icon, "index", 0..(MAX_CUSTOMIZATIONS - 1))
                    val assetName = icon.optString("asset")
                    val match = SAFE_ICON_PATH.matchEntire(assetName) ?: fail("A custom icon asset path is invalid.")
                    if (match.groupValues[1].toInt() != index || match.groupValues[2].toInt() != customIndex || customIndex !in customizations.indices) fail("A custom icon points to the wrong app.")
                    if (customIndex in iconMap) fail("A custom icon is repeated.")
                    iconMap[customIndex] = assetName
                }
                if (customizations.indices.any { customizations[it].optString("iconUri").isNotBlank() && it !in iconMap }) fail("A custom image reference is missing from this backup.")
                val wallpaperValue = row.opt("wallpaperAsset")
                val wallpaperAsset = if (wallpaperValue == JSONObject.NULL) null else wallpaperValue as? String ?: fail("A wallpaper entry is invalid.")
                if (wallpaperAsset != null) {
                    val match = SAFE_WALLPAPER_PATH.matchEntire(wallpaperAsset) ?: fail("A wallpaper asset path is invalid.")
                    if (match.groupValues[1].toInt() != index) fail("A wallpaper points to the wrong home mode.")
                    if (snapshot.optInt("wallpaper_style", 0) == 0) fail("A wallpaper file is attached to a mode with no downloaded wallpaper.")
                } else if (snapshot.optInt("wallpaper_style", 0) > 0 || snapshot.optInt("wallpaper_style", 0) == PersonalWallpaper.STYLE) {
                    fail("The selected wallpaper for $name is missing from this backup.")
                }
                val sourceWallpaperValue = row.opt("sourceWallpaperAsset")
                val sourceWallpaperAsset = if (sourceWallpaperValue == null || sourceWallpaperValue == JSONObject.NULL) null
                    else sourceWallpaperValue as? String ?: fail("An original wallpaper photo entry is invalid.")
                if (sourceWallpaperAsset != null) {
                    val match = SAFE_WALLPAPER_SOURCE_PATH.matchEntire(sourceWallpaperAsset) ?: fail("An original wallpaper photo path is invalid.")
                    if (match.groupValues[1].toInt() != index) fail("An original wallpaper photo points to the wrong home mode.")
                }
                ModeRow(id, name, JSONObject(snapshot.toString()), iconMap, wallpaperAsset, sourceWallpaperAsset)
            }
            validateModeList(parsedModes.map { HomeMode(it.id, it.name, it.snapshot.toString()) }, manifest.optString("activeModeId"))
            if (parsedModes.any { it.snapshot.optBoolean(PRIVATE_MODE_KEY) }) {
                fail("This older backup contains private modes and cannot be restored without exposing their layouts.")
            }
            val requestedActive = manifest.optString("activeModeId")
            val active = parsedModes.firstOrNull { it.id == requestedActive && !it.snapshot.optBoolean(PRIVATE_MODE_KEY) }?.id
                ?: parsedModes.firstOrNull { !it.snapshot.optBoolean(PRIVATE_MODE_KEY) }?.id
                ?: fail("A backup needs a public home mode.")
            val scheduleRows = manifest.optJSONArray("schedules") ?: fail("The home mode schedules in this backup are invalid.")
            val parsedSchedules = parseSchedules(scheduleRows, parsedModes.map { it.id }.toSet())
            val shared = parseSharedSettings(manifest.optJSONObject("sharedSettings") ?: fail("The shared settings in this backup are invalid."))
            val automationRaw = shared[AutomationRules.PREF_KEY] as? String
            val modeIds = parsedModes.map { it.id }.toSet()
            if (automationRaw != null && AutomationRules.decode(automationRaw).any { it.modeId !in modeIds }) fail("An automation routine in this backup refers to a missing home mode.")
            val widgetCount = exactInt(manifest, "appWidgetPlacementsSkipped", 0..MAX_WIDGET_ROWS)
            val referenced = mutableSetOf(MANIFEST)
            parsedModes.forEach { mode ->
                referenced += mode.icons.values
                mode.wallpaperAsset?.let(referenced::add)
                mode.sourceWallpaperAsset?.let(referenced::add)
            }
            if (referenced != files.keys) fail("This backup contains missing or unexpected files.")
            parsedModes.forEachIndexed { index, mode ->
                mode.wallpaperAsset?.let { asset -> validateImage(files[asset] ?: fail("A saved wallpaper is missing."), requireWebp = true) }
                mode.sourceWallpaperAsset?.let { asset -> validateImage(files[asset] ?: fail("An original wallpaper photo is missing."), requireWebp = true) }
                mode.icons.forEach { (customIndex, asset) ->
                    if (customIndex !in 0 until MAX_CUSTOMIZATIONS) fail("A custom icon index is invalid.")
                    validateImage(files[asset] ?: fail("A custom icon image is missing."), requireWebp = false)
                    if (!asset.startsWith("assets/icons/m${index}_i")) fail("A custom icon belongs to the wrong home mode.")
                }
            }
            val rowsWidgets = parsedModes.sumOf { countWidgetRows(it.snapshot) }
            if (widgetCount + rowsWidgets > MAX_WIDGET_ROWS) fail("This backup contains too many app widget placements.")
            return ParsedBackup(stage, files.filterKeys { it != MANIFEST }, parsedModes, active, parsedSchedules, shared, widgetCount + rowsWidgets)
        } catch (error: Exception) {
            stage.deleteRecursively()
            throw if (error is IOException) error else IOException(error.message ?: "This backup could not be read.", error)
        }
    }

    private fun validateModeList(modes: List<HomeMode>, activeId: String) {
        if (modes.isEmpty() || modes.size > MAX_MODES) fail("A backup must contain between one and eight home modes.")
        if (modes.map { it.id }.toSet().size != modes.size) fail("This backup repeats a home mode.")
        if (modes.map { it.name.trim().lowercase() }.toSet().size != modes.size) fail("This backup repeats a home mode name.")
        modes.forEach { mode ->
            if (!SAFE_ID.matches(mode.id) || mode.name.isBlank() || mode.name.length > 24) fail("A home mode name or ID is invalid.")
            if (mode.snapshot.length > MAX_MANIFEST_BYTES) fail("A saved home mode is too large.")
        }
        if (modes.none { it.id == activeId }) fail("The active home mode is missing from this backup.")
    }

    private fun parseSchedules(rows: JSONArray, modeIds: Set<String>): List<ModeSchedule> {
        if (rows.length() > MAX_SCHEDULES) fail("This backup contains too many schedules.")
        val schedules = mutableListOf<ModeSchedule>()
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: fail("A schedule entry is invalid.")
            if (row.keys().asSequence().toSet() != setOf("id", "modeId", "days", "minute", "enabled")) fail("A schedule entry is incomplete.")
            val id = row.optString("id")
            val modeId = row.optString("modeId")
            if (!SAFE_ID.matches(id) || modeId !in modeIds || schedules.any { it.id == id }) fail("A schedule refers to an invalid home mode.")
            val daysJson = row.optJSONArray("days") ?: fail("A schedule has invalid days.")
            val days = (0 until daysJson.length()).map { indexInDays ->
                val number = daysJson.opt(indexInDays)
                if (number !is Number || number.toInt().toDouble() != number.toDouble() || number.toInt() !in Calendar.SUNDAY..Calendar.SATURDAY) fail("A schedule has an invalid weekday.")
                number.toInt()
            }.toSet()
            val minute = exactInt(row, "minute", 0..1439)
            val enabledValue = row.opt("enabled")
            if (enabledValue !is Boolean) fail("A schedule has an invalid enabled setting.")
            val schedule = ModeSchedule(id, modeId, days, minute, enabledValue)
            val issue = HomeModeRules.scheduleError(schedule, schedules, modeIds)
            if (issue != null) fail("This backup has conflicting home mode schedules.")
            schedules += schedule
        }
        return schedules
    }

    private fun parseSharedSettings(raw: JSONObject): Map<String, Any> {
        if (raw.keys().asSequence().any { it !in sharedTypes && it !in discardedSharedSettings }) fail("This backup contains an unsupported setting.")
        val parsed = linkedMapOf<String, Any>()
        raw.keys().forEach { key ->
            if (key in discardedSharedSettings) return@forEach
            val row = raw.optJSONObject(key) ?: fail("A saved setting is invalid.")
            if (row.keys().asSequence().toSet() != setOf("type", "value") || row.optString("type") != sharedTypes[key]) fail("A saved setting has the wrong type.")
            val value = row.opt("value")
            val parsedValue: Any = when (sharedTypes[key]) {
                "boolean" -> value as? Boolean ?: fail("A saved setting has the wrong type.")
                "int" -> {
                    if (value !is Number || value.toDouble() != value.toInt().toDouble()) fail("A saved setting has the wrong type.")
                    value.toInt()
                }
                "float" -> {
                    if (value !is Number || !value.toDouble().isFinite()) fail("A saved setting has the wrong type.")
                    value.toFloat()
                }
                "string" -> value as? String ?: fail("A saved setting has the wrong type.")
                else -> fail("A saved setting type is unsupported.")
            }
            val compatibleValue = when {
                key == "double_tap_action" && parsedValue == "lock" -> configuredDoubleTapAction("lock")
                key == KabirUiFeatureModules.PREF_KEY -> KabirUiFeatureModules.encode(KabirUiFeatureModules.decode(parsedValue as String))
                else -> parsedValue
            }
            validateSharedValue(key, compatibleValue)
            parsed[key] = compatibleValue
        }
        return parsed
    }

    private fun validateSharedValue(key: String, value: Any) {
        when (key) {
            "hidden_v2" -> {
                val array = runCatching { JSONArray(value as String) }.getOrElse { fail("The hidden app list is invalid.") }
                if (array.length() > 4096 || (0 until array.length()).any { array.opt(it) !is String }) fail("The hidden app list is invalid.")
            }
            PocketWidgetLibrary.BACKUP_KEY -> runCatching{PocketWidgetLibrary.parse(value as String)}.getOrElse{fail("The widget library in this backup is invalid.")}
            AutomationRules.PREF_KEY -> {
                val raw = value as String
                val rows = runCatching { JSONArray(raw) }.getOrElse { fail("The automation routines in this backup are invalid.") }
                if (rows.length() > 50 || AutomationRules.decode(raw).size != rows.length()) fail("The automation routines in this backup are invalid.")
            }
            "wallpaper_favorites" -> if (!WallpaperFavorites.isValidTransfer(value as String)) fail("The saved wallpaper favorites are invalid.")
            AppDrawerStore.PREF_KEY -> if (!AppDrawerStore.isValidTransferConfig(value as String)) fail("The app drawer settings in this backup are invalid.")
            "recent_app_count" -> if ((value as Int) !in 1..5) fail("The recent apps setting is invalid.")
            "power" -> if ((value as Int) !in 1..1000) fail("The performance setting is invalid.")
            "accessibility_text_scale" -> if ((value as Float).let { !it.isFinite() || it !in .85f..1.35f }) fail("The text size setting is invalid.")
            "double_tap_action" -> if ((value as String) !in homeGestureActions) fail("A gesture setting is invalid.")
            "swipe_down_action" -> if ((value as String) !in setOf("search", "drawer")) fail("A gesture setting is invalid.")
            "swipe_up_action" -> if ((value as String) !in homeSwipeActions) fail("A gesture setting is invalid.")
            KabirUiFeatureModules.PREF_KEY -> {
                val decoded = KabirUiFeatureModules.decode(value as String)
                if (decoded.any { it !in KabirUiFeatureModules.ids }) fail("The KabirUI feature list in this backup is invalid.")
            }
        }
    }

    private fun validateSnapshot(snapshot: JSONObject, allowIconUris: Boolean) {
        snapshot.remove("home_layers_v1")
        if (snapshot.keys().asSequence().any { it !in HomeModeRepository.MODE_KEYS }) fail("A home mode contains an unsupported saved setting.")
        snapshot.keys().forEach { key ->
            val value = snapshot.opt(key)
            if (value == JSONObject.NULL) fail("A saved home mode setting is invalid.")
            when (key) {
                "dynamic_theme", "labels", "round", "free_placement_enabled", "locked", PRIVATE_MODE_KEY -> if (value !is Boolean) fail("A saved home mode setting has the wrong type.")
                "wallpaper_style", "wallpaper_resolution", "universal_font", "palette", "columns", "rows", "home_page_count", "dock_slots" -> if (value !is Number || value.toDouble() != value.toInt().toDouble()) fail("A saved home mode setting has the wrong type.")
                else -> if (value !is String || value.length > 2 * 1024 * 1024) fail("A saved home mode setting has the wrong type.")
            }
        }
        val wallpaperStyle = snapshot.optInt("wallpaper_style", 0)
        if (wallpaperStyle !in PersonalWallpaper.STYLE..1024) fail("A wallpaper setting is invalid.")
        val resolution = snapshot.optInt("wallpaper_resolution", 1)
        if (resolution !in 0..8) fail("A wallpaper resolution setting is invalid.")
        if (snapshot.has("wallpaper_studio")) {
            val studio = runCatching { JSONObject(snapshot.getString("wallpaper_studio")) }
                .getOrElse { fail("A saved wallpaper studio setting is invalid.") }
            if (studio.optDouble("zoom", 1.0) !in 1.0..2.5 ||
                studio.optDouble("pan_x", 0.0) !in -1.0..1.0 ||
                studio.optDouble("pan_y", 0.0) !in -1.0..1.0 ||
                studio.optDouble("dim", 0.0) !in 0.0..0.55 ||
                studio.optString("tone", "natural") !in WallpaperStudioSettings.TONES
            ) fail("A saved wallpaper studio setting is outside its supported range.")
        }
        if (snapshot.has("universal_font") && snapshot.optInt("universal_font") !in 0..kabirFontNames.lastIndex) fail("A font setting is invalid.")
        if (snapshot.has("palette") && snapshot.optInt("palette") !in 0..3) fail("A color setting is invalid.")
        if (snapshot.has("columns") && snapshot.optInt("columns") !in 3..6) fail("A grid setting is invalid.")
        if (snapshot.has("rows") && snapshot.optInt("rows") !in 4..8) fail("A grid setting is invalid.")
        listOf("icon_config", "badge_config", "clock_config", "weather_place", "manual_weather_place").forEach { key ->
            if (snapshot.has(key) && !snapshot.isNull(key)) {
                val json = runCatching { JSONObject(snapshot.getString(key)) }.getOrElse { fail("A saved $key setting is invalid.") }
                if (json.length() > 128) fail("A saved $key setting is too large.")
            }
        }
        if (snapshot.has("weather_source") && snapshot.optString("weather_source").length > 32) fail("A weather setting is invalid.")
        if (snapshot.has("icon_pack") && snapshot.optString("icon_pack").length > 1024) fail("An icon pack setting is too large.")
        val customizations = readCustomizations(snapshot, allowIconUris)
        if (customizations.size > MAX_CUSTOMIZATIONS) fail("A home mode contains too many app customizations.")
        validateWorkspace(snapshot)
        val dock = parseArrayString(snapshot.optString("dock_v2", "[]"), "The dock layout is invalid.", 64)
        if (dock.any { it.length > 512 }) fail("A dock app reference is invalid.")
    }

    internal fun validateWorkspace(snapshot: JSONObject) {
        val raw = snapshot.optString("workspace_v2", "[]")
        val rows = runCatching { JSONArray(raw) }.getOrElse { fail("The saved home layout is invalid.") }
        if (rows.length() > MAX_WORKSPACE_ITEMS) fail("This home mode has too many home screen items.")
        val ids = mutableSetOf<String>()
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: fail("A home screen item is invalid.")
            val id = item.optString("id")
            val kind = item.optString("kind")
            if (id.isBlank() || id.length > 128 || !ids.add(id)) fail("A home screen item ID is invalid.")
            if (kind !in KabirUiFeatureModules.retiredWidgetKinds + setOf("search_bar", "quick_apps", "app", "app_shortcut", "folder", "clock", "battery", "weather", "music", "timer", "countdown", "quick_note", "changelog", "widget", "import_widget")) fail("A home screen item type is not supported.")
            if (kind == "widget") continue
            if (item.optString("key").length > 512 || item.optString("title").length > 120 || item.optString("settingsJson").length > 64 * 1024) fail("A home screen item is too large.")
            if (kind == "app_shortcut" && (item.optString("key").isBlank() || item.optString("settingsJson").isBlank() || item.optString("title").isBlank())) fail("A saved app shortcut is incomplete.")
            optionalInt(item, "page", 0, 0..7)
            optionalInt(item, "x", 0, 0..128)
            optionalInt(item, "y", 0, 0..128)
            optionalInt(item, "w", 1, 1..8)
            optionalInt(item, "h", 1, 1..8)
            optionalInt(item, "style", 0, 0..WidgetStyleCatalog.savedStyleLimit(kind))
            val freeX = if (item.has("freeX")) item.opt("freeX") else -1.0
            val freeY = if (item.has("freeY")) item.opt("freeY") else -1.0
            if (freeX !is Number || freeY !is Number || !freeX.toDouble().isFinite() || !freeY.toDouble().isFinite() || freeX.toDouble() !in -1.0..1.0 || freeY.toDouble() !in -1.0..1.0) fail("A free placement position is invalid.")
            val children = item.optJSONArray("children") ?: JSONArray()
            if (item.has("children") && item.opt("children") !is JSONArray) fail("A folder contains invalid app entries.")
            if (children.length() > 36 || (0 until children.length()).any { children.opt(it) !is String }) fail("A folder contains invalid app entries.")
        }
    }

    private fun readCustomizations(snapshot: JSONObject, allowIconUris: Boolean): MutableList<JSONObject> {
        val rows = runCatching { JSONArray(snapshot.optString("app_customizations", "[]")) }.getOrElse { fail("The app icon settings are invalid.") }
        if (rows.length() > MAX_CUSTOMIZATIONS) fail("A home mode contains too many app customizations.")
        val keys = mutableSetOf<String>()
        return (0 until rows.length()).map { index ->
            val row = rows.optJSONObject(index) ?: fail("An app customization is invalid.")
            listOf("key", "label", "iconUri").forEach { field -> if (row.has(field) && row.opt(field) !is String) fail("An app customization contains invalid text.") }
            val key = row.optString("key")
            if (key.isBlank() || key.length > 512 || !keys.add(key)) fail("An app customization key is invalid.")
            if (row.optString("label").length > 100) fail("A custom app name is too long.")
            val uri = row.optString("iconUri")
            if (!allowIconUris && uri.isNotBlank()) fail("A custom icon reference was not bundled with this backup.")
            if (row.has("showLabel") && row.opt("showLabel") !is Boolean) fail("An app label setting is invalid.")
            val shape = if (row.has("shape")) exactInt(row, "shape", -1..5) else -1
            val scaleValue = if (row.has("scale")) row.opt("scale") else 1.0
            if (scaleValue !is Number || !scaleValue.toDouble().isFinite() || scaleValue.toDouble() !in .75..1.25 || shape !in -1..5) fail("An app icon setting is invalid.")
            JSONObject(row.toString())
        }.toMutableList()
    }

    private fun encodeCustomizations(customizations: List<JSONObject>): String = JSONArray().apply {
        customizations.forEach { put(it) }
    }.toString()

    /** Strip device-owned Android AppWidget placements and retired launcher destinations. */
    private fun stripAppWidgetRows(snapshot: JSONObject): Int {
        val raw = snapshot.optString("workspace_v2", "[]")
        val rows = runCatching { JSONArray(raw) }.getOrElse { fail("The saved home layout is invalid.") }
        val clean = JSONArray()
        var skipped = 0
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: fail("A home screen item is invalid.")
            if (row.optString("kind") == "widget") skipped++ else clean.put(row)
        }
        snapshot.put("workspace_v2", clean.toString())
        NativeSettingsMigration.cleanSnapshot(snapshot)
        return skipped
    }

    private fun countWidgetRows(snapshot: JSONObject): Int = runCatching {
        val rows = JSONArray(snapshot.optString("workspace_v2", "[]"))
        (0 until rows.length()).count { rows.optJSONObject(it)?.optString("kind") == "widget" }
    }.getOrDefault(0)

    private fun parseSnapshot(raw: String): JSONObject = runCatching { JSONObject(raw) }.getOrElse { fail("A saved home mode could not be read.") }

    private fun schedulesToJson(schedules: List<ModeSchedule>): JSONArray = JSONArray(HomeModeRules.encodeSchedules(schedules))

    private fun encodeSharedSettings(prefs: SharedPreferences): JSONObject = JSONObject().apply {
        sharedTypes.forEach { (key, expectedType) ->
            if (key == AppDrawerStore.PREF_KEY) return@forEach
            val savedValue = prefs.all[key] ?: return@forEach
            val value = if (key == "double_tap_action" && savedValue == "lock") configuredDoubleTapAction("lock") else savedValue
            val type = when (value) { is String -> "string"; is Boolean -> "boolean"; is Int -> "int"; is Float -> "float"; else -> fail("A saved setting cannot be included in a backup.") }
            if (type != expectedType) fail("A saved setting has an unsupported type.")
            validateSharedValue(key, value)
            put(key, JSONObject().put("type", type).put("value", value))
        }
        val drawerConfig = AppDrawerStore.decode(prefs.getString(AppDrawerStore.PREF_KEY, null))
        put(AppDrawerStore.PREF_KEY, JSONObject().put("type", "string").put("value", AppDrawerStore.encodeForTransfer(drawerConfig)))
    }

    private fun exactInt(row: JSONObject, key: String, range: IntRange): Int {
        val value = row.opt(key)
        if (value !is Number || !value.toDouble().isFinite() || value.toDouble() != value.toInt().toDouble() || value.toInt() !in range) fail("A saved $key value is invalid.")
        return value.toInt()
    }

    private fun optionalInt(row: JSONObject, key: String, default: Int, range: IntRange): Int {
        if (!row.has(key)) return default
        return exactInt(row, key, range)
    }

    private fun parseArrayString(raw: String, error: String, max: Int): List<String> {
        val array = runCatching { JSONArray(raw) }.getOrElse { fail(error) }
        if (array.length() > max || (0 until array.length()).any { array.opt(it) !is String }) fail(error)
        return (0 until array.length()).map { array.getString(it) }
    }

    private fun openIcon(context: Context, raw: String) = try {
        val uri = Uri.parse(raw)
        when (uri.scheme) {
            "content", "file" -> context.contentResolver.openInputStream(uri) ?: fail("A custom app image can no longer be read. Open that home mode and choose the image again before creating a backup.")
            else -> fail("A custom app image uses an unsupported location.")
        }
    } catch (error: Exception) {
        if (error is IOException) throw error
        throw IOException("A custom app image can no longer be read. Open that home mode and choose the image again before creating a backup.", error)
    }

    private fun writeAsset(zip: ZipOutputStream, name: String, input: java.io.InputStream, maxBytes: Long, total: ByteCounter) {
        zip.putNextEntry(ZipEntry(name))
        total.value += copyLimited(input, zip, maxBytes, MAX_TOTAL_BYTES - total.value)
        zip.closeEntry()
    }

    private fun copyLimited(input: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long, totalLimit: Long = maxBytes): Long {
        val buffer = ByteArray(16 * 1024)
        var copied = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (copied + read > maxBytes || copied + read > totalLimit) fail("A backup image is larger than KabirUI allows.")
            output.write(buffer, 0, read)
            copied += read
        }
        return copied
    }

    private fun copyLimited(source: File, destination: File, maxBytes: Long) {
        destination.parentFile?.mkdirs()
        FileInputStream(source).use { input -> FileOutputStream(destination).use { output -> copyLimited(input, output, maxBytes) } }
    }

    private fun validateImage(file: File, requireWebp: Boolean) {
        if (!file.isFile || file.length() <= 12 || file.length() > MAX_WALLPAPER_BYTES) fail("A backup image is missing or too large.")
        if (requireWebp) {
            val header = ByteArray(12)
            FileInputStream(file).use { java.io.DataInputStream(it).readFully(header) }
            if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF" || String(header, 8, 4, Charsets.US_ASCII) != "WEBP") fail("A saved wallpaper image is not a valid WebP file.")
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        FileInputStream(file).use { BitmapFactory.decodeStream(it, null, bounds) }
        val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
        if (bounds.outWidth !in 1..16384 || bounds.outHeight !in 1..16384 || pixels > 120_000_000L) fail("A backup image has unsupported dimensions.")
        if (requireWebp && !bounds.outMimeType.orEmpty().contains("webp", ignoreCase = true)) fail("A saved wallpaper image is invalid.")
    }

    private fun installWallpaperFiles(swaps: List<WallpaperSwap>) {
        swaps.forEach { swap ->
            swap.target.parentFile?.mkdirs()
            if (swap.target.exists()) {
                if (!swap.target.renameTo(swap.backup)) fail("KabirUI could not protect the current wallpapers during restore.")
                swap.backedUp = true
            }
            if (swap.temporary != null) {
                if (!swap.temporary.renameTo(swap.target)) fail("KabirUI could not install a restored wallpaper.")
                swap.installed = true
            }
        }
    }

    private fun rollbackWallpaperFiles(swaps: List<WallpaperSwap>) {
        swaps.asReversed().forEach { swap ->
            if (swap.installed) swap.target.delete()
            if (swap.backedUp && swap.backup.exists()) swap.backup.renameTo(swap.target)
            swap.temporary?.delete()
        }
    }

    private fun putSnapshotValue(editor: SharedPreferences.Editor, key: String, value: Any) {
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Number -> editor.putInt(key, value.toInt())
            else -> fail("A home mode setting has an unsupported type.")
        }
    }

    private fun putPreferenceValue(editor: SharedPreferences.Editor, key: String, value: Any) {
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Float -> editor.putFloat(key, value)
            else -> fail("A saved setting has an unsupported type.")
        }
    }

    private fun fail(message: String): Nothing = throw IOException(message)
}
