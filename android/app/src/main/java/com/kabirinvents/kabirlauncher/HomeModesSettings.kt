package com.kabirinvents.kabirlauncher

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.text.DateFormatSymbols
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class PrivateModeToggleController(
    private val onRequest: (modeId: String, showIntro: Boolean) -> Unit
) {
    fun request(modeId: String, showIntro: Boolean) = onRequest(modeId, showIntro)
}

@Composable
private fun rememberPrivateModeToggleController(
    a: MainActivity,
    modes: List<HomeMode>
): PrivateModeToggleController {
    var privateIntroModeId by remember { mutableStateOf<String?>(null) }

    fun requestPrivateModeToggle(modeId: String, showIntro: Boolean) {
        val mode = a.homeModeRepository.modes().firstOrNull { it.id == modeId } ?: return
        val enabling = !mode.isPrivate
        if (!a.canAuthenticateHiddenApps()) {
            a.message(uiString(R.string.private_home_auth_unavailable))
            return
        }
        if (enabling && a.homeModeRepository.modes().none { it.id != mode.id && !it.isPrivate }) {
            a.message(uiString(R.string.keep_one_public_home_mode))
            return
        }
        if (enabling && showIntro) {
            privateIntroModeId = mode.id
            return
        }
        a.authenticateLauncherAction(uiString(R.string.private_home_mode), mode.name) { authenticated ->
            if (authenticated && a.homeModeRepository.setModePrivate(mode.id, enabling, allowPrivate = true)) {
                a.homeModeRevision++
            }
        }
    }

    privateIntroModeId?.let { modeId ->
        modes.firstOrNull { it.id == modeId }?.let { mode ->
            AlertDialog(
                onDismissRequest = { privateIntroModeId = null },
                title = { Text(uiString(R.string.private_home_intro_title)) },
                text = { Text(uiString(R.string.private_home_intro_message)) },
                confirmButton = {
                    PineGlassButton(onClick = {
                        privateIntroModeId = null
                        requestPrivateModeToggle(mode.id, showIntro = false)
                    }) { Text(uiString(R.string.private_home_intro_turn_on)) }
                },
                dismissButton = {
                    PineGlassSecondaryButton(onClick = { privateIntroModeId = null }) { Text(uiString(R.string.cancel)) }
                },
                modifier = Modifier.testTag("private_home_intro")
            )
        }
    }

    return remember(a, modes) { PrivateModeToggleController(::requestPrivateModeToggle) }
}

@Composable
internal fun HomeModeSelector(a: MainActivity, modifier: Modifier = Modifier, onManage: () -> Unit) {
    val revision = a.homeModeRevision
    val modes = remember(revision) { a.homeModes }
    var expanded by remember { mutableStateOf(false) }
    val privateModeToggle = rememberPrivateModeToggleController(a, modes)

    androidx.compose.foundation.layout.Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Surface(
            modifier = Modifier.heightIn(min=48.dp).clickable { expanded = true }
                .semantics { contentDescription = uiFormat(R.string.current_home_mode_accessibility, "name" to a.activeHomeModeName) },
            shape = RoundedCornerShape(17.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .16f))
        ) {
            Row(Modifier.padding(start = 12.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(a.activeHomeModeName, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontSize = 13.sp)
                Text("▾", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            modes.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(if (mode.id == a.activeHomeModeId) "✓  ${mode.name}" else mode.name, maxLines = 1) },
                    trailingIcon = if (mode.isPrivate) { { Text(uiString(R.string.private_home_mode)) } } else null,
                    onClick = { expanded = false; if (mode.id != a.activeHomeModeId) a.activateHomeMode(mode.id) },
                    modifier = Modifier.testTag("home_mode_quick_switch_${mode.id}")
                )
            }
            DropdownMenuItem(
                text = { Text(uiString(R.string.private_home_mode)) },
                trailingIcon = { Switch(checked = modes.any { it.id == a.activeHomeModeId && it.isPrivate }, onCheckedChange = null) },
                onClick = {
                    expanded = false
                    val mode = modes.firstOrNull { it.id == a.activeHomeModeId }
                    mode?.let { privateModeToggle.request(it.id, showIntro = !it.isPrivate) }
                },
                modifier = Modifier.testTag("home_mode_private")
            )
            DropdownMenuItem(text = { Text(uiString(R.string.manage_modes)) }, onClick = { expanded = false; onManage() }, modifier = Modifier.testTag("home_mode_manage"))
        }
    }
}

