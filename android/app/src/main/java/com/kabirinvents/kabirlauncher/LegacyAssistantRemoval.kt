package com.kabirinvents.kabirlauncher

import android.app.NotificationManager
import android.content.Context
import androidx.work.WorkManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.concurrent.TimeUnit

/** Removes persisted state from the retired optional assistant without clearing launcher data. */
internal object LegacyAssistantRemoval {
    private const val LAUNCHER_PREFS = "launcher"
    private const val CLEANUP_COMPLETE_KEY = "legacy_assistant_data_removed_v1"
    private const val LEGACY_APP_KEY = "com.kabirinvents.kabirlauncher/com.kabirinvents.kabirlauncher.KabirAIEntry"
    private const val CHAT_PREFS = "kabirai_chat"
    private const val TERMS_PREFS = "kabirai_terms"
    private const val PROVIDER_PREFS = "kabirai_providers"
    private const val LEGACY_DATABASE = "kabirai_conversations.db"
    private const val REMINDER_WORK_TAG = "kabirai_reminder"
    private const val KEYSTORE_ALIAS = "kabirai_custom_provider_key_v1"
    private const val MODEL_PREFIX = "kabirai-"
    private const val MODEL_SUFFIX = ".litertlm"
    private const val INFERENCE_CACHE = "kabirai-litert-cache"
    private const val REMINDER_CHANNEL = "kabirai_reminders"
    private val legacyAppKeys = setOf("kabirai", LEGACY_APP_KEY)

    /** Runs before launcher preferences are loaded; leaves all non-assistant values untouched. */
    fun cleanupLauncherState(context: Context) {
        val prefs = context.getSharedPreferences(LAUNCHER_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false

        prefs.all.keys.filter { it.startsWith("kabirai_", ignoreCase = true) }.forEach {
            editor.remove(it)
            changed = true
        }

        cleanWorkspace(prefs.getString("workspace_v2", null))?.let { cleaned ->
            editor.putString("workspace_v2", cleaned)
            changed = true
        }
        listOf("dock_v2", "recent_apps", "hidden_v2", "today_favorites").forEach { key ->
            cleanJsonArray(prefs.getString(key, null))?.let { cleaned ->
                editor.putString(key, cleaned)
                changed = true
            }
        }
        cleanCustomizations(prefs.getString("app_customizations", null))?.let { cleaned ->
            editor.putString("app_customizations", cleaned)
            changed = true
        }
        cleanHomeModes(prefs.getString(HomeModeRepository.KEY_MODES, null))?.let { cleaned ->
            editor.putString(HomeModeRepository.KEY_MODES, cleaned)
            changed = true
        }
        cleanModuleIds(prefs.getString(KabirUiFeatureModules.PREF_KEY, null))?.let { cleaned ->
            editor.putString(KabirUiFeatureModules.PREF_KEY, cleaned)
            changed = true
        }
        val drawerRaw = prefs.getString(AppDrawerStore.PREF_KEY, null)
        if (drawerRaw != null) {
            val drawer = AppDrawerStore.decode(drawerRaw)
            val cleaned = AppDrawerStore.normalize(
                drawer.copy(categoryOverrides = drawer.categoryOverrides.filterKeys { it !in legacyAppKeys })
            )
            if (cleaned != drawer) {
                editor.putString(AppDrawerStore.PREF_KEY, AppDrawerStore.encode(cleaned))
                changed = true
            }
        }
        if (changed) editor.commit()
    }

    /** Called on an IO dispatcher from launcher startup; repeats until every purge step succeeds. */
    fun purgeStoredData(context: Context) {
        val launcherPrefs = context.getSharedPreferences(LAUNCHER_PREFS, Context.MODE_PRIVATE)
        if (launcherPrefs.getBoolean(CLEANUP_COMPLETE_KEY, false)) return

        var complete = true
        fun attempt(action: () -> Boolean) {
            if (!runCatching(action).getOrDefault(false)) complete = false
        }

        attempt {
            WorkManager.getInstance(context).cancelAllWorkByTag(REMINDER_WORK_TAG)
                .result.get(10, TimeUnit.SECONDS)
            true
        }
        listOf(CHAT_PREFS, TERMS_PREFS, PROVIDER_PREFS).forEach { name ->
            attempt {
                val preferenceFile = File(context.applicationInfo.dataDir, "shared_prefs/$name.xml")
                val existed = preferenceFile.exists()
                val cleared = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
                val deleted = context.deleteSharedPreferences(name)
                cleared && (!existed || deleted || !preferenceFile.exists())
            }
        }
        attempt {
            context.deleteDatabase(LEGACY_DATABASE)
            val db = context.getDatabasePath(LEGACY_DATABASE)
            !db.exists() && !File("${db.path}-wal").exists() && !File("${db.path}-shm").exists()
        }
        attempt {
            context.filesDir.listFiles().orEmpty()
                .filter { file ->
                    file.isFile && file.name.startsWith(MODEL_PREFIX) &&
                        (file.name.endsWith(MODEL_SUFFIX) || file.name.endsWith("$MODEL_SUFFIX.part"))
                }
                .all { file -> !file.exists() || file.delete() }
        }
        attempt {
            val cache = File(context.cacheDir, INFERENCE_CACHE)
            !cache.exists() || cache.deleteRecursively()
        }
        attempt {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) keyStore.deleteEntry(KEYSTORE_ALIAS)
            !keyStore.containsAlias(KEYSTORE_ALIAS)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            attempt {
                context.getSystemService(NotificationManager::class.java)
                    ?.deleteNotificationChannel(REMINDER_CHANNEL)
                true
            }
        }
        if (complete) launcherPrefs.edit().putBoolean(CLEANUP_COMPLETE_KEY, true).commit()
    }

