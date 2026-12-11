package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSystemBarsTest {
    @Test fun onboardingAndReplayUseTheDarkStatusBackdrop() {
        assertTrue(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.HOME, true, false))
        assertTrue(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.SETUP, false, false))
        assertTrue(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.WELCOME, false, false))
    }

    @Test fun drawerUsesTheDarkBackdropThroughItsTransition() {
        assertTrue(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.HOME, false, true))
        assertTrue(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.DRAWER, false, true))
        assertFalse(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.HOME, false, false))
    }

    @Test fun openingSettingsFromDrawerDoesNotCarryTheBackdrop() {
        assertFalse(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.SETTINGS, false, true))
        assertFalse(launcherStatusBarNeedsDarkBackdrop(LauncherDestination.SEARCH, false, false))
    }
}
