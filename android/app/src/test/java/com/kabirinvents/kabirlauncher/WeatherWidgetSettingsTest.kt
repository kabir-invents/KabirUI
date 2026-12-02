package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherWidgetSettingsTest {
    @Test fun oldWidgetSettingsKeepTheExistingForecastAndMetricRows() {
        val restored = WeatherWidgetSettings.fromJson("{\"fahrenheit\":true}", WeatherWidgetSettings())
        assertTrue(restored.fahrenheit)
        assertTrue(restored.showHourlyForecast)
        assertTrue(restored.showMetrics)
    }

    @Test fun forecastAndMetricVisibilityRoundTripIndependently() {
        val saved = WeatherWidgetSettings(showHourlyForecast = false, showMetrics = true)
        val restored = WeatherWidgetSettings.fromJson(saved.toJson().toString(), WeatherWidgetSettings())
        assertFalse(restored.showHourlyForecast)
        assertTrue(restored.showMetrics)
    }
}