    /** Scrubs retired app references from imported home-mode snapshots as well as startup state. */
    internal fun sanitizeSnapshot(snapshot: JSONObject) {
        cleanWorkspace(snapshotString(snapshot, "workspace_v2"))?.let { snapshot.put("workspace_v2", it) }
        listOf("dock_v2", "recent_apps", "hidden_v2", "today_favorites").forEach { key ->
            cleanJsonArray(snapshotString(snapshot, key))?.let { snapshot.put(key, it) }
        }
        cleanCustomizations(snapshotString(snapshot, "app_customizations"))
            ?.let { snapshot.put("app_customizations", it) }
    }

    private fun snapshotString(snapshot: JSONObject, key: String): String? =
        if (snapshot.has(key) && !snapshot.isNull(key)) snapshot.optString(key) else null

    private fun cleanHomeModes(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val modes = JSONArray(raw)
            var changed = false
            for (index in 0 until modes.length()) {
                val mode = modes.optJSONObject(index) ?: continue
                val snapshotRaw = mode.optString("snapshot", "")
                val snapshot = runCatching { JSONObject(snapshotRaw) }.getOrNull() ?: continue
                val before = snapshot.toString()
                sanitizeSnapshot(snapshot)
                if (snapshot.toString() != before) {
                    mode.put("snapshot", snapshot.toString())
                    changed = true
                }
            }
            if (changed) modes.toString() else null
        }.getOrNull()
    }

    private fun cleanModuleIds(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val source = JSONArray(raw)
            val clean = JSONArray()
            var changed = false
            for (index in 0 until source.length()) {
                val value = source.optString(index)
                if (value.equals("kabirai", ignoreCase = true)) changed = true else clean.put(value)
            }
            if (changed) clean.toString() else null
        }.getOrNull()
    }

    private fun cleanCustomizations(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val source = JSONArray(raw)
            val clean = JSONArray()
            var changed = false
            for (index in 0 until source.length()) {
                val row = source.optJSONObject(index)
                if (row == null) {
                    clean.put(source.get(index))
                    continue
                }
                if (row.optString("key") in legacyAppKeys) changed = true else clean.put(row)
            }
            if (changed) clean.toString() else null
        }.getOrNull()
    }

    private fun cleanWorkspace(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val source = JSONArray(raw)
            val clean = JSONArray()
            var changed = false
            for (index in 0 until source.length()) {
                val row = source.optJSONObject(index)
                if (row == null) {
                    clean.put(source.get(index))
                    continue
                }
                if (row.optString("key") in legacyAppKeys) {
                    changed = true
                    continue
                }
                val children = row.optJSONArray("children")
                if (children != null) {
                    val kept = JSONArray()
                    for (childIndex in 0 until children.length()) {
                        val child = children.get(childIndex)
                        if (child is String && child in legacyAppKeys) changed = true else kept.put(child)
                    }
                    if (kept.length() != children.length()) row.put("children", kept)
                }
                clean.put(row)
            }
            if (changed) clean.toString() else null
        }.getOrNull()
    }

    private fun cleanJsonArray(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val source = JSONArray(raw)
            val clean = JSONArray()
            var changed = false
            for (index in 0 until source.length()) {
                val value = source.get(index)
                if (value is String && value in legacyAppKeys) changed = true else clean.put(value)
            }
            if (changed) clean.toString() else null
        }.getOrNull()
    }
}
