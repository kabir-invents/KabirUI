package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal data class TimerWidgetSettings(
    val title: String = "Focus timer",
    val durationSeconds: Long = 25 * 60L,
    val remainingSeconds: Long = 25 * 60L,
    val targetTimeMillis: Long = 0L,
    val running: Boolean = false
) {
    fun remainingAt(nowMillis: Long): Long = if (running) ((targetTimeMillis - nowMillis).coerceAtLeast(0L) + 999L) / 1000L else remainingSeconds.coerceAtLeast(0L)
    fun toggleAt(nowMillis: Long): TimerWidgetSettings {
        if (running) return copy(remainingSeconds = remainingAt(nowMillis), targetTimeMillis = 0L, running = false)
        val remaining = remainingSeconds.takeIf { it > 0L } ?: durationSeconds
        return copy(remainingSeconds = remaining, targetTimeMillis = nowMillis + remaining * 1000L, running = true)
    }
    fun reset(): TimerWidgetSettings = copy(remainingSeconds = durationSeconds, targetTimeMillis = 0L, running = false)
    fun withDuration(seconds: Long): TimerWidgetSettings {
        val safe = seconds.coerceIn(60L, 7_200L)
        return copy(durationSeconds = safe, remainingSeconds = safe, targetTimeMillis = 0L, running = false)
    }
    fun toJson() = JSONObject().put("title", title).put("duration_seconds", durationSeconds).put("remaining_seconds", remainingSeconds).put("target_time_millis", targetTimeMillis).put("running", running)

    companion object {
        fun fromJson(raw: String): TimerWidgetSettings = runCatching {
            val json = JSONObject(raw)
            val duration = json.optLong("duration_seconds", 1_500L).coerceIn(60L, 7_200L)
            val targetTimeMillis = json.optLong("target_time_millis", 0L).coerceAtLeast(0L)
            val running = json.optBoolean("running", false) && targetTimeMillis > 0L
            TimerWidgetSettings(
                title = json.optString("title", "Focus timer").take(32).ifBlank { "Focus timer" },
                durationSeconds = duration,
                remainingSeconds = json.optLong("remaining_seconds", duration).coerceIn(0L, duration),
                targetTimeMillis = targetTimeMillis.takeIf { running } ?: 0L,
                running = running
            )
        }.getOrDefault(TimerWidgetSettings())
    }
}

internal data class CountdownParts(val days: Long, val hours: Long, val minutes: Long, val seconds: Long)

internal fun countdownParts(targetMillis: Long, nowMillis: Long): CountdownParts {
    var remaining = ((targetMillis - nowMillis).coerceAtLeast(0L)) / 1000L
    val days = remaining / 86_400L; remaining %= 86_400L
    val hours = remaining / 3_600L; remaining %= 3_600L
    val minutes = remaining / 60L; remaining %= 60L
    return CountdownParts(days, hours, minutes, remaining)
}

internal fun countdownTargetIsFuture(targetMillis: Long, nowMillis: Long): Boolean = targetMillis > nowMillis

internal data class CountdownWidgetSettings(val title: String = "Countdown", val targetTimeMillis: Long = System.currentTimeMillis() + 7L * 86_400_000L) {
    fun toJson() = JSONObject().put("title", title).put("target_time_millis", targetTimeMillis)
    companion object {
        fun fromJson(raw: String): CountdownWidgetSettings = runCatching {
            val json = JSONObject(raw)
            CountdownWidgetSettings(json.optString("title", "Countdown").take(32).ifBlank { "Countdown" }, json.optLong("target_time_millis", System.currentTimeMillis() + 7L * 86_400_000L).coerceAtLeast(0L))
        }.getOrDefault(CountdownWidgetSettings())
    }
}

internal data class QuickNoteWidgetSettings(val title: String = "Quick note", val note: String = "") {
    fun toJson() = JSONObject().put("title", title).put("note", note)
    companion object {
        fun fromJson(raw: String): QuickNoteWidgetSettings = runCatching {
            val json = JSONObject(raw)
            QuickNoteWidgetSettings(json.optString("title", "Quick note").take(32).ifBlank { "Quick note" }, json.optString("note", "").take(2_000))
        }.getOrDefault(QuickNoteWidgetSettings())
    }
}

