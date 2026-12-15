package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSwipeActionsTest {
    @Test fun retiredLockGestureFallsBackToOff() {
        assertEquals("none", configuredDoubleTapAction("lock"))
        assertEquals("search", configuredDoubleTapAction(null))
        assertEquals(listOf("search", "drawer", "settings", "edit", "none"), homeGestureActions)
        homeGestureActions.forEach { assertEquals(it, configuredDoubleTapAction(it)) }
    }

    @Test fun swipeUpSupportsDrawerSearchAndOff() {
        assertEquals("drawer", configuredHomeSwipeAction(true, "drawer", "search"))
        assertEquals("search", configuredHomeSwipeAction(true, "search", "drawer"))
        assertNull(configuredHomeSwipeAction(true, "none", "drawer"))
        assertEquals(setOf("drawer", "search", "none"), homeSwipeActions)
    }

    @Test fun swipeDownKeepsItsIndependentConfiguredAction() {
        assertEquals("search", configuredHomeSwipeAction(false, "drawer", "search"))
        assertEquals("drawer", configuredHomeSwipeAction(false, "search", "drawer"))
        assertTrue(configuredHomeSwipeAction(false, "none", "search") == "search")
    }
}
