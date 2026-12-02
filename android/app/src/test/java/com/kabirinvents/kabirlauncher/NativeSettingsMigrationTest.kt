package com.kabirinvents.kabirlauncher

import org.json.*
import org.junit.Test
import org.junit.Assert.*

class NativeSettingsMigrationTest {
    @Test fun retiresOnlyOldFeatureShortcutsAndPreservesWidgetsAndFolders(){
        val raw=JSONArray().put(JSONObject().put("kind","app").put("key","kabirui://layout_studio"))
            .put(JSONObject().put("kind","app").put("key",KabirUiFeatureModules.MARKET_KEY))
            .put(JSONObject().put("kind","clock").put("style",7))
            .put(JSONObject().put("kind","folder").put("children",JSONArray(listOf("kabirui://universal_font","kabirui://today_page","com.camera/.Main"))))
        val result=JSONArray(NativeSettingsMigration.cleanWorkspace(raw.toString()))
        assertEquals(2,result.length());assertEquals(7,result.getJSONObject(0).getInt("style"))
        assertEquals(listOf("kabirui://universal_font","kabirui://today_page","com.camera/.Main"),(0 until result.getJSONObject(1).getJSONArray("children").length()).map{result.getJSONObject(1).getJSONArray("children").getString(it)})
    }
    @Test fun modeCleanupRetiresMarketAndWatchShortcutsButRetainsOtherApps(){
        val snapshot=JSONObject().put("universal_font",3).put("wallpaper_style",42)
            .put("dock_v2",JSONArray(listOf("kabirui://universal_font","kabirui://kabirwatch","kabirui://market","kabirui://wallpaper_market")).toString())
        assertTrue(NativeSettingsMigration.isRetiredShortcut(KabirUiFeatureModules.MARKET_KEY))
        assertFalse(KabirUiFeatureModules.isVirtualAppKey(KabirUiFeatureModules.MARKET_KEY))
        val cleaned=NativeSettingsMigration.cleanSnapshot(snapshot)
        assertEquals(3,cleaned.getInt("universal_font"));assertEquals(42,cleaned.getInt("wallpaper_style"))
        assertEquals("[\"kabirui://universal_font\",\"kabirui://wallpaper_market\"]",cleaned.getString("dock_v2"))
        assertEquals(cleaned.toString(),NativeSettingsMigration.cleanSnapshot(cleaned).toString())
        assertEquals(setOf("home_modes","today_page"),KabirUiFeatureModules.decode("[\"home_modes\",\"today_page\",\"kabirwatch\",\"icon_studio\"]"))
    }
}
