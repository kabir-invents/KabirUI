package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

internal object HomeModeSwitchState {
    var switchingToName by mutableStateOf<String?>(null)
}

private const val HOME_MODE_SWITCH_MIN_OVERLAY_MS = 160L

internal fun MainActivity.releaseIconIfUnused(uri: String) {
    if (!homeModeRepository.iconUriStillUsed(uri)) {
        runCatching { contentResolver.releasePersistableUriPermission(android.net.Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
}

internal fun MainActivity.createHomeMode(name: String, appKeys: List<String> = emptyList(), preview: ((HomeMode) -> Unit)? = null): String? {
    val clean = name.trim()
    val selectedApps = appKeys.distinctBy { it.substringBefore('/') }
        .filter { key -> apps.any { it.key == key } }
        .take(14)
    when {
        clean.isBlank() -> return "Enter a name for this mode."
        clean.length > 24 -> return "Keep the name to 24 characters or fewer."
        homeModes.size >= HomeModeRepository.MAX_MODES -> return "You can have up to ${HomeModeRepository.MAX_MODES} home modes."
        homeModes.any { it.name.equals(clean, true) } -> return "A mode already uses that name."
        appKeys.isNotEmpty() && selectedApps.isEmpty() -> return "Choose at least one installed app."
    }
    save()
    val created = homeModeRepository.create(clean, selectedApps) ?: return "This mode could not be created."
    if (preview == null) activateHomeMode(created.id) else {
        homeModeRevision++
        preview(created)
    }
    return null
}

internal fun MainActivity.cloneActiveHomeMode(name: String, preview: ((HomeMode) -> Unit)? = null): String? {
    val clean = name.trim()
    when {
        clean.isBlank() -> return "Enter a name for this mode."
        clean.length > 24 -> return "Keep the name to 24 characters or fewer."
        homeModes.size >= HomeModeRepository.MAX_MODES -> return "You can have up to ${HomeModeRepository.MAX_MODES} home modes."
        homeModes.any { it.name.equals(clean, true) } -> return "A mode already uses that name."
    }
    save()
    val source = homeModeRepository.activeMode() ?: return "This mode could not be copied."
    val created = homeModeRepository.createClone(clean, source.id) ?: return "This mode could not be copied."
    if (preview == null) activateHomeMode(created.id) else {
        homeModeRevision++
        preview(created)
    }
    return null
}

internal fun MainActivity.applyAppsToActiveHomeMode(appKeys: List<String>): String? {
    val selectedApps = appKeys.distinctBy { it.substringBefore('/') }
        .filter { key -> apps.any { it.key == key } }
        .take(14)
    if (selectedApps.isEmpty()) return "Choose at least one installed app."
    val layout = LauncherWorkspaceStore.forApps(selectedApps, columns, rows)
    val before = captureHomeEdit()
    items.clear()
    items.addAll(layout.items)
    dock.clear()
    dock.addAll(layout.dock)
    save()
    recordHomeEdit(before)
    return null
}

private fun MainActivity.authorizeHomeModeChange(id: String, change: (verifiedPrivate: Boolean) -> Unit) {
    val mode = homeModes.firstOrNull { it.id == id } ?: return
    if (!mode.isPrivate) {
        change(false)
    } else if (!canAuthenticateHiddenApps()) {
        message(uiString(R.string.private_home_auth_unavailable))
    } else {
        authenticateLauncherAction(uiString(R.string.private_home_mode), mode.name) { authenticated ->
            if (authenticated) change(true)
        }
    }
}

internal fun MainActivity.renameHomeMode(id: String, name: String, onComplete: (String?) -> Unit) {
    authorizeHomeModeChange(id) { verified -> onComplete(renameHomeModeAfterVerification(id, name, verified)) }
}

private fun MainActivity.renameHomeModeAfterVerification(id: String, name: String, verifiedPrivate: Boolean): String? {
    val clean = name.trim()
    when {
        clean.isBlank() -> return "Enter a name for this mode."
        clean.length > 24 -> return "Keep the name to 24 characters or fewer."
        homeModes.any { it.id != id && it.name.equals(clean, true) } -> return "A mode already uses that name."
    }
    if (!homeModeRepository.rename(id, clean, allowPrivate = verifiedPrivate)) return "This mode could not be renamed."
    homeModeRevision++
    return null
}

internal fun MainActivity.activateHomeMode(id: String, scheduled: Boolean = false, smartTrigger: Boolean = false, recordUndo: Boolean = true) {
    if (id == activeHomeModeId) {
        if (!smartTrigger) SmartHomeModeEngine.noteManualSelection(this)
        homeModeRepository.clearPendingSchedule()
        getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(SmartHomeModeEngine.KEY_PENDING_SMART).apply()
        pendingScheduledModeId = null
        return
    }
    val target = homeModes.firstOrNull { it.id == id } ?: return
    if (target.isPrivate) {
        if (scheduled || smartTrigger) {
            homeModeRepository.clearPendingSchedule()
            pendingScheduledModeId = null
            return
        }
        if (!canAuthenticateHiddenApps()) {
            message(uiString(R.string.private_home_auth_unavailable))
            return
        }
        authenticateLauncherAction(uiString(R.string.private_home_mode), target.name) { success ->
            if (success) switchHomeMode(id, verifiedPrivate = true, recordUndo = recordUndo)
        }
    } else switchHomeMode(id, smartTrigger = smartTrigger, recordUndo = recordUndo)
}

internal val MainActivity.undoHomeModeTarget: HomeMode?
    get() {
        val id = homeModeRepository.undoModeId() ?: return null
        return homeModes.firstOrNull { it.id == id && it.id != activeHomeModeId }
    }

internal fun MainActivity.undoHomeModeSwitch() {
    val previousId = homeModeRepository.undoModeId() ?: return
    homeModeRepository.clearUndoModeId()
    activateHomeMode(previousId, recordUndo = false)
}

internal fun MainActivity.dismissHomeModeUndo() {
    homeModeRepository.clearUndoModeId()
    homeModeRevision++
}

private fun MainActivity.switchHomeMode(id: String, verifiedPrivate: Boolean = false, smartTrigger: Boolean = false, recordUndo: Boolean = true) {
    val previousId = activeHomeModeId
    val targetName = homeModes.firstOrNull { it.id == id }?.name
    if (!smartTrigger) SmartHomeModeEngine.noteManualSelection(this)
    HomeModeSwitchState.switchingToName = targetName
    clearHomeEditHistory()
    save()
    val mode = homeModeRepository.activate(id, allowPrivate = verifiedPrivate)
    if (mode == null) {
        HomeModeSwitchState.switchingToName = null
        return
    }
    if (recordUndo && previousId.isNotBlank() && previousId != id) {
        homeModeRepository.setUndoModeId(previousId)
    } else if (!recordUndo) {
        homeModeRepository.clearUndoModeId()
    }
    pendingScheduledModeId = null
    finishHomeModeSwitch(mode)
}

private fun MainActivity.finishHomeModeSwitch(mode: HomeMode) {
    HomeModeSwitchState.switchingToName = mode.name
    lifecycleScope.launch {
        try {
            val startedAt = SystemClock.elapsedRealtime()
            withContext(Dispatchers.IO) { homeModeRepository.restoreWallpaper(mode) }
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            if (elapsed < HOME_MODE_SWITCH_MIN_OVERLAY_MS) {
                delay(HOME_MODE_SWITCH_MIN_OVERLAY_MS - elapsed)
            }
            homeModeRevision++
            if (isFinishing || isDestroyed) {
                HomeModeSwitchState.switchingToName = null
            } else {
                recreate()
            }
        } catch (e: Exception) {
            HomeModeSwitchState.switchingToName = null
            throw e
        }
    }
}

internal fun MainActivity.applyPendingScheduledMode() {
    if (!isKabirUiModuleInstalled("home_modes")) {
        homeModeRepository.clearPendingSchedule()
        getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(SmartHomeModeEngine.KEY_PENDING_SMART).apply()
        pendingScheduledModeId = null
        return
    }
    if (homeInteractionActive) return
    val pending = homeModeRepository.pendingScheduledModeId()
    if (pending == null) {
        getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(SmartHomeModeEngine.KEY_PENDING_SMART).apply()
        pendingScheduledModeId = null
        return
    }
    if (pending == activeHomeModeId) {
        homeModeRepository.clearPendingSchedule()
        pendingScheduledModeId = null
        return
    }
    val smartTrigger = getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        .getBoolean(SmartHomeModeEngine.KEY_PENDING_SMART, false)
    if (smartTrigger) getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).edit()
        .remove(SmartHomeModeEngine.KEY_PENDING_SMART).apply()
    activateHomeMode(pending, scheduled = true, smartTrigger = smartTrigger)
}

internal fun MainActivity.deleteHomeMode(id: String, onComplete: (String?) -> Unit = {}) {
    authorizeHomeModeChange(id) { verified -> onComplete(deleteHomeModeAfterVerification(id, verified)) }
}

private fun MainActivity.deleteHomeModeAfterVerification(id: String, verifiedPrivate: Boolean): String? {
    if (homeModes.size <= 1) return "Keep at least one home mode."
    val removed = homeModes.firstOrNull { it.id == id } ?: return "This mode could not be found."
    if (!removed.isPrivate && homeModes.none { it.id != id && !it.isPrivate }) {
        return uiString(R.string.keep_one_public_home_mode)
    }
    val wasActive = id == activeHomeModeId
    if (wasActive) save()
    val deleted = homeModeRepository.delete(id, allowPrivate = verifiedPrivate) ?: return "This mode could not be deleted."
    val remainingWidgets = homeModes.flatMap { homeModeRepository.widgetIds(it) }.toSet()
    homeModeRepository.widgetIds(deleted).filterNot { it in remainingWidgets }.forEach { runCatching { widgetHost.deleteAppWidgetId(it) } }
    val remainingIcons = homeModes.flatMap { homeModeRepository.iconUris(it) }.toSet()
    homeModeRepository.iconUris(deleted).filterNot { it in remainingIcons }.forEach { releaseIconIfUnused(it) }
    HomeModeScheduler.reschedule(this)
    pendingScheduledModeId = homeModeRepository.pendingScheduledModeId()
    if (wasActive) {
        val fallback = homeModeRepository.activeMode() ?: return "Another mode could not be opened."
        finishHomeModeSwitch(fallback)
    } else homeModeRevision++
    return null
}

internal fun MainActivity.addModeSchedule(modeId: String, days: Set<Int>, minuteOfDay: Int): String? {
    val rule = ModeSchedule(UUID.randomUUID().toString(), modeId, days, minuteOfDay)
    val error = HomeModeRules.scheduleError(rule, homeModeSchedules, homeModes.map { it.id }.toSet())
    if (error != null) return error
    homeModeRepository.saveSchedules(homeModeSchedules + rule)
    homeModeRevision++
    return null
}

internal fun MainActivity.removeModeSchedule(id: String) {
    homeModeRepository.saveSchedules(homeModeSchedules.filterNot { it.id == id })
    homeModeRevision++
}

internal fun MainActivity.setModeScheduleEnabled(id: String, enabled: Boolean) {
    val error = homeModeRepository.setScheduleEnabled(id, enabled)
    if (error != null) {
        message(error)
        return
    }
    homeModeRevision++
}

internal fun MainActivity.modeWidgetCount(mode: HomeMode): Int = homeModeRepository.widgetIds(mode).size
