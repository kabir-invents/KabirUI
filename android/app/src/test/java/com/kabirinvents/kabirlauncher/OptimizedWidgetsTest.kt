package com.kabirinvents.kabirlauncher

import org.junit.Assert.*
import org.junit.Test

class OptimizedWidgetsTest {
    @Test fun retiredWidgetsAreAbsentFromAppAndWidgetCatalogs(){
        val retired=KabirUiFeatureModules.retiredWidgetKinds
        assertEquals(16,retired.size)
        assertTrue(KabirUiFeatureCatalog.optionalEntries().none{it.id in retired})
        assertTrue(KabirUiFeatureModules.drawerApps(retired).none{KabirUiFeatureModules.idForAppKey(it.key) in retired})
        val retiredCollections=KabirUiFeatureModules.retiredCollectionWidgetKinds+"battery_trio"
        assertTrue(optimizedWidgetTemplates.none{it.kind in retiredCollections})
        assertTrue(KabirUiFeatureModules.decode(KabirUiFeatureModules.encode(retired)).isEmpty())
    }
    @Test fun everyShapeFitsTheActualGrid(){
        optimizedWidgetTemplates.forEach{template->
            listOf("compact","square","wide").forEach{shape->
                for(columns in 2..8)for(rows in 2..10){
                    val (w,h)=optimizedWidgetSize(template.kind,shape,columns,rows)
                    assertTrue(w in 1..columns);assertTrue(h in 1..rows)
                }
            }
        }
        assertEquals(2 to 2,optimizedWidgetSize("battery","square",4,6))
        assertEquals(4 to 2,optimizedWidgetSize("weather","wide",4,6))
        assertEquals(2 to 1,optimizedWidgetSize("weather","compact",4,6))
    }
    @Test fun accessoryChargeExpiresInsteadOfShowingAnOldReadingAsLive(){
        assertEquals(77,freshAccessoryCharge(77,1000,2000))
        assertNull(freshAccessoryCharge(77,1000,3_601_001))
        assertNull(freshAccessoryCharge(101,1000,2000))
        assertNull(freshAccessoryCharge(77,0,2000))
        assertNull(freshAccessoryCharge(77,3000,2000))
    }
    @Test fun widgetAppearanceRoundTripsAndRejectsUnsafeValues(){
        val value=PocketWidgetAppearance("My reading",false,false,8,.55f,2)
        assertEquals(value,PocketWidgetAppearance.decode(value.toJson()))
        val bounded=PocketWidgetAppearance.decode("""{"opacity":-2,"maxItems":999,"accent":500}""")
        assertEquals(.25f,bounded.opacity)
        assertEquals(12,bounded.maxItems)
        assertEquals(3,bounded.accent)
        assertEquals(PocketWidgetAppearance(),PocketWidgetAppearance.decode("broken"))
    }
    @Test fun workspaceCleanupRemovesRetiredPlacementsAndKeepsOtherWidgets(){
        val rows="""[{"id":"app","kind":"app","key":"kabirui://shopping_list"},{"kind":"shopping_list","settingsJson":"{}"},{"kind":"battery_trio"},{"id":"weather","kind":"weather","settingsJson":"{}"}]"""
        val cleaned=org.json.JSONArray(NativeSettingsMigration.cleanWorkspace(rows))
        assertEquals(1,cleaned.length())
        assertEquals("weather",cleaned.getJSONObject(0).getString("kind"))
        assertEquals(listOf("weather"), LauncherWorkspaceStore.decodeWorkspace(cleaned.toString(), "").map { it.kind })
    }
    @Test fun removingTheActiveRetiredWidgetKeepsTheSurvivingStackVisible(){
        val rows = """[{"kind":"battery_trio","stackId":"stack","stackActive":true},{"id":"clock","kind":"clock","stackId":"stack"},{"id":"weather","kind":"weather","stackId":"stack"}]"""
        val cleaned = LauncherWorkspaceStore.decodeWorkspace(NativeSettingsMigration.cleanWorkspace(rows), "")
        assertEquals(listOf("clock", "weather"), cleaned.map { it.kind })
        assertEquals("clock", cleaned.single { it.stackActive }.kind)
    }
    @Test fun oldCollectionWidgetDataAndPlacementsPassBackupValidation(){
        val raw="""{"quick_notes":[{"id":"note","title":"Remember","body":"Keep this note"}]}"""
        assertEquals("Keep this note",PocketWidgetLibrary.parse(raw).getJSONArray("quick_notes").getJSONObject(0).getString("body"))
        val rows=org.json.JSONArray()
        KabirUiFeatureModules.retiredWidgetKinds.forEach{rows.put(org.json.JSONObject().put("id",it).put("kind",it).put("settingsJson","{}"))}
        LauncherBackup.validateWorkspace(org.json.JSONObject().put("workspace_v2",rows.toString()))
    }
    @Test fun widgetLibraryRejectsUnknownToolsAndExecutableLinks(){
        assertTrue(runCatching{PocketWidgetLibrary.parse("""{"unknown":[]}""")}.isFailure)
        assertTrue(runCatching{PocketWidgetLibrary.parse("""{"link_board":[{"id":"link","title":"Bad link","body":"javascript:alert(1)"}]}""")}.isFailure)
        assertTrue(runCatching{PocketWidgetLibrary.parse("""{"quick_notes":[{"id":"same","title":"One"},{"id":"same","title":"Two"}]}""")}.isFailure)
    }
}
