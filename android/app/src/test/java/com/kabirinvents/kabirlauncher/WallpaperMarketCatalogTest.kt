package com.kabirinvents.kabirlauncher
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
class WallpaperMarketCatalogTest {
    private fun fixture() = javaClass.getResource("/wallpapers.json")!!.readText()
    @Test fun filtersWallpaperNameDescriptionAndCategoryWithoutChangingTheCatalog() {
        val entries = listOf(
            LauncherWallpapers.MarketItem(20, "Quiet Arch", "Architecture", "Limestone beside still water"),
            LauncherWallpapers.MarketItem(21, "Silk Fold", "Abstract", "Copper curves on warm stone"),
            LauncherWallpapers.MarketItem(22, "Eclipse Bloom", "AMOLED", "A violet flower on dark water")
        )
        assertEquals(listOf(20), filterWallpaperEntries(entries, "Architecture", "  QUIET ").map { it.id })
        assertEquals(listOf(20, 22), filterWallpaperEntries(entries, "All", "water").map { it.id })
        assertTrue(filterWallpaperEntries(entries, "Nature", "").isEmpty())
        assertEquals(3, entries.size)
    }
    @Test fun filtersSavedFavoritesTogetherWithSearchAndCategories() {
        val entries = listOf(
            LauncherWallpapers.MarketItem(20, "Quiet Arch", "Architecture", "Limestone beside still water"),
            LauncherWallpapers.MarketItem(21, "Silk Fold", "Abstract", "Copper curves on warm stone"),
            LauncherWallpapers.MarketItem(22, "Eclipse Bloom", "AMOLED", "A violet flower on dark water")
        )
        assertEquals(listOf(20, 22), filterWallpaperEntries(entries, "Favorites", "", setOf(20, 22)).map { it.id })
        assertEquals(listOf(22), filterWallpaperEntries(entries, "Favorites", "violet", setOf(20, 22)).map { it.id })
        assertTrue(filterWallpaperEntries(entries, "Favorites", "", emptySet()).isEmpty())
    }
    @Test fun catalogLoadsAllRemoteWallpapersAndKeepsDuskLocal() {
        val entries = RemoteWallpapers.parseCatalog(fixture())
        assertEquals(92, entries.size)
        assertEquals((1..92).toList(), entries.map { it.id })
        assertEquals(setOf("Color", "AMOLED", "Nature", "Abstract", "Space", "Architecture", "Floral"), entries.map { it.category }.toSet())
        val earlierCatalog = entries.take(82)
        assertEquals(listOf("solar-ember", "saturn-shadow", "far-reach", "celestial-current", "graviton", "comet-wake", "blue-dwarf"), earlierCatalog.takeLast(7).map { it.slug })
        assertEquals(listOf("jade-orbit", "lavender-ridge", "glacial-mirror", "ember-eclipse", "icebound-orbit", "violet-veil", "cosmic-lotus", "aurora-eclipse", "coral-nebula", "ringlit-sea"), entries.takeLast(10).map { it.slug })
        assertEquals(listOf(0), LauncherWallpapers.marketItems.map { it.id })
    }
    @Test fun downloadsHaveExactSizesAndAvailableResolutions() {
        val entries = RemoteWallpapers.parseCatalog(fixture())
        entries.forEach { item ->
            assertEquals(listOf("720p", "1080p", "2k", "4k"), item.variants.map { it.quality })
            item.variants.forEach { assertTrue(it.bytes > 0); assertTrue(it.url.startsWith(RemoteWallpapers.BASE_URL + "/wallpapers/")) }
        }
        assertEquals(232152L, entries.single { it.id == 9 }.variants[0].bytes)
        assertEquals(1139528L, entries.single { it.id == 13 }.variants[3].bytes)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsDownloadHostsOutsideTheWebsite() {
        RemoteWallpapers.parseCatalog(fixture().replace(RemoteWallpapers.BASE_URL, "https://invalid.example"))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsDuplicateWallpaperIds() {
        val json = JSONObject(fixture())
        val array = json.getJSONArray("wallpapers")
        array.put(array.getJSONObject(1))
        RemoteWallpapers.parseCatalog(json.toString())
    }
    @Test fun honorsUnavailableResolutions() {
        val json = JSONObject(fixture())
        json.getJSONArray("wallpapers").getJSONObject(1).getJSONObject("variants").remove("4k")
        assertEquals(3, RemoteWallpapers.parseCatalog(json.toString()).single { it.id == 1 }.variants.size)
    }
}
