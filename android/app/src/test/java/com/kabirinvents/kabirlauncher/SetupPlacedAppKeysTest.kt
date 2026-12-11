package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupPlacedAppKeysTest {
    @Test
    fun dockOnlyAppIsCountedAndEmptySlotsAreIgnored() {
        assertEquals(
            listOf("calendar"),
            setupPlacedAppKeys(emptyList(), listOf("", "calendar", " "), setOf("calendar", "mail"))
        )
    }

    @Test
    fun duplicateAppsAndUnresolvableKeysDoNotInflateTheSummary() {
        val items = listOf(
            HomeItem("first", "app", key = "calendar"),
            HomeItem("second", "app", key = "calendar", page = 1),
            HomeItem("battery", "battery", key = "browser"),
            HomeItem("removed", "app", key = "uninstalled")
        )
        assertEquals(
            listOf("calendar", "mail"),
            setupPlacedAppKeys(items, listOf("calendar", "mail", "missing", "mail"), setOf("calendar", "mail", "browser"))
        )
    }
}
