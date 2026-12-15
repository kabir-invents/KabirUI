package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawerAlphabetPickerTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun gridJumpsToFirstMatchingPageAndRefreshesRenamedLetters() {
        val a = compose.activity
        val alpha = apps("Alpha", 22)
        val metro = apps("Metro", 22)
        showDrawer(AppDrawerConfig(viewMode = DrawerViewMode.GRID), alpha + metro + apps("Zulu", 22))

        val firstMatch = appNode(metro.first())
        firstMatch.assertIsNotDisplayed()
        openPicker()
        letter('A').assertIsSelected()
        letter('B').assertDoesNotExist()
        val jumpLabel = alphabetJumpAccessibilityLabel(uiString(R.string.jump_to_letter_apps), 'M')
        letter('M')
            .assertHasClickAction()
            .assert(hasContentDescription(jumpLabel))
            .performClick()

        firstMatch.assertIsDisplayed()
        appNode(metro.last()).assertIsNotDisplayed()
        compose.onNodeWithTag("drawer_alphabet_choices").assertDoesNotExist()
        assertCurrentLetter('M')

        compose.runOnIdle { a.appCustomizations[alpha.last().key] = AppCustomization(label = "Beta") }
        openPicker()
        letter('M').assertIsSelected()
        letter('B').performClick()
        appNode(alpha.last()).assertIsDisplayed()
        assertCurrentLetter('B')
    }

    @Test fun largeTextListJumpsPastBuiltInsToFirstMatchingRowAndTracksManualScroll() {
        val metro = apps("Metro", 2)
        val zulu = apps("Zulu", 1).single()
        val regular = apps("Alpha", 12) + metro + apps("November", 35) + zulu
        val builtIns = apps("Kabir", 2)
        val config = AppDrawerStore.createCategory(
            AppDrawerConfig(viewMode = DrawerViewMode.LIST, showCategoryButtons = true),
            "Test apps"
        )
        val category = config.customCategories.single()
        showDrawer(AppDrawerStore.assign(config, (regular + builtIns).map { it.key }, category.id), regular, builtIns, 2f)

        val tab = hasTestTag("drawer_category_${category.id}")
        compose.onNodeWithTag("drawer_category_strip").performScrollToNode(tab)
        compose.onNode(tab).performClick().assertIsSelected()

        val center = compose.onNodeWithTag("drawer_pages").fetchSemanticsNode().boundsInRoot.center
        val activeList = hasTestTag("drawer_list") and
            SemanticsMatcher("covers the center of the drawer") { it.boundsInRoot.contains(center) }
        val list = compose.onNode(activeList)
        val firstMatch = compose.onNode(
            hasTestTag("drawer_app_${metro.first().key}") and hasAnyAncestor(activeList),
            useUnmergedTree = true
        )

        openPicker()
        letter('K').assertDoesNotExist()
        letter('M').assertHeightIsAtLeast(48.dp).performClick()
        firstMatch.assertIsDisplayed()
        assertEquals(list.fetchSemanticsNode().boundsInRoot.top, firstMatch.fetchSemanticsNode().boundsInRoot.top, 1f)
        assertCurrentLetter('M')

        openPicker()
        letter('Z').performClick()
        val lastMatch = compose.onNode(
            hasTestTag("drawer_app_${zulu.key}") and hasAnyAncestor(activeList),
            useUnmergedTree = true
        )
        lastMatch.assertIsDisplayed()
        assertCurrentLetter('Z')
        list.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> scrollBy(0f, -12f) }
        lastMatch.assertIsDisplayed()
        assertCurrentLetter('N')
    }

    private fun showDrawer(
        config: AppDrawerConfig,
        regular: List<DeviceApp>,
        builtIns: List<DeviceApp> = emptyList(),
        fontScale: Float = 1f
    ) {
        val a = compose.activity
        compose.runOnUiThread {
            a.drawerConfig = config
            a.systemMotionDisabled = true
            a.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    FocusedTheme(a) {
                        Surface(Modifier.fillMaxSize()) {
                            Drawer(
                                a, isOpen = true, onBack = {}, onLaunch = {}, onHold = {},
                                onSearchEverything = {}, onOpenSettings = {}, onDrawerDrag = {}, onDrawerDragEnd = {},
                                kabirApps = builtIns, installedApps = regular
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openPicker() {
        compose.onNodeWithTag("drawer_alphabet")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        compose.onNode(isDialog()).assertExists()
    }

    private fun assertCurrentLetter(letter: Char) {
        compose.onNodeWithTag("drawer_alphabet")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, letter.toString()))
    }

    private fun letter(letter: Char) = compose.onNodeWithTag("drawer_alphabet_letter_$letter")

    private fun appNode(app: DeviceApp) = compose.onNodeWithTag("drawer_app_${app.key}", useUnmergedTree = true)

    private fun apps(prefix: String, count: Int): List<DeviceApp> = List(count) { index ->
        val label = prefix + index.toString().padStart(2, '0')
        DeviceApp("dev.kabir.fixture.${label.lowercase(Locale.ROOT)}/.Main", label)
    }
}
