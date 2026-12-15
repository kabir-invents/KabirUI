package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@androidx.compose.runtime.Immutable
internal data class LauncherRelease(
    val versionName: String,
    val versionCode: Int,
    val channel: String,
    val publishedAtMillis: Long,
    val importance: String,
    val popupAfterDays: Int,
    val popupReminderDays: Int,
    val releaseNotes: String,
    val changes: List<ReleaseChange>,
    val updateUrl: String?
) {
    fun toJson(): JSONObject = JSONObject()
        .put("versionName", versionName)
        .put("versionCode", versionCode)
        .put("channel", channel)
        .put("publishedAtMillis", publishedAtMillis)
        .put("importance", importance)
        .put("popupAfterDays", popupAfterDays)
        .put("popupReminderDays", popupReminderDays)
        .put("releaseNotes", releaseNotes)
        .put("changes", org.json.JSONArray().also { array -> changes.forEach { array.put(org.json.JSONObject().put("title", it.title).put("detail", it.detail)) } })
        .put("updateUrl", updateUrl ?: "")

    companion object {
        private val versionPattern = Regex("[0-9]+(?:\\.[0-9]+){1,3}(?:[-+][A-Za-z0-9.-]+)?")

        fun parse(jsonText: String): LauncherRelease {
            val json = JSONObject(jsonText)
            val name = json.getString("versionName").trim()
            require(versionPattern.matches(name)) { "Invalid launcher version name" }
            val code = json.getInt("versionCode")
            require(code > 0) { "Invalid launcher version code" }
            val channel = json.optString("channel", "beta").trim().lowercase(Locale.ROOT)
            require(channel in setOf("beta", "stable", "alpha")) { "Invalid release channel" }
            val importance = when (json.getString("importance").trim().lowercase(Locale.ROOT)) {
                "normal" -> "normal"
                "important", "high" -> "important"
                else -> throw IllegalArgumentException("Invalid update importance")
            }
            val published = json.getLong("publishedAtMillis")
            require(published > 0L) { "Invalid release date" }
            val popupAfter = json.getInt("popupAfterDays")
            require(popupAfter in 0..365) { "Invalid popup delay" }
            val reminder = json.getInt("popupReminderDays")
            require(reminder in 1..90) { "Invalid popup reminder delay" }
            val target = json.optString("updateUrl", "").trim().takeIf { it.isNotEmpty() }
            if (target != null) {
                val parsed = URL(target)
                require(parsed.protocol == "https" && parsed.host.isNotBlank()) { "Invalid update URL" }
            }
            val rawChanges = json.optJSONArray("changes")
            val changes = buildList {
                if (rawChanges != null) for (index in 0 until minOf(rawChanges.length(), 20)) {
                    val entry = rawChanges.optJSONObject(index) ?: continue
                    val title = entry.optString("title", "").trim().take(80)
                    val detail = entry.optString("detail", entry.optString("description", "")).trim().take(300)
                    if (title.isNotBlank() && detail.isNotBlank()) add(ReleaseChange(title, detail))
                }
            }
            return LauncherRelease(
                versionName = name,
                versionCode = code,
                channel = channel,
                publishedAtMillis = published,
                importance = importance,
                popupAfterDays = popupAfter,
                popupReminderDays = reminder,
                releaseNotes = json.optString("releaseNotes", "").take(400),
                changes = changes,
                updateUrl = target
            )
        }
    }
}

internal object LauncherUpdateService {
    const val VERSION_URL = "https://kabirui.kabirinvents.com/api/version"

    /** Call on Dispatchers.IO. Network failures leave the last cached release untouched. */
    fun fetch(): LauncherRelease {
        val connection = (URL(VERSION_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw java.io.IOException("Version service returned HTTP " + connection.responseCode)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            require(body.length in 1..65536) { "Version response was empty or too large" }
            return LauncherRelease.parse(body)
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
internal fun LauncherUpdateBanner(
    release: LauncherRelease,
    modifier: Modifier = Modifier,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xF01C1C1C),
        contentColor = Color(0xFFF5F5F5),
        border = BorderStroke(1.dp, Color(0x66404040)),
        shadowElevation = 8.dp
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    (if (release.importance == "important") uiString(R.string.important_update_v) else uiString(R.string.update_available_version)) + release.versionName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (release.releaseNotes.isNotBlank()) {
                    Text(release.releaseNotes, fontSize = 11.sp, color = KabirDesign.secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (release.updateUrl != null) {
                TextButton(onClick = onUpdate) { Text(uiString(R.string.update), color = KabirDesign.chromeAccent) }
            }
            IconButton(onClick = onDismiss,modifier=Modifier.semantics{contentDescription=uiString(R.string.dismiss_update)}) {
                CloseGlyph(color = KabirDesign.secondary, size = 14.dp)
            }
        }
    }
}

@Composable
internal fun LauncherImportantUpdateDialog(
    release: LauncherRelease,
    onUpdate: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(uiString(R.string.important_update_v) + release.versionName) },
        text = {
            Text(
                release.releaseNotes.ifBlank { "A newer KabirUI version is available." } +
                    "\n\nWe'll remind you again in " + release.popupReminderDays + " days if you tap Later."
            )
        },
        confirmButton = {
            if (release.updateUrl != null) TextButton(onClick = onUpdate) { Text(uiString(R.string.update)) }
            else TextButton(onClick = onLater) { Text(uiString(R.string.got_it)) }
        },
        dismissButton = if (release.updateUrl != null) ({ TextButton(onClick = onLater) { Text(uiString(R.string.later)) } }) else null
    )
}
