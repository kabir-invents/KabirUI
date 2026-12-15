package com.kabirinvents.kabirlauncher

import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CLICKER_KEY = "home_mode_clicker"

internal fun MainActivity.setHomeModeClicker(enabled: Boolean) {
    getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
        .edit().putBoolean(CLICKER_KEY, enabled).apply()
    homeModeRevision++
}

private fun MainActivity.clickerSelected(): Boolean =
    getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE).getBoolean(CLICKER_KEY, false)

@Composable
internal fun rememberHomeModeClicker(a: MainActivity, count: Int): Boolean {
    val selected = remember(a.homeModeRevision) { a.clickerSelected() }
    val eligible = count in 2..3
    LaunchedEffect(selected, eligible) {
        if (selected && !eligible) a.setHomeModeClicker(false)
    }
    return selected && eligible
}

@Composable
internal fun HomeModeSwitchControl(
    a: MainActivity, modifier: Modifier, scrolling: Boolean, clickerSwipe: Modifier, onManage: () -> Unit
) {
    val modes = remember(a.homeModeRevision) { a.homeModes.map { it.id to it.name } }
    if (!rememberHomeModeClicker(a, modes.size)) {
        HomeModeSelector(a, modifier, onManage)
    } else {
        val label = uiString(R.string.home_mode_clicker)
        Box(
            modifier.size(width = 120.dp, height = 48.dp)
                .then(clickerSwipe)
                .semantics {
                    contentDescription = label
                    customActions = modes.map { mode ->
                        CustomAccessibilityAction(mode.second) { a.activateHomeMode(mode.first); true }
                    }
                }
                .pointerInput(modes.map { it.first }, scrolling) {
                    if (scrolling) return@pointerInput
                    coroutineScope {
                        var taps = 0
                        var pending: Job? = null
                        fun clear() {
                            pending?.cancel()
                            pending = null
                            taps = 0
                        }
                        detectTapGestures(
                            onPress = {
                                pending?.cancel()
                                if (!tryAwaitRelease()) clear()
                            },
                            onLongPress = {
                                clear()
                                a.activateHomeMode(modes[0].first)
                            },
                            onTap = {
                                pending?.cancel()
                                taps++
                                if (taps == 3) {
                                    clear()
                                    modes.getOrNull(2)?.let { a.activateHomeMode(it.first) }
                                } else if (taps == 2 && modes.size == 2) {
                                    clear()
                                    a.activateHomeMode(modes[1].first)
                                } else {
                                    pending = launch {
                                        delay(viewConfiguration.doubleTapTimeoutMillis)
                                        val count = taps
                                        taps = 0
                                        pending = null
                                        if (count == 2) a.activateHomeMode(modes[1].first)
                                    }
                                }
                            }
                        )
                    }
                }
        )
    }
}

@Composable
internal fun HomeModeSwitchSettings(a: MainActivity, modes: List<HomeMode>) {
    val eligible = modes.size in 2..3
    val clicker = rememberHomeModeClicker(a, modes.size)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(uiString(R.string.home_mode_switch_control), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !clicker, onClick = { a.setHomeModeClicker(false) },
                label = { Text(uiString(R.string.home_mode_picker)) })
            FilterChip(selected = clicker, onClick = { a.setHomeModeClicker(true) }, enabled = eligible,
                label = { Text(uiString(R.string.home_mode_clicker)) })
        }
        if (!eligible) {
            Text(uiString(R.string.home_mode_clicker_limit), style = MaterialTheme.typography.bodySmall)
        } else if (clicker) {
            Text(uiString(R.string.home_mode_clicker_hint), style = MaterialTheme.typography.bodySmall)
            val gestures = listOf(R.string.home_mode_long_press, R.string.home_mode_double_tap, R.string.home_mode_triple_tap)
            modes.forEachIndexed { index, mode ->
                Text(uiFormat(gestures[index], "name" to mode.name), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
