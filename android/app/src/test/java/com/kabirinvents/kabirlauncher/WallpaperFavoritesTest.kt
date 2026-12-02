package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperFavoritesTest {
    @Test fun favoritesRoundTripSortedAndIgnoreInvalidStoredIds() {
        assertEquals(setOf(2, 8, 24, 31, 39), WallpaperFavorites.decode(WallpaperFavorites.encode(setOf(39, 31, 24, 2, 8, -1, 2000))))
        assertEquals(setOf(3), WallpaperFavorites.decode("[3,3,-1,1025]"))
        assertTrue(WallpaperFavorites.decode("invalid").isEmpty())
        assertTrue(WallpaperFavorites.decode("[" + "0,".repeat(5000) + "0]").isEmpty())
    }

    @Test fun backupValidationRejectsInvalidOrDuplicatedFavoriteIds() {
        assertTrue(WallpaperFavorites.isValidTransfer("[0,24,27,31,39]"))
        assertTrue(WallpaperFavorites.isValidTransfer("[]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[-1]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[5,5]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[1.5]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[1025]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[\"3\"]"))
        assertFalse(WallpaperFavorites.isValidTransfer("[" + "0,".repeat(5000) + "0]"))
    }
}
