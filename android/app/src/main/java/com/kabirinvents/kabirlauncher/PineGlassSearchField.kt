package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics

internal val SearchPillOpticalLens = SemanticsPropertyKey<Boolean>("SearchPillOpticalLens")

/** Keep the same editable control and width motion; only replace its material. */
@Composable
internal fun Modifier.launcherSearchPill(
    expanded: Boolean,
    focused: Boolean,
    highContrast: Boolean,
    reducedMotion: Boolean,
    quickSearch: Boolean = false,
    wallpaper: Bitmap? = null,
): Modifier {
    val width by animateFloatAsState(
        targetValue = if (expanded) 1f else if (quickSearch) .42f else .66f,
        animationSpec = if (reducedMotion) snap() else tween(if (quickSearch) 185 else 140, easing = FastOutSlowInEasing),
        label = "search_pill_width",
    )
    val shape = RoundedCornerShape(50)
    val surface = when {
        quickSearch && focused -> Color(0xFF242426)
        quickSearch -> Color(0xF02A2A2C)
        focused -> Color(0xFF242424)
        else -> Color(0xF0383838)
    }
    val optical = !highContrast && hasWallpaperLens(wallpaper)
    val fill = if (optical) {
        Modifier.wallpaperLensSurface(
            wallpaper, shape, Color(0xFF111A20).copy(alpha = if (focused) .63f else .58f)
        )
    } else Modifier.background(surface, shape)
    return fillMaxWidth(width)
        .then(fill)
        .semantics { this[SearchPillOpticalLens] = optical }
        .border(
            if (highContrast) 2.dp else 1.dp,
            Color.White.copy(alpha = if (highContrast) .85f else if (focused && quickSearch) .37f else if (focused) .50f else if (optical) .30f else .15f),
            shape,
        )
}
