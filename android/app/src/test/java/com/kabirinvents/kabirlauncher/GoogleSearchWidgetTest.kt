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
}
