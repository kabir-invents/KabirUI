package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class LegalConsentUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun consentActionStaysVisibleAndRequiresBothDocuments() {
        val accepted = AtomicBoolean(false)
        compose.runOnUiThread {
            compose.activity.setContent {
                LegalConsentScreen(compose.activity, onAccept = { accepted.set(true) })
            }
        }
        compose.waitForIdle()

        val continueButton = compose.onNodeWithText("Agree and continue")
        continueButton.assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Agree to the Privacy Policy").performClick()
        continueButton.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Agree to the Terms of Use").performClick()
        continueButton.assertIsEnabled().performClick()
        assertTrue(accepted.get())
    }
    @Test fun largeTextCanReachDoLaterOnTheDefaultLauncherGate() {
        compose.runOnUiThread {
            val a = compose.activity
            a.defaultLauncherGatePending = true
            a.systemMotionDisabled = true
            a.setContent {
                val density = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 2f)
                ) { DefaultLauncherGate(a) }
            }
        }
        compose.onNodeWithText("Do later").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(!compose.activity.defaultLauncherGatePending) }
    }
}
