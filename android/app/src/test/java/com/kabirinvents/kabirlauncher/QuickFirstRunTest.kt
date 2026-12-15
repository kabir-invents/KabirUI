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

    @Test fun everydaySetupDoesNotReplaceTheFullEditorOrNewModeFlow() {
        assertEquals(true, useEverydaySetup(onboarded = false, showIntro = false, creatingMode = false))
        assertEquals(true, useEverydaySetup(onboarded = true, showIntro = true, creatingMode = false))
        assertEquals(false, useEverydaySetup(onboarded = true, showIntro = false, creatingMode = false))
        assertEquals(false, useEverydaySetup(onboarded = true, showIntro = true, creatingMode = true))
    }

    @Test fun cityIsRestoredOnlyWithConsentAndSelectedApps() {
        assertEquals(SetupPage.DRAWER, restoreFirstRunStep(SetupPage.DRAWER, true, true))
        assertEquals(SetupPage.PLACE_CITY, restoreFirstRunStep(SetupPage.PLACE_CITY, true, true))
        assertEquals(SetupPage.APPS, restoreFirstRunStep(SetupPage.PLACE_CITY, true, false))
        assertEquals(SetupPage.LEGAL, restoreFirstRunStep(SetupPage.PLACE_CITY, false, true))
        listOf(SetupPage.PLACE, SetupPage.CLOCK, SetupPage.CLOCK_OPTIONS, SetupPage.BATTERY,
            SetupPage.WEATHER, SetupPage.EXTRAS, SetupPage.ICONS).forEach { page ->
            assertEquals(SetupPage.APPS, restoreFirstRunStep(page, true, true))
        }
    }

    @Test fun restoredReplayCannotApplyAnOldEditorDraft() {
        for (page in listOf(SetupPage.REVIEW, SetupPage.CHOICE, SetupPage.PLACE, SetupPage.CLOCK_OPTIONS)) {
            assertEquals(SetupPage.APPS, restoreTourStep(page, true, true))
        }
        assertEquals(SetupPage.ALL_SET, restoreTourStep(SetupPage.ALL_SET, true, true))
        assertEquals(SetupPage.LEGAL, restoreTourStep(SetupPage.ALL_SET, false, true))
    }

    @Test fun everydayPinsOnlySelectedEssentialsAndOneRowInSelectionOrder() {
        val roles = listOf(
            DeviceApp("com.samsung.android.dialer/Main", "Teléfono"),
            DeviceApp("com.google.android.apps.messaging/Main", "Mensajes"),
            DeviceApp("com.android.chrome/Main", "Chrome"),
            DeviceApp("com.sec.android.app.camera/Main", "Cámara")
        )
        val others = (1..10).map { DeviceApp("other-$it", "App $it") }
        val selected = (others + roles.reversed()).map { it.key }
        val visible = (roles + others).reversed()
        assertEquals(roles.map { it.key } + selected.take(4), everydayHomeKeys(selected, visible))
        assertEquals(selected.take(3), everydayHomeKeys(selected.take(3), visible))
        assertEquals(listOf(roles[2].key, selected.first()), everydayHomeKeys(
            listOf("hidden", selected.first(), roles[2].key, selected.first()), visible))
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
    @Test fun freshEverydayKeepsOneClearRowAboveTheDock() {
        val keys = (1..12).map { "app-$it" }
        val layout = HomeModePresets.buildWorkspace(
            slots = keys, columns = 4, rows = 5, dockSlots = 4, clockStyle = 0,
            batteryStyle = 0, searchBar = false, quickApps = false, clockWidth = 4, clockHeight = 2,
            batteryWidth = 2, batteryHeight = 1, showWeather = true, weatherWidth = 2,
            weatherHeight = 1, includeChangelog = false, freshEveryday = true
        )
        assertEquals(keys.take(4), layout.dock)
        assertEquals(keys.slice(4..7), layout.items.filter { it.kind == "app" && it.page == 0 }.map { it.key })
        assertEquals(keys.drop(8), layout.items.filter { it.kind == "app" && it.page == 1 }.map { it.key })
        assertEquals(setOf(3), layout.items.filter { it.kind == "app" && it.page == 0 }.map { it.y }.toSet())
        assertEquals(setOf(2), layout.items.filter { it.kind in setOf("battery", "weather") }.map { it.y }.toSet())
        assertEquals(0, layout.items.single { it.kind == "clock" }.y)
        assertEquals(2, layout.items.single { it.kind == "clock" }.h)
        assertEquals(false, layout.items.any { it.page == 0 && it.y == 4 })
    }

    @Test fun searchPrefersExactPrefixAndWordPrefixToSubstring() {
        assertEquals(0, quickSearchMatchRank("app", "original", "app"))
        assertEquals(1, quickSearchMatchRank("app", "app finder", "finder"))
        assertEquals(2, quickSearchMatchRank("app", "my-app", "finder"))
        assertEquals(3, quickSearchMatchRank("app", "happy", "finder"))
    }
}