@Composable
internal fun TimerWidget(settings: TimerWidgetSettings, onChange: (TimerWidgetSettings) -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier, interactive: Boolean = true) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.running, settings.targetTimeMillis) {
        while (settings.running) {
            now = System.currentTimeMillis()
            if (settings.remainingAt(now) <= 0L) {
                onChange(settings.copy(remainingSeconds = 0L, targetTimeMillis = 0L, running = false))
                break
            }
            delay(1_000L)
        }
    }
    val remaining = settings.remainingAt(now)
    ProductivityCard(modifier) {
        if(LocalCompactProductivity.current){
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f).clickable(enabled=interactive,onClick=onSettings)){Text(localizedProductivityTitle(settings.title),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text(formatTimer(remaining),fontSize=24.sp,fontWeight=FontWeight.SemiBold,maxLines=1)}
                if(interactive){TextButton(onClick={onChange(settings.toggleAt(System.currentTimeMillis()))},contentPadding=PaddingValues(horizontal=5.dp)){Text(if(settings.running)uiString(R.string.pause)else uiString(R.string.start).trim().replaceFirstChar{it.titlecase()},fontSize=12.sp)}}
            }
            return@ProductivityCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(localizedProductivityTitle(settings.title), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (interactive) TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("⚙", fontSize = 17.sp) }
        }
        Text(formatTimer(remaining), fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
        if (interactive) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PineGlassButton(onClick = { onChange(settings.toggleAt(System.currentTimeMillis())) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp)) { Text(if (settings.running) uiString(R.string.pause) else if (remaining == 0L) uiString(R.string.pocket_restart) else uiString(R.string.start).trim().replaceFirstChar{it.titlecase()}) }
                TextButton(onClick = { onChange(settings.reset()) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)) { Text(uiString(R.string.reset)) }
            }
        }
    }
}

@Composable
internal fun CountdownWidget(settings: CountdownWidgetSettings, onSettings: () -> Unit, modifier: Modifier = Modifier, interactive: Boolean = true) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.targetTimeMillis) {
        while (true) {
            val currentTimeMillis = System.currentTimeMillis()
            now = currentTimeMillis
            if (!countdownTargetIsFuture(settings.targetTimeMillis, currentTimeMillis)) break
            delay(1_000L)
        }
    }
    val parts = countdownParts(settings.targetTimeMillis, now)
    ProductivityCard(modifier) {
        if(LocalCompactProductivity.current){
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(localizedProductivityTitle(settings.title),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text("${parts.days}d · ${parts.hours}h",fontSize=22.sp,fontWeight=FontWeight.SemiBold,maxLines=1)};if(interactive)TextButton(onClick=onSettings){Text(uiString(R.string.edit),fontSize=12.sp)}}
            return@ProductivityCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(localizedProductivityTitle(settings.title), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (interactive) TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("⚙", fontSize = 17.sp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            CountdownUnit(parts.days, uiText(if(parts.days==1L)"day" else "days"), Modifier.weight(1.2f))
            CountdownUnit(parts.hours, uiText(if(parts.hours==1L)"hour" else "hours"), Modifier.weight(1f))
            CountdownUnit(parts.minutes, uiText(if(parts.minutes==1L)"minute" else "minutes"), Modifier.weight(1f))
        }
        Text(if (parts.days == 0L && parts.hours == 0L && parts.minutes == 0L && parts.seconds == 0L) uiString(R.string.done) else DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(settings.targetTimeMillis)), fontSize = 11.sp, color = LocalContentColor.current.copy(alpha = .72f))
    }
}

@Composable private fun CountdownUnit(value: Long, label: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Color.White.copy(alpha = .055f), RoundedCornerShape(14.dp)).padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString().padStart(2, '0'), fontSize = 23.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(label, fontSize = 10.sp, color = LocalContentColor.current.copy(alpha = .72f))
    }
}

