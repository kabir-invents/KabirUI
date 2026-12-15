package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.*
import org.junit.runner.RunWith

/** Run first on an empty, isolated -PkabirPreview=true installation. */
@RunWith(AndroidJUnit4::class)
class PreviewFirstLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        ui.waitForIdle(250, 5000)
        // Compose can settle before the emulator compositor presents the final frame.
        android.os.SystemClock.sleep(450)
        val shot = checkNotNull(ui.takeScreenshot())
        try {
            File(compose.activity.getExternalFilesDir(null), "preview-$name.png").outputStream().use {
                check(shot.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { shot.recycle() }
    }

    @Test fun cleanLaunchThroughEverydayAndDrawer() {
        val a = compose.activity
        Assume.assumeTrue(a.packageName.endsWith(".preview") && !a.onboarded)
        compose.waitUntil(30_000) { a.apps.size >= 10 }
        compose.runOnIdle { Assert.assertFalse(a.dockOutlineEnabled); Assert.assertFalse(a.actionSounds.enabled) }
        compose.onNodeWithContentDescription("Introducing KabirUI 6.5").assertIsDisplayed()
        compose.onNodeWithText("A minimal home screen, built for speed.").assertDoesNotExist()
        compose.onNodeWithTag("startup_loading_screen", useUnmergedTree = true).assertDoesNotExist()
        capture("01-introducing")
        compose.onNodeWithTag("intro_welcome_next").performClick()
        compose.onNodeWithContentDescription("Agree to the Privacy Policy").performClick()
        compose.onNodeWithContentDescription("Agree to the Terms of Use").performClick()
        compose.onNodeWithText("Agree and continue").performClick()

        val list = compose.onNodeWithTag("setup_app_selection_list")
        val row = hasTestTag("setup_first_app_row")
        val names = compose.runOnIdle {
            a.apps.map { a.appLabel(it) }.filter { it.isNotBlank() && !it.startsWith("Kabir") }
                .distinct().sorted().take(10)
        }
        Assert.assertEquals(10, names.size)
        for (name in names) {
            val app = row and hasText(name)
            list.performScrollToNode(app)
            compose.onAllNodes(app).onFirst().performClick()
        }
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Auto").assertIsSelected()
        compose.onNodeWithText("Use device location").assertIsDisplayed()
        capture("06-weather")
        compose.onNodeWithText("Do later").performScrollTo().performClick()
        compose.onNodeWithText("Grid").assertIsSelected()
        compose.onNodeWithText("List").assertIsNotSelected()
        compose.onNodeWithText("App Library").assertIsNotSelected()
        capture("07-drawer-choices")
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithTag("setup_completion_check", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle {
            Assert.assertFalse(a.actionSounds.enabled)
            Assert.assertTrue(a.onboarded && !a.labels && !a.dockOutlineEnabled)
            Assert.assertEquals(1.15f, a.iconConfig.scale, .0001f)
            Assert.assertEquals(8, (a.dock + a.items.filter { it.kind == "app" }.map { it.key }).distinct().size)
        }
        capture("08-all-set")
        compose.onNodeWithTag("all_set_continue").performClick()
        compose.onNodeWithTag("home_page_0").assertIsDisplayed()
        fun checkDock() {
            repeat(4) { i ->
                compose.onNode(hasAnyAncestor(hasTestTag("home_dock_slot_$i")) and hasClickAction(),
                    useUnmergedTree = true).assertIsDisplayed()
            }
        }
        checkDock()
        compose.onNodeWithTag("setup_all_set").assertDoesNotExist()
        if (compose.onAllNodesWithTag("whats_new_dismiss").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("whats_new_dismiss").performClick()
        }
        compose.onNodeWithTag("whats_new_banner").assertDoesNotExist()
        capture("09-home")
        compose.runOnIdle { a.setDockOutlineEnabled(true) }
        checkDock()
        capture("10-home-outline")
        compose.runOnIdle { a.setDockOutlineEnabled(false) }
        compose.onRoot().performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(width*.5f, height*.76f),
                androidx.compose.ui.geometry.Offset(width*.5f, height*.32f), 280)
        }
        compose.onNodeWithTag("drawer_alphabet").assertIsDisplayed()
        capture("11-grid")
        compose.onNodeWithTag("drawer_alphabet").performClick()
        compose.onNodeWithTag("drawer_alphabet_choices").assertIsDisplayed()
        capture("12-letters")
        compose.onAllNodes(hasAnyAncestor(hasTestTag("drawer_alphabet_choices")) and hasClickAction())
            .onFirst().performClick()
        compose.onNodeWithTag("drawer_actions").performClick()
        compose.onNodeWithTag("drawer_layout_list").performClick()
        compose.onNodeWithTag("drawer_alphabet").assertIsDisplayed()
        capture("13-list")
        compose.runOnIdle { a.drawerConfigChanged { it.copy(viewMode = DrawerViewMode.GRID) } }
    }
}
