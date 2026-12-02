package com.kabirinvents.kabirlauncher

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

internal enum class WallpaperPage { ROOT, MARKET }

@Composable
internal fun WallpaperHub(a: MainActivity, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(WallpaperPage.ROOT) }
    if (page == WallpaperPage.MARKET) {
        WallpaperMarketScreen(a, { page = WallpaperPage.ROOT }, { page = WallpaperPage.ROOT })
        return
    }
    FocusedTheme(a) {
        FocusedPage("Wallpapers", "Choose or edit your wallpaper.", onBack = onBack) {
            NavigationCard(uiString(R.string.change_wallpaper), "Browse wallpapers or pick a photo") { page = WallpaperPage.MARKET }
        }
    }
}