@Composable
internal fun QuickNoteWidget(settings: QuickNoteWidgetSettings, onChange: (QuickNoteWidgetSettings) -> Unit, onSettings: () -> Unit, onVoiceUnavailable: () -> Unit, modifier: Modifier = Modifier, interactive: Boolean = true) {
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val phrase = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (result.resultCode == android.app.Activity.RESULT_OK && !phrase.isNullOrEmpty()) {
            onChange(settings.copy(note = listOf(settings.note, phrase).filter { it.isNotBlank() }.joinToString(" ").take(2_000)))
        }
    }
    ProductivityCard(modifier) {
        if(LocalCompactProductivity.current){
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(localizedProductivityTitle(settings.title),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text(settings.note.ifBlank{uiString(R.string.productivity_widget_write_note)},fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)};if(interactive)TextButton(onClick=onSettings){Text(uiString(R.string.edit),fontSize=12.sp)}}
            return@ProductivityCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(localizedProductivityTitle(settings.title), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (interactive) TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text(uiString(R.string.edit), fontSize = 12.sp) }
        }
        Text(settings.note.ifBlank { uiString(R.string.productivity_widget_add_note) }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = if (settings.note.isBlank()) LocalContentColor.current.copy(alpha = .72f) else LocalContentColor.current, modifier = Modifier.weight(1f))
        if (interactive) PineGlassButton(onClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_PROMPT, uiString(R.string.productivity_widget_speech_prompt))
            runCatching { speech.launch(intent) }.onFailure { onVoiceUnavailable() }
        }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Text(uiString(R.string.voice_note), fontSize = 12.sp) }
    }
}

private val LocalCompactProductivity=compositionLocalOf{false}
private fun localizedProductivityTitle(title:String)=when(title){"Focus timer"->uiText("Focus timer");"Countdown"->uiText("Countdown");"Quick note"->uiText("Quick note");else->title}

@Composable
private fun ProductivityCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()){
      val compact=maxHeight<140.dp
      CompositionLocalProvider(LocalCompactProductivity provides compact){
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = .9f), contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .08f))) {
          Column(Modifier.fillMaxSize().padding(horizontal = if(compact)8.dp else 14.dp, vertical = if(compact)6.dp else 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
        }
      }
    }
}

private fun formatTimer(seconds: Long): String = "%02d:%02d".format(Locale.getDefault(), seconds / 60L, seconds % 60L)

internal fun showCountdownDateTimePicker(context: android.content.Context, currentMillis: Long, onSelected: (Long) -> Unit, onInvalidSelection: () -> Unit = {}) {
    val initial = Calendar.getInstance().apply { timeInMillis = currentMillis.coerceAtLeast(System.currentTimeMillis()) }
    DatePickerDialog(context, { _, year, month, day ->
        val date = Calendar.getInstance().apply {
            set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, initial.get(Calendar.HOUR_OF_DAY)); set(Calendar.MINUTE, initial.get(Calendar.MINUTE)); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        TimePickerDialog(context, { _, hour, minute ->
            date.set(Calendar.HOUR_OF_DAY, hour)
            date.set(Calendar.MINUTE, minute)
            val targetMillis = date.timeInMillis
            if (countdownTargetIsFuture(targetMillis, System.currentTimeMillis())) onSelected(targetMillis) else onInvalidSelection()
        }, date.get(Calendar.HOUR_OF_DAY), date.get(Calendar.MINUTE), false).show()
    }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = System.currentTimeMillis() }.show()
}

