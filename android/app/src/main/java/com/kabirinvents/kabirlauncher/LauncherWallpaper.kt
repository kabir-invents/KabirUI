package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap

internal fun sameLauncherWallpaper(recorded: Int, actual: Int, style: Int): Boolean =
    recorded > 0 && recorded == actual && style != -1

private const val WALLPAPER_PROVENANCE = "glass_wallpaper_provenance"

/** Only record the ID returned by a successful launcher-owned wallpaper operation. */
internal fun Context.setLauncherWallpaper(image: Bitmap) {
    val manager = WallpaperManager.getInstance(this)
    val id = manager.setBitmap(image, null, true, WallpaperManager.FLAG_SYSTEM)
    getSharedPreferences(WALLPAPER_PROVENANCE, Context.MODE_PRIVATE).edit().putInt("id", id).apply()
}
