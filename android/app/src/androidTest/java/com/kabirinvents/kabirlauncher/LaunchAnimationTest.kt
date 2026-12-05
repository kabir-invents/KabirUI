package com.kabirinvents.kabirlauncher

import android.graphics.Rect
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaunchAnimationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun usesIconInsteadOfTileAndConsumesOrigin() {
        val activity = compose.activity
        var captured: Rect? = null
        var firstOptionsPresent = false
        var secondOptionsPresent = true
        compose.waitUntil(20_000) { activity.apps.isNotEmpty() }
        val app = compose.runOnIdle { activity.apps.first() }
        compose.runOnUiThread {
            activity.setContent {
                FocusedTheme(activity) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AppTile(app, labels = true, round = false,
                            modifier = Modifier.size(120.dp, 112.dp).testTag("launch_test_tile"),
                            iconSizeLimit = 40.dp,
                            onClick = {
                                activity.power = 500
                                activity.systemMotionDisabled = false
                                activity.motionPresetId = MotionPresetCatalog.DEFAULT_ID
                                captured = activity.launchIconBounds?.let { Rect(it) }
                                firstOptionsPresent = activity.appLaunchOptions() != null
                                secondOptionsPresent = activity.appLaunchOptions() != null
                            },
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("launch_test_tile").performTouchInput { click() }
        compose.runOnIdle {
            assertNotNull(captured)
            val density = activity.resources.displayMetrics.density
            val rect = checkNotNull(captured)
            assertTrue(rect.width() in (27 * density).toInt()..(58 * density).toInt())
            assertTrue(rect.height() in (27 * density).toInt()..(58 * density).toInt())
            assertTrue(firstOptionsPresent)
            assertFalse(secondOptionsPresent)
            activity.systemMotionDisabled = true
            activity.launchIconBounds = rect
            assertNotNull(activity.appLaunchOptions())
            assertNull(activity.launchIconBounds)
        }
    }
}
