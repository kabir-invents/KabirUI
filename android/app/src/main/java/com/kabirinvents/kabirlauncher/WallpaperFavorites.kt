package com.kabirinvents.kabirlauncher

import org.json.JSONArray

internal object WallpaperFavorites {
    const val MAX_WALLPAPER_ID = 1024
    const val MAX_COUNT = 1025
    const val MAX_JSON_LENGTH = 8192

    fun decode(raw: String?): Set<Int> = runCatching {
        val encoded = raw ?: "[]"
        if (encoded.length > MAX_JSON_LENGTH) return@runCatching emptySet()
        val rows = JSONArray(encoded)
        (0 until rows.length()).mapNotNull { index ->
            val value = rows.opt(index)
            (value as? Number)?.toInt()?.takeIf { value.toDouble() == it.toDouble() && it in 0..MAX_WALLPAPER_ID }
        }.toSet()
    }.getOrDefault(emptySet())

    fun encode(ids: Set<Int>): String = JSONArray(ids.filter { it in 0..MAX_WALLPAPER_ID }.sorted()).toString()

    fun isValidTransfer(raw: String): Boolean = runCatching {
        if (raw.length > MAX_JSON_LENGTH) return@runCatching false
        val rows = JSONArray(raw)
        if (rows.length() > MAX_COUNT) return@runCatching false
        val ids = (0 until rows.length()).map { index ->
            val value = rows.opt(index) as? Number ?: return@runCatching false
            val id = value.toInt()
            if (value.toDouble() != id.toDouble() || id !in 0..MAX_WALLPAPER_ID) return@runCatching false
            id
        }
        ids.distinct().size == ids.size
    }.getOrDefault(false)
}
