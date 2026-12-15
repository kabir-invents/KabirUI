package com.kabirinvents.kabirlauncher

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class KabirUiMarketTest {
    @Test fun installedNewsCannotBeRestoredOrOpened() {
        val retired = "today_page"
        val old = KabirUiFeatureModules.decode("""["today_page","universal_font"]""")
        assertEquals(setOf("universal_font"), old)
        assertEquals(old, KabirUiFeatureModules.install(old, retired))
        assertNull(KabirUiFeatureModules.featureFor(retired))
        assertNull(KabirUiFeatureModules.settingsPageFor(retired))
        assertTrue(KabirUiFeatureModules.searchableApps(setOf(retired), "Google News").isEmpty())
        assertTrue(NativeSettingsMigration.isRetiredShortcut(KabirUiFeatureModules.appKey(retired)))
    }
    @Test fun homeModesAreRetiredWithoutRemovingOtherShortcuts() {
        val retiredKey = "kabirui://home_modes"
        assertTrue(NativeSettingsMigration.isRetiredShortcut(retiredKey))
        assertFalse(KabirUiFeatureModules.isVirtualAppKey(retiredKey))
        assertNull(KabirUiFeatureModules.featureFor("home_modes"))
        assertNull(KabirUiFeatureModules.settingsPageFor("home_modes"))
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("""["home_modes","universal_font"]"""))
        assertEquals("""["com.example/.Main","kabirui://settings"]""",
            NativeSettingsMigration.cleanKeys("""["com.example/.Main","kabirui://home_modes","kabirui://settings"]"""))
    }

    @Test fun upgradeRequiresFreshOptInButKeepsUnknownOrUninstalledSettingsOutOfDrawer() {
        assertTrue(KabirUiFeatureModules.decode(null).isEmpty())
        assertTrue(KabirUiFeatureModules.decode("broken").isEmpty())
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("[\"universal_font\",\"removed_remote_feature\"]"))
        val installed = KabirUiFeatureModules.install(emptySet(), "universal_font")
        assertEquals("[\"universal_font\"]", KabirUiFeatureModules.encode(installed))
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.uninstall(installed, "missing"))
        assertTrue(KabirUiFeatureModules.uninstall(installed, "universal_font").isEmpty())
    }

    @Test fun appDrawerAlwaysKeepsCoreAppsAndShowsEachInstalledKabirUiAppOnce() {
        val apps = KabirUiFeatureModules.drawerApps(setOf("kabirwatch", "home_modes", "universal_font", "optimized_widgets", "kabir_connect", "app_pairs", "not_a_module"))
        assertEquals(listOf("universal_font", "settings", "wallpaper_market"), apps.mapNotNull { KabirUiFeatureModules.idForAppKey(it.key) })
        assertTrue(KabirUiFeatureModules.isVirtualAppKey(apps.first().key))
        assertTrue(KabirUiFeatureModules.isVirtualAppKey(KabirUiFeatureModules.SETTINGS_KEY))
        assertTrue(KabirUiFeatureModules.isVirtualAppKey(KabirUiFeatureModules.WALLPAPER_MARKET_KEY))
        assertFalse(KabirUiFeatureModules.isVirtualAppKey("com.android.settings/.Settings"))
        assertTrue(apps.all { it.label.isNotBlank() })
    }

    @Test fun nativeToolsOpenRealDestinationsAndOnlyOptionalFeaturesCanBeEnabled() {
        val tools = KabirUiFeatureModules.nativeIds
        assertTrue("Native Settings tools stay available", tools.size >= 7)
        tools.forEach { id ->
            assertNotNull("Missing native definition for $id", KabirUiFeatureCatalog.definitionFor(id))
            assertNotNull("Missing app destination for $id", KabirUiFeatureModules.settingsPageFor(id))
        }
        val installed = tools.fold(emptySet<String>()) { current, id -> KabirUiFeatureModules.install(current, id) }
        val appIds = KabirUiFeatureModules.drawerApps(installed).mapNotNull { KabirUiFeatureModules.idForAppKey(it.key) }
        assertTrue(appIds.containsAll(tools.intersect(KabirUiFeatureModules.ids)))
        assertTrue(appIds.none { it in KabirUiFeatureModules.retiredAppIds })
        assertTrue(appIds.none {it in tools - KabirUiFeatureModules.ids})
        assertTrue(KabirUiFeatureModules.nativeSettingsIds.all { rootSettingsEntryIsVisible(it, tools) })
        assertTrue(KabirUiFeatureModules.dataSummary("motion_studio").contains("motion preset"))
    }

    @Test fun onlyFontCanBeEnabledAsAnOptionalFeature() {
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.ids.toSet())
        val listed = KabirUiFeatureModules.ids
        assertTrue(listed.none { it in KabirUiFeatureModules.retiredAppIds })
        assertTrue(kabirProfileStudioIds.all { it in KabirUiFeatureModules.nativeIds })
        listed.forEach { assertNotNull("Missing Settings destination for $it", KabirUiFeatureModules.settingsPageFor(it)) }
    }

    @Test fun removedWidgetStudioIsNotRestoredFromOldInstallPreferences() {
        assertFalse("Widget Studio is no longer an installable app", "widget_studio" in KabirUiFeatureModules.ids)
        assertNull(KabirUiFeatureModules.featureFor("widget_studio"))
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("[\"widget_studio\",\"universal_font\"]"))
        assertEquals(emptySet<String>(), KabirUiFeatureModules.install(emptySet(), "widget_studio"))
        assertFalse(KabirUiFeatureModules.drawerApps(setOf("widget_studio")).any { it.label == "Widget Studio" })
    }

    @Test fun removedKabirAppsAreNotRestoredFromOldDrawerPreferences() {
        listOf("optimized_widgets", "kabir_connect").forEach { id ->
            assertFalse("$id is no longer installable", id in KabirUiFeatureModules.ids)
            assertNull(KabirUiFeatureModules.featureFor(id))
            assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("[\"$id\",\"universal_font\"]"))
            assertFalse(KabirUiFeatureModules.drawerApps(setOf(id)).any { it.label.contains("Optimized Widgets") || it.label == "Kabir Connect" })
            assertTrue(NativeSettingsMigration.isRetiredShortcut(KabirUiFeatureModules.appKey(id)))
        }
    }

    @Test fun removedAppPairsAreNotRestoredFromOldPreferencesOrSearch() {
        assertFalse("App Pairs is no longer installable", "app_pairs" in KabirUiFeatureModules.ids)
        assertTrue("Old App Pairs shortcuts are retired", "app_pairs" in KabirUiFeatureModules.retiredAppIds)
        assertNull(KabirUiFeatureModules.featureFor("app_pairs"))
        assertNull(KabirUiFeatureModules.settingsPageFor("app_pairs"))
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("[\"app_pairs\",\"universal_font\"]"))
        assertEquals(emptySet<String>(), KabirUiFeatureModules.install(emptySet(), "app_pairs"))
        assertFalse(KabirUiFeatureModules.drawerApps(setOf("app_pairs")).any { it.label == "App Pairs" })
        assertTrue(KabirUiFeatureModules.searchableApps(setOf("app_pairs"), "App Pairs").isEmpty())
        assertTrue(NativeSettingsMigration.isRetiredShortcut(KabirUiFeatureModules.appKey("app_pairs")))
    }

    @Test fun customizationSettingsAreAlwaysAvailableWithoutInstallingApps() {
        assertTrue("Core settings remain available", rootSettingsEntryIsVisible(null, emptySet()))

        listOf("universal_font", "layout_studio", "motion_studio").forEach { id ->
            assertTrue("$id must be a Settings root entry", rootSettingsEntryIsVisible(id, emptySet()))
            assertTrue("$id stays visible after install too", rootSettingsEntryIsVisible(id, setOf(id)))
        }
    }

    @Test fun removedBrowserIsNotRestoredFromOldInstallPreferences() {
        assertFalse("browser is no longer installable", "browser" in KabirUiFeatureModules.ids)
        assertTrue("Old browser shortcuts are retired", "browser" in KabirUiFeatureModules.retiredAppIds)
        assertNull(KabirUiFeatureModules.featureFor("browser"))
        assertEquals(setOf("universal_font"), KabirUiFeatureModules.decode("[\"browser\",\"universal_font\"]"))
        assertEquals(emptySet<String>(), KabirUiFeatureModules.install(emptySet(), "browser"))
        assertFalse(KabirUiFeatureModules.drawerApps(setOf("browser")).any { it.label == "KabirUI Browser" })
        assertTrue(NativeSettingsMigration.isRetiredShortcut(KabirUiFeatureModules.appKey("browser")))
        assertTrue(NativeSettingsMigration.isRetiredShortcut("kabirui://browser#https%3A%2F%2Fexample.com"))
    }

    @Test fun savedCustomizationProfilesReplaceByNameAndStayWithinPerAppLimit() {
        var profiles = emptyList<SavedKabirProfile>()
        repeat(KabirFeatureProfileStore.MAX_PROFILES_PER_APP) { index ->
            profiles = KabirFeatureProfileStore.upsert(profiles, "Style ${index + 1}", "{\"value\":$index}", index.toLong())
        }
        val replaced = KabirFeatureProfileStore.upsert(profiles, "style 1", "{\"value\":99}", 99)
        assertEquals(KabirFeatureProfileStore.MAX_PROFILES_PER_APP, replaced.size)
        assertEquals("style 1", replaced.first().name)
        assertEquals(99L, replaced.first().savedAt)
        assertEquals("{\"value\":99}", replaced.first().config)
        assertEquals(replaced, KabirFeatureProfileStore.decode(KabirFeatureProfileStore.encode(replaced)))
    }

    @Test fun savedCustomizationProfilesCanBeCopiedWithoutChangingTheOriginal() {
        val original = listOf(SavedKabirProfile("Work", "{\"grid\":5}", 10))
        val copied = KabirFeatureProfileStore.copy(original, "work", "Travel", 20)
        assertEquals("{\"grid\":5}", copied.first { it.name == "Travel" }.config)
        assertEquals(20L, copied.first { it.name == "Travel" }.savedAt)
        assertEquals("{\"grid\":5}", original.single().config)
        assertEquals(1, original.size)
    }

    @Test fun stylePacksRoundTripStayStudioScopedAndMergePredictably() {
        val local = listOf(SavedKabirProfile("Work", "{\"grid\":4}", 10))
        val packProfiles = listOf(
            SavedKabirProfile("Work", "{\"grid\":5}", 20),
            SavedKabirProfile("Travel", "{\"grid\":3}", 30)
        )
        val encoded = KabirFeatureProfileBundle.encode("layout_studio", packProfiles)
        assertEquals(packProfiles, KabirFeatureProfileBundle.decode(encoded, "layout_studio"))
        val merged = KabirFeatureProfileBundle.merge(local, packProfiles)
        assertEquals(1, merged.replaced)
        assertEquals(1, merged.added)
        assertEquals(0, merged.skipped)
        assertEquals("{\"grid\":5}", merged.profiles.first { it.name == "Work" }.config)
        assertEquals("{\"grid\":3}", merged.profiles.first { it.name == "Travel" }.config)
    }

    @Test(expected = IllegalArgumentException::class)
    fun stylePackCannotBeImportedIntoAnotherStudio() {
        val encoded = KabirFeatureProfileBundle.encode("layout_studio", listOf(SavedKabirProfile("Work", "{}", 1)))
        KabirFeatureProfileBundle.decode(encoded, "icon_studio")
    }

    @Test fun widgetPickerFavoritesAreIndependentAndCanBeRemoved() {
        val before = setOf(WidgetPickerFavorites.builtInKey("clock"))
        val added = WidgetPickerFavorites.toggle(before, WidgetPickerFavorites.appWidgetKey("sample/ClockWidget"))
        assertEquals(1, before.size)
        assertEquals(2, added.size)
        val removed = WidgetPickerFavorites.toggle(added, WidgetPickerFavorites.builtInKey("clock"))
        assertEquals(setOf(WidgetPickerFavorites.appWidgetKey("sample/ClockWidget")), removed)
    }

    @Test(expected = IllegalArgumentException::class)
    fun savedCustomizationProfilesRejectBlankNames() {
        KabirFeatureProfileStore.upsert(emptyList(), "  ", "{}", 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun savedCustomizationProfilesRejectMoreThanEightDistinctStyles() {
        val profiles = (1..KabirFeatureProfileStore.MAX_PROFILES_PER_APP).map { SavedKabirProfile("Style $it", "{}", it.toLong()) }
        KabirFeatureProfileStore.upsert(profiles, "Another style", "{}", 99)
    }

    @Test fun drawerStudioPresetsKeepCustomCategoriesAndAppAssignments() {
        val current = AppDrawerConfig(
            customCategories = listOf(UserDrawerCategory("work", "Work")),
            pageOrder = listOf("work", "communication", "media", "games", "utilities"),
            categoryOverrides = mapOf("com.example.mail" to "work")
        )
        val preset = AppDrawerConfig(viewMode = DrawerViewMode.LIST, density = DrawerDensity.COMPACT, sortMode = DrawerSortMode.NEWEST)
        val merged = mergeDrawerStudioPreset(preset, current)
        assertEquals(DrawerViewMode.LIST, merged.viewMode)
        assertEquals(DrawerDensity.COMPACT, merged.density)
        assertEquals(DrawerSortMode.NEWEST, merged.sortMode)
        assertEquals(current.customCategories, merged.customCategories)
        assertEquals(current.pageOrder, merged.pageOrder)
        assertEquals(current.categoryOverrides, merged.categoryOverrides)
    }

    @Test fun savedCustomizationProfilesIgnoreBadRowsAndDuplicateNames() {
        val raw = JSONArray().put(JSONObject().put("name", "Work").put("config", "{\"grid\":4}").put("savedAt", -5))
            .put(JSONObject().put("name", "work").put("config", "{\"grid\":5}"))
            .put(JSONObject().put("name", "Broken").put("config", "not-json"))
            .toString()
        val decoded = KabirFeatureProfileStore.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("Work", decoded.single().name)
        assertEquals(0L, decoded.single().savedAt)
        assertTrue(KabirFeatureProfileStore.decode("broken").isEmpty())
    }

    @Test fun quickSearchFindsCoreAndInstalledKabirUiAppsByNameOrBrand() {
        val installed = setOf("kabirwatch", "home_modes", "universal_font")
        assertEquals(listOf("Wallpaper Market"), KabirUiFeatureModules.searchableApps(installed, "market").map { it.label })
        assertEquals("KabirUI Settings", KabirUiFeatureModules.searchableApps(installed, "settings").single().label)
        assertTrue(KabirUiFeatureModules.searchableApps(installed, "home modes").isEmpty())
        assertTrue(KabirUiFeatureModules.searchableApps(installed, "KABIRUI watch").isEmpty())
        assertEquals(KabirUiFeatureModules.drawerApps(installed).map { it.key }, KabirUiFeatureModules.searchableApps(installed, "KabirUI").map { it.key })
        assertTrue(KabirUiFeatureModules.searchableApps(emptySet(), "Home Modes").isEmpty())
        assertTrue(KabirUiFeatureModules.searchableApps(installed, "KabirWatch").isEmpty())
    }

    @Test fun moduleUninstallWarningsExplainTheData() {
        assertTrue(KabirUiFeatureModules.dataSummary("universal_font").contains("font"))
    }

    @Test fun onboardingRestoresRetiredStoreAndWatchStepsAsReview() {
        assertEquals(SetupPage.REVIEW, restoreSetupPage("KABIRUI_APPS"))
        assertEquals(SetupPage.REVIEW, restoreSetupPage("KABIRWATCH_INTRO"))
        assertEquals(SetupPage.REVIEW, restoreSetupPage("REVIEW"))
    }

    @Test fun installIntroAndPermissionExplanationsCoverEveryOptionalApp() {
        KabirUiFeatureModules.ids.forEach { id ->
            val intro = KabirUiFeatureModules.introSummary(id)
            val optIn = KabirUiFeatureModules.optInDetails(id)
            val permissions = KabirUiFeatureModules.permissionDetails(id)
            assertTrue("Intro summary must be non-blank for $id", intro.isNotBlank())
            assertTrue("Opt-in details must be non-blank for $id", optIn.isNotBlank())
            assertFalse("Opt-in details must not pretend Look items install into the drawer for $id",
                id in KabirUiFeatureModules.nativeSettingsIds && optIn.contains("Adds ") && optIn.contains("drawer"))
            assertTrue("Permission details must be non-blank for $id", permissions.isNotBlank())
        }
        assertTrue(KabirUiFeatureModules.permissionDetails("universal_font").contains("No permissions") || KabirUiFeatureModules.permissionDetails("universal_font").contains("Fonts"))
    }

}

