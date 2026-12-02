package com.kabirinvents.kabirlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

internal enum class AutomationTrigger(val label: String) {
    TIME("At a time"), APP_OPEN("When I open an app"), UNLOCKED("When I unlock my phone"), SCREEN_OFF("When my screen turns off"), AUDIO_CONNECTED("When headphones connect"), AUDIO_DISCONNECTED("When headphones disconnect"), WIFI_CONNECTED("When Wi-Fi becomes active"), WIFI_DISCONNECTED("When Wi-Fi is no longer active"), CHARGING("When charging starts"), UNPLUGGED("When unplugged"), BATTERY_LOW("When battery gets low"), BATTERY_HIGH("When battery reaches a level"), MANUAL("Run manually")
}

internal data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trigger: AutomationTrigger,
    val modeId: String,
    val enabled: Boolean = true,
    val days: Set<Int> = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY),
    val minuteOfDay: Int = 8 * 60,
    val appKey: String = "",
    val batteryThreshold: Int = 20,
    val durationMinutes: Int = 0,
    val appKeys: Set<String> = emptySet()
) {
    fun selectedApps(): Set<String> = appKeys.ifEmpty { appKey.takeIf { it.isNotBlank() }?.let(::setOf).orEmpty() }
}

internal data class AutomationRun(val ruleId: String, val ruleName: String, val modeName: String, val atMillis: Long, val result: String, val modeId: String = "", val previousModeId: String = "")
internal data class AutomationOccurrence(val rule: AutomationRule, val atMillis: Long)

internal object AutomationRules {
    const val PREF_KEY = "automation_rules_v1"
    const val HISTORY_KEY = "automation_history_v1"
    const val PAUSED_KEY = "automation_paused_v1"
    const val PAUSED_UNTIL_KEY = "automation_paused_until_v1"
    const val LAST_BATTERY_KEY = "automation_last_battery_pct"
    const val APP_OPEN_AFTER_RETURN_KEY = "automation_app_open_after_return"
    const val PENDING_AUTOMATION_MODE_KEY = "automation_pending_mode_id"
    const val REVERT_PREVIOUS_KEY = "automation_revert_previous_mode"
    private const val REVERT_DURATION_KEY = "automation_revert_duration"
    const val REVERT_EXPECTED_KEY = "automation_revert_expected_mode"
    const val REVERT_AT_KEY = "automation_revert_at"
    const val ACTION_ALARM = "com.kabirinvents.kabirlauncher.AUTOMATION_ALARM"
    const val ACTION_REVERT = "com.kabirinvents.kabirlauncher.AUTOMATION_REVERT"
    const val ACTION_RESUME = "com.kabirinvents.kabirlauncher.AUTOMATION_RESUME"
    const val EXTRA_RULE_ID = "automation_rule_id"
    const val EXTRA_REVERT_MODE_ID = "automation_revert_mode_id"
    const val EXTRA_EXPECTED_MODE_ID = "automation_expected_mode_id"
    private const val MAX_HISTORY = 30

    /** Cancel alarms created by older APKs and remove their saved routine state. */
    fun retire(context: Context) {
        val prefs = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        if (prefs.contains(PENDING_AUTOMATION_MODE_KEY)) edit.remove(HomeModeRepository.KEY_PENDING_MODE)
        prefs.all.keys.filter { it.startsWith("automation_") }.forEach { edit.remove(it) }
        edit.apply()
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        listOf(99412 to ACTION_ALARM, 99413 to ACTION_REVERT, 99414 to ACTION_RESUME).forEach { (code, action) ->
            val intent = Intent().setClassName(context.packageName, "${context.packageName}.AutomationEventReceiver").setAction(action)
            val pending = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pending != null) { alarms.cancel(pending); pending.cancel() }
        }
    }

    fun encode(rules: List<AutomationRule>): String = JSONArray().apply {
        rules.take(50).forEach { rule -> put(JSONObject().put("id", rule.id).put("name", rule.name).put("trigger", rule.trigger.name).put("mode", rule.modeId).put("enabled", rule.enabled).put("days", JSONArray(rule.days.sorted())).put("minute", rule.minuteOfDay).put("app", rule.appKey).put("apps", JSONArray(rule.selectedApps().sorted())).put("battery", rule.batteryThreshold).put("duration", rule.durationMinutes)) }
    }.toString()
    fun decode(raw: String?): List<AutomationRule> = runCatching {
        val rows = JSONArray(raw ?: "[]")
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = row.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = row.optString("name").trim().take(32).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val trigger = runCatching { AutomationTrigger.valueOf(row.optString("trigger")) }.getOrNull() ?: return@mapNotNull null
            val mode = row.optString("mode").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val dayRows = row.optJSONArray("days") ?: JSONArray()
            val days = (0 until dayRows.length()).map { dayRows.optInt(it) }.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
            val appRows = row.optJSONArray("apps")
            val appKeys = appRows?.let { values -> (0 until values.length()).map { values.optString(it) }.filter { it.isNotBlank() }.toSet() }.orEmpty()
            val minute = row.optInt("minute", 8 * 60).coerceIn(0, 1439)
            AutomationRule(id, name, trigger, mode, row.optBoolean("enabled", true), days, minute, row.optString("app"), row.optInt("battery", 20).coerceIn(5, 90), row.optInt("duration", 0).coerceIn(0, 1440), appKeys)
        }.distinctBy { it.id }.take(50)
    }.getOrDefault(emptyList())

}
