package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperStudioTest {
    @Test fun cropFillsPortraitScreenAndCanBeReframedToEachEdge() {
        val centered = wallpaperCropBounds(4000, 3000, .5f, WallpaperStudioSettings())
        assertEquals(WallpaperCropBounds(1250, 0, 1500, 3000), centered)

        val lowerRight = wallpaperCropBounds(4000, 3000, .5f, WallpaperStudioSettings(zoom = 2f, panX = 1f, panY = 1f))
        assertEquals(WallpaperCropBounds(3250, 1500, 750, 1500), lowerRight)
        assertTrue(lowerRight.left + lowerRight.width <= 4000)
        assertTrue(lowerRight.top + lowerRight.height <= 3000)
    }

    @Test fun settingsClampToSupportedEditorRanges() {
        val settings = WallpaperStudioSettings(zoom = 8f, panX = -3f, panY = 2f, dim = 1f, tone = "sepia").normalized()
        assertEquals(WallpaperStudioSettings(2.5f, -1f, 1f, .55f, "natural"), settings)
    }

    @Test fun settingsRoundTripAcrossHomeModeSnapshots() {
        val chosen = WallpaperStudioSettings(zoom = 1.8f, panX = .3f, panY = -.4f, dim = .22f, tone = "warm")
        val savedMode = HomeMode("focus", "Focus", "{\"wallpaper_studio\":${chosen.toJson()}}")
        val restored = HomeModeRules.decodeModes(HomeModeRules.encodeModes(listOf(savedMode))).single()
        val rawSettings = org.json.JSONObject(restored.snapshot).optString("wallpaper_studio")
        assertEquals(chosen, WallpaperStudioSettings.fromJson(rawSettings))
    }
}
