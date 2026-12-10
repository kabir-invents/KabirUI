package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherWidgetLayoutTest {
    @Test fun weatherLayoutsPreferTheirShapeAndFitShortLandscapeTiles() {
        assertEquals(2, weatherLayoutFor(168f, 78f)) // two by one: compact landscape
        assertEquals(2, weatherLayoutFor(156f, 106f)) // two by one on the actual Home grid
        assertEquals(2, weatherLayoutFor(260f, 160f)) // three by two: landscape, not crowded square
        assertEquals(1, weatherLayoutFor(170f, 170f)) // two by two
        assertEquals(3, weatherLayoutFor(80f, 250f)) // one by three
        assertEquals(4, weatherLayoutFor(260f, 260f)) // three by three: detailed forecast
    }
}
