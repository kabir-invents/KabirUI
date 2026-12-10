package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStyleCatalogTest {
    @Test fun existingSavedWidgetStyleIdsKeepTheirOriginalNames() {
        assertEquals(
            listOf("Clear face", "Local Time", "Analog Dial", "Split Stack", "Accent Rule", "Warm Editorial", "Minute Ring", "Flip Tiles", "Clean Light", "Wide Copper"),
            WidgetStyleCatalog.clockNames.take(10)
        )
        assertEquals(
            listOf("Pine glass", "Full Ring", "Ten Segments", "Pill Bar", "Gauge Arc", "Vertical Cell", "Liquid Wave", "Status Bar", "Minimal Dot", "Twenty Ticks"),
            WidgetStyleCatalog.batteryNames.take(10)
        )
    }

    @Test fun newStylesAppendAndNormalizeWithoutChangingLegacyIds() {
        assertEquals(57, WidgetStyleCatalog.maxStyle("clock"))
        assertEquals(59, WidgetStyleCatalog.maxStyle("battery"))
        assertEquals(57, WidgetStyleCatalog.savedStyleLimit("clock"))
        assertEquals(60, WidgetStyleCatalog.savedStyleLimit("battery"))
        assertEquals(16, WidgetStyleCatalog.savedStyleLimit("folder"))
        assertEquals(listOf("Orbit Ring", "Calendar Split", "Quiet Rail"), WidgetStyleCatalog.clockNames.drop(10).take(3))
        assertEquals(listOf("Arc Segments", "Cell Stack", "Soft Gradient"), WidgetStyleCatalog.batteryNames.drop(10).take(3))
        assertEquals(listOf("Daymark", "Sun Dial", "Sidecar", "Lattice Time", "Quiet Halo"), WidgetStyleCatalog.clockNames.drop(13).take(5))
        assertEquals(listOf("Pulse Dots", "Power Cell", "Radial Steps", "Matrix Meter", "Core Glow"), WidgetStyleCatalog.batteryNames.drop(13).take(5))
        assertEquals(listOf("Solar Arc", "Mono Terminal", "Date Column", "Minute Sweep", "Week Dial", "Soft Grid"), WidgetStyleCatalog.clockNames.drop(18).take(6))
        assertEquals(listOf("Pulse Track", "Four Point Ring", "Battery Capsule", "Charge Ladder", "Energy Beads", "Quiet Gauge"), WidgetStyleCatalog.batteryNames.drop(18).take(6))
        assertEquals(listOf("Glass Chips", "Blueprint", "Sunrise Arc", "Tall Stack", "Marker Rail", "Moon Phase", "Pulse Line", "Type Study"), WidgetStyleCatalog.clockNames.drop(24).take(8))
        assertEquals(listOf("Thermal Scale", "Double Orbit", "Power Dock", "Step Ladder", "Moonwell", "Voltage Grid", "Beacon", "Quiet Battery"), WidgetStyleCatalog.batteryNames.drop(24).take(8))
        assertEquals(listOf("Orbital Date", "Contour Line", "Agenda Tile", "Signal Rail", "Sunline", "Mono Stack", "Horizon Glow", "Marker Strip"), WidgetStyleCatalog.clockNames.drop(32).take(8))
        assertEquals(listOf("Orbit Halo", "Column Cell", "Wave Meter", "Charge Beads", "Split Gauge", "Power Ladder", "Glass Capsule", "Status Line"), WidgetStyleCatalog.batteryNames.drop(32).take(8))
        assertEquals(listOf("Satin Horizon", "Signal Split", "Orbit Calendar", "Sunset Arc", "Seconds Grid", "Halo Focus", "Edge Notes", "Spectral Sweep"), WidgetStyleCatalog.clockNames.drop(40).take(8))
        assertEquals(listOf("Comet Arc", "Leaf Cell", "Tide Fill", "Pixel Meter", "Orbit Beads", "Stacked Current", "Arc Ladder", "Halo Pulse"), WidgetStyleCatalog.batteryNames.drop(40).take(8))
        assertEquals((0..12).toList(), (0..12).map { WidgetStyleCatalog.normalize("clock", it) })
        assertEquals(9, WidgetStyleCatalog.normalize("battery", 9))
        assertEquals(59, WidgetStyleCatalog.normalize("battery", 99))
        assertEquals(13, WidgetStyleCatalog.normalize("clock", 13))
        assertEquals(57, WidgetStyleCatalog.normalize("clock", 99))
        assertEquals(0, WidgetStyleCatalog.normalize("unknown", 99))
        assertTrue(WidgetStyleCatalog.clockNames.distinct().size == WidgetStyleCatalog.clockNames.size)
        assertTrue(WidgetStyleCatalog.batteryNames.distinct().size == WidgetStyleCatalog.batteryNames.size)
    }

    @Test fun retiredThinMeterUsesClassicBarWithoutRenumberingOtherStyles() {
        val classic = WidgetStyleCatalog.CLASSIC_BATTERY_STYLE
        assertEquals(58, classic)
        assertEquals(listOf("All"), WidgetStyleCatalog.groups("clock"))
        assertEquals(listOf("All"), WidgetStyleCatalog.groups("battery"))
        assertEquals(listOf(0), WidgetStyleCatalog.stylesInGroup("clock", "All"))
        assertEquals(listOf(0, classic, 59), WidgetStyleCatalog.stylesInGroup("battery", "All"))
        assertEquals(listOf("Solid fill"), WidgetStyleCatalog.batteryNames.drop(59))
        for (kind in listOf("clock", "battery")) {
            assertTrue(WidgetStyleCatalog.stylesInGroup(kind, "New").isEmpty())
            for (style in 0..57) assertEquals(style, WidgetStyleCatalog.normalize(kind, style))
        }
        assertEquals(classic, WidgetStyleCatalog.normalize("battery", classic))
        assertEquals(classic, WidgetStyleCatalog.normalize("battery", 60))
        assertEquals("Clear face", WidgetStyleCatalog.clockNames.first())
        assertEquals("Pine glass", WidgetStyleCatalog.batteryNames.first())
        assertEquals("Classic bar", WidgetStyleCatalog.batteryNames[classic])
    }

    @Test fun compactBatteryColorsUseBatteryBandsAndChargingOverride() {
        assertEquals(CompactBatteryBand.UNKNOWN, compactBatteryBand(-1, false))
        assertEquals(CompactBatteryBand.LOW, compactBatteryBand(0, false))
        assertEquals(CompactBatteryBand.LOW, compactBatteryBand(20, false))
        assertEquals(CompactBatteryBand.MIDDLE, compactBatteryBand(21, false))
        assertEquals(CompactBatteryBand.MIDDLE, compactBatteryBand(69, false))
        assertEquals(CompactBatteryBand.HIGH, compactBatteryBand(70, false))
        assertEquals(CompactBatteryBand.HIGH, compactBatteryBand(100, false))
        assertEquals(CompactBatteryBand.CHARGING, compactBatteryBand(15, true))
    }

    @Test fun tenNewClockAndBatteryStylesAppendWithoutReorderingSavedIds() {
        assertEquals(
            listOf("Horizon Line", "Soft Meridian", "Daily Orbit", "Quiet Blocks", "Sunlit Rail", "Pulse Index", "Minute Path", "Halo Calendar", "Wide Split", "Night Dial"),
            WidgetStyleCatalog.clockNames.drop(48)
        )
        assertEquals(
            listOf("Aura Arc", "Prism Bar", "Pulse Ladder", "Circuit Ring", "Liquid Core", "Orbit Meter", "Dot Matrix", "Power Sweep", "Soft Cell", "Current Wave"),
            WidgetStyleCatalog.batteryNames.subList(48, 58)
        )
        assertEquals((48..57).toList(), (48..57).map { WidgetStyleCatalog.normalize("clock", it) })
        assertEquals((48..57).toList(), (48..57).map { WidgetStyleCatalog.normalize("battery", it) })
    }
}
