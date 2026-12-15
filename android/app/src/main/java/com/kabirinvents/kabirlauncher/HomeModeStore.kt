package com.kabirinvents.kabirlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

internal data class HomeMode(val id: String, val name: String, val snapshot: String) {
    val isPrivate: Boolean by lazy {
        runCatching {
            val payload = JSONObject(snapshot)
            payload.has(PrivateModeCipher.SEALED) || payload.optBoolean(PRIVATE_MODE_KEY)
        }.getOrDefault(false)
    }
}

internal const val PRIVATE_MODE_KEY = "private_home_mode"

internal data class ModeSchedule(
    val id: String,
    val modeId: String,
    val daysOfWeek: Set<Int>,
    val minuteOfDay: Int,
    val enabled: Boolean = true
)

internal data class ScheduledModeSwitch(val schedule: ModeSchedule, val atMillis: Long)

/** Pure serialization and local-time schedule rules shared by the UI, alarm, and tests. */
internal object HomeModeRules {
    fun encodeModes(modes: List<HomeMode>): String = JSONArray().apply {
        modes.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("snapshot", it.snapshot)) }
    }.toString()

    fun decodeModes(raw: String?): List<HomeMode> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val row = array.optJSONObject(index) ?: return@mapNotNull null
            val id = row.optString("id").trim()
            val name = row.optString("name").trim()
            val snapshot = row.optString("snapshot", "{}")
            if (id.isBlank() || name.isBlank()) null else HomeMode(id, name, snapshot)
        }.distinctBy { it.id }.take(HomeModeRepository.MAX_MODES)
    }.getOrDefault(emptyList())

    fun encodeSchedules(schedules: List<ModeSchedule>): String = JSONArray().apply {
        schedules.forEach { schedule ->
            put(JSONObject()
                .put("id", schedule.id)
                .put("modeId", schedule.modeId)
                .put("days", JSONArray(schedule.daysOfWeek.sorted()))
                .put("minute", schedule.minuteOfDay)
                .put("enabled", schedule.enabled))
        }
    }.toString()

    fun decodeSchedules(raw: String?): List<ModeSchedule> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val row = array.optJSONObject(index) ?: return@mapNotNull null
            val daysArray = row.optJSONArray("days") ?: JSONArray()
            val days = (0 until daysArray.length()).map { daysArray.optInt(it) }.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
            val modeId = row.optString("modeId").trim()
            val minute = row.optInt("minute", -1)
            if (row.optString("id").isBlank() || modeId.isBlank() || days.isEmpty() || minute !in 0..1439) null
            else ModeSchedule(row.optString("id"), modeId, days, minute, row.optBoolean("enabled", true))
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    fun scheduleError(schedule: ModeSchedule, existing: List<ModeSchedule>, modeIds: Set<String>): String? = when {
        schedule.modeId !in modeIds -> "Choose a home mode for this schedule."
        schedule.daysOfWeek.isEmpty() -> "Choose at least one day."
        schedule.daysOfWeek.any { it !in Calendar.SUNDAY..Calendar.SATURDAY } -> "Choose valid days."
        schedule.minuteOfDay !in 0..1439 -> "Choose a valid time."
        existing.any { old ->
            old.enabled && schedule.enabled && old.id != schedule.id && old.minuteOfDay == schedule.minuteOfDay && old.daysOfWeek.intersect(schedule.daysOfWeek).isNotEmpty()
        } -> "Another mode is already scheduled for one of those days at that time."
        else -> null
    }

    fun nextOccurrence(
        schedules: List<ModeSchedule>,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ScheduledModeSwitch? {
        var next: ScheduledModeSwitch? = null
        schedules.filter { it.enabled }.forEach { schedule ->
            for (offset in 0..7) {
                val occurrence = occurrence(afterMillis, offset, schedule.minuteOfDay, timeZone)
                if (occurrence.get(Calendar.DAY_OF_WEEK) in schedule.daysOfWeek && occurrence.timeInMillis > afterMillis) {
                    if (next == null || occurrence.timeInMillis < next!!.atMillis) next = ScheduledModeSwitch(schedule, occurrence.timeInMillis)
                    break
                }
            }
        }
        return next
    }

    fun latestDueOccurrence(
        schedules: List<ModeSchedule>,
        nowMillis: Long,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ScheduledModeSwitch? {
        var latest: ScheduledModeSwitch? = null
        schedules.filter { it.enabled }.forEach { schedule ->
            for (offset in 0 downTo -7) {
                val occurrence = occurrence(nowMillis, offset, schedule.minuteOfDay, timeZone)
                val at = occurrence.timeInMillis
                if (occurrence.get(Calendar.DAY_OF_WEEK) in schedule.daysOfWeek && at > afterMillis && at <= nowMillis) {
                    if (latest == null || at > latest!!.atMillis) latest = ScheduledModeSwitch(schedule, at)
                    break
                }
            }
        }
        return latest
    }

    private fun occurrence(baseMillis: Long, offsetDays: Int, minuteOfDay: Int, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = baseMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, offsetDays)
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
}

/** Retain decoded public modes across Activity recreation. Private modes keep only their
 * encrypted record here; their plaintext working copy belongs to PrivateModeSession. */
private object HomeModeReadCache {
    private data class PublicSnapshot(val raw: String, val values: Map<String, Any>)
    private var rawModes: String? = null
    private var decodedModes: List<HomeMode> = emptyList()
    private val publicSnapshots = mutableMapOf<String, PublicSnapshot>()

    @Synchronized fun modes(raw: String?): List<HomeMode> {
        if (raw != rawModes) {
            decodedModes = HomeModeRules.decodeModes(raw)
            rawModes = raw
            val validPublic = decodedModes.filterNot { it.isPrivate }.associate { it.id to it.snapshot }
            publicSnapshots.entries.removeAll { (id, entry) -> validPublic[id] != entry.raw }
        }
        return decodedModes
    }

    @Synchronized fun forget(id: String) { publicSnapshots.remove(id) }

    @Synchronized fun publicSettings(mode: HomeMode, decode: () -> Map<String, Any>): Map<String, Any> {
        check(!mode.isPrivate)
        publicSnapshots[mode.id]?.takeIf { it.raw == mode.snapshot }?.let { return it.values }
        return decode().also { publicSnapshots[mode.id] = PublicSnapshot(mode.snapshot, it) }
    }
}

internal class HomeModeRepository(private val context: Context) {
    private val disk = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val prefs = PrivateModePreferences(disk)

    fun restorePublicModeAfterProcessRestart() {
        val active = activeMode() ?: return
        if (active.isPrivate && PrivateModeSession.modeId != active.id) {
            modes().firstOrNull { !it.isPrivate }?.let { activate(it.id) }
        }
    }

    private fun openSnapshot(mode: HomeMode): JSONObject =
        PrivateModeCipher.open(mode.id, JSONObject(mode.snapshot))

    private fun storedSnapshot(id: String, snapshot: JSONObject): String =
        if (snapshot.optBoolean(PRIVATE_MODE_KEY) && !snapshot.has(PrivateModeCipher.SEALED))
            PrivateModeCipher.seal(id, snapshot)
        else snapshot.toString()

    fun encryptLegacyPrivateModes() {
        val list = modes()
        val updated = runCatching {
            list.map { mode ->
                if (mode.isPrivate) mode.copy(snapshot = storedSnapshot(mode.id, JSONObject(mode.snapshot))) else mode
            }
        }.getOrElse { return }
        if (updated != list) prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(updated)).commit()
    }

    fun modes(): List<HomeMode> = HomeModeReadCache.modes(disk.getString(KEY_MODES, null))
    fun activeId(): String = prefs.getString(KEY_ACTIVE, null)?.takeIf { id -> modes().any { it.id == id } } ?: modes().firstOrNull()?.id.orEmpty()
    fun activeMode(): HomeMode? = modes().firstOrNull { it.id == activeId() }
    fun schedules(): List<ModeSchedule> = HomeModeRules.decodeSchedules(prefs.getString(KEY_SCHEDULES, null))
    fun pendingScheduledModeId(): String? = prefs.getString(KEY_PENDING_MODE, null)?.takeIf { id -> modes().any { it.id == id } }
    fun clearPendingSchedule() { prefs.edit().remove(KEY_PENDING_MODE).apply() }

    /** Move existing default font values from Google Sans to Geist Sans once, keeping other choices. */
    fun migrateGeistSansDefault() {
        if (prefs.getBoolean(KEY_GEIST_SANS_DEFAULT_MIGRATED, false)) return
        val current = modes()
        val updated = current.map { mode ->
            val snapshot = runCatching { JSONObject(mode.snapshot) }.getOrNull() ?: return@map mode
            if (!snapshot.has("universal_font") || snapshot.isNull("universal_font") || snapshot.optInt("universal_font") == 0) {
                mode.copy(snapshot = snapshot.put("universal_font", KABIR_DEFAULT_FONT_INDEX).toString())
            } else mode
        }
        val editor = prefs.edit()
            .putBoolean(KEY_GEIST_SANS_DEFAULT_MIGRATED, true)
            .also { if (!prefs.contains("universal_font") || prefs.getInt("universal_font", KABIR_DEFAULT_FONT_INDEX) == 0) it.putInt("universal_font", KABIR_DEFAULT_FONT_INDEX) }
            .also { if (updated != current) it.putString(KEY_MODES, HomeModeRules.encodeModes(updated)) }
        editor.commit()
    }

    /** One-time migration. Existing preference values remain the active state and are copied to Everyday first. */
    fun migrateLegacyState() {
        migrateLegacyAccentSnapshots()
        val current = modes()
        if (current.isNotEmpty()) {
            val active = current.firstOrNull { it.id == prefs.getString(KEY_ACTIVE, null) } ?: current.first()
            if (prefs.getString(KEY_ACTIVE, null) != active.id) prefs.edit().putString(KEY_ACTIVE, active.id).apply()
            prefs.edit().putBoolean(KEY_MIGRATED, true).apply()
            cacheWallpaperForSnapshot(active.id, active.snapshot)
            return
        }
        val snapshot = captureCurrentSettings()
        val mode = HomeMode(EVERYDAY_ID, "Everyday", snapshot.toString())
        cacheWallpaperForSnapshot(mode.id, mode.snapshot)
        // commit the profile and migration marker together so a restart cannot create an empty Everyday profile.
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(listOf(mode)))
            .putString(KEY_ACTIVE, mode.id).putBoolean(KEY_MIGRATED, true).commit()
    }

    private fun migrateLegacyAccentSnapshots() {
        if (prefs.getBoolean(KEY_MONOCHROME_THEME_MODES_MIGRATED, false)) return
        val current = modes()
        val migrated = current.map { mode ->
            val snapshot = runCatching { JSONObject(mode.snapshot) }.getOrNull() ?: return@map mode
            if (snapshot.optBoolean("dynamic_theme", false)) {
                snapshot.put("dynamic_theme", false)
                mode.copy(snapshot = snapshot.toString())
            } else mode
        }
        prefs.edit()
            .putBoolean(KEY_MONOCHROME_THEME_MODES_MIGRATED, true)
            .also { editor -> if (migrated != current) editor.putString(KEY_MODES, HomeModeRules.encodeModes(migrated)) }
            .commit()
    }

    fun saveActiveSnapshot() {
        val list = modes()
        val index = list.indexOfFirst { it.id == activeId() }
        if (index < 0) return
        val mode = list[index]
        val snapshot = captureCurrentSettings().apply { if (mode.isPrivate) put(PRIVATE_MODE_KEY, true) }
        val encoded = runCatching { storedSnapshot(mode.id, snapshot) }.getOrElse { return }
        val updated = mode.copy(snapshot = encoded)
        val next = list.toMutableList().apply { this[index] = updated }
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(next)).apply()
        cacheWallpaperForSnapshot(updated.id, snapshot.toString())
    }

    fun hasSeparateWallpaperFiles(id: String): Boolean {
        val style = if (id == activeId()) prefs.getInt("wallpaper_style", -1) else -1
        return style > 0 || style == PersonalWallpaper.STYLE ||
            modeWallpaperFile(context, id).isFile || PersonalWallpaper.sourceFile(context, id).isFile ||
            PersonalWallpaper.pendingFile(context, id).isFile
    }

    fun setModePrivate(id: String, enabled: Boolean, allowPrivate: Boolean = false): Boolean {
        val list = modes()
        val mode = list.firstOrNull { it.id == id } ?: return false
        if (!allowPrivate) return false
        if (enabled && !mode.isPrivate && list.none { it.id != id && !it.isPrivate }) return false
        val isActive = activeId() == id
        val decoded = runCatching {
            if (isActive) captureCurrentSettings() else openSnapshot(mode)
        }.getOrElse { return false }
        val wallpaperStyle = decoded.optInt("wallpaper_style", -1)
        val snapshot = runCatching {
            storedSnapshot(id, decoded.put(PRIVATE_MODE_KEY, enabled))
        }.getOrElse { return false }
        val prepared = if (isActive) {
            runCatching { prepareSnapshot(PrivateModeCipher.open(id, JSONObject(snapshot))) }.getOrElse { return false }
        } else null
        val migration = when {
            enabled && !mode.isPrivate -> runCatching {
                PrivateModeWallpapers.encryptPublicAssets(context, id, wallpaperStyle, isActive)
            }.getOrElse { return false }
            !enabled && mode.isPrivate -> runCatching {
                PrivateModeWallpapers.decryptToPublicAssets(context, id, wallpaperStyle, isActive)
            }.getOrElse { return false }
            else -> null
        }
        val editor = disk.edit().putString(KEY_MODES, HomeModeRules.encodeModes(
            list.map { if (it.id == id) mode.copy(snapshot = snapshot) else it }
        ))
        if (isActive && enabled) MODE_KEYS.forEach(editor::remove)
        if (!enabled && prepared != null) applyPreparedSnapshot(editor, prepared)
        if (enabled && prefs.getString(KEY_PENDING_MODE, null) == id) editor.remove(KEY_PENDING_MODE)
        if (!editor.commit()) {
            migration?.rollback()
            return false
        }
        migration?.commit()
        HomeModeReadCache.forget(id)
        if (prepared != null) {
            if (enabled) PrivateModeSession.start(id, prepared) else PrivateModeSession.end()
        }
        return true
    }

    fun activate(id: String, allowPrivate: Boolean = false): HomeMode? {
        val target = modes().firstOrNull { it.id == id } ?: return null
        if (target.isPrivate && !allowPrivate) return null
        val prepared = runCatching {
            if (target.isPrivate) prepareSnapshot(openSnapshot(target))
            else HomeModeReadCache.publicSettings(target) { prepareSnapshot(JSONObject(target.snapshot)) }
        }.getOrElse { return null }
        val editor = disk.edit()
        if (target.isPrivate) MODE_KEYS.forEach(editor::remove) else applyPreparedSnapshot(editor, prepared)
        if (!editor.putString(KEY_ACTIVE, target.id).remove(KEY_PENDING_MODE).commit()) return null
        if (target.isPrivate) PrivateModeSession.start(id, prepared) else PrivateModeSession.end()
        return target
    }

    fun create(name: String, appKeys: List<String> = emptyList()): HomeMode? {
        val clean = name.trim()
        val list = modes()
        if (clean.isBlank() || clean.length > 24 || list.size >= MAX_MODES || list.any { it.name.equals(clean, true) }) return null
        val appLayout = LauncherWorkspaceStore.forApps(appKeys)
        val snapshot = defaultSnapshot()
            .put(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, LauncherWorkspaceStore.encodeWorkspace(appLayout.items))
            .put(LauncherWorkspaceStore.DOCK_PREF_KEY, LauncherWorkspaceStore.encodeDock(appLayout.dock))
        val mode = HomeMode(UUID.randomUUID().toString(), clean, snapshot.toString())
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(list + mode)).apply()
        return mode
    }

    /** Create an independent mode from a saved home, omitting Android-owned widget IDs. */
    fun createClone(name: String, sourceId: String): HomeMode? {
        val clean = name.trim()
        val list = modes()
        if (clean.isBlank() || clean.length > 24 || list.size >= MAX_MODES || list.any { it.name.equals(clean, true) }) return null
        val source = list.firstOrNull { it.id == sourceId } ?: return null
        if (source.isPrivate) return null
        val snapshot = runCatching { JSONObject(source.snapshot) }.getOrElse { defaultSnapshot() }
        val clonedSnapshot = JSONObject(snapshot.toString())
        clonedSnapshot.put(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, copyWorkspaceWithoutAndroidWidgets(snapshot))
        clonedSnapshot.remove("home_layers_v1")
        clonedSnapshot.remove(PRIVATE_MODE_KEY)

        var mode = HomeMode(UUID.randomUUID().toString(), clean, clonedSnapshot.toString())
        val wallpaperStyle = clonedSnapshot.optInt("wallpaper_style", -1)
        val wallpaperCopied = copyWallpaperFiles(source.id, mode.id, wallpaperStyle)
        if ((wallpaperStyle > 0 || wallpaperStyle == PersonalWallpaper.STYLE) && !wallpaperCopied) {
            clonedSnapshot.put("wallpaper_style", 0)
            mode = mode.copy(snapshot = clonedSnapshot.toString())
        }
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(list + mode)).apply()
        return mode
    }

    private fun copyWorkspaceWithoutAndroidWidgets(snapshot: JSONObject): String {
        val raw = snapshot.optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, "[]")
        val clockSettings = snapshot.optString("clock_config")
            .ifBlank { ClockConfig().toJson().toString() }
        val items = LauncherWorkspaceStore.decodeWorkspace(raw, clockSettings)
            .filterNot { it.kind == "widget" }
        val stackGroups = items.filter { it.stackId.isNotBlank() }.groupBy { it.stackId }
        val copiedStackIds = stackGroups.filterValues { it.size > 1 }.keys.associateWith { UUID.randomUUID().toString() }
        val activeStackItems = stackGroups.mapValues { (_, members) ->
            members.firstOrNull { it.stackActive }?.id ?: members.first().id
        }
        return LauncherWorkspaceStore.encodeWorkspace(items.map { item ->
            val copyStackId = copiedStackIds[item.stackId].orEmpty()
            item.copy(
                id = UUID.randomUUID().toString(),
                widgetId = -1,
                stackId = copyStackId,
                stackActive = copyStackId.isNotBlank() && activeStackItems[item.stackId] == item.id
            )
        })
    }

    /** Keep a wallpaper copy owned by the new mode so deleting the source cannot break it. */
    private fun copyWallpaperFiles(sourceId: String, targetId: String, style: Int): Boolean {
        val sourceWallpaper = if (style > 0) {
            File(context.filesDir, "wallpapers/current.webp").takeIf { it.isFile }
                ?: modeWallpaperFile(context, sourceId)
        } else modeWallpaperFile(context, sourceId)
        val targetWallpaper = modeWallpaperFile(context, targetId)
        val wallpaperCopied = copyFileIfPresent(sourceWallpaper, targetWallpaper)
        copyFileIfPresent(PersonalWallpaper.sourceFile(context, sourceId), PersonalWallpaper.sourceFile(context, targetId))
        return wallpaperCopied
    }

    private fun copyFileIfPresent(source: File, target: File): Boolean {
        if (!source.isFile) return false
        val copied = runCatching {
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
            true
        }.getOrDefault(false)
        if (!copied) target.delete()
        return copied
    }

    fun rename(id: String, name: String, allowPrivate: Boolean = false): Boolean {
        val clean = name.trim()
        val list = modes()
        if (!allowPrivate && list.any { it.id == id && it.isPrivate }) return false
        if (clean.isBlank() || clean.length > 24 || list.any { it.id != id && it.name.equals(clean, true) }) return false
        if (list.none { it.id == id }) return false
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(list.map { if (it.id == id) it.copy(name = clean) else it })).apply()
        return true
    }

    /** Deletes one profile; an active deletion atomically loads the first remaining profile. */
    fun delete(id: String, allowPrivate: Boolean = false): HomeMode? {
        val list = modes()
        if (list.size <= 1) return null
        val removed = list.firstOrNull { it.id == id } ?: return null
        if (removed.isPrivate && !allowPrivate) return null
        val remaining = list.filterNot { it.id == id }
        val remainingSchedules = schedules().filterNot { it.modeId == id }
        val editor = disk.edit()
            .putString(KEY_MODES, HomeModeRules.encodeModes(remaining))
            .putString(KEY_SCHEDULES, HomeModeRules.encodeSchedules(remainingSchedules))
        if (prefs.getString(KEY_PENDING_MODE, null) == id) editor.remove(KEY_PENDING_MODE).remove(SmartHomeModeEngine.KEY_PENDING_SMART)
        if (activeId() == id) {
            val fallback = remaining.firstOrNull { !it.isPrivate } ?: return null
            applySnapshot(editor, fallback.snapshot)
            editor.putString(KEY_ACTIVE, fallback.id)
        }
        if (!editor.commit()) return null
        if (PrivateModeSession.modeId == id) PrivateModeSession.end()
        SmartHomeTriggerStore.pruneModes(context, remaining.map { it.id }.toSet())
        modeWallpaperFile(context, id).delete()
        PersonalWallpaper.sourceFile(context, id).delete()
        PersonalWallpaper.clearPending(context, id)
        PrivateModeWallpapers.deleteAll(context, id)
        return removed
    }

    /** Destructively consolidate profiles to Everyday; feature disable must use pauseScheduling instead. */
    fun keepOnlyActiveAsEveryday(): List<HomeMode> {
        saveActiveSnapshot()
        val previous = modes()
        if (previous.any { it.isPrivate }) return emptyList()
        val active = previous.firstOrNull { it.id == activeId() } ?: previous.firstOrNull()
        if (active == null) {
            migrateLegacyState()
            return emptyList()
        }
        val oldWallpaper = modeWallpaperFile(context, active.id)
        val oldPhoto = PersonalWallpaper.sourceFile(context, active.id)
        val everydayWallpaper = modeWallpaperFile(context, EVERYDAY_ID)
        val everydayPhoto = PersonalWallpaper.sourceFile(context, EVERYDAY_ID)
        val wallpaperStyle = runCatching { JSONObject(active.snapshot).optInt("wallpaper_style", -1) }.getOrDefault(-1)
        val currentWallpaper = File(context.filesDir, "wallpapers/current.webp")
        runCatching {
            everydayWallpaper.parentFile?.mkdirs()
            when {
                wallpaperStyle > 0 && currentWallpaper.isFile -> currentWallpaper.copyTo(everydayWallpaper, overwrite = true)
                oldWallpaper.isFile && oldWallpaper != everydayWallpaper -> oldWallpaper.copyTo(everydayWallpaper, overwrite = true)
            }
        }
        runCatching { if (oldPhoto.isFile && oldPhoto != everydayPhoto) oldPhoto.copyTo(everydayPhoto.apply { parentFile?.mkdirs() }, overwrite = true) }
        val everyday = HomeMode(EVERYDAY_ID, "Everyday", active.snapshot)
        prefs.edit()
            .putString(KEY_MODES, HomeModeRules.encodeModes(listOf(everyday)))
            .putString(KEY_ACTIVE, EVERYDAY_ID)
            .putString(KEY_SCHEDULES, HomeModeRules.encodeSchedules(emptyList()))
            .remove(KEY_PENDING_MODE)
            .remove(KEY_LAST_SCHEDULE_AT)
            .apply()
        previous.filter { it.id != EVERYDAY_ID }.forEach { old ->
            modeWallpaperFile(context, old.id).delete()
            PersonalWallpaper.sourceFile(context, old.id).delete()
            PersonalWallpaper.clearPending(context, old.id)
        }
        HomeModeScheduler.cancel(context)
        return previous
    }

    /** Reset this feature's saved choice in every mode without changing any other mode setting. */
    fun resetUniversalFont() {
        val updated = modes().map { mode ->
            val snapshot = runCatching { JSONObject(mode.snapshot) }.getOrDefault(JSONObject())
            mode.copy(snapshot = snapshot.put("universal_font", KABIR_DEFAULT_FONT_INDEX).toString())
        }
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(updated)).putInt("universal_font", KABIR_DEFAULT_FONT_INDEX).apply()
    }

    fun saveSchedules(schedules: List<ModeSchedule>) {
        prefs.edit().putString(KEY_SCHEDULES, HomeModeRules.encodeSchedules(schedules))
            .putLong(KEY_LAST_SCHEDULE_AT, System.currentTimeMillis()).apply()
        HomeModeScheduler.reschedule(context)
    }

    /** Temporarily stop automatic switching while leaving every saved schedule and mode intact. */
    fun pauseScheduling() {
        prefs.edit().remove(KEY_PENDING_MODE)
            .putLong(KEY_LAST_SCHEDULE_AT, System.currentTimeMillis())
            .apply()
        HomeModeScheduler.cancel(context)
    }

    /** Pause or resume a schedule without removing its target, days, or time. */
    fun setScheduleEnabled(id: String, enabled: Boolean): String? {
        val current = schedules()
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return "This schedule could not be found."
        val existing = current[index]
        if (existing.enabled == enabled) return null

        val updated = existing.copy(enabled = enabled)
        if (enabled) {
            val modeIds = modes().map { it.id }.toSet()
            HomeModeRules.scheduleError(updated, current, modeIds)?.let { return it }
        }
        saveSchedules(current.toMutableList().apply { this[index] = updated })
        return null
    }

    fun widgetIds(mode: HomeMode): Set<Int> = runCatching {
        val rows = openSnapshot(mode).optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, "[]")
        val items = JSONArray(rows)
        (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            item.optInt("widgetId", -1).takeIf { item.optString("kind") == "widget" && it > 0 }
        }.toSet()
    }.getOrDefault(emptySet())

    fun iconUris(mode: HomeMode): Set<String> = runCatching {
        val rows = openSnapshot(mode).optString("app_customizations", "[]")
        val custom = JSONArray(rows)
        (0 until custom.length()).mapNotNull { index -> custom.optJSONObject(index)?.optString("iconUri")?.takeIf { it.isNotBlank() } }.toSet()
    }.getOrDefault(emptySet())

    fun iconUriStillUsed(uri: String): Boolean = modes().any { uri in iconUris(it) }

    fun restoreWallpaper(mode: HomeMode) = restoreCachedWallpaper(mode)

    private fun captureCurrentSettings(): JSONObject = JSONObject().apply {
        val current = prefs.all
        MODE_KEYS.forEach { key ->
            val value = current[key] ?: return@forEach
            put(key, value)
        }
    }

    private fun prepareSnapshot(raw: JSONObject): Map<String, Any> {
        val snapshot = NativeSettingsMigration.cleanSnapshot(raw)
        return MODE_KEYS.mapNotNull { key ->
            if (!snapshot.has(key) || snapshot.isNull(key)) return@mapNotNull null
            key to when (key) {
                "dynamic_theme", "labels", "round", "free_placement_enabled", "locked", PRIVATE_MODE_KEY -> snapshot.optBoolean(key)
                "wallpaper_style", "wallpaper_resolution", "universal_font", "palette", "columns", "rows", "home_page_count", "dock_slots" -> snapshot.optInt(key)
                else -> snapshot.optString(key)
            }
        }.toMap()
    }

    private fun applyPreparedSnapshot(editor: SharedPreferences.Editor, prepared: Map<String, Any>) {
        MODE_KEYS.forEach(editor::remove)
        prepared.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is String -> editor.putString(key, value)
            }
        }
    }

    private fun applySnapshot(editor: SharedPreferences.Editor, raw: String) {
        applyPreparedSnapshot(editor, prepareSnapshot(runCatching { JSONObject(raw) }.getOrElse { defaultSnapshot() }))
    }

    private fun defaultSnapshot(): JSONObject = JSONObject()
        .put("icon_config", IconConfig().toJson().toString())
        .put("badge_config", BadgeConfig().toJson().toString())
        .put("dynamic_theme", false)
        .put("icon_pack", "")
        .put("app_customizations", "[]")
        .put("clock_config", ClockConfig().toJson().toString())
        .put("weather_source", "manual")
        .put("wallpaper_style", 0)
        .put("wallpaper_resolution", 1)
        .put("wallpaper_studio", WallpaperStudioSettings().toJson().toString())
        .put(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, "[]")
        .put(LauncherWorkspaceStore.DOCK_PREF_KEY, "[]")
        .put("universal_font", KABIR_DEFAULT_FONT_INDEX)
        .put("palette", 0)
        .put("labels", true)
        .put("round", true)
        .put("columns", 4)
        .put("rows", 6)
        .put("home_page_count", 3)
        .put("dock_slots", 4)
        .put("free_placement_enabled", false)
        .put("locked", false)

    private fun cacheWallpaperForSnapshot(id: String, raw: String) {
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        val isSealed = parsed?.has(PrivateModeCipher.SEALED) == true
        val style = if (isSealed) Int.MIN_VALUE else parsed?.optInt("wallpaper_style", -1) ?: -1
        val isPrivateRaw = parsed?.let { it.optBoolean(PRIVATE_MODE_KEY) || it.has(PrivateModeCipher.SEALED) } == true
        val appContext = context.applicationContext
        wallpaperCacheExecutor.execute {
            runCatching {
                val isPrivate = isPrivateRaw || modes().firstOrNull { it.id == id }?.isPrivate == true
                if (isPrivate) {
                    if (!isSealed && (style == 0 || style == -1)) {
                        PrivateModeWallpapers.deleteWallpaper(appContext, id)
                    }
                    return@runCatching
                }
                val target = modeWallpaperFile(appContext, id)
                target.parentFile?.mkdirs()
                when {
                    style > 0 -> {
                        val current = File(appContext.filesDir, "wallpapers/current.webp")
                        if (current.isFile) current.copyTo(target, overwrite = true)
                    }
                    style == 0 -> target.delete()
                    style == -1 -> target.delete()
                    style == PersonalWallpaper.STYLE -> Unit
                }
            }
        }
    }

    private fun restoreCachedWallpaper(mode: HomeMode) {
        if (mode.isPrivate) {
            if (PrivateModeSession.modeId != mode.id) return
            RemoteWallpapers.clearActiveDownload(context)
            val style = (PrivateModeSession.value("wallpaper_style") as? Number)?.toInt() ?: -1
            if (style == 0) {
                runCatching { LauncherWallpapers.apply(context, 0) }
                return
            }
            if (style == -1) return
            val restored = runCatching {
                val bytes = PrivateModeWallpapers.readWallpaper(context, mode.id) ?: return@runCatching false
                LauncherWallpapers.applyBytes(context, bytes)
                true
            }.getOrDefault(false)
            if (!restored) {
                prefs.edit().putInt("wallpaper_style", 0).apply()
                runCatching { LauncherWallpapers.apply(context, 0) }
            }
            return
        }
        val style = runCatching {
            HomeModeReadCache.publicSettings(mode) { prepareSnapshot(JSONObject(mode.snapshot)) }["wallpaper_style"] as? Int
        }.getOrNull() ?: -1
        val file = modeWallpaperFile(context, mode.id)
        if (style == 0) {
            runCatching { LauncherWallpapers.apply(context, 0) }
            return
        }
        // Android does not let ordinary launcher apps read the current system wallpaper.
        // A "keep current" mode therefore leaves the system wallpaper untouched on activation.
        if (style == -1) return
        val restored = file.isFile && runCatching {
            val active = File(context.filesDir, "wallpapers/current.webp")
            active.parentFile?.mkdirs()
            file.copyTo(active, overwrite = true)
            LauncherWallpapers.applyDownloadedFile(context, file)
            true
        }.getOrDefault(false)
        if (!restored && style > 0) {
            val resolution = runCatching {
                (HomeModeReadCache.publicSettings(mode) { prepareSnapshot(JSONObject(mode.snapshot)) }["wallpaper_resolution"] as? Int) ?: 1
            }.getOrDefault(1)
            val downloaded = runCatching {
                if (RemoteWallpapers.entries.isEmpty()) RemoteWallpapers.restoreCache(context)
                if (RemoteWallpapers.entries.none { it.id == style }) RemoteWallpapers.loadCatalog(context)
                RemoteWallpapers.downloadAndApply(context, style, resolution) { downloadedFile ->
                    file.parentFile?.mkdirs()
                    downloadedFile.copyTo(file, overwrite = true)
                    LauncherWallpapers.applyDownloadedFile(context, downloadedFile)
                }
                true
            }.getOrDefault(false)
            if (downloaded) return
        }
        if (!restored) {
            // A missing cache should not silently keep the wallpaper from the previous mode.
            prefs.edit().putInt("wallpaper_style", 0).apply()
            runCatching { LauncherWallpapers.apply(context, 0) }
        }
    }

    fun undoModeId(): String? =
        prefs.getString(KEY_UNDO_MODE, null)?.takeIf { id -> id != activeId() && modes().any { it.id == id } }

    fun setUndoModeId(id: String?) {
        if (id.isNullOrBlank()) prefs.edit().remove(KEY_UNDO_MODE).apply()
        else prefs.edit().putString(KEY_UNDO_MODE, id).apply()
    }

    fun clearUndoModeId() {
        prefs.edit().remove(KEY_UNDO_MODE).apply()
    }

    fun seedStarterModesIfSingle(
        apps: List<DeviceApp>,
        appLabel: (DeviceApp) -> String,
        chosenPresetName: String? = null,
        selectedKeys: List<String> = emptyList()
    ) {
        val current = modes()
        if (current.size > 1) return
        val active = activeMode() ?: current.firstOrNull() ?: return
        val baseSettings = runCatching { openSnapshot(active) }.getOrElse { defaultSnapshot() }
        val updatedActive = if (!chosenPresetName.isNullOrBlank() && active.name == "Everyday" && chosenPresetName != "Everyday") {
            active.copy(name = chosenPresetName)
        } else {
            active
        }
        val existingNames = mutableSetOf(updatedActive.name.lowercase())
        val additions = HomeModePresets.all.mapNotNull { preset ->
            if (preset.name.lowercase() in existingNames) return@mapNotNull null
            existingNames.add(preset.name.lowercase())
            val snapshot = HomeModePresets.buildPresetSnapshot(preset, apps, appLabel, baseSettings, selectedKeys)
            HomeMode(preset.id, preset.name, snapshot.toString())
        }
        val next = (listOf(updatedActive) + additions).take(MAX_MODES)
        prefs.edit().putString(KEY_MODES, HomeModeRules.encodeModes(next)).apply()
    }

    companion object {
        const val PREFERENCES = "launcher"
        const val MAX_MODES = 8
        const val EVERYDAY_ID = "everyday"
        const val KEY_MODES = "home_modes_v1"
        const val KEY_ACTIVE = "active_home_mode_id"
        const val KEY_UNDO_MODE = "home_mode_undo_id"
        const val KEY_MIGRATED = "home_modes_migrated_v1"
        const val KEY_MONOCHROME_THEME_MODES_MIGRATED = "monochrome_theme_modes_migrated_v1"
        const val KEY_GEIST_SANS_DEFAULT_MIGRATED = "geist_sans_default_migrated_v1"
        const val KEY_SCHEDULES = "home_mode_schedules_v1"
        const val KEY_PENDING_MODE = "pending_home_mode_id"
        const val KEY_LAST_SCHEDULE_AT = "home_mode_last_schedule_at"
        const val KEY_INITIALIZED = "initialized_v2"
        const val KEY_ONBOARDED = "onboard_v2"
        const val ACTION_PENDING_MODE = "com.kabirinvents.kabirlauncher.HOME_MODE_PENDING"
        const val ACTION_SCHEDULE_ALARM = "com.kabirinvents.kabirlauncher.HOME_MODE_ALARM"
        const val EXTRA_TRIGGER_AT = "home_mode_trigger_at"

        val MODE_KEYS = listOf(
            "icon_config", "badge_config", "dynamic_theme", "icon_pack", "app_customizations",
            "clock_config", "weather_place", "weather_source", "manual_weather_place",
            "wallpaper_style", "wallpaper_resolution", "wallpaper_studio",
            LauncherWorkspaceStore.WORKSPACE_PREF_KEY, LauncherWorkspaceStore.DOCK_PREF_KEY,
            "universal_font", "palette", "labels", "round", "columns", "rows", "home_page_count", "dock_slots", "free_placement_enabled", "locked", PRIVATE_MODE_KEY
        )

        private val wallpaperCacheExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

        fun modeWallpaperFile(context: Context, id: String): File = File(File(context.filesDir, "wallpapers/home_modes"), "$id.webp")
    }
}

