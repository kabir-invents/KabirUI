package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LauncherFeaturesSettings(
    activity: MainActivity,
    onOpen: (SettingsPage) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pendingDisable by rememberSaveable { mutableStateOf<String?>(null) }
    var disabling by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        KabirUiFeatureCatalog.optionalEntries().forEach { entry ->
            val title = uiText(entry.title)
            val enabled = activity.isKabirUiModuleInstalled(entry.id)
            val destination = KabirUiFeatureModules.settingsPageFor(entry.id)
            Column(Modifier.fillMaxWidth()) {
                OptionalFeatureSettingRow(
                    title = title,
                    description = uiText(entry.subtitle),
                    icon = optionalFeatureSettingsIcon(entry.id),
                    value = enabled,
                    modifier = Modifier.testTag("settings_feature_row_${entry.id}"),
                    switchModifier = Modifier.testTag("settings_feature_toggle_${entry.id}"),
                    enabled = !disabling,
                    onOpen = { destination?.let(onOpen) }
                ) { checked ->
                    if (checked) {
                        runCatching { activity.installKabirUiModule(entry.id) }.onFailure {
                            activity.message(activity.getString(R.string.settings_feature_change_error, title))
                        }
                    } else {
                        pendingDisable = entry.id
                    }
                }
                if (enabled && destination != null) {
                    TextButton(
                        onClick = { onOpen(destination) },
                        enabled = !disabling,
                        modifier = Modifier.align(Alignment.End).testTag("settings_feature_open_${entry.id}")
                    ) {
                        Text(stringResource(R.string.settings_feature_open, title))
                    }
                }
            }
        }
    }

    val id = pendingDisable ?: return
    val entry = KabirUiFeatureCatalog.definitionFor(id) ?: return
    val title = uiText(entry.title)
    val impact = when (id) {
        "today_page" -> R.string.settings_feature_reset_news
        "home_modes" -> R.string.settings_feature_remove_modes
        "universal_font" -> R.string.settings_feature_keep_font
        else -> null
    }
    AlertDialog(
        onDismissRequest = { pendingDisable = null },
        title = { Text(stringResource(R.string.settings_feature_turn_off, title)) },
        text = {
            Text(if (impact != null) stringResource(impact) else KabirUiFeatureModules.dataSummary(id))
        },
        confirmButton = {
            PineGlassButton(
                onClick = {
                    pendingDisable = null
                    disabling = true
                    scope.launch {
                        try {
                            activity.uninstallKabirUiModule(id)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            activity.message(activity.getString(R.string.settings_feature_change_error, title))
                        } finally {
                            disabling = false
                        }
                    }
                },
                modifier = Modifier.testTag("settings_feature_disable_$id")
            ) { Text(stringResource(R.string.turn_off)) }
        },
        dismissButton = {
            PineGlassSecondaryButton(onClick = { pendingDisable = null }) {
                Text(stringResource(R.string.keep_enabled))
            }
        }
    )
}

@Composable
internal fun OptionalFeatureSettingRow(
    title: String,
    description: String,
    icon: SettingsNavIcon,
    value: Boolean,
    modifier: Modifier = Modifier,
    switchModifier: Modifier = Modifier,
    enabled: Boolean = true,
    grouped: Boolean = false,
    onOpen: () -> Unit,
    onChange: (Boolean) -> Unit
) {
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val colors = MaterialTheme.colorScheme
    val highContrast = activity?.highContrast == true
    val largeTouchTargets = activity?.largeTouchTargets == true
    val shape = if (grouped) androidx.compose.ui.graphics.RectangleShape else KabirDesign.shape(KabirDesign.Radii.md)

    val glass = if (grouped) null else launcherControlGlass(shape, enabled, radius = KabirDesign.Radii.md)
    val subtitleInk = glass?.ink?.copy(alpha = .82f) ?: colors.onSurfaceVariant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (grouped) 0.dp else 6.dp)
            .defaultMinSize(minHeight = if (largeTouchTargets) 76.dp else 68.dp)
            .then(glass?.draw ?: Modifier.clip(shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen),
        shape = shape,
        contentColor = glass?.ink ?: colors.onSurface,
        color = if (glass != null) Color.Transparent else if (grouped) colors.surface else colors.surfaceVariant,
        border = if (grouped) null else BorderStroke(
            if (highContrast) 1.5.dp else 1.dp,
            glass?.edge ?: colors.onSurface.copy(alpha = if (highContrast) .24f else .06f)
        )
    ) {
        Row(
            Modifier.padding(horizontal = if (largeTouchTargets) 16.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(if (largeTouchTargets) 40.dp else 36.dp),
                shape = KabirDesign.shape(KabirDesign.Radii.iconWell),
                color = (glass?.ink ?: colors.onSurface).copy(alpha = if (highContrast) .12f else .06f)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    SettingsNavGlyph(icon, (glass?.ink ?: colors.onSurface).copy(alpha = .88f))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                if (description.isNotBlank()) {
                    Text(
                        description,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = subtitleInk,
                        modifier = Modifier.padding(top = 2.dp),
                        maxLines = 2
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Chevron()
            Spacer(Modifier.width(8.dp))
            CompositionLocalProvider(LocalOnOpticalCard provides (glass != null)) {
                Switch(
                    checked = value,
                    onCheckedChange = onChange,
                    enabled = enabled,
                    modifier = switchModifier
                )
            }
        }
    }
}

internal fun optionalFeatureSettingsIcon(id: String): SettingsNavIcon = when (id) {
    "today_page" -> SettingsNavIcon.NEWS
    "home_modes" -> SettingsNavIcon.MODES
    "universal_font" -> SettingsNavIcon.FONT
    else -> SettingsNavIcon.PRESETS
}