@Composable
internal fun TimerWidgetSettingsPage(a: MainActivity, widget: HomeItem, onBack: () -> Unit) {
    var settings by remember(widget.id, widget.settingsJson) { mutableStateOf(TimerWidgetSettings.fromJson(widget.settingsJson)) }
    fun update(next: TimerWidgetSettings) { settings = next; a.updateProductivityWidgetSettings(widget.id, widget.kind, next.toJson().toString()) }
    FocusedTheme(a) {
        FocusedPage(uiText("Timer widget"), uiText("Set timer name and duration."), onBack = onBack) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                WidgetSettingsPreview { TimerWidget(settings, ::update, {}, interactive = false) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(localizedProductivityTitle(settings.title), { update(settings.copy(title = it.take(32))) }, label = { Text(uiString(R.string.timer_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("timer_widget_title"))
                Text(uiFormat(R.string.duration_minutes,"count" to settings.durationSeconds / 60L), fontSize = 14.sp, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.session_length)},value = (settings.durationSeconds / 60f).coerceIn(1f, 120f), onValueChange = { update(settings.withDuration(it.toLong() * 60L)) }, valueRange = 1f..120f, steps = 118)
                Text(uiString(R.string.changing_duration_resets_the_timer), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PremiumButton(uiString(R.string.reset_timer), { update(settings.reset()) }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), secondary = true)
            }
        }
    }
}

@Composable
internal fun CountdownWidgetSettingsPage(a: MainActivity, widget: HomeItem, onBack: () -> Unit) {
    val context = LocalContext.current
    var settings by remember(widget.id, widget.settingsJson) { mutableStateOf(CountdownWidgetSettings.fromJson(widget.settingsJson)) }
    fun update(next: CountdownWidgetSettings) { settings = next; a.updateProductivityWidgetSettings(widget.id, "countdown", next.toJson().toString()) }
    FocusedTheme(a) {
        FocusedPage(uiText("Countdown widget"), uiText("Pick a date and time."), onBack = onBack) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                WidgetSettingsPreview { CountdownWidget(settings, {}, interactive = false) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(localizedProductivityTitle(settings.title), { update(settings.copy(title = it.take(32))) }, label = { Text(uiString(R.string.countdown_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("countdown_widget_title"))
                Text(uiString(R.string.target_date), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
                Text(DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT, Locale.getDefault()).format(Date(settings.targetTimeMillis)), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PremiumButton(uiString(R.string.choose_date_and_time), {
                    showCountdownDateTimePicker(
                        context,
                        settings.targetTimeMillis,
                        onSelected = { update(settings.copy(targetTimeMillis = it)) },
                        onInvalidSelection = { a.message(uiString(R.string.choose_a_future_time)) }
                    )
                }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
    }
}

@Composable
internal fun QuickNoteWidgetSettingsPage(a: MainActivity, widget: HomeItem, onBack: () -> Unit) {
    var settings by remember(widget.id, widget.settingsJson) { mutableStateOf(QuickNoteWidgetSettings.fromJson(widget.settingsJson)) }
    fun update(next: QuickNoteWidgetSettings) { settings = next; a.updateProductivityWidgetSettings(widget.id, "quick_note", next.toJson().toString()) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val phrase = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (result.resultCode == android.app.Activity.RESULT_OK && !phrase.isNullOrEmpty()) update(settings.copy(note = listOf(settings.note, phrase).filter { it.isNotBlank() }.joinToString(" ").take(2_000)))
    }
    FocusedTheme(a) {
        FocusedPage(uiString(R.string.quick_note_widget_page_title), uiString(R.string.quick_note_widget_page_subtitle), onBack = onBack) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                WidgetSettingsPreview { QuickNoteWidget(settings, ::update, {}, { a.message(uiString(R.string.voice_input_is_unavailable)) }, interactive = false) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(localizedProductivityTitle(settings.title), { update(settings.copy(title = it.take(32))) }, label = { Text(uiString(R.string.widget_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("quick_note_widget_title"))
                OutlinedTextField(settings.note, { update(settings.copy(note = it.take(2_000))) }, label = { Text(uiString(R.string.note)) }, placeholder = { Text(uiString(R.string.write_a_note)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp).padding(top = 12.dp).testTag("quick_note_widget_body"), maxLines = 6)
                PremiumButton(uiString(R.string.dictate_note), {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_PROMPT, uiString(R.string.productivity_widget_speech_prompt))
                    runCatching { speech.launch(intent) }.onFailure { a.message(uiString(R.string.voice_input_is_unavailable)) }
                }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), secondary = true)
                Text(uiString(R.string.voice_input_uses_android_speech_recognition_when_you_tap_dic), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}
