package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperProvenanceTest {
    @Test fun onlyCurrentLauncherWallpaperMatchesRecordedId() {
        assertTrue(sameLauncherWallpaper(71, 71, 9))
        assertTrue(sameLauncherWallpaper(71, 71, PersonalWallpaper.STYLE))
        assertFalse(sameLauncherWallpaper(71, 71, -1))
        assertFalse(sameLauncherWallpaper(71, 72, 9))
        assertFalse(sameLauncherWallpaper(-1, -1, 9))
        assertFalse(sameLauncherWallpaper(0, 0, 9))
    }
}
