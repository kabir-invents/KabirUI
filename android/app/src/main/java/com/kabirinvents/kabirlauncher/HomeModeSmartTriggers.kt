package com.kabirinvents.kabirlauncher

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.CalendarContract
import android.util.Base64
import android.app.AlarmManager
import android.app.PendingIntent
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

internal enum class SmartHomeTriggerKind { WIFI, BLUETOOTH, CALENDAR }

internal data class SmartHomeTrigger(
    val id: String = UUID.randomUUID().toString(),
    val kind: SmartHomeTriggerKind,
    val targetId: String,
    val targetLabel: String,
    val modeId: String,
    val returnModeId: String,
    val enabled: Boolean = true
)

internal data class SmartHomeTriggerTarget(val id: String, val label: String)

/** User-selected trigger identifiers are sealed with Android Keystore and remain device-local. */
internal object SmartHomeTriggerStore {
    private const val RULES_KEY = "home_mode_smart_triggers_v1"
    private const val CIPHER_ID = "home_mode_smart_triggers"
    private const val CIPHER_PURPOSE = "rules"
    private const val MAX_RULES = 32

    fun read(context: Context): List<SmartHomeTrigger> {
        val encoded = prefs(context).getString(RULES_KEY, null) ?: return emptyList()
        return runCatching {
            val sealed = Base64.decode(encoded, Base64.NO_WRAP)
            val raw = PrivateModeCipher.openBytes(CIPHER_ID, CIPHER_PURPOSE, sealed).toString(Charsets.UTF_8)
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val row = array.optJSONObject(index) ?: return@mapNotNull null
                val kind = runCatching { SmartHomeTriggerKind.valueOf(row.optString("kind")) }.getOrNull() ?: return@mapNotNull null
                val id = row.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val targetId = row.optString("targetId").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val modeId = row.optString("modeId").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val returnModeId = row.optString("returnModeId").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val targetLabel = row.optString("targetLabel").take(80).ifBlank { targetId.take(48) }
                SmartHomeTrigger(id, kind, targetId, targetLabel, modeId, returnModeId, row.optBoolean("enabled", true))
            }.distinctBy { it.id }.take(MAX_RULES)
        }.getOrDefault(emptyList())
    }

    fun write(context: Context, rules: List<SmartHomeTrigger>): Boolean {
        val raw = JSONArray().apply {
            rules.take(MAX_RULES).forEach { rule ->
                put(JSONObject()
                    .put("id", rule.id)
                    .put("kind", rule.kind.name)
                    .put("targetId", rule.targetId)
                    .put("targetLabel", rule.targetLabel)
                    .put("modeId", rule.modeId)
                    .put("returnModeId", rule.returnModeId)
                    .put("enabled", rule.enabled))
            }
        }.toString()
        val sealed = PrivateModeCipher.sealBytes(CIPHER_ID, CIPHER_PURPOSE, raw.toByteArray(Charsets.UTF_8))
        val committed = prefs(context).edit().putString(RULES_KEY, Base64.encodeToString(sealed, Base64.NO_WRAP)).commit()
        if (committed) SmartHomeTriggerScheduler.sync(context)
        return committed
    }

    fun pruneModes(context: Context, validModeIds: Set<String>) {
        val current = read(context)
        val retained = current.filter { it.modeId in validModeIds && it.returnModeId in validModeIds }
        if (retained.size != current.size) write(context, retained)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
}

internal object SmartHomeTriggerSignals {
    private val calendarPermission = Manifest.permission.READ_CALENDAR
    private val bluetoothPermission = Manifest.permission.BLUETOOTH_CONNECT

