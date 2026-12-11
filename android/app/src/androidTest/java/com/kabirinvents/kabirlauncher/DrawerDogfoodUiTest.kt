package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawerDogfoodUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun drawerDensityOptionsWrapWholeChipsInNarrowSpace() {
        var clickedDensity: DrawerDensity? = null
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(200.dp)) {
                    DrawerIconSizeOptions(DrawerDensity.COMFORTABLE) { clickedDensity = it }
                }
            }
        }

        val compactLabel = uiString(R.string.compact)
        val largeLabel = uiString(R.string.large)
        val first = compose.onNodeWithText(compactLabel).assertIsDisplayed().fetchSemanticsNode()
        val large = compose.onNodeWithText(largeLabel).assertIsDisplayed()
        assertTrue(large.fetchSemanticsNode().boundsInRoot.top > first.boundsInRoot.top)

        for (label in listOf(compactLabel, uiString(R.string.comfortable), largeLabel)) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            val layout = layouts.single()
            assertEquals("Chip label wraps: $label", 1, layout.lineCount)
            assertFalse("Chip label clips: $label (size=${layout.size}, " +
                "text=${layout.multiParagraph.width} x ${layout.multiParagraph.height})",
                layout.hasVisualOverflow)
        }

        large.assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(DrawerDensity.LARGE, clickedDensity) }
    }
}
