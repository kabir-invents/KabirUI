package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Only rank visible, explicitly selected apps. Nothing is removed from the drawer. */
internal fun everydayHomeKeys(chosen: List<String>, visible: List<DeviceApp>): List<String> {
    val byKey = visible.associateBy { it.key }
    val pool = firstRunAppKeys(chosen, byKey.keys).mapNotNull(byKey::get)
    val dock = linkedSetOf<String>()
    fun prefer(matches: (DeviceApp) -> Boolean) {
        pool.firstOrNull { it.key !in dock && matches(it) }?.let { dock += it.key }
    }
    prefer(SuggestedAppRoles::isPhone)
    prefer(SuggestedAppRoles::isMessages)
    prefer { app ->
        app.key.substringBefore('/') in setOf("com.android.chrome", "org.mozilla.firefox",
            "com.sec.android.app.sbrowser", "com.microsoft.emmx", "com.brave.browser", "com.android.browser") ||
            app.label.lowercase() in setOf("browser", "chrome", "firefox", "samsung internet")
    }
    prefer { app ->
        app.key.substringBefore('/') in setOf("com.google.android.GoogleCamera", "com.sec.android.app.camera",
            "com.android.camera", "com.android.camera2", "com.oplus.camera", "com.huawei.camera") ||
            app.label.equals("camera", ignoreCase = true)
    }
    // Fill any unfilled dock slots and one Home row in selection order.
    return (dock + pool.map { it.key }).take(8)
}

@Composable
internal fun SetupDrawerOptions(selected: DrawerViewMode, onSelect: (DrawerViewMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).selectableGroup().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DrawerViewMode.entries.forEach { mode ->
            val active = selected == mode
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (active) colors.primaryContainer else colors.surfaceVariant)
                    .selectable(active, role = Role.RadioButton) { onSelect(mode) }
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val ink = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                Canvas(Modifier.size(64.dp, 52.dp)) {
                    val unit = size.width / 64f
                    fun dot(x: Float, y: Float, radius: Float) =
                        drawCircle(ink, radius * unit, Offset(x * unit, y * unit))
                    when (mode) {
                        DrawerViewMode.GRID -> repeat(12) { i ->
                            dot(8f + i % 4 * 16f, 10f + i / 4 * 16f, 5f)
                        }
                        DrawerViewMode.LIST -> repeat(3) { i ->
                            val y = 10f + i * 16f
                            dot(8f, y, 5f)
                            drawRoundRect(ink, Offset(20 * unit, (y - 2) * unit),
                                Size((if (i == 1) 30f else 40f) * unit, 4 * unit), CornerRadius(2 * unit))
                        }
                        DrawerViewMode.LIBRARY -> repeat(4) { i ->
                            val x = (i % 2) * 34f
                            val y = (i / 2) * 28f
                            drawRoundRect(ink.copy(alpha = .15f), Offset(x * unit, y * unit),
                                Size(30 * unit, 24 * unit), CornerRadius(6 * unit))
                            repeat(4) { j -> dot(x + 10 + j % 2 * 10, y + 7 + j / 2 * 10, 3.5f) }
                        }
                    }
                }
                Text(uiString(mode.labelRes), Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleMedium)
                RadioButton(selected = active, onClick = null)
            }
        }
    }
}
