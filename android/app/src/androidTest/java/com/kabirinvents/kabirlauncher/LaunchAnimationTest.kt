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

    @Test fun decodedCustomIconIsAvailableForLaunchWithoutReadingTheFileAgain() {
        val context = compose.activity
        val file = java.io.File.createTempFile("launch-icon-", ".png", context.cacheDir)
        try {
            val bitmap = android.graphics.Bitmap.createBitmap(20, 40, android.graphics.Bitmap.Config.ARGB_8888)
            file.outputStream().use { assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
            val uri = android.net.Uri.fromFile(file).toString()
            val decoded = AppCatalog.loadCustomIcon(context, uri)
            assertNotNull(decoded)
            assertTrue(file.delete())
            org.junit.Assert.assertSame(decoded, AppCatalog.getCachedCustomIcon(uri))
        } finally {
            file.delete()
        }
    }

    @Test fun realAppLaunchSendsIconThumbnailForColdAndRepeatLaunches() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val ui = instrumentation.uiAutomation
        val activity = compose.activity
        val target = "com.android.settings"
        org.junit.Assume.assumeTrue(
            androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("verifyLaunchMotion") == "true"
        )
        assertTrue("Android animations must be enabled for this test",
            android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled())
        compose.waitUntil(20_000) { activity.apps.any { it.key.startsWith("$target/") } }
        val app = compose.runOnIdle { activity.apps.first { it.key.startsWith("$target/") } }
        compose.runOnUiThread {
            activity.power = 500
            activity.systemMotionDisabled = false
            activity.motionPresetId = MotionPresetCatalog.DEFAULT_ID
            checkNotNull(AppCatalog.loadIcon(activity, app.key, activity.iconPack, activity.iconConfig.shape != 0))
            activity.setContent {
                FocusedTheme(activity) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AppTile(app, labels = true, round = false,
                            modifier = Modifier.size(120.dp, 112.dp).testTag("real_launch_icon"),
                            iconSizeLimit = 44.dp,
                            onClick = { activity.launch(app) }
                        )
                    }
                }
            }
        }
        repeat(2) { attempt ->
            compose.onNodeWithTag("real_launch_icon").performTouchInput { click() }
            try {
                val deadline = android.os.SystemClock.uptimeMillis() + 10_000
                while (ui.rootInActiveWindow?.packageName?.toString() != target &&
                    android.os.SystemClock.uptimeMillis() < deadline) android.os.SystemClock.sleep(100)
                assertTrue("Settings must open on launch ${attempt + 1}", ui.rootInActiveWindow?.packageName?.toString() == target)
                instrumentation.runOnMainSync {
                    val bounds = activity.lastLaunchThumbnailBounds
                    assertNotNull("Android must receive the real icon thumbnail, not the fallback", bounds)
                    val px = 44 * activity.resources.displayMetrics.density
                    assertTrue("The launch should originate at icon size", bounds!!.width() in (px * .65f).toInt()..(px * 1.4f).toInt())
                }
                android.os.SystemClock.sleep(950)
            } finally {
                ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            }
            val deadline = android.os.SystemClock.uptimeMillis() + 5_000
            while (ui.rootInActiveWindow?.packageName?.toString() != activity.packageName &&
                android.os.SystemClock.uptimeMillis() < deadline) android.os.SystemClock.sleep(100)
            assertTrue("The launcher must be visible again", ui.rootInActiveWindow?.packageName?.toString() == activity.packageName)
            android.os.SystemClock.sleep(450)
        }
    }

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
