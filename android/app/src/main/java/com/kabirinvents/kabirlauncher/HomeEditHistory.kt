package com.kabirinvents.kabirlauncher

import androidx.compose.material3.Snackbar
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

internal data class HomeEditSnapshot(
    val modeId: String,
    val items: List<HomeItem>,
    val dock: List<String>,
    val columns: Int,
    val rows: Int,
    val homePageCount: Int,
    val dockSlots: Int,
    val iconScale: Float,
    val labels: Boolean,
    val freePlacementEnabled: Boolean
)

@Composable
internal fun HomeEditUndoHost(a: MainActivity, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val revision = a.homeUndoRevision
    val canUndo = a.canUndoHomeEdit

    LaunchedEffect(revision) {
        if (!canUndo) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = uiString(R.string.home_change_made),
            actionLabel = uiString(R.string.undo_home_change_action),
            withDismissAction = true,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) a.undoHomeEdit()
    }

    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            containerColor = Color.Black,
            contentColor = Color.White,
            actionColor = Color.White,
            dismissActionContentColor = Color.White
        )
    }
}
