package com.kabirinvents.kabirlauncher

import java.util.Locale

/** Favor what was typed over launch history; history breaks ties within a tier. */
internal fun quickSearchLabelRank(original: String, customized: String, query: String): Int? {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isEmpty()) return null
    val labels = listOf(original, customized).map { it.lowercase(Locale.ROOT) }
    return when {
        labels.any { it == needle } -> 0
        labels.any { it.startsWith(needle) } -> 1
        labels.any { needle in it } -> 2
        else -> null
    }
}

/** Keep each tile wide enough for readable text and a reachable touch target. */
internal fun quickSearchTrayColumns(widthDp: Float, fontScale: Float, largeTargets: Boolean): Int {
    val minCell = (if (largeTargets) 88f else 70f) * fontScale.coerceIn(1f, 1.7f)
    return ((widthDp - 16f + 4f) / (minCell + 4f)).toInt().coerceIn(2, 4)
}
