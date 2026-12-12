package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickFirstRunTest {
    @Test fun newInstallStartsAtWelcomeInsteadOfLanguage() {
        assertEquals(SetupPage.WELCOME, initialHomeSetupPage(false, false, false))
        assertEquals(SetupPage.CHOICE, initialHomeSetupPage(true, false, false))
        assertEquals(SetupPage.LANGUAGE, initialHomeSetupPage(true, true, false))
    }

    @Test fun consentIsRequiredBeforePickingApps() {
        assertEquals(SetupPage.LEGAL, firstRunAppSelectionPage(false))
        assertEquals(SetupPage.APPS, firstRunAppSelectionPage(true))
    }

    @Test fun chosenAppsKeepTheirOrderAndIgnoreUnavailableApps() {
        assertEquals(listOf("b", "a"), firstRunAppKeys(listOf("b", "missing", "b", "a"), setOf("a","b")))
        val keys = (0..20).map { "app-$it" }
        assertEquals(keys.take(14), firstRunAppKeys(keys, keys.toSet()))
    }

    @Test fun autoPickKeepsManualSelectionsAndGivesBackAnEditableList() {
        assertEquals(listOf("b", "a", "c"),
            mergeSuggestedFirstRunApps(listOf("b"), listOf("a", "hidden", "b", "c"), setOf("a","b","c")))
        val keys = (0..20).map { "app-$it" }
        assertEquals(keys.take(14), mergeSuggestedFirstRunApps(keys.take(12), keys.drop(12), keys.toSet()))
    }

    @Test fun noCityKeepsTheWeatherTileOnFirstHomePage() {
        val layout = HomeModePresets.buildWorkspace(
            slots = listOf("a", "b"), columns = 4, rows = 6, dockSlots = 4, clockStyle = 0,
            batteryStyle = 0, searchBar = false, quickApps = false, clockWidth = 4, clockHeight = 2,
            batteryWidth = 2, batteryHeight = 1, showWeather = true, weatherWidth = 2,
            weatherHeight = 1, weatherPlace = null, includeChangelog = false, placeAllAppsOnHome = true
        )
        val weather = layout.items.single { it.kind == "weather" }
        assertEquals(listOf(0, 2, 2, 2, 1), listOf(weather.page, weather.x, weather.y, weather.w, weather.h))
        assertEquals(null, WeatherWidgetSettings.fromJson(weather.settingsJson, WeatherWidgetSettings()).place)
        assertEquals(listOf("a", "b"), layout.items.filter { it.kind == "app" }.map { it.key })
    }
}
