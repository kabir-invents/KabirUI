package com.kabirinvents.kabirlauncher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** Optional, scoped appearance. A null value leaves the normal controls unchanged. */
internal val LocalSetupControlLens = staticCompositionLocalOf<SetupControlLens?> { null }
internal const val EXTRA_ENABLE_SETUP_LENS_PREVIEW = "com.kabirinvents.kabirlauncher.qa.SETUP_LENS"

internal interface SetupControlLens {
    @Composable fun Scene()
    @Composable fun surface(shape: Shape, pressed: Boolean, isThumb: Boolean = false): SetupLensSurface
}

internal data class SetupLensSurface(val draw: Modifier, val ink: Color, val edge: Color)

internal data class SetupLensPalette(val tint: Color, val ink: Color, val edge: Color)

/** A smoked or milk-glass treatment, never white text over a bright translucent surface. */
internal fun setupLensPalette(backdropLuminance: Float, pressed: Boolean): SetupLensPalette =
    if (backdropLuminance >= .24f) {
        SetupLensPalette(
            tint = Color(0xFFF1F6FA).copy(alpha = if (pressed) .77f else .64f),
            ink = Color(0xFF10151C),
            edge = Color.White.copy(alpha = .74f),
        )
    } else {
        SetupLensPalette(
            tint = Color(0xFF0C1520).copy(alpha = if (pressed) .73f else .60f),
            ink = Color.White,
            edge = Color.White.copy(alpha = .38f),
        )
    }