@Composable
internal fun EmptyHomeModeWelcome(onSetup: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val compact = LocalConfiguration.current.screenHeightDp < 450 || LocalConfiguration.current.fontScale >= 1.6f
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = KabirDesign.shape(KabirDesign.Radii.md),
        color = KabirDesign.glassFill,
        border = KabirDesign.glassStrokeSoft
    ) {
        Column(
            Modifier.padding(if (compact) 12.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
        ) {
            Text(uiString(R.string.home_mode_label), fontSize=if (compact) 11.sp else 12.sp, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.primary)
            Text(uiString(R.string.choose_apps_for_home), style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
            Text(
                uiString(R.string.home_mode_apps_help),
                fontSize = if (compact) 12.sp else 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            PineGlassButton(onClick = onSetup, modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 44.dp else 48.dp).padding(top = 2.dp), shape = KabirDesign.shape(KabirDesign.Radii.sm)) {
                Text(uiString(R.string.choose_apps))
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = if (compact) 40.dp else 44.dp)) { Text(uiText("Later")) }
        }
    }
}

@Composable
internal fun HomeModeAppSetupDialog(
    a: MainActivity,
    creatingMode: Boolean,
    onDismiss: () -> Unit,
    onFinish: (String, List<String>) -> String?
) {
    var modeName by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var suggestionsLoading by remember { mutableStateOf(false) }
    var suggestionsLoaded by remember { mutableStateOf(false) }
    var userChangedSelection by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf(emptyList<String>()) }
    val apps = remember(a.apps, a.hiddenApps.toList()) {
        a.apps.filter { it.key !in a.hiddenApps && it.key.substringBefore('/') != a.packageName }
    }
    val filteredApps = remember(apps, query) {
        apps.filter { it.label.contains(query, ignoreCase = true) || a.appLabel(it).contains(query, ignoreCase = true) }
            .sortedBy { a.appLabel(it).lowercase() }
    }

    LaunchedEffect(apps) {
        if (!suggestionsLoaded && apps.isNotEmpty()) {
            suggestionsLoading = true
            val suggested = runCatching { withContext(Dispatchers.IO) { a.suggestApps(apps, 8) } }.getOrDefault(emptyList())
            if (!userChangedSelection) selectedKeys = suggested
            suggestionsLoading = false
            suggestionsLoaded = suggested.isNotEmpty()
        }
    }

    fun toggleApp(key: String) {
        userChangedSelection = true
        selectedKeys = if (key in selectedKeys) selectedKeys - key else if (selectedKeys.size < 14) selectedKeys + key else selectedKeys
        error = null
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(.94f).fillMaxHeight(.9f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .18f)),
            tonalElevation = 4.dp
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(uiText(if (creatingMode) "Set up a home mode" else "Choose apps for this home"), style = MaterialTheme.typography.titleLarge)
                Text(
                    uiString(R.string.choose_mode_apps_limit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (creatingMode) {
                    OutlinedTextField(
                        value = modeName,
                        onValueChange = { modeName = it.take(24); error = null },
                        label = { Text(uiString(R.string.mode_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("home_mode_name")
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(uiString(R.string.mode_selected_count, selectedKeys.size), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    if (suggestionsLoading) LinearProgressIndicator(Modifier.size(width = 48.dp, height = 3.dp))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(uiString(R.string.search_apps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (apps.isEmpty()) {
                    if (AppCatalog.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else Text(uiString(R.string.no_installed_apps_available), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (apps.isNotEmpty() && filteredApps.isEmpty()) Text(uiString(R.string.no_apps_match_this_search), color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filteredApps, key = { it.key }) { app ->
                        val checked = app.key in selectedKeys
                        val canSelect = checked || selectedKeys.size < 14
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .45f) else Color.Transparent)
                                .clickable(enabled = canSelect) { toggleApp(app.key) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(app, a.round, Modifier.size(38.dp))
                            Text(a.appLabel(app), Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(checked, onCheckedChange = null, enabled = canSelect)
                        }
                    }
                }
                error?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(uiString(R.string.cancel)) }
                    PineGlassButton(
                        onClick = { val result = onFinish(modeName, selectedKeys); error = result; if (result == null) onDismiss() },
                        enabled = selectedKeys.isNotEmpty() && (!creatingMode || modeName.isNotBlank()),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(if (creatingMode) "home_mode_create_confirm" else "home_mode_apps_confirm")
                    ) { Text(uiText(if (creatingMode) "Create mode" else "Add apps")) }
                }
            }
        }
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun HomeModesSettings(a: MainActivity, onSetupNewMode: () -> Unit = {}, preview: Boolean = false) {
    val revision = a.homeModeRevision
    val modes = if (preview) remember { listOf(HomeMode("example-everyday", "Everyday", "{}"), HomeMode("example-study", "Study", "{}")) }
        else remember(revision) { a.homeModes }
    val schedules = if (preview) remember { listOf(ModeSchedule("example-weekday", "example-study", setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY), 9 * 60)) }
        else remember(revision) { a.homeModeSchedules }
    var smartTriggers by remember(revision, preview) {
        mutableStateOf(
            if (preview) listOf(SmartHomeTrigger("example-wifi", SmartHomeTriggerKind.WIFI, "wifi", "", "example-study", "example-everyday"))
            else SmartHomeTriggerStore.read(a)
        )
    }
    var createChoiceOpen by remember { mutableStateOf(false) }
    var cloneOpen by remember { mutableStateOf(false) }
    var cloneName by remember { mutableStateOf("") }
    var cloneError by remember { mutableStateOf<String?>(null) }
    var editingMode by remember { mutableStateOf<HomeMode?>(null) }
    var comparing by remember { mutableStateOf<HomeMode?>(null) }
    comparing?.let { ModeLayoutComparison(a, it) { comparing = null } }
    var deletingMode by remember { mutableStateOf<HomeMode?>(null) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var smartTriggerOpen by remember { mutableStateOf(false) }
    val privateModeToggle = rememberPrivateModeToggleController(a, modes)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(uiString(R.string.mode_explainer), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!preview) {
            a.undoHomeModeTarget?.let { undoTarget ->
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("home_mode_undo_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = .14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .35f))
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(uiFormat(R.string.switched_to_mode, "name" to a.activeHomeModeName), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(uiFormat(R.string.tap_undo_to_restore_mode, "name" to undoTarget.name), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        PineGlassButton(
                            onClick = { a.undoHomeModeSwitch() },
                            modifier = Modifier.testTag("home_mode_undo_button")
                        ) { Text(uiString(R.string.undo_home_change_action)) }
                        TextButton(onClick = { a.dismissHomeModeUndo() }) { Text(uiText("×")) }
                    }
                }
            }
        }
        if (!preview) HomeModeSwitchSettings(a, modes)
        if (!preview) PineGlassButton(onClick = { createChoiceOpen = true }, enabled = modes.size < HomeModeRepository.MAX_MODES, modifier = Modifier.fillMaxWidth().testTag("home_mode_create")) {
            Text(if (modes.size < HomeModeRepository.MAX_MODES) uiString(R.string.new_home_mode) else uiFormat(R.string.home_modes_limit_reached, "count" to HomeModeRepository.MAX_MODES))
        }
        modes.forEachIndexed { index, mode ->
            val isActive = if (preview) index == 0 else mode.id == a.activeHomeModeId
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("home_mode_${mode.id}"),
                shape = RoundedCornerShape(20.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = .10f) else MaterialTheme.colorScheme.surface.copy(alpha = .55f),
                border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = .30f) else MaterialTheme.colorScheme.outline.copy(alpha = .18f))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (preview) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeModeSummary(mode.name, isActive, Modifier.weight(1f))
                        }
                        Text(uiFormat(R.string.home_mode_preview_summary, "appCount" to (if (index == 0) 6 else 4), "widgetCount" to 2), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LiveHomeModePreview(
                                a = a,
                                mode = mode,
                                height = 160.dp,
                                onClick = { comparing = mode }
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HomeModeSummary(mode.name, isActive, Modifier.fillMaxWidth())
                                Text(
                                    homeModeSummaryLine(mode),
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!isActive) {
                                    PineGlassButton(
                                        onClick = { a.activateHomeMode(mode.id) },
                                        modifier = Modifier.fillMaxWidth().testTag("home_mode_switch_${mode.id}")
                                    ) { Text(uiString(R.string.switch_to)) }
                                } else {
                                    PineGlassSecondaryButton(
                                        onClick = { comparing = mode },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(uiString(R.string.home_screen_preview)) }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { privateModeToggle.request(mode.id, showIntro = !mode.isPrivate) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = uiString(R.string.private_home_mode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = mode.isPrivate,
                                onCheckedChange = { privateModeToggle.request(mode.id, showIntro = !mode.isPrivate) },
                                modifier = Modifier
                                    .testTag("home_mode_private_${mode.id}")
                                    .semantics {
                                        contentDescription = "${mode.name}, ${uiString(R.string.private_home_mode)}"
                                    }
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = .10f))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!isActive) TextButton(onClick = { comparing = mode }) { Text(uiString(R.string.home_screen_preview)) }
                            TextButton(onClick = { editingMode = mode }, modifier = Modifier.testTag("home_mode_rename_${mode.id}")) { Text(uiString(R.string.rename)) }
                            if (modes.size > 1) TextButton(
                                onClick = { deletingMode = mode },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("home_mode_delete_${mode.id}")
                            ) { Text(uiString(R.string.delete)) }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(uiString(R.string.schedules), style = MaterialTheme.typography.titleMedium)
        Text(uiString(R.string.automatically_switch_modes_at_set_times_during_the_week), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!preview) PineGlassButton(onClick = { scheduleOpen = true }, enabled = modes.size > 1, modifier = Modifier.fillMaxWidth().testTag("home_mode_add_schedule")) {
            Text(uiString(if (modes.size > 1) R.string.add_schedule else R.string.mode_schedule_needs_two))
        }
        if (schedules.isEmpty() && modes.size > 1) Text(uiString(R.string.no_schedules_yet), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        schedules.forEach { schedule ->
            val targetName = modes.firstOrNull { it.id == schedule.modeId }?.name ?: uiString(R.string.unavailable_mode)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .45f)) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(targetName, style = MaterialTheme.typography.titleSmall)
                        Text("${schedule.daySummary()}, ${schedule.timeLabel(a)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!schedule.enabled) Text(uiString(R.string.settings_schedule_paused), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!preview) {
                        Switch(
                            checked = schedule.enabled,
                            onCheckedChange = { enabled -> a.setModeScheduleEnabled(schedule.id, enabled) },
                            modifier = Modifier
                                .testTag("home_mode_schedule_enabled_${schedule.id}")
                                .semantics {
                                    contentDescription = uiString(if (schedule.enabled) R.string.settings_pause_schedule else R.string.settings_resume_schedule)
                                    stateDescription = uiString(if (schedule.enabled) R.string.active else R.string.settings_schedule_paused)
                                }
                        )
                        TextButton(onClick = { a.removeModeSchedule(schedule.id) }, modifier = Modifier.semantics { contentDescription = uiString(R.string.remove_schedule_for_targetname) }) { Text(uiString(R.string.remove)) }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(uiString(R.string.smart_switching), style = MaterialTheme.typography.titleMedium)
        Text(uiString(R.string.smart_switching_description), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(uiString(R.string.smart_switching_background_note), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!preview) PineGlassButton(
            onClick = { smartTriggerOpen = true },
            enabled = modes.count { !it.isPrivate } > 1 && smartTriggers.size < 32,
            modifier = Modifier.fillMaxWidth().testTag("home_mode_add_smart_trigger")
        ) { Text(uiString(R.string.smart_trigger_add)) }
        if (modes.count { !it.isPrivate } < 2) Text(uiString(R.string.smart_trigger_need_two_modes), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (smartTriggers.isEmpty()) Text(uiString(R.string.smart_trigger_empty), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!preview && smartTriggers.size >= 32) Text(uiString(R.string.smart_trigger_rules_limit), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        smartTriggers.forEach { trigger ->
            SmartHomeTriggerCard(
                trigger = trigger,
                modeName = modes.firstOrNull { it.id == trigger.modeId }?.name ?: uiString(R.string.unavailable_mode),
                returnModeName = modes.firstOrNull { it.id == trigger.returnModeId }?.name ?: uiString(R.string.unavailable_mode),
                editable = !preview,
                onEnabledChange = { enabled ->
                    val updated = smartTriggers.map { if (it.id == trigger.id) it.copy(enabled = enabled) else it }
                    if (SmartHomeTriggerStore.write(a, updated)) {
                        smartTriggers = updated
                        a.homeModeRevision++
                    }
                },
                onRemove = {
                    val updated = smartTriggers.filterNot { it.id == trigger.id }
                    if (SmartHomeTriggerStore.write(a, updated)) {
                        smartTriggers = updated
                        a.homeModeRevision++
                    }
                }
            )
        }
    }

    if (!preview && createChoiceOpen) AlertDialog(
        onDismissRequest = { createChoiceOpen = false },
        title = { Text(uiString(R.string.new_home_mode)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(uiString(R.string.choose_how_to_start), color = MaterialTheme.colorScheme.onSurfaceVariant)
                PineGlassButton(
                    onClick = { createChoiceOpen = false; cloneName = ""; cloneError = null; cloneOpen = true },
                    modifier = Modifier.fillMaxWidth().testTag("home_mode_clone_current")
                ) { Text(uiString(R.string.clone_current_home)) }
                Text(uiString(R.string.clone_current_home_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PineGlassSecondaryButton(
                    onClick = { createChoiceOpen = false; onSetupNewMode() },
                    modifier = Modifier.fillMaxWidth().testTag("home_mode_create_new")
                ) { Text(uiString(R.string.create_new_home)) }
                Text(uiString(R.string.create_new_home_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { PineGlassButton(onClick = { createChoiceOpen = false }) { Text(uiString(R.string.cancel)) } }
    )

    if (!preview && cloneOpen) AlertDialog(
        onDismissRequest = { cloneOpen = false },
        title = { Text(uiString(R.string.clone_current_home)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(uiString(R.string.clone_current_home_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = cloneName,
                    onValueChange = { cloneName = it.take(24); cloneError = null },
                    label = { Text(uiString(R.string.mode_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("home_mode_clone_name")
                )
                cloneError?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            PineGlassButton(
                onClick = {
                    cloneError = a.cloneActiveHomeMode(cloneName) { comparing = it }
                    if (cloneError == null) cloneOpen = false
                },
                enabled = cloneName.isNotBlank(),
                modifier = Modifier.testTag("home_mode_clone_confirm")
            ) { Text(uiString(R.string.clone_home_mode)) }
        },
        dismissButton = { PineGlassSecondaryButton(onClick = { cloneOpen = false }) { Text(uiString(R.string.cancel)) } }
    )

    if (!preview) editingMode?.let { mode ->
        var name by remember(mode.id) { mutableStateOf(mode.name) }
        var error by remember(mode.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editingMode = null },
            title = { Text(uiString(R.string.rename_mode)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(24); error = null }, label = { Text(uiString(R.string.mode_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    error?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                }
            },
            confirmButton = { PineGlassButton(onClick = { a.renameHomeMode(mode.id, name) { result -> error = result; if (result == null) editingMode = null } }) { Text(uiString(R.string.save)) } },
            dismissButton = { PineGlassSecondaryButton(onClick = { editingMode = null }) { Text(uiString(R.string.cancel)) } }
        )
    }

    if (!preview) deletingMode?.let { mode ->
        val widgetCount = a.modeWidgetCount(mode)
        AlertDialog(
            onDismissRequest = { deletingMode = null },
            title = { Text(uiFormat(R.string.delete_named_category_question, "name" to mode.name)) },
            text = { Text(buildString {
                append(uiString(R.string.this_deletes_the_mode_its_layout_and_its_wallpaper))
                if (widgetCount > 0) append(" ").append(uiFormat(R.string.home_mode_removed_widgets, "count" to widgetCount))
                if (mode.id == a.activeHomeModeId) append(uiString(R.string.another_saved_mode_will_become_active))
            }) },
            confirmButton = {
                PineGlassButton(
                    onClick = { a.deleteHomeMode(mode.id) { error -> if (error == null) deletingMode = null else a.message(uiText(error)) } },
                ) { Text(uiString(R.string.delete), color = Color(0xFFFFB4AB)) }
            },
            dismissButton = { PineGlassSecondaryButton(onClick = { deletingMode = null }) { Text(uiString(R.string.cancel)) } }
        )
    }

    if (!preview && scheduleOpen) AddModeScheduleDialog(a, modes, onDismiss = { scheduleOpen = false })
    if (!preview && smartTriggerOpen) AddSmartHomeTriggerDialog(
        a = a,
        modes = modes,
        onDismiss = { smartTriggerOpen = false },
        onSave = { trigger ->
            val updated = smartTriggers + trigger
            if (SmartHomeTriggerStore.write(a, updated)) {
                smartTriggers = updated
                a.homeModeRevision++
                smartTriggerOpen = false
            } else a.message(uiString(R.string.smart_trigger_save_failed))
        }
    )
}

@Composable
private fun SmartHomeTriggerCard(
    trigger: SmartHomeTrigger,
    modeName: String,
    returnModeName: String,
    editable: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    val title = when (trigger.kind) {
        SmartHomeTriggerKind.WIFI -> uiString(R.string.smart_trigger_any_wifi)
        SmartHomeTriggerKind.BLUETOOTH -> uiString(R.string.smart_trigger_any_bluetooth)
        SmartHomeTriggerKind.CALENDAR -> uiFormat(R.string.smart_trigger_calendar_active, "name" to trigger.targetLabel)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("smart_home_trigger_${trigger.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .12f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                uiFormat(R.string.smart_trigger_return_summary, "target" to modeName, "fallback" to returnModeName),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (editable) Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = trigger.enabled,
                    onCheckedChange = onEnabledChange,
                    modifier = Modifier.testTag("smart_home_trigger_enabled_${trigger.id}")
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRemove, modifier = Modifier.testTag("smart_home_trigger_remove_${trigger.id}")) {
                    Text(uiString(R.string.remove))
                }
            }
        }
    }
}

@Composable
private fun SmartHomeModePicker(
    label: String,
    key: String,
    selectedId: String,
    publicModes: List<HomeMode>,
    expandedMenu: String?,
    onExpandedMenuChange: (String?) -> Unit,
    onSelected: (String) -> Unit
) {
    val selectedName = publicModes.firstOrNull { it.id == selectedId }?.name ?: uiString(R.string.choose_mode)
    Box {
        PineGlassSecondaryButton(
            onClick = { onExpandedMenuChange(key) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("smart_trigger_$key")
        ) { Text("$label: $selectedName", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        DropdownMenu(expanded = expandedMenu == key, onDismissRequest = { onExpandedMenuChange(null) }) {
            publicModes.forEach { mode ->
                DropdownMenuItem(text = { Text(mode.name) }, onClick = { onSelected(mode.id); onExpandedMenuChange(null) })
            }
        }
    }
}

@Composable
private fun AddSmartHomeTriggerDialog(
    a: MainActivity,
    modes: List<HomeMode>,
    onDismiss: () -> Unit,
    onSave: (SmartHomeTrigger) -> Unit
) {
    val publicModes = modes.filterNot { it.isPrivate }
    val activePublicId = publicModes.firstOrNull { it.id == a.activeHomeModeId }?.id
    var selectedModeId by remember(modes) { mutableStateOf(publicModes.firstOrNull { it.id != activePublicId }?.id ?: publicModes.firstOrNull()?.id.orEmpty()) }
    var returnModeId by remember(modes) { mutableStateOf(activePublicId ?: publicModes.firstOrNull { it.id != selectedModeId }?.id.orEmpty()) }
    var kind by remember { mutableStateOf(SmartHomeTriggerKind.WIFI) }
    var selectedCalendarId by remember { mutableStateOf("") }
    var calendarOptions by remember { mutableStateOf<List<SmartHomeTriggerTarget>>(emptyList()) }
    var calendarLoaded by remember { mutableStateOf(false) }
    var calendarGranted by remember { mutableStateOf(SmartHomeTriggerSignals.hasPermission(a, SmartHomeTriggerKind.CALENDAR)) }
    var bluetoothGranted by remember { mutableStateOf(SmartHomeTriggerSignals.hasPermission(a, SmartHomeTriggerKind.BLUETOOTH)) }
    var pendingPermissionKind by remember { mutableStateOf<SmartHomeTriggerKind?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var loadingCalendars by remember { mutableStateOf(false) }
    var expandedMenu by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun loadCalendars() {
        scope.launch {
            loadingCalendars = true
            calendarOptions = withContext(Dispatchers.IO) { SmartHomeTriggerSignals.calendars(a) }
            loadingCalendars = false
            calendarLoaded = true
            if (selectedCalendarId !in calendarOptions.map { it.id }) selectedCalendarId = calendarOptions.firstOrNull()?.id.orEmpty()
        }
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when (pendingPermissionKind) {
            SmartHomeTriggerKind.CALENDAR -> {
                calendarGranted = granted
                if (granted) { permissionDenied = false; loadCalendars() } else { permissionDenied = true; error = uiString(R.string.smart_trigger_permission_denied) }
            }
            SmartHomeTriggerKind.BLUETOOTH -> {
                bluetoothGranted = granted
                if (granted) permissionDenied = false else { permissionDenied = true; error = uiString(R.string.smart_trigger_permission_denied) }
            }
            else -> Unit
        }
        pendingPermissionKind = null
    }

    LaunchedEffect(kind, calendarGranted) {
        if (kind == SmartHomeTriggerKind.CALENDAR && calendarGranted && !calendarLoaded) loadCalendars()
    }

    fun requestPermission(triggerKind: SmartHomeTriggerKind) {
        val permission = SmartHomeTriggerSignals.requiredPermission(triggerKind)
        if (permission == null) {
            if (triggerKind == SmartHomeTriggerKind.CALENDAR) loadCalendars()
            return
        }
        pendingPermissionKind = triggerKind
        permissionRequest.launch(permission)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(uiString(R.string.smart_trigger_add)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(uiString(R.string.smart_trigger_rule_type), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(kind == SmartHomeTriggerKind.WIFI, { kind = SmartHomeTriggerKind.WIFI; error = null }, label = { Text(uiString(R.string.smart_trigger_wifi_short)) })
                    FilterChip(kind == SmartHomeTriggerKind.BLUETOOTH, { kind = SmartHomeTriggerKind.BLUETOOTH; error = null }, label = { Text(uiString(R.string.smart_trigger_bluetooth_short)) })
                    FilterChip(kind == SmartHomeTriggerKind.CALENDAR, { kind = SmartHomeTriggerKind.CALENDAR; error = null }, label = { Text(uiString(R.string.smart_trigger_calendar_short)) })
                }

                when (kind) {
                    SmartHomeTriggerKind.WIFI -> Text(uiString(R.string.smart_trigger_wifi_help), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SmartHomeTriggerKind.BLUETOOTH -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(uiString(R.string.smart_trigger_bluetooth_permission), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!bluetoothGranted) PineGlassSecondaryButton(onClick = { requestPermission(SmartHomeTriggerKind.BLUETOOTH) }, modifier = Modifier.fillMaxWidth()) {
                            Text(uiString(R.string.smart_trigger_allow_bluetooth))
                        }
                    }
                    SmartHomeTriggerKind.CALENDAR -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(uiString(R.string.smart_trigger_calendar_permission), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!calendarGranted) PineGlassSecondaryButton(onClick = { requestPermission(SmartHomeTriggerKind.CALENDAR) }, modifier = Modifier.fillMaxWidth()) {
                            Text(uiString(R.string.smart_trigger_allow_calendar))
                        }
                        else if (loadingCalendars) Text(uiString(R.string.smart_trigger_loading_calendar), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else if (calendarOptions.isEmpty() && calendarLoaded) Text(uiString(R.string.smart_trigger_no_calendars), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else if (calendarOptions.isNotEmpty()) {
                            val selected = calendarOptions.firstOrNull { it.id == selectedCalendarId }
                            Box {
                                PineGlassSecondaryButton(onClick = { expandedMenu = "calendar" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("smart_trigger_calendar_target")) {
                                    Text(selected?.label ?: uiString(R.string.smart_trigger_choose_calendar), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(expanded = expandedMenu == "calendar", onDismissRequest = { expandedMenu = null }) {
                                    calendarOptions.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { selectedCalendarId = option.id; expandedMenu = null }) }
                                }
                            }
                        }
                    }
                }

                SmartHomeModePicker(uiString(R.string.smart_trigger_switch_to), "target_mode", selectedModeId, publicModes, expandedMenu, { expandedMenu = it }) { selectedModeId = it }
                SmartHomeModePicker(uiString(R.string.smart_trigger_return_to), "return_mode", returnModeId, publicModes, expandedMenu, { expandedMenu = it }) { returnModeId = it }
                error?.let { errorText ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(errorText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (permissionDenied) TextButton(onClick = {
                            a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}")))
                        }, modifier = Modifier.align(Alignment.End)) { Text(uiString(R.string.settings)) }
                    }
                }
                Text(uiString(R.string.smart_switching_background_note), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            val calendarReady = kind != SmartHomeTriggerKind.CALENDAR || (calendarGranted && selectedCalendarId.isNotBlank())
            val bluetoothReady = kind != SmartHomeTriggerKind.BLUETOOTH || bluetoothGranted
            PineGlassButton(
                onClick = {
                    val target = when (kind) {
                        SmartHomeTriggerKind.WIFI -> SmartHomeTriggerTarget("wifi-connected", uiString(R.string.smart_trigger_any_wifi))
                        SmartHomeTriggerKind.BLUETOOTH -> SmartHomeTriggerTarget("bluetooth-connected", uiString(R.string.smart_trigger_any_bluetooth))
                        SmartHomeTriggerKind.CALENDAR -> calendarOptions.firstOrNull { it.id == selectedCalendarId } ?: return@PineGlassButton
                    }
                    if (selectedModeId == returnModeId) {
                        error = uiString(R.string.smart_trigger_modes_must_differ)
                        return@PineGlassButton
                    }
                    onSave(SmartHomeTrigger(kind = kind, targetId = target.id, targetLabel = target.label, modeId = selectedModeId, returnModeId = returnModeId))
                },
                enabled = publicModes.size > 1 && selectedModeId.isNotBlank() && returnModeId.isNotBlank() && selectedModeId != returnModeId && calendarReady && bluetoothReady,
                modifier = Modifier.testTag("smart_trigger_save")
            ) { Text(uiString(R.string.smart_trigger_save)) }
        },
        dismissButton = { PineGlassSecondaryButton(onClick = onDismiss) { Text(uiString(R.string.cancel)) } }
    )
}

@Composable
private fun HomeModeSummary(name: String, active: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        if (active) Text(uiString(R.string.mode_in_use), fontSize = 13.sp, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AddModeScheduleDialog(a: MainActivity, modes: List<HomeMode>, onDismiss: () -> Unit) {
    var selectedModeId by remember(modes) { mutableStateOf(modes.firstOrNull { it.id == a.activeHomeModeId }?.id ?: modes.firstOrNull()?.id.orEmpty()) }
    var days by remember { mutableStateOf(setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)) }
    val current = remember { Calendar.getInstance() }
    var minuteOfDay by remember { mutableIntStateOf(((current.get(Calendar.HOUR_OF_DAY) + 1) % 24) * 60) }
    var modeMenuOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val dayOptions = listOf(Calendar.MONDAY to "M", Calendar.TUESDAY to "T", Calendar.WEDNESDAY to "W", Calendar.THURSDAY to "T", Calendar.FRIDAY to "F", Calendar.SATURDAY to "S", Calendar.SUNDAY to "S")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(uiString(R.string.add_schedule)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(uiString(R.string.switch_to), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.layout.Box {
                    PineGlassSecondaryButton(onClick = { modeMenuOpen = true }, modifier = Modifier.fillMaxWidth().testTag("home_mode_schedule_target")) { Text(modes.firstOrNull { it.id == selectedModeId }?.name ?: uiString(R.string.choose_mode)) }
                    DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                        modes.forEach { mode -> DropdownMenuItem(text = { Text(mode.name) }, onClick = { selectedModeId = mode.id; modeMenuOpen = false }) }
                    }
                }
                Text(uiString(R.string.days), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayOptions.forEach { (day, label) ->
                        val selected = day in days
                        FilterChip(selected = selected, onClick = { days = if (selected) days - day else days + day }, label = { Text(label) }, modifier = Modifier.size(width = 39.dp, height = 38.dp).semantics { contentDescription = DateFormatSymbols.getInstance().weekdays[day] })
                    }
                }
                PineGlassSecondaryButton(onClick = {
                    TimePickerDialog(a, { _, hour, minute -> minuteOfDay = hour * 60 + minute }, minuteOfDay / 60, minuteOfDay % 60, android.text.format.DateFormat.is24HourFormat(a)).show()
                }, modifier = Modifier.fillMaxWidth().testTag("home_mode_schedule_time")) { Text(uiFormat(R.string.home_mode_schedule_time, "time" to "${minuteOfDay / 60}:${(minuteOfDay % 60).toString().padStart(2, '0')}")) }
                error?.let { Text(uiText(it), color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
        },
        confirmButton = { PineGlassButton(onClick = { error = a.addModeSchedule(selectedModeId, days, minuteOfDay); if (error == null) onDismiss() }, modifier = Modifier.testTag("home_mode_schedule_save")) { Text(uiString(R.string.save_schedule)) } },
        dismissButton = { PineGlassSecondaryButton(onClick = onDismiss) { Text(uiString(R.string.cancel)) } }
    )
}

private fun ModeSchedule.daySummary(): String {
    val names = DateFormatSymbols.getInstance().shortWeekdays
    return daysOfWeek.sorted().joinToString(", ") { names.getOrNull(it).orEmpty() }
}

private fun ModeSchedule.timeLabel(context: Context): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        set(Calendar.MINUTE, minuteOfDay % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return android.text.format.DateFormat.getTimeFormat(context).format(time.time)
}
