package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSearchWidgetTest {
    @Test fun onlyRecognizesSearchFromTheGoogleApp() {
        val google = "com.google.android.googlequicksearchbox"
        assertTrue(GoogleSearchWidget.matches(google, "$google.SearchWidgetProvider", "Buscar"))
        assertTrue(GoogleSearchWidget.matches(google, "$google.DefaultProvider", "Google Search"))
        assertFalse(GoogleSearchWidget.matches(google, "$google.WeatherWidgetProvider", "Weather"))
        assertFalse(GoogleSearchWidget.matches("example.other", "SearchWidgetProvider", "Search"))
    }

    @Test fun placesFullWidthSearchOnTheLowestVacantRowOfTheFirstPage() {
        val existing = listOf(
            HomeItem("clock", "clock", x = 0, y = 0, w = 4, h = 2),
            HomeItem("app", "app", x = 0, y = 5),
            HomeItem("other-page", "weather", page = 1, x = 0, y = 4, w = 4, h = 2)
        )
        val slot = requireNotNull(GoogleSearchWidget.bottomSlot(42, 1, existing, 4, 6))
        assertEquals(HomeItem("widget42", "widget", x = 0, y = 4, w = 4, h = 1, page = 0, widgetId = 42), slot)
        assertTrue(existing.none { WorkspaceGrid.overlaps(it, slot) })
    }

    @Test fun skipsWhenRowsAreFragmentedOrSearchIsAlreadyOnHome() {
        val apps = (0 until 6).map { HomeItem("app-$it", "app", x = it % 4, y = it) }
        assertNull(GoogleSearchWidget.bottomSlot(42, 1, apps, 4, 6))
        val search = HomeItem("search", "search_bar", y = 0, w = 4)
        assertNull(GoogleSearchWidget.bottomSlot(42, 1, listOf(search), 4, 6))
    }

    @Test fun respectsTheWidgetHeight() {
        val apps = listOf(HomeItem("app", "app", x = 1, y = 4))
        assertEquals(2, requireNotNull(GoogleSearchWidget.bottomSlot(42, 2, apps, 4, 6)).y)
        assertNull(GoogleSearchWidget.bottomSlot(42, 7, apps, 4, 6))
    }
    @Test fun firstRunPlacesEightAppsAroundGoogleSearchWithoutADock() {
        val selected = (1..8).map { "app-$it" }
        val workspace = HomeModePresets.buildWorkspace(
            slots = selected, columns = 4, rows = 6, dockSlots = 4,
            clockStyle = 0, batteryStyle = null, searchBar = false, quickApps = false,
            clockWidth = 4, clockHeight = 2, batteryWidth = 2, batteryHeight = 1,
            showWeather = false, weatherWidth = 2, weatherHeight = 1,
            includeChangelog = false, placeAllAppsOnHome = true, defaultGoogleSearchHeight = 1
        )
        val homeApps = workspace.items.filter { it.kind == "app" && it.page == 0 }
        assertTrue(workspace.dock.isEmpty())
        assertEquals(selected, homeApps.map { it.key })
        assertEquals(0, workspace.items.count { it.kind == "widget" })
        val google = requireNotNull(GoogleSearchWidget.setupSlot(42, 1, workspace.items, 4, 6))
        assertEquals(4, homeApps.count { it.y == google.y - 1 })
        assertEquals(4, homeApps.count { it.y == google.y + google.h })
        assertTrue(workspace.items.none { WorkspaceGrid.overlaps(it, google) })
    }

    @Test fun setupFallsBackToTheLowestFreeRowWhenThereIsNoSplit() {
        val items = listOf(HomeItem("clock", "clock", w = 4, h = 2))
        assertEquals(5, requireNotNull(GoogleSearchWidget.setupSlot(42, 1, items, 4, 6)).y)
        val filled = (0..5).map { HomeItem("app-$it", "app", x = 0, y = it) }
        assertNull(GoogleSearchWidget.setupSlot(42, 1, filled, 4, 6))
    }

    @Test fun storeDefaultsToTwoWhenTheProviderAllowsIt() {
        assertEquals(2, preferredWidgetStoreSpan(1, 4, 4, resizable = true))
        assertEquals(2, preferredWidgetStoreSpan(2, 4, 4, resizable = true))
        assertEquals(3, preferredWidgetStoreSpan(3, 4, 4, resizable = true))
        assertEquals(1, preferredWidgetStoreSpan(1, 1, 4, resizable = true))
        assertEquals(1, preferredWidgetStoreSpan(1, 4, 4, resizable = false))
    }
}
