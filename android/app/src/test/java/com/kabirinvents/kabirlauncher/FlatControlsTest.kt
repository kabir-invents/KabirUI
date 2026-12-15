package com.kabirinvents.kabirlauncher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlatControlsTest {
    @Test fun searchIsOpaqueAndWhiteTextIsReadableInEveryState() {
        for (focused in listOf(false, true)) {
            for (contrast in listOf(false, true)) {
                val surface = searchFieldColor(focused, contrast)
                assertEquals(1f, surface.alpha, 0f)
                assertTrue(1.05f / (surface.luminance() + .05f) >= 7f)
            }
        }
    }

    @Test fun focusChangesTheFillAndHighContrastAlwaysUsesBlack() {
        assertNotEquals(searchFieldColor(false, false), searchFieldColor(true, false))
        assertEquals(Color.Black, searchFieldColor(false, true))
        assertEquals(Color.Black, searchFieldColor(true, true))
    }
}