    fun requiredPermission(kind: SmartHomeTriggerKind): String? = when (kind) {
        SmartHomeTriggerKind.WIFI -> null
        SmartHomeTriggerKind.BLUETOOTH -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) bluetoothPermission else null
        SmartHomeTriggerKind.CALENDAR -> calendarPermission
    }

    fun hasPermission(context: Context, kind: SmartHomeTriggerKind): Boolean {
        val permission = requiredPermission(kind) ?: return true
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("DEPRECATION")
    fun isWifiConnected(context: Context): Boolean = runCatching {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        // Inspect all current networks so an active VPN does not hide its underlying Wi-Fi transport.
        connectivity.allNetworks.any { network ->
            connectivity.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
    }.getOrDefault(false)

    fun isBluetoothConnected(context: Context): Boolean {
        if (!hasPermission(context, SmartHomeTriggerKind.BLUETOOTH)) return false
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return false
        val profiles = buildList {
            add(BluetoothProfile.A2DP)
            add(BluetoothProfile.HEADSET)
            add(BluetoothProfile.GATT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(BluetoothProfile.HEARING_AID)
            if (Build.VERSION.SDK_INT >= 33) add(BluetoothProfile.LE_AUDIO)
        }
        return profiles.any { profile -> runCatching { manager.getConnectedDevices(profile).isNotEmpty() }.getOrDefault(false) }
    }

    fun calendars(context: Context): List<SmartHomeTriggerTarget> {
        if (!hasPermission(context, SmartHomeTriggerKind.CALENDAR)) return emptyList()
        return runCatching {
            val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE}=1",
                null,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIndex = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                buildList {
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idIndex).toString()
                        val name = cursor.getString(nameIndex)?.takeIf(String::isNotBlank) ?: continue
                        add(SmartHomeTriggerTarget(id, name.take(80)))
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    fun activeCalendarIds(context: Context, now: Long = System.currentTimeMillis()): Set<String> {
        if (!hasPermission(context, SmartHomeTriggerKind.CALENDAR)) return emptySet()
        return runCatching {
            val projection = arrayOf(CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END)
            CalendarContract.Instances.query(context.contentResolver, projection, now - TimeUnit.DAYS.toMillis(1), now + TimeUnit.DAYS.toMillis(1))?.use { cursor ->
                val calendarIndex = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
                if (calendarIndex < 0 || beginIndex < 0 || endIndex < 0) return@use emptySet()
                buildSet {
                    while (cursor.moveToNext()) {
                        if (cursor.getLong(beginIndex) <= now && cursor.getLong(endIndex) > now) add(cursor.getLong(calendarIndex).toString())
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptySet())
    }

    fun nextCalendarBoundary(context: Context, now: Long = System.currentTimeMillis()): Long? {
        if (!hasPermission(context, SmartHomeTriggerKind.CALENDAR)) return null
        val selectedCalendars = SmartHomeTriggerStore.read(context)
            .filter { it.enabled && it.kind == SmartHomeTriggerKind.CALENDAR }
            .map { it.targetId }
            .toSet()
        if (selectedCalendars.isEmpty()) return null
        return runCatching {
            val projection = arrayOf(CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END)
            CalendarContract.Instances.query(
                context.contentResolver,
                projection,
                now - TimeUnit.DAYS.toMillis(1),
                now + TimeUnit.DAYS.toMillis(30)
            )?.use { cursor ->
                val calendarIndex = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
                if (calendarIndex < 0 || beginIndex < 0 || endIndex < 0) return@use null
                var next: Long? = null
                while (cursor.moveToNext()) {
                    if (cursor.getLong(calendarIndex).toString() !in selectedCalendars) continue
                    val begin = cursor.getLong(beginIndex)
                    val end = cursor.getLong(endIndex)
                    listOf(begin, end).filter { it > now }.minOrNull()?.let { boundary ->
                        val currentNext = next
                        if (currentNext == null || boundary < currentNext) next = boundary
                    }
                }
                next
            }
        }.getOrNull()
    }
}

/** Evaluates encrypted, device-local rules. Mode changes are queued for the launcher UI to apply. */
internal object SmartHomeModeEngine {
    const val KEY_PENDING_SMART = "home_mode_smart_pending_v1"
    private const val KEY_ACTIVE_RULE = "home_mode_smart_active_rule_v1"
    private const val KEY_BASE_MODE = "home_mode_smart_base_mode_v1"
    private const val KEY_AUTO_MODE = "home_mode_smart_auto_mode_v1"
    private const val KEY_MANUAL_OVERRIDE = "home_mode_smart_manual_override_v1"
    private const val KEY_LAST_MATCH_SIGNATURE = "home_mode_smart_last_signature_v1"
    private const val MAX_PENDING_BROADCAST = "com.kabirinvents.kabirlauncher.HOME_MODE_PENDING"

    fun evaluate(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        if (!isHomeModesEnabled(appContext)) return
        val modes = HomeModeRepository(appContext).modes()
        val publicModes = modes.filterNot { it.isPrivate }.associateBy { it.id }
        val rules = SmartHomeTriggerStore.read(appContext).filter { it.enabled && it.modeId in publicModes && it.returnModeId in publicModes }
        val wifi = rules.any { it.kind == SmartHomeTriggerKind.WIFI } && SmartHomeTriggerSignals.isWifiConnected(appContext)
        val bluetooth = rules.any { it.kind == SmartHomeTriggerKind.BLUETOOTH } && SmartHomeTriggerSignals.isBluetoothConnected(appContext)
        val calendars = if (rules.any { it.kind == SmartHomeTriggerKind.CALENDAR }) SmartHomeTriggerSignals.activeCalendarIds(appContext) else emptySet()
        val matches = rules.filter { rule ->
            when (rule.kind) {
                SmartHomeTriggerKind.WIFI -> wifi
                SmartHomeTriggerKind.BLUETOOTH -> bluetooth
                SmartHomeTriggerKind.CALENDAR -> rule.targetId in calendars
            }
        }
        val signature = matches.map { it.id }.sorted().joinToString("|")
        prefs.edit().putString(KEY_LAST_MATCH_SIGNATURE, signature).apply()
        val queuedMode = prefs.getString(HomeModeRepository.KEY_PENDING_MODE, null)
        val queuedModeIsSmart = prefs.getBoolean(KEY_PENDING_SMART, false)
        // A time schedule is an explicit choice and must not be replaced by a context rule.
        if (queuedMode != null && !queuedModeIsSmart) {
            prefs.edit()
                .putString(KEY_MANUAL_OVERRIDE, signature)
                .remove(KEY_ACTIVE_RULE)
                .remove(KEY_BASE_MODE)
                .remove(KEY_AUTO_MODE)
                .apply()
            return
        }
        val override = prefs.getString(KEY_MANUAL_OVERRIDE, null)
        if (override != null) {
            if (override == signature) return
            prefs.edit().remove(KEY_MANUAL_OVERRIDE).apply()
        }

        val activeRuleId = prefs.getString(KEY_ACTIVE_RULE, null)
        val activeRule = matches.firstOrNull { it.id == activeRuleId }
        val winner = activeRule ?: matches.firstOrNull()
        val repository = HomeModeRepository(appContext)
        val persistedCurrentId = repository.activeId()
        val pendingModeId = prefs.getString(HomeModeRepository.KEY_PENDING_MODE, null)
            ?.takeIf { prefs.getBoolean(KEY_PENDING_SMART, false) }
        val currentId = pendingModeId ?: persistedCurrentId
        if (winner == null) {
            val autoModeId = prefs.getString(KEY_AUTO_MODE, null)
            val baseModeId = prefs.getString(KEY_BASE_MODE, null)
            if (autoModeId != null && currentId == autoModeId && baseModeId != null && baseModeId in publicModes && baseModeId != currentId) {
                queueMode(appContext, baseModeId)
            }
            clearActiveState(prefs)
            return
        }

        val currentStillAutomatic = currentId == prefs.getString(KEY_AUTO_MODE, null)
        val baseModeId = when {
            activeRuleId == null -> winner.returnModeId
            currentStillAutomatic -> prefs.getString(KEY_BASE_MODE, null)?.takeIf { it in publicModes } ?: winner.returnModeId
            else -> currentId.takeIf { it in publicModes && it != winner.modeId } ?: winner.returnModeId
        }
        prefs.edit()
            .putString(KEY_ACTIVE_RULE, winner.id)
            .putString(KEY_BASE_MODE, baseModeId)
            .putString(KEY_AUTO_MODE, winner.modeId)
            .apply()
        if (currentId != winner.modeId) queueMode(appContext, winner.modeId)
    }

    /** A manual or time-scheduled choice wins until the set of matching rules changes. */
    fun noteManualSelection(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        val signature = prefs.getString(KEY_LAST_MATCH_SIGNATURE, "").orEmpty()
        clearActiveState(prefs)
        val editor = prefs.edit().remove(KEY_MANUAL_OVERRIDE)
        if (prefs.getBoolean(KEY_PENDING_SMART, false)) editor.remove(HomeModeRepository.KEY_PENDING_MODE).remove(KEY_PENDING_SMART)
        if (signature.isNotEmpty()) editor.putString(KEY_MANUAL_OVERRIDE, signature)
        editor.apply()
    }

    fun pause(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .remove(KEY_ACTIVE_RULE)
            .remove(KEY_BASE_MODE)
            .remove(KEY_AUTO_MODE)
            .remove(KEY_MANUAL_OVERRIDE)
            .remove(KEY_LAST_MATCH_SIGNATURE)
        if (prefs.getBoolean(KEY_PENDING_SMART, false)) {
            editor.remove(HomeModeRepository.KEY_PENDING_MODE)
                .remove(KEY_PENDING_SMART)
        }
        editor.apply()
    }

    private fun queueMode(context: Context, modeId: String) {
        val prefs = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        if (prefs.getString(HomeModeRepository.KEY_PENDING_MODE, null) == modeId && prefs.getBoolean(KEY_PENDING_SMART, false)) return
        prefs.edit().putString(HomeModeRepository.KEY_PENDING_MODE, modeId).putBoolean(KEY_PENDING_SMART, true).apply()
        context.sendBroadcast(Intent(MAX_PENDING_BROADCAST).setPackage(context.packageName))
    }

    private fun clearActiveState(prefs: android.content.SharedPreferences) {
        prefs.edit().remove(KEY_ACTIVE_RULE).remove(KEY_BASE_MODE).remove(KEY_AUTO_MODE).apply()
    }

    private fun isHomeModesEnabled(context: Context): Boolean = KabirUiFeatureModules.decode(
        context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(KabirUiFeatureModules.PREF_KEY, null)
    ).contains("home_modes")
}

internal object SmartHomeTriggerScheduler {
    private const val PERIODIC_NAME = "home_mode_smart_trigger_periodic"
    private const val ONCE_NAME = "home_mode_smart_trigger_check"
    private const val CALENDAR_BOUNDARY_REQUEST = 8278
    const val ACTION_CALENDAR_BOUNDARY = "com.kabirinvents.kabirlauncher.SMART_HOME_CALENDAR_BOUNDARY"

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val manager = WorkManager.getInstance(appContext)
        val featureEnabled = KabirUiFeatureModules.decode(appContext.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(KabirUiFeatureModules.PREF_KEY, null)).contains("home_modes")
        if (!featureEnabled) {
            manager.cancelUniqueWork(ONCE_NAME)
            manager.cancelUniqueWork(PERIODIC_NAME)
            cancelCalendarBoundary(appContext)
            SmartHomeModeEngine.pause(appContext)
            return
        }
        val hasRules = SmartHomeTriggerStore.read(appContext).any { it.enabled }
        if (!hasRules) {
            manager.cancelUniqueWork(PERIODIC_NAME)
            cancelCalendarBoundary(appContext)
            evaluateSoon(appContext)
            return
        }
        val periodic = PeriodicWorkRequestBuilder<SmartHomeTriggerWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
            .build()
        manager.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, periodic)
        evaluateSoon(appContext)
    }

    fun rescheduleCalendarBoundary(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val pending = calendarBoundaryPendingIntent(appContext)
        alarmManager.cancel(pending)
        val nextAt = SmartHomeTriggerSignals.nextCalendarBoundary(appContext) ?: return
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt, pending)
    }

    private fun cancelCalendarBoundary(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(calendarBoundaryPendingIntent(context))
    }

    private fun calendarBoundaryPendingIntent(context: Context) = PendingIntent.getBroadcast(
        context,
        CALENDAR_BOUNDARY_REQUEST,
        Intent(context, SmartHomeTriggerSignalReceiver::class.java).setAction(ACTION_CALENDAR_BOUNDARY),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun evaluateSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<SmartHomeTriggerWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(ONCE_NAME, ExistingWorkPolicy.REPLACE, request)
    }
}

internal class SmartHomeTriggerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = runCatching {
        SmartHomeModeEngine.evaluate(applicationContext)
        SmartHomeTriggerScheduler.rescheduleCalendarBoundary(applicationContext)
        Result.success()
    }.getOrElse { Result.retry() }
}

internal class SmartHomeTriggerSignalReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) SmartHomeTriggerScheduler.sync(context)
        else SmartHomeTriggerScheduler.evaluateSoon(context)
    }
}
