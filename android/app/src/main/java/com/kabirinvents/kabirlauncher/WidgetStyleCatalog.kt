package com.kabirinvents.kabirlauncher

/**
 * Built-in widget style IDs are persisted in home layouts and backups. Keep existing
 * entries in place and append new choices so saved homes continue to render the same.
 */
internal object WidgetStyleCatalog {
    const val CLASSIC_BATTERY_STYLE = 58
    const val SOLID_BATTERY_STYLE = 59
    private const val RETIRED_THIN_BATTERY_STYLE = 60
    val pickerBatteryStyles = listOf(0, CLASSIC_BATTERY_STYLE, SOLID_BATTERY_STYLE)
    val clockNames = listOf(
        "Clear face",
        "Local Time",
        "Analog Dial",
        "Split Stack",
        "Accent Rule",
        "Warm Editorial",
        "Minute Ring",
        "Flip Tiles",
        "Clean Light",
        "Wide Copper",
        "Orbit Ring",
        "Calendar Split",
        "Quiet Rail",
        "Daymark",
        "Sun Dial",
        "Sidecar",
        "Lattice Time",
        "Quiet Halo",
        "Solar Arc",
        "Mono Terminal",
        "Date Column",
        "Minute Sweep",
        "Week Dial",
        "Soft Grid",
        "Glass Chips",
        "Blueprint",
        "Sunrise Arc",
        "Tall Stack",
        "Marker Rail",
        "Moon Phase",
        "Pulse Line",
        "Type Study",
        "Orbital Date",
        "Contour Line",
        "Agenda Tile",
        "Signal Rail",
        "Sunline",
        "Mono Stack",
        "Horizon Glow",
        "Marker Strip",
        "Satin Horizon",
        "Signal Split",
        "Orbit Calendar",
        "Sunset Arc",
        "Seconds Grid",
        "Halo Focus",
        "Edge Notes",
        "Spectral Sweep",
        "Horizon Line",
        "Soft Meridian",
        "Daily Orbit",
        "Quiet Blocks",
        "Sunlit Rail",
        "Pulse Index",
        "Minute Path",
        "Halo Calendar",
        "Wide Split",
        "Night Dial"
    )

    val batteryNames = listOf(
        "Pine glass",
        "Full Ring",
        "Ten Segments",
        "Pill Bar",
        "Gauge Arc",
        "Vertical Cell",
        "Liquid Wave",
        "Status Bar",
        "Minimal Dot",
        "Twenty Ticks",
        "Arc Segments",
        "Cell Stack",
        "Soft Gradient",
        "Pulse Dots",
        "Power Cell",
        "Radial Steps",
        "Matrix Meter",
        "Core Glow",
        "Pulse Track",
        "Four Point Ring",
        "Battery Capsule",
        "Charge Ladder",
        "Energy Beads",
        "Quiet Gauge",
        "Thermal Scale",
        "Double Orbit",
        "Power Dock",
        "Step Ladder",
        "Moonwell",
        "Voltage Grid",
        "Beacon",
        "Quiet Battery",
        "Orbit Halo",
        "Column Cell",
        "Wave Meter",
        "Charge Beads",
        "Split Gauge",
        "Power Ladder",
        "Glass Capsule",
        "Status Line",
        "Comet Arc",
        "Leaf Cell",
        "Tide Fill",
        "Pixel Meter",
        "Orbit Beads",
        "Stacked Current",
        "Arc Ladder",
        "Halo Pulse",
        "Aura Arc",
        "Prism Bar",
        "Pulse Ladder",
        "Circuit Ring",
        "Liquid Core",
        "Orbit Meter",
        "Dot Matrix",
        "Power Sweep",
        "Soft Cell",
        "Current Wave",
        "Classic bar",
        "Solid fill"
    )

    private val clockGroups = linkedMapOf(
        "Minimal" to setOf(0, 8, 12, 17, 23, 28, 31, 39, 45, 48, 54),
        "Digital" to setOf(1, 3, 7, 9, 16, 19, 21, 24, 25, 27, 30, 35, 37, 41, 44, 51, 53, 56),
        "Analog" to setOf(2, 6, 10, 14, 18, 20, 26, 29, 32, 36, 38, 43, 47, 49, 50, 57),
        "Editorial" to setOf(4, 5, 11, 13, 15, 22, 33, 34, 40, 42, 46, 52, 55)
    )
    private val batteryGroups = linkedMapOf(
        "Compact" to setOf(0, 5, 6, 8, 14, 23, 31, 39, 52, 56),
        "Rings" to setOf(1, 4, 10, 15, 19, 22, 25, 28, 32, 36, 40, 44, 47, 48, 51, 53, 55),
        "Bars" to setOf(3, 7, 12, 17, 18, 20, 26, 30, 34, 37, 38, 41, 42, 45, 49, 57),
        "Segments" to setOf(2, 9, 11, 13, 16, 21, 24, 27, 29, 33, 35, 43, 46, 50, 54)
    )

    /** Curated starter set — full catalog remains under All / groups. */
    private val clockFeatured = listOf(0, 1, 2, 8, 12, 17, 23, 28, 39, 45, 48, 54)
    private val batteryFeatured = listOf(0, 1, 3, 5, 8, 14, 23, 31, 39, 48, 52, 56)

    // Only these IDs are available for new 6.0 layouts. Legacy IDs still render and restore.
    private val releasedClockStyles = setOf(0)
    private val releasedBatteryStyles = pickerBatteryStyles.toSet()

    private fun releasedStyles(kind: String): Set<Int> = when (kind) {
        "clock" -> releasedClockStyles
        "battery" -> releasedBatteryStyles
        else -> emptySet()
    }

    private val curatedGroups = setOf("Featured", "All", "New")

    fun groups(kind: String): List<String> {
        if (releasedStyles(kind).size <= 4) return listOf("All")
        val groups = if (kind == "clock") clockGroups.keys else batteryGroups.keys
        return (listOf("Featured", "All", "New") + groups).filter { stylesInGroup(kind, it).isNotEmpty() }
    }

    fun stylesInGroup(kind: String, group: String): List<Int> {
        val names = when (kind) {
            "clock" -> clockNames
            "battery" -> batteryNames
            else -> return emptyList()
        }
        val released = releasedStyles(kind)
        val groups = if (kind == "clock") clockGroups else batteryGroups
        val candidates = when (group) {
            "Featured" -> if (kind == "clock") clockFeatured else batteryFeatured
            "All" -> names.indices.toList()
            "New" -> 48..57
            else -> groups[group].orEmpty()
        }
        return candidates.filter { it in names.indices && it in released }
    }

    fun discoveryGroups(kind: String): List<String> =
        groups(kind).filterNot { it in curatedGroups }

    fun maxStyle(kind: String): Int = when (kind) {
        "clock" -> clockNames.lastIndex
        "battery" -> batteryNames.lastIndex
        else -> 0
    }

    /** Backup validation follows widget registries while retaining the legacy non-widget style range. */
    fun savedStyleLimit(kind: String): Int = when (kind) {
        "battery" -> RETIRED_THIN_BATTERY_STYLE
        "clock" -> maxStyle(kind)
        else -> 16
    }

    fun normalize(kind: String, style: Int): Int =
        if (kind == "battery" && style == RETIRED_THIN_BATTERY_STYLE) CLASSIC_BATTERY_STYLE
        else style.coerceIn(0, maxStyle(kind))
}

