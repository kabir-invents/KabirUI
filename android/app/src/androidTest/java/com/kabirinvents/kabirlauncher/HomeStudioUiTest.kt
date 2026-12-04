package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class HomeStudioUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsDraftEditUndoRecoverApplyAndRestore() {
        val a = compose.activity
        compose.waitUntil(20_000) { a.apps.any { !it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX) } }
        compose.runOnUiThread {
            a.systemMotionDisabled = true
            a.locked = false
            val fixtureApp = a.apps.first { !it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX) }
            a.items.clear()
            a.items.add(HomeItem("studio-existing-app", "app", key = fixtureApp.key, positionLocked = true))
            a.dock.clear()
            a.dock.add(fixtureApp.key)
            a.getSharedPreferences("launcher", 0).edit().putBoolean("initialized_v2", true).apply()
            a.completeOnboarding()
            resetSettingsNavigationState(a)
            a.getSharedPreferences("home_studio_draft", 0).edit().remove(a.activeHomeModeId).commit()
            a.setContent { SettingsScreen(a, { a.setContent { Launcher(a) } }, {}, {}, {}) }
        }
        val original = compose.runOnIdle { a.captureHomeEdit() }
        val app = compose.runOnIdle { a.apps.first { !it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX) } }
        val label = compose.runOnIdle { a.appLabel(app) }
        compose.onNode(hasText(a.getString(R.string.settings_home_layout)) and hasClickAction())
            .performScrollTo().performClick()
        val studio = compose.onNodeWithText("Home Studio")
        studio.performScrollTo().performClick()
        compose.onNodeWithTag("studio_prompt").performTextInput("Apps near the bottom")
        compose.onNodeWithTag("studio_widget_clock").performClick()
        compose.onNodeWithTag("studio_app_search").performTextInput(label)
        compose.onNodeWithTag("studio_app_${app.key}").performScrollTo().performClick()
        picture("01-selections")
        compose.onNodeWithTag("studio_generate").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Your home is ready").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Your home is ready").assertIsDisplayed()
        picture("02-ready")
        val draft = compose.runOnIdle {
            assertEquals(original, a.captureHomeEdit())
            HomeStudioDraft.decode(a.getSharedPreferences("home_studio_draft", 0).getString(a.activeHomeModeId, null))!!
        }
        val appItem = draft.items.single { it.kind == "app" }
        compose.onNodeWithTag("studio_make_changes").performClick()
        compose.onNodeWithTag("finish_home_item_${appItem.id}").performClick()
        compose.onNodeWithTag("studio_scoped_prompt").performTextInput("remove")
        compose.onNodeWithTag("studio_send_edit").performClick()
        compose.onNodeWithTag("finish_home_item_${appItem.id}").assertDoesNotExist()
        draft.items.filterNot { it.id == appItem.id }.forEach {
            compose.onNodeWithTag("finish_home_item_${it.id}").assertExists()
        }
        picture("03-scoped-edit")
        compose.onNodeWithTag("studio_undo").performClick()
        compose.onNodeWithTag("finish_home_item_${appItem.id}").assertExists()
        compose.onNodeWithText("Back").performClick()
        studio.performScrollTo().performClick()
        compose.onNodeWithTag("finish_home_item_${appItem.id}").assertExists()
        compose.runOnIdle { assertEquals(original, a.captureHomeEdit()) }
        compose.onNodeWithTag("studio_review_continue").performClick()
        compose.runOnIdle { assertEquals(original, a.captureHomeEdit()); a.locked = true }
        compose.onNodeWithTag("studio_apply").performClick()
        compose.onNodeWithText("Couldn’t add the page.", substring = true).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(original, a.captureHomeEdit())
            assertNotNull(a.getSharedPreferences("home_studio_draft", 0).getString(a.activeHomeModeId, null))
            a.locked = false
        }
        compose.onNodeWithTag("studio_apply").performClick()
        compose.onNodeWithTag("studio_continue").assertIsDisplayed()
        picture("04-saved")
        compose.onNodeWithTag("studio_continue").performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("home_item_${appItem.id}", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("startup_loading_screen", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("home_item_${appItem.id}", useUnmergedTree = true).assertIsDisplayed()
        picture("05-live-home")
        compose.runOnIdle {
            val added = a.items.filter { it.page == original.homePageCount }
            assertEquals(draft.items.map { it.id }.toSet(), added.map { it.id }.toSet())
            assertEquals(original.items, a.items.filter { it.page != original.homePageCount })
            assertEquals(original.dock, a.dock.toList())
            val stored = a.getSharedPreferences("launcher", 0).getString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY, null)
            assertEquals(added.map { it.id }.toSet(), LauncherWorkspaceStore.decodeWorkspace(stored, "").filter { it.page == original.homePageCount }.map { it.id }.toSet())
            assertTrue(a.undoHomeEdit())
            assertEquals(original, a.captureHomeEdit())
        }
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        try {
            val path = File(compose.activity.getExternalFilesDir(null), "studio-$name.png")
            path.outputStream().use { check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { image.recycle() }
    }
}
