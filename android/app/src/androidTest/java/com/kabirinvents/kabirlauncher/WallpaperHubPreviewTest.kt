package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WallpaperHubPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun distinguishesSystemWallpaperSampleFromSelectedImage() {
        val activity = compose.activity
        val originalStyle = activity.wallpaperStyle
        try {
            compose.runOnUiThread {
                activity.wallpaperStyle = -1
                activity.setContent { WallpaperHub(activity, {}) }
            }
            waitForImage("wallpaper_hub_sample")
            compose.onNodeWithText("System wallpaper").assertIsDisplayed()
            compose.onNodeWithText("Current image unavailable. Showing Dusk as an example.").assertIsDisplayed()
            compose.onNodeWithTag("wallpaper_hub_selected").assertDoesNotExist()

            // Update launcher state without changing the emulator or user's system wallpaper.
            compose.runOnIdle { activity.wallpaperStyle = 0 }
            waitForImage("wallpaper_hub_selected")
            compose.onNodeWithText("Dusk").assertIsDisplayed()
            compose.onNodeWithTag("wallpaper_hub_sample").assertDoesNotExist()
        } finally {
            compose.runOnUiThread { activity.wallpaperStyle = originalStyle }
        }
    }

    private fun waitForImage(tag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
    }
}
