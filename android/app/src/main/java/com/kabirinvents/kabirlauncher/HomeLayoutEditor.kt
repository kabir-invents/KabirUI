package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeLayoutEditor(
    a: MainActivity,
    minimumPageCount: Int,
    onDismiss: () -> Unit,
    onDeletePage: (() -> Unit)? = null,
    onApply: (columns: Int, rows: Int, iconScale: Float, labels: Boolean, dockSlots: Int, homePages: Int) -> Boolean
) {
    var columns by remember(a.columns) { mutableIntStateOf(a.columns) }
    var rows by remember(a.rows) { mutableIntStateOf(a.rows) }
    var iconScale by remember(a.iconConfig.scale) { mutableFloatStateOf(a.iconConfig.scale) }
    var labels by remember(a.labels) { mutableStateOf(a.labels) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(uiString(R.string.delete_page)) },
            confirmButton = {
                PineGlassButton(onClick = {
                    confirmDelete = false
                    onDeletePage?.invoke()
                }) { Text(uiString(R.string.delete_page)) }
            },
            dismissButton = {
                PineGlassSecondaryButton(onClick = { confirmDelete = false }) { Text(uiString(R.string.cancel)) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (LocalLauncherOptics.current == null) KabirDesign.chromeBackground else Color(0xDC222222),
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = .36f)) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * .84f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(uiString(R.string.home_layout), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(uiString(R.string.grid), style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = .76f))
                Text(uiString(R.string.columns), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (4..6).forEach { value ->
                        FilterChip(
                            selected = columns == value,
                            onClick = { columns = value },
                            enabled = !a.freePlacementEnabled,
                            label = { Text(value.toString()) },
                            modifier = Modifier.testTag("home_layout_columns_$value")
                        )
                    }
                }
                Text(uiString(R.string.rows), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (4..7).forEach { value ->
                        FilterChip(
                            selected = rows == value,
                            onClick = { rows = value },
                            enabled = !a.freePlacementEnabled,
                            label = { Text(value.toString()) },
                            modifier = Modifier.testTag("home_layout_rows_$value")
                        )
                    }
                }
                if (a.freePlacementEnabled) {
                    Text(uiString(R.string.turn_off_free_placement_to_adjust_grid_columns_and_rows), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(uiString(R.string.icon_size), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text("${(iconScale * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                LiquidGlassSlider(
                    value = iconScale,
                    onValueChange = { iconScale = it },
                    valueRange = .8f..1.3f,
                    steps = 4,
                    modifier = Modifier.testTag("home_layout_icon_size")
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(uiString(R.string.show_app_labels), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Switch(checked = labels, onCheckedChange = { labels = it }, modifier = Modifier.testTag("home_layout_labels"))
            }

            if (onDeletePage != null) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(uiString(R.string.delete_page))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PineGlassSecondaryButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(uiString(R.string.cancel))
                }
                PineGlassButton(
                    onClick = {
                        if (onApply(columns, rows, iconScale, labels, a.dockSlots, a.homePageCount)) onDismiss()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("home_layout_apply")
                ) {
                    Text(uiString(R.string.apply))
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    decreaseEnabled: Boolean,
    increaseEnabled: Boolean,
    testTag: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(uiText(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        PineGlassSecondaryButton(
            onClick = onDecrease,
            enabled = decreaseEnabled,
            modifier = Modifier.size(width = 48.dp, height = 44.dp).semantics { contentDescription = "${uiString(R.string.remove)} $label" }.testTag("${testTag}_decrease"),
            contentPadding = PaddingValues(0.dp)
        ) { Text("−", fontSize = 20.sp) }
        Text(value.toString(), modifier = Modifier.widthIn(min = 44.dp).padding(horizontal = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        PineGlassSecondaryButton(
            onClick = onIncrease,
            enabled = increaseEnabled,
            modifier = Modifier.size(width = 48.dp, height = 44.dp).semantics { contentDescription = "${uiString(R.string.add)} $label" }.testTag("${testTag}_increase"),
            contentPadding = PaddingValues(0.dp)
        ) { Text("+", fontSize = 19.sp) }
    }
}
