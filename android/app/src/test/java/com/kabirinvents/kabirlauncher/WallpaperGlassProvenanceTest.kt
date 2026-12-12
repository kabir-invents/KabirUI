package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperGlassProvenanceTest {
    @Test fun onlyConfirmedLauncherWallpaperCanBeSampled() {
        assertTrue(sameLauncherWallpaper(71, 71, 9))
        assertTrue(sameLauncherWallpaper(71, 71, PersonalWallpaper.STYLE))
        assertFalse(sameLauncherWallpaper(71, 71, -1))
        assertFalse(sameLauncherWallpaper(71, 72, 9))
        assertFalse(sameLauncherWallpaper(-1, -1, 9))
        assertFalse(sameLauncherWallpaper(0, 0, 9))
    }

    @Test fun onlyChromeChangesMaterial() {
        assertTrue(isNeutralChrome(.11f, .11f, .13f, .91f))
        assertTrue(isNeutralChrome(1f, 1f, 1f, .12f))
        assertFalse(isNeutralChrome(0f, 0f, 0f, 0f))
        assertFalse(isNeutralChrome(.87f, .12f, .12f, 1f))
        assertFalse(isNeutralChrome(1f, 1f, 1f, 1f))
    }
}
