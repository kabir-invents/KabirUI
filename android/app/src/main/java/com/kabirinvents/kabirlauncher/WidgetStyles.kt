package com.kabirinvents.kabirlauncher

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar

internal val clockNames = WidgetStyleCatalog.clockNames
internal val batteryNames = WidgetStyleCatalog.batteryNames

@Composable
internal fun WidgetStylePicker(
    widget: HomeItem,
    onPick: (Int) -> Unit,
    onClose: () -> Unit,
    batterySettings: BatteryWidgetSettings? = null,
    clockSettings: ClockWidgetSettings? = null
) {
    val clock = widget.kind == "clock"
    val names = if (clock) clockNames else batteryNames
    val activity = LocalActivity.current as? MainActivity
    var previewStyle by remember(widget.id) { mutableIntStateOf(widget.style.coerceIn(names.indices)) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.86f),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0A0A0C),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        uiText(if (clock) "Clock styles" else "Battery styles"),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        uiText(names[previewStyle.coerceIn(names.indices)]),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                WidgetSettingsPreview(height = 148.dp) {
                    if (clock) {
                        Clock(
                            previewStyle,
                            clockSettings?.config,
                            activity?.widgetWeather?.get(widget.id),
                            clockSettings?.place,
                            activity?.widgetWeatherError?.get(widget.id) ?: false,
                            true
                        )
                    } else {
                        BatteryWidget(
                            reducedMotion = activity?.reducedMotion == true,
                            style = previewStyle,
                            accent = batterySettings?.accent ?: 0,
                            showPercentage = batterySettings?.showPercentage ?: true,
                            showStatus = batterySettings?.showStatus ?: true,
                            showChargingIndicator = batterySettings?.showChargingIndicator ?: true,
                            surfaceAlpha = batterySettings?.surfaceAlpha ?: 1f
                        )
                    }
                }
                WidgetStyleGrid(
                    kind = if (clock) "clock" else "battery",
                    selected = previewStyle,
                    reducedMotion = activity?.reducedMotion == true,
                    onPick = { previewStyle = it },
                    batterySettings = batterySettings,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onClose) {
                        Text(uiString(R.string.cancel))
                    }
                    PremiumButton(
                        uiText("Apply"),
                        onClick = { onPick(previewStyle) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun WidgetStyleGrid(
    kind: String,
    selected: Int,
    reducedMotion: Boolean,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    batterySettings: BatteryWidgetSettings? = null,
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val clock = kind == "clock"
    val names = if (clock) clockNames else batteryNames
    val groups = remember(kind) { WidgetStyleCatalog.groups(kind) }
    var group by rememberSaveable(kind) { mutableStateOf(groups.first()) }
    val styles = remember(kind, group, groups) { WidgetStyleCatalog.stylesInGroup(kind, group.takeIf { it in groups } ?: groups.first()) }
    val currentStyle = selected.coerceIn(names.indices)
    val previewTime = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 24)
            set(Calendar.SECOND, 0)
        }.time
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (header != null) item(key = "preview", span = { GridItemSpan(maxLineSpan) }) { header() }
        if (groups.size > 1) item(key = "categories", span = { GridItemSpan(maxLineSpan) }) {
            WidgetStyleCategories(kind, group, onSelect = { group = it })
        }
        items(styles, key = { it }) { index ->
            WidgetStyleTile(
                name = uiText(names[index]),
                selected = currentStyle == index,
                reducedMotion = reducedMotion,
                onClick = { onPick(index) }
            ) {
                if (clock) {
                    ClockStyleFace(index, previewTime, 72)
                } else {
                    BatteryStyleFace(
                        index, 72, false, { .72f }, { batteryWidgetColor(batterySettings?.accent ?: 0, 72, false) },
                        showPercentage = batterySettings?.showPercentage ?: true,
                        showStatus = batterySettings?.showStatus ?: true,
                        showChargingIndicator = batterySettings?.showChargingIndicator ?: true,
                        surfaceAlpha = batterySettings?.surfaceAlpha ?: 1f
                    )
                }
            }
        }
        if (footer != null) item(key = "options", span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WidgetStyleCategories(
    kind: String,
    selected: String,
    onSelect: (String) -> Unit,
    chipModifier: (String) -> Modifier = { Modifier },
    label: @Composable (String) -> String = { uiText(it) }
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WidgetStyleCatalog.groups(kind).forEach { group ->
            FilterChip(
                selected = selected == group,
                onClick = { onSelect(group) },
                label = { Text(label(group)) },
                modifier = chipModifier(group),
                shape = RoundedCornerShape(8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = colors.onSurfaceVariant,
                    selectedContainerColor = colors.onSurface,
                    selectedLabelColor = colors.surface
                )
            )
        }
    }
}

@Composable
private fun WidgetStyleTile(
    name: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    preview: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val stroke by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.10f),
        animationSpec = if (reducedMotion) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "widget style outline"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = shape,
        color = Color(0xFF151822),
        border = BorderStroke(if (selected) 2.dp else 1.dp, stroke)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E1018)),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalContentColor provides KabirDesign.ink) {
                    preview()
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = uiText("Selected"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
