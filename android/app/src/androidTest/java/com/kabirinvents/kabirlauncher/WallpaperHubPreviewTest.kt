package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
        val scenario = compose.activityRule.scenario
        val originalStyle = compose.runOnIdle { compose.activity.wallpaperStyle }
        var mountedActivity: MainActivity? = null
        fun showPreview(style: Int) {
            scenario.onActivity { current ->
                current.wallpaperStyle = style
                // System wallpaper color updates can recreate MainActivity mid-suite.
                // Restore only the test content if the host was replaced.
                if (mountedActivity !== current) {
                    current.setContent { WallpaperHub(current, {}) }
                    mountedActivity = current
                }
            }
        }
        try {
            waitForImage("wallpaper_hub_sample") { showPreview(-1) }
            compose.onNodeWithText("Collection sample").assertIsDisplayed()
            compose.onAllNodesWithText("Aurora Eclipse").onFirst().assertIsDisplayed()
            compose.onNodeWithTag("wallpaper_hub_selected").assertDoesNotExist()

            // Update launcher state without changing the emulator or user's system wallpaper.
            waitForImage("wallpaper_hub_selected") { showPreview(0) }
            compose.onNodeWithText("Dusk").assertIsDisplayed()
            compose.onNodeWithTag("wallpaper_hub_sample").assertDoesNotExist()
        } finally {
            scenario.onActivity { it.wallpaperStyle = originalStyle }
        }
    }

    private fun waitForImage(tag: String, updateHost: () -> Unit) {
        compose.waitUntil(10_000) {
            updateHost()
            compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
    }
}