internal object HomeModeWallpapers {
    fun cacheCurrentDownloaded(context: Context, modeId: String) {
        if (HomeModeRepository(context).modes().firstOrNull { it.id == modeId }?.isPrivate == true) return
        val current = File(context.filesDir, "wallpapers/current.webp")
        if (current.isFile) runCatching { current.copyTo(HomeModeRepository.modeWallpaperFile(context, modeId).apply { parentFile?.mkdirs() }, overwrite = true) }
    }
}

internal object HomeModeScheduler {
    private const val REQUEST_CODE = 8271

    fun reschedule(context: Context) {
        if (!isFeatureInstalled(context)) { cancel(context); return }
        val repository = HomeModeRepository(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        alarmManager.cancel(pending)
        val next = HomeModeRules.nextOccurrence(repository.schedules(), System.currentTimeMillis()) ?: return
        val intent = Intent(context, HomeModeScheduleReceiver::class.java).setAction(HomeModeRepository.ACTION_SCHEDULE_ALARM)
            .putExtra(HomeModeRepository.EXTRA_TRIGGER_AT, next.atMillis)
        val updated = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMillis, updated)
    }

    fun checkDueAndReschedule(context: Context) {
        if (!isFeatureInstalled(context)) { cancel(context); return }
        val repository = HomeModeRepository(context)
        val prefs = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        val lastAt = prefs.getLong(HomeModeRepository.KEY_LAST_SCHEDULE_AT, 0L)
        val due = HomeModeRules.latestDueOccurrence(repository.schedules(), System.currentTimeMillis(), lastAt)
        if (due != null && repository.modes().any { it.id == due.schedule.modeId }) {
            prefs.edit().putString(HomeModeRepository.KEY_PENDING_MODE, due.schedule.modeId).remove(AutomationRules.PENDING_AUTOMATION_MODE_KEY)
                .remove(SmartHomeModeEngine.KEY_PENDING_SMART)
                .putLong(HomeModeRepository.KEY_LAST_SCHEDULE_AT, due.atMillis).apply()
            context.sendBroadcast(Intent(HomeModeRepository.ACTION_PENDING_MODE).setPackage(context.packageName))
        }
        reschedule(context)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context))
    }

    private fun isFeatureInstalled(context: Context): Boolean = KabirUiFeatureModules.decode(
        context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(KabirUiFeatureModules.PREF_KEY, null)
    ).contains("home_modes")

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HomeModeScheduleReceiver::class.java).setAction(HomeModeRepository.ACTION_SCHEDULE_ALARM)
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class HomeModeScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        if (intent.action != HomeModeRepository.ACTION_SCHEDULE_ALARM) {
            appContext.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).edit()
                .putLong(HomeModeRepository.KEY_LAST_SCHEDULE_AT, System.currentTimeMillis() - 8L * 24L * 60L * 60L * 1000L).apply()
        }
        HomeModeScheduler.checkDueAndReschedule(appContext)
        SmartHomeTriggerScheduler.sync(appContext)
    }
}
