package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONArray
import org.json.JSONObject

/** A shortcut exposed by an installed app through Android's launcher shortcut API. */
internal data class InstalledAppShortcut(
    val packageName: String,
    val id: String,
    val label: String,
    val appLabel: String,
    val pinned: Boolean
) {
    val favoriteKey: String get() = ShortcutFavoriteStore.key(packageName, id)
}

/** Thin wrapper around the platform launcher APIs. Android app shortcuts start at API 25. */
internal object LauncherShortcutPlatform {
    private val allShortcutFlags: Int
        get() = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED

    private fun launcherApps(context: Context): LauncherApps? =
        context.getSystemService(LauncherApps::class.java)

    fun hasHostPermission(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 &&
        runCatching { launcherApps(context)?.hasShortcutHostPermission() == true }.getOrDefault(false)

    fun search(context: Context, query: String): List<InstalledAppShortcut> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyList()
        return runCatching {
            val service = launcherApps(context) ?: return emptyList()
            if (!service.hasShortcutHostPermission()) return emptyList()
            val infos = service.getShortcuts(
                LauncherApps.ShortcutQuery().setQueryFlags(allShortcutFlags),
                Process.myUserHandle()
            ).orEmpty()
            val needle = query.trim()
            val packageManager = context.packageManager
            val packageLabels = mutableMapOf<String, String>()
            infos.asSequence()
                .filter { it.isEnabled && !it.shortLabel.isNullOrBlank() }
                .mapNotNull { shortcut ->
                    val packageName = shortcut.getPackage()
                    val appLabel = packageLabels.getOrPut(packageName) {
                        runCatching {
                            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
                        }.getOrDefault(packageName.substringAfterLast('.'))
                    }
                    InstalledAppShortcut(
                        packageName = packageName,
                        id = shortcut.id,
                        label = shortcut.shortLabel.toString(),
                        appLabel = appLabel,
                        pinned = shortcut.isPinned
                    )
                }
                .filter { shortcut ->
                    needle.isBlank() || shortcut.label.contains(needle, ignoreCase = true) ||
                        shortcut.appLabel.contains(needle, ignoreCase = true) ||
                        shortcut.packageName.contains(needle, ignoreCase = true)
                }
                .distinctBy { it.favoriteKey }
                .sortedWith(compareByDescending<InstalledAppShortcut> { it.pinned }.thenBy { it.label.lowercase() })
                .toList()
        }.getOrDefault(emptyList())
    }

    fun start(context: Context, packageName: String, shortcutId: String, options: android.os.Bundle?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        return runCatching {
            val service = launcherApps(context) ?: return false
            if (!service.hasShortcutHostPermission()) return false
            service.startShortcut(packageName, shortcutId, null, options, Process.myUserHandle())
            true
        }.getOrDefault(false)
    }

    /** Keep the package's existing pinned IDs because pinShortcuts replaces the whole list. */
    fun setPinned(context: Context, packageName: String, shortcutId: String, pinned: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        return runCatching {
            val service = launcherApps(context) ?: return false
            if (!service.hasShortcutHostPermission()) return false
            val user: UserHandle = Process.myUserHandle()
            val currentIds = service.getShortcuts(
                LauncherApps.ShortcutQuery()
                    .setPackage(packageName)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED),
                user
            ).orEmpty().filter { it.isPinned }.mapTo(linkedSetOf()) { it.id }
            if (pinned) currentIds.add(shortcutId) else currentIds.remove(shortcutId)
            service.pinShortcuts(packageName, currentIds.toList(), user)
            true
        }.getOrDefault(false)
    }

    fun loadIcon(context: Context, packageName: String, shortcutId: String, densityDpi: Int): ImageBitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return null
        return runCatching {
            val service = launcherApps(context) ?: return null
            if (!service.hasShortcutHostPermission()) return null
            val shortcut = service.getShortcuts(
                LauncherApps.ShortcutQuery()
                    .setPackage(packageName)
                    .setShortcutIds(listOf(shortcutId))
                    .setQueryFlags(allShortcutFlags),
                Process.myUserHandle()
            ).orEmpty().firstOrNull { it.id == shortcutId } ?: return null
            service.getShortcutIconDrawable(shortcut, densityDpi)
                ?.toBitmap(96, 96)
                ?.asImageBitmap()
        }.getOrNull()
    }
}

/** Keep system-pinned shortcuts alive while any saved home mode still references them. */
internal fun MainActivity.hasShortcutInAnyHomeMode(packageName: String, shortcutId: String): Boolean {
    fun contains(rows: JSONArray): Boolean = (0 until rows.length()).any { index ->
        val item = rows.optJSONObject(index) ?: return@any false
        item.optString("kind") == "app_shortcut" && item.optString("key") == packageName && item.optString("settingsJson") == shortcutId
    }
    if (items.any { it.kind == "app_shortcut" && it.key == packageName && it.settingsJson == shortcutId }) return true
    return homeModes.any { mode ->
        runCatching {
            val snapshot = JSONObject(mode.snapshot)
            contains(JSONArray(snapshot.optString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, "[]")))
        }.getOrDefault(false)
    }
}

/** Local Quick Search favorites. System pinning is synchronized separately through LauncherApps. */
internal object ShortcutFavoriteStore {
    private const val PREFS = "launcher_shortcut_favorites_v1"
    private const val KEY = "favorites"

    fun key(packageName: String, shortcutId: String) = "$packageName\u001f$shortcutId"

    fun read(context: Context): Set<String> = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(KEY, emptySet())?.toSet().orEmpty()

    fun write(context: Context, favoriteKeys: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, favoriteKeys.toSet()).apply()
    }
}
