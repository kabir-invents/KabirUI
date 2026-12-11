package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLibraryUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val a get() = compose.activity
    private val suggestions get() = compose.onNodeWithTag("app_library_folder_$LIBRARY_SUGGESTIONS")
    private val expand get() = compose.onNodeWithTag("app_library_expand_$LIBRARY_SUGGESTIONS")
    private val folder get() = compose.onNodeWithTag("app_library_open_folder")
    private val close get() = compose.onNodeWithTag("app_library_close")
    private val search get() = compose.onNodeWithTag("drawer_search", useUnmergedTree = true)
    private val menu get() = compose.onNodeWithTag("drawer_actions")
    private val launched = mutableListOf<String>()
    private val held = mutableListOf<String>()
    private val sentToSearch = mutableListOf<String>()
    private var openedSettings = false

    private fun show() {
        compose.waitUntil(20_000) { a.apps.size >= 8 }
        compose.runOnUiThread {
            a.drawerConfig = AppDrawerConfig()
            a.systemMotionDisabled = true
            a.recentApps.clear()
            a.recentApps.addAll(a.apps.filterNot { it.key in a.hiddenApps }.distinctBy { it.key.substringBefore('/') }.take(5).map { it.key })
            a.setContent {
                MaterialTheme {
                    Drawer(a, true, {}, { launched += it.key }, { held += it.key }, { sentToSearch += it },
                        { openedSettings = true }, {}, {})
                }
            }
        }
        suggestions.assertIsDisplayed()
    }

    @Test fun largeIconsLaunchOrShowOptionsAndMiniGridOpensFolder() {
        show()
        val app = a.recentApps.first()
        val icon = compose.onNodeWithTag("app_library_icon_${LIBRARY_SUGGESTIONS}_$app")
        val size = icon.assertIsDisplayed().assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val touchTarget = a.resources.displayMetrics.density * 48f
        assertTrue(size.width >= touchTarget - 1f && size.height >= touchTarget - 1f)
        icon.performClick()
        icon.performTouchInput { longClick() }
        compose.runOnIdle {
            assertEquals(listOf(app), launched)
            assertEquals(listOf(app), held)
        }
        expand.assertHasClickAction().performClick()
        folder.assertIsDisplayed()
        compose.onNodeWithTag("drawer_app_$app", useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(app, app), launched) }
        close.performClick()
        suggestions.assertIsDisplayed()
        suggestions.performClick()
        folder.assertIsDisplayed()
        compose.runOnIdle { a.onBackPressedDispatcher.onBackPressed() }
        suggestions.assertIsDisplayed()
    }

    @Test fun searchClearHandoffAndDrawerMenuUseRealActions() {
        show()
        val privateApp = a.apps.first { it.key !in a.hiddenApps }
        compose.runOnIdle { a.hiddenApps.add(privateApp.key) }
        search.performClick().assertIsFocused()
        search.performTextReplacement(privateApp.label)
        compose.onNodeWithTag("drawer_app_${privateApp.key}", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("drawer_search_clear", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("drawer_search_everything").assertDoesNotExist()
        search.performTextReplacement("unmatched library item")
        compose.onNodeWithTag("drawer_search_everything").performClick()
        compose.runOnIdle { assertEquals(listOf("unmatched library item"), sentToSearch) }
        close.performClick()
        menu.performClick()
        compose.onNodeWithText("Recently added first", substring = true, ignoreCase = true).performClick()
        compose.runOnIdle { assertEquals(DrawerSortMode.NEWEST, a.drawerConfig.sortMode) }
        menu.performClick()
        compose.onNodeWithText(a.getString(R.string.app_drawer_settings)).performClick()
        compose.runOnIdle {
            a.hiddenApps.remove(privateApp.key)
            assertTrue(openedSettings)
        }
    }

    @Test fun folderTransitionsRunWithMotionAndSettleImmediatelyWithoutIt() {
        show()
        val oldPower = a.power
        val oldPreset = a.motionPresetId
        val oldSystemMotion = a.systemMotionDisabled
        try {
            compose.runOnIdle {
                // Scores 0 and 1 explicitly select reduced motion even if
                // the system and preset allow animations.
                a.power = 540
                a.motionPresetId = MotionPresetCatalog.DEFAULT_ID
                a.systemMotionDisabled = false
            }
            assertFalse("The normal-motion test must use the normal-motion branch", a.reducedMotion)
            compose.mainClock.autoAdvance = false
            val width = compose.onNodeWithTag("drawer_pages").fetchSemanticsNode().boundsInRoot.width
            expand.performClick()
            compose.mainClock.advanceTimeBy(82)
            val opening = folder.assertExists().fetchSemanticsNode().boundsInRoot.width
            assertTrue("Folder scales into place: opening=$opening, settled=$width",
                opening > width * .94f && opening < width - 1f)
            compose.mainClock.advanceTimeBy(300)
            val open = folder.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width
            assertEquals(width, open, 2f)
            close.performClick()
            compose.mainClock.advanceTimeBy(82)
            folder.assertExists()
            compose.mainClock.advanceTimeBy(270)
            folder.assertDoesNotExist()
            suggestions.assertIsDisplayed()

            compose.runOnIdle { a.systemMotionDisabled = true }
            expand.performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            assertEquals(width, folder.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width, 2f)
            close.performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            folder.assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle {
                a.power = oldPower
                a.motionPresetId = oldPreset
                a.systemMotionDisabled = oldSystemMotion
            }
        }
    }
}
