package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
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
}
