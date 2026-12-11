package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val settingsMint = Color(0xFFBAEFD3)
private val settingsDeepPine = Color(0xFF101E18)

@Composable
internal fun SettingsSectionHeading(title: String) {
    Text(
        title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 2.dp).semantics { heading() },
    )
}

@Composable
internal fun SettingsTaskGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 7.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(Modifier.width(3.dp).height(16.dp).background(settingsMint, RoundedCornerShape(3.dp)))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() })
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.onSurface.copy(alpha = .16f)),
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), content = content)
        }
    }
}

@Composable
internal fun SettingsRowDivider() {
    HorizontalDivider(
        Modifier.padding(start = 62.dp, end = 14.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .48f),
    )
}

@Composable
internal fun SettingsHubRow(
    a: MainActivity, title: String, summary: String, icon: SettingsNavIcon, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tile = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (a.largeTouchTargets) 68.dp else 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).background(settingsDeepPine, tile), contentAlignment = Alignment.Center) {
            SettingsNavGlyph(icon, settingsMint, Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(uiText(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(uiText(summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Chevron()
    }
}

@Composable
internal fun SettingsLayoutPreview(a: MainActivity, drawer: Boolean) {
    val layoutText = uiString(R.string.layout)
    val previewText = if (drawer) uiString(R.string.preview) else uiString(R.string.home_screen_preview)
    val detail = if (drawer) {
        uiString(a.drawerConfig.viewMode.labelRes)
    } else {
        "${a.columns} × ${a.rows}"
    }
    Surface(
        Modifier.fillMaxWidth().padding(vertical = 12.dp)
            .testTag(if (drawer) "settings_drawer_layout_preview" else "settings_home_layout_preview"),
        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .16f)),
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                SettingsSectionHeading(previewText)
                Text("$layoutText: $detail", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (drawer) DrawerSettingsMiniature(a, Modifier.width(94.dp).height(126.dp))
            else SettingsWorkspaceMiniature(a, Modifier.width(94.dp).height(148.dp))
        }
    }
}

@Composable
private fun SettingsWorkspaceMiniature(a: MainActivity, modifier: Modifier) {
    val style = a.wallpaperStyle
    val image by produceState<ImageBitmap?>(null, style) {
        value = withContext(Dispatchers.IO) {
            runCatching { LauncherWallpapers.selectedPreview(a, style, 240, 400)?.asImageBitmap() }.getOrNull()
        }
    }
    val appsByKey = remember(a.apps) { a.apps.associateBy { it.key } }
    val frame = RoundedCornerShape(15.dp)
    BoxWithConstraints(modifier.clip(frame).background(settingsDeepPine)
        .clearAndSetSemantics { }.padding(4.dp)) {
        ImagePanel(image)
        val columns = a.columns.coerceIn(3, 8)
        val rows = a.rows.coerceIn(4, 10)
        val cellWidth = maxWidth / columns
        val workHeight = (maxHeight - if (a.showHomeDock) 30.dp else 8.dp).coerceAtLeast(24.dp)
        val cellHeight = workHeight / rows
        a.items.filter { it.page == 0 && it.kind != "empty" }.take(40).forEach { item ->
            val w = item.w.coerceIn(1, columns)
            val h = item.h.coerceIn(1, rows)
            val x = if (a.freePlacementEnabled && item.freeX in 0f..1f)
                (item.freeX * columns).coerceIn(0f, (columns - w).toFloat()) else item.x.coerceIn(0, columns - w).toFloat()
            val y = if (a.freePlacementEnabled && item.freeY in 0f..1f)
                (item.freeY * rows).coerceIn(0f, (rows - h).toFloat()) else item.y.coerceIn(0, rows - h).toFloat()
            Box(Modifier.offset(cellWidth * x, cellHeight * y).size(cellWidth * w, cellHeight * h).padding(1.dp),
                contentAlignment = Alignment.Center) {
                val app = if (item.kind == "app") appsByKey[item.key] else null
                if (app != null) AppIcon(app, a.round, Modifier.size(minOf(13.dp, cellWidth - 2.dp, cellHeight - 2.dp).coerceAtLeast(4.dp)))
                else if (item.kind != "app") {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = .63f)),
                        contentAlignment = Alignment.Center) {
                        val icon = when (item.kind) {
                            "clock" -> SettingsNavIcon.CLOCK
                            "search_bar" -> SettingsNavIcon.SEARCH
                            else -> SettingsNavIcon.LAYOUT
                        }
                        SettingsNavGlyph(icon, settingsMint, Modifier.size(minOf(11.dp, cellHeight * h - 2.dp).coerceAtLeast(4.dp)))
                    }
                }
            }
        }
        if (a.showHomeDock && a.dock.isNotEmpty()) {
            Row(Modifier.align(Alignment.BottomCenter).padding(2.dp).fillMaxWidth().height(20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                a.dock.take(a.dockSlots.coerceIn(3, 6)).forEach { key ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        appsByKey[key]?.let { AppIcon(it, a.round, Modifier.size(11.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagePanel(image: ImageBitmap?) {
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF345D4D), Color(0xFF132B21), Color(0xFF09110D)))
    )) {
        image?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun DrawerSettingsMiniature(a: MainActivity, modifier: Modifier) {
    val config = a.drawerConfig
    val list = config.viewMode == DrawerViewMode.LIST
    val iconSize = when (config.density) {
        DrawerDensity.COMPACT -> 10.dp
        DrawerDensity.COMFORTABLE -> 13.dp
        DrawerDensity.LARGE -> 16.dp
    }
    val library = config.viewMode == DrawerViewMode.LIBRARY
    val sample = a.apps.filterNot { it.key in a.hiddenApps }.take(if (list) 4 else 12)
    Column(
        modifier.background(settingsDeepPine, RoundedCornerShape(14.dp)).clearAndSetSemantics { }.padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (library) {
            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF416E58), RoundedCornerShape(6.dp)))
            sample.chunked(8).firstOrNull()?.chunked(4)?.let { groups ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    groups.forEach { apps ->
                        Column(Modifier.weight(1f).background(Color(0xFF274337), RoundedCornerShape(9.dp)).padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            apps.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    row.forEach { AppIcon(it, a.round, Modifier.size(10.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        } else if (list) sample.forEach { app ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                AppIcon(app, a.round, Modifier.size(iconSize))
                Text(a.appLabel(app), color = Color.White, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        else sample.chunked(4).forEach { apps ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                apps.forEach { app -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { AppIcon(app, a.round, Modifier.size(iconSize)) } }
                repeat(4 - apps.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.weight(1f))
        if (!library) Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF416E58), RoundedCornerShape(6.dp)))
    }
}
