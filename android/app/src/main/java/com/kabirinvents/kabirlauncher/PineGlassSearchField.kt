package com.kabirinvents.kabirlauncher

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

/** Solid search field and one width transition; the input and its semantics stay native. */
@Composable
internal fun Modifier.launcherSearchPill(
    expanded: Boolean,
    focused: Boolean,
    highContrast: Boolean,
    reducedMotion: Boolean,
    quickSearch: Boolean = false,
): Modifier {
    val width by animateFloatAsState(
        targetValue = if (expanded) 1f else if (quickSearch) .62f else .66f,
        animationSpec = if (reducedMotion) snap() else tween(if (quickSearch) 165 else 140, easing = FastOutSlowInEasing),
        label = "search_pill_width",
    )
    val shape = RoundedCornerShape(50)
    val surface = searchFieldColor(focused, highContrast)
    return fillMaxWidth(width)
        .background(surface, shape)
        .border(
            if (highContrast) 2.dp else 1.dp,
            Color.White.copy(alpha = if (highContrast) .85f else if (focused) .43f else .28f),
            shape,
        )
}

internal fun searchFieldColor(focused: Boolean, highContrast: Boolean): Color = when {
    highContrast -> Color.Black
    focused -> Color(0xFF383838)
    else -> Color(0xFF242426)
}
