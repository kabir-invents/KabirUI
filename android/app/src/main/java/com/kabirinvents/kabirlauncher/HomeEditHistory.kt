package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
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

internal data class PinConfirmation(val revision: Int, val message: String)

internal val PinCheckProgress = SemanticsPropertyKey<Float>("PinCheckProgress")

@Composable
private fun PinCheck(reduced: Boolean) {
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) progress.snapTo(1f)
        else if (progress.value < 1f) progress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.size(32.dp).testTag("home_pin_check")
        .semantics { this[PinCheckProgress] = if (reduced) 1f else progress.value }
        .graphicsLayer {
            val p = if (reduced) 1f else progress.value
            scaleX = .92f + .08f * p
            scaleY = scaleX
        }
        .background(Color(0xFF30463D), RoundedCornerShape(10.dp)).padding(6.dp)) {
        drawCompletionCheck(Color.White, if (reduced) 1f else progress.value, 2.2.dp.toPx())
    }
}

@Composable
internal fun HomeEditUndoHost(a: MainActivity, modifier: Modifier = Modifier) {
    val notice = a.pinConfirmation ?: return
    if (notice.revision != a.homeUndoRevision || !a.canUndoHomeEdit) return
    val hostState = remember(notice.revision) { SnackbarHostState() }
    LaunchedEffect(notice) {
        try {
            val result = hostState.showSnackbar(
                message = notice.message,
                actionLabel = uiString(R.string.undo_home_change_action),
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && a.homeUndoRevision == notice.revision) {
                a.undoHomeEdit()
            }
        } finally {
            if (a.pinConfirmation == notice) a.pinConfirmation = null
        }
    }
    // A replacement confirmation must not leave the old check and Undo on screen.
    key(notice.revision) {
        SnackbarHost(hostState = hostState, modifier = modifier) { data ->
            Snackbar(
                containerColor = Color(0xFF1C1D20), contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                action = {
                    TextButton(onClick = data::performAction) {
                        Text(data.visuals.actionLabel.orEmpty(), color = Color.White)
                    }
                },
                dismissAction = {
                    IconButton(onClick = data::dismiss,
                        modifier = Modifier.semantics { contentDescription = uiString(R.string.close) }) {
                        CloseGlyph(color = Color.White, size = 14.dp)
                    }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PinCheck(a.reducedMotion)
                    Text(data.visuals.message)
                }
            }
        }
    }
}
