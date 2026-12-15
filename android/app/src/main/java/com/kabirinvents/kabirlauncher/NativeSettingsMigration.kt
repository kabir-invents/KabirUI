package com.kabirinvents.kabirlauncher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Remove retired virtual app shortcuts without resetting the settings they used to control. */
internal object NativeSettingsMigration {
    fun isRetiredShortcut(key:String):Boolean {
        if (key == "kabirui://kabirwatch") return true
        val id = KabirUiFeatureModules.idForAppKey(key) ?: return false
        return id in KabirUiFeatureModules.retiredAppIds
    }

    fun cleanKeys(raw:String, preserveDockSlots:Boolean = false):String = runCatching {
        val input=JSONArray(raw);val output=JSONArray()
        repeat(input.length()) { index ->
            val key = input.getString(index)
            if (!isRetiredShortcut(key)) output.put(key)
            else if (preserveDockSlots && KabirUiFeatureModules.idForAppKey(key) == "today_page") output.put("")
        }
        output.toString()
    }.getOrDefault(raw)

    fun cleanWorkspace(raw:String):String = runCatching {
        val input = JSONArray(raw)
        val retained = mutableListOf<JSONObject>()
        val affectedStacks = mutableSetOf<String>()
        repeat(input.length()) { index ->
            val row = input.getJSONObject(index)
            if (row.optString("kind") in KabirUiFeatureModules.retiredWidgetKinds ||
                isRetiredShortcut(row.optString("key"))) {
                row.optString("stackId").takeIf { it.isNotBlank() }?.let(affectedStacks::add)
                return@repeat
            }
            row.optJSONArray("children")?.let { row.put("children", JSONArray(cleanKeys(it.toString()))) }
            retained.add(row)
        }
        retained.filter { it.optString("stackId") in affectedStacks }
            .groupBy { it.optString("stackId") }
            .values.forEach { members ->
                if (members.size == 1) {
                    members.single().put("stackId", "").put("stackActive", false)
                } else if (members.none { it.optBoolean("stackActive") }) {
                    members.first().put("stackActive", true)
                }
            }
        JSONArray(retained).toString()
    }.getOrDefault(raw)

    fun cleanSnapshot(snapshot:JSONObject):JSONObject {
        if(snapshot.has("workspace_v2"))snapshot.put("workspace_v2",cleanWorkspace(snapshot.getString("workspace_v2")))
        if(snapshot.has("dock_v2"))snapshot.put("dock_v2",cleanKeys(snapshot.getString("dock_v2"), preserveDockSlots = true))
        return snapshot
    }

    fun apply(context:Context) {
        AutomationRules.retire(context)
        context.getSharedPreferences("kabirwatch_link_v1", Context.MODE_PRIVATE).edit().clear().apply()
        val prefs=context.getSharedPreferences("launcher",Context.MODE_PRIVATE);val edit=prefs.edit();var changed=false
        if (prefs.contains("kabir_app_pairs_v1")) { edit.remove("kabir_app_pairs_v1"); changed = true }
        val todayKeys = listOf("today_news_topic", "today_news_interests", "today_modules", "today_tasks", "today_rss_url", "today_title", "today_density", "today_photo_uri")
        if (todayKeys.any(prefs::contains)) {
            (prefs.all["today_photo_uri"] as? String)?.takeIf { it.isNotBlank() }?.let { uri ->
                runCatching { context.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            todayKeys.forEach { edit.remove(it) }
            changed = true
        }
        val oldModules = prefs.getString(KabirUiFeatureModules.PREF_KEY, null)
        if (oldModules != null) {
            val cleaned = KabirUiFeatureModules.encode(KabirUiFeatureModules.decode(oldModules))
            if (cleaned != oldModules) { edit.putString(KabirUiFeatureModules.PREF_KEY, cleaned); changed = true }
        }
        for(key in listOf("workspace_v2","dock_v2","recent_apps")) {
            val old=prefs.getString(key,null)?:continue
            val next=if(key=="workspace_v2")cleanWorkspace(old)else cleanKeys(old, preserveDockSlots = key == "dock_v2")
            if(next!=old){edit.putString(key,next);changed=true}
        }
        val old=prefs.getString(HomeModeRepository.KEY_MODES,null)
        if(old!=null)runCatching {
            val modes=JSONArray(old)
            repeat(modes.length()){index->val mode=modes.getJSONObject(index);val snapshot=mode.optString("snapshot");if(snapshot.isNotBlank())mode.put("snapshot",cleanSnapshot(JSONObject(snapshot)).toString())}
            if(modes.toString()!=old){edit.putString(HomeModeRepository.KEY_MODES,modes.toString());changed=true}
        }
        if(changed)edit.apply()
    }
}
