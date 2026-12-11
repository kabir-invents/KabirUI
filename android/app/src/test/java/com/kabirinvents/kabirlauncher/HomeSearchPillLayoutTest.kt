package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSearchPillLayoutTest {
    @Test fun aSavedSearchWidgetIsNotDuplicatedOnItsOwnPage() {
        val saved = listOf(HomeItem("search", "search_bar", page = 2))
        assertTrue(homeSearchPillUsesFooter(saved, savedPage = 0, screenHeightDp = 780))
        assertFalse(homeSearchPillUsesFooter(saved, savedPage = 2, screenHeightDp = 780))
    }

    @Test fun aShortWindowDoesNotLoseAnotherRowOfGridSpace() {
        assertFalse(homeSearchPillUsesFooter(emptyList(), savedPage = 0, screenHeightDp = 340))
        assertTrue(homeSearchPillUsesFooter(emptyList(), savedPage = 0, screenHeightDp = 600))
    }
}
