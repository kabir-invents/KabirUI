package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

internal class RecordedCues : CueOutput {
    val played = mutableListOf<ActionCue>()
    override fun play(cue: ActionCue) { played += cue }
    override fun stop() = Unit
    fun controller(enabled: Boolean) = ActionSounds(enabled, {}, { true }, this).apply { foreground(true) }
}

@RunWith(AndroidJUnit4::class)
class ActionFeedbackUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val a get() = compose.activity
    private val checkNode get() = compose.onNodeWithTag("home_pin_check", useUnmergedTree = true)

    @Before fun settled() {
        compose.waitUntil(30_000) {
            a.apps.isNotEmpty() && compose.onAllNodesWithTag("startup_loading_screen", true).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(a.getExternalFilesDir(null), "feedback-$name.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun home(cues: RecordedCues, enabled: Boolean) {
        compose.runOnIdle {
            a.actionSounds = cues.controller(enabled)
            a.systemMotionDisabled = true
            a.power = 0
            a.locked = false
            a.freePlacementEnabled = false
            a.items.clear()
            a.clearHomeEditHistory()
            a.dismissWhatsNewBanner()
            a.drawerConfigChanged { AppDrawerConfig() }
            resetSettingsNavigationState(a)
        }
    }

    // Runs before the other tests against the already onboarded preview.
    @Test fun upgradeDefaultsOffAndSettingsRoundTripPreservesHome() {
        assertTrue(a.onboarded)
        assertFalse(a.actionSounds.enabled)
        val original = compose.runOnIdle { a.captureHomeEdit() }
        val drawer = a.drawerConfig
        val icons = a.iconConfig
        fun openSettings() {
            compose.runOnIdle { a.systemMotionDisabled = true; resetSettingsNavigationState(a) }
            compose.onNodeWithTag("home_page_0").performTouchInput { longClick(Offset(width*.48f, height*.60f)) }
            compose.onNodeWithText("Settings").performClick()
            compose.onNodeWithTag("settings_search_input").performTextReplacement("Action sounds")
            compose.onNodeWithText("Accessibility").performScrollTo().performClick()
            compose.onNodeWithTag("action_sounds").performScrollTo().assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        }
        try {
            openSettings()
            compose.onNodeWithTag("action_sounds").assertIsOff().performClick().assertIsOn()
            capture("settings")
            compose.activityRule.scenario.recreate()
            settled()
            assertTrue(a.actionSounds.enabled)
            assertTrue(a.onboarded)
            assertEquals(original, compose.runOnIdle { a.captureHomeEdit() })
            assertEquals(icons, a.iconConfig)
            assertEquals(drawer, a.drawerConfig)
            if (compose.onAllNodesWithTag("action_sounds").fetchSemanticsNodes().isEmpty()) openSettings()
            compose.onNodeWithTag("action_sounds").performScrollTo().assertIsOn().performClick().assertIsOff()
            compose.activityRule.scenario.recreate()
            settled()
            assertFalse(a.actionSounds.enabled)
            assertTrue(a.onboarded)
        } finally {
            compose.runOnIdle { a.actionSounds.change(false); resetSettingsNavigationState(a) }
        }
    }

    @Test fun drawerPinAndDragRemovalEachConfirmOnce() {
        val cues = RecordedCues()
        home(cues, true)
        compose.onRoot().performTouchInput { swipe(Offset(width*.5f,height*.76f), Offset(width*.5f,height*.32f), 280) }
        compose.onNodeWithTag("drawer_pages").assertIsDisplayed()
        val app = compose.runOnIdle { a.apps.first { it.label == "Calendar" } }
        compose.onNodeWithTag("drawer_app_${app.key}", useUnmergedTree = true).performTouchInput { longClick() }
        assertTrue(cues.played.isEmpty())
        compose.onNodeWithText("Add to home").performClick()
        compose.onNodeWithText("Calendar added to your home screen.").assertIsDisplayed()
        val id = compose.runOnIdle { a.items.single { it.key == app.key }.id }
        assertEquals(1f, checkNode.assertIsDisplayed().fetchSemanticsNode().config[PinCheckProgress], 0f)
        capture("pin")
        assertEquals(listOf(ActionCue.CLICK), cues.played)
        compose.onNodeWithContentDescription("Close").performClick()
        val tile = compose.onNodeWithTag("home_item_$id")
        tile.performTouchInput {
            down(center)
            advanceEventTime(750)
            moveBy(Offset(width*1.3f, -height*1.15f))
            advanceEventTime(120)
            up()
        }
        compose.onNodeWithText("App removed from Home.").assertIsDisplayed()
        checkNode.assertIsDisplayed()
        assertEquals(listOf(ActionCue.CLICK, ActionCue.CLICK), cues.played)
        compose.onNodeWithText("Undo").performClick()
        tile.assertIsDisplayed()
        checkNode.assertDoesNotExist()
        assertEquals(2, cues.played.size)
    }

    @Test fun mutedSuccessDrawsAndReducedMotionShowsFinishedCheck() {
        val cues = RecordedCues()
        home(cues, false)
        compose.runOnIdle {
            a.power = 700
            a.motionPresetId = MotionPresetCatalog.DEFAULT_ID
            a.systemMotionDisabled = false
            assertFalse(a.reducedMotion)
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { a.addApp(a.apps.first(), 0) }
            compose.mainClock.advanceTimeBy(144)
            val progress = checkNode.fetchSemanticsNode().config[PinCheckProgress]
            assertTrue("Expected a partial stroke, got $progress", progress > 0f && progress < 1f)
            compose.mainClock.advanceTimeBy(400)
            assertEquals(1f, checkNode.fetchSemanticsNode().config[PinCheckProgress], 0f)
            // Keep control of the clock while changing motion. With normal motion,
            // other Home transitions can keep the full launcher from becoming idle.
            compose.runOnUiThread {
                a.systemMotionDisabled = true
                a.remove(a.items.single().id)
                assertTrue(a.items.isEmpty())
            }
            compose.mainClock.advanceTimeBy(96)
            assertEquals(1f, checkNode.fetchSemanticsNode().config[PinCheckProgress], 0f)
        } finally {
            compose.runOnUiThread { a.systemMotionDisabled = true }
            compose.mainClock.autoAdvance = true
        }
        assertTrue(cues.played.isEmpty())
    }

    @Test fun failedOrMissingPinsProduceNoConfirmation() {
        val cues = RecordedCues()
        home(cues, true)
        compose.runOnIdle {
            a.locked = true
            a.addApp(a.apps.first(), 0)
            assertTrue(a.items.isEmpty())
            a.locked = false
            a.remove("missing")
            repeat(8) { page -> a.items.add(HomeItem("full-$page", "clock", page=page, w=a.columns, h=a.rows)) }
            a.addApp(a.apps.first(), 0)
            assertEquals(8, a.items.size)
            a.items.clear()
            assertNull(a.pinConfirmation)
        }
        checkNode.assertDoesNotExist()
        assertTrue(cues.played.isEmpty())
    }
}
