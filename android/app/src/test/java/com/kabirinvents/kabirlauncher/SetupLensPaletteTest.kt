package com.kabirinvents.kabirlauncher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupLensPaletteTest {
    @Test fun brightAndDarkAreasChooseReadableOppositeInk() {
        val dark = setupLensPalette(.08f, false)
        val bright = setupLensPalette(.6f, false)
        assertEquals(Color.White, dark.ink)
        assertEquals(Color(0xFF10151C), bright.ink)
        for (palette in listOf(dark, bright)) for (background in listOf(Color.Black, Color.White)) {
            val b = palette.tint.compositeOver(background).luminance()
            val f = palette.ink.luminance()
            assertTrue("text contrast on ${background}", (maxOf(f,b)+.05f)/(minOf(f,b)+.05f) >= 4.5f)
        }
    }

    @Test fun pressAddsTintWithoutSwitchingThePalette() {
        for (backdrop in listOf(.1f,.7f)) {
            val normal = setupLensPalette(backdrop, false)
            val pressed = setupLensPalette(backdrop, true)
            assertEquals(normal.ink, pressed.ink)
            assertTrue(pressed.tint.alpha > normal.tint.alpha)
        }
    }
}
