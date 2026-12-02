package com.kabirinvents.kabirlauncher

import androidx.compose.ui.graphics.Color

/** Shared accents for clock text and battery indicators. Append new entries to preserve saved indices. */
internal object WidgetAccentPalette {
    val names = listOf("Coral", "Glacier", "Citrus", "Rose", "Terracotta", "Cobalt", "Mauve", "Olive")
    val colors = listOf(
        Color(0xFFCB6550), Color(0xFF378CAD), Color(0xFF748C25), Color(0xFFB86C87),
        Color(0xFFBE6D57), Color(0xFF5588B3), Color(0xFF9E75A1), Color(0xFF7B8A43)
    )
}
