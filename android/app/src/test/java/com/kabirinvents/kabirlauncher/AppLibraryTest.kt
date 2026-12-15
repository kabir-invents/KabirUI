package com.kabirinvents.kabirlauncher

import org.junit.Assert.*
import org.junit.Test

class AppLibraryTest {
    private fun app(id: String, category: Int = -1) = DeviceApp("example.$id/.Main", id, category)

    @Test fun layoutSettingsRoundTripWithoutChangingTheExistingDefault() {
        assertEquals(DrawerViewMode.GRID, AppDrawerStore.decode("").viewMode)
        assertEquals(DrawerViewMode.GRID, AppDrawerStore.decode("{\"view\":\"obsolete\"}").viewMode)
        for (mode in DrawerViewMode.entries) {
            val config = AppDrawerConfig(viewMode = mode, density = DrawerDensity.LARGE, showCategoryButtons = false)
            val restored = AppDrawerStore.decode(AppDrawerStore.encode(config))
            assertEquals(mode, restored.viewMode)
            assertEquals(config.density, restored.density)
            assertFalse(restored.showCategoryButtons)
        }
    }

    @Test fun fourAppsLaunchDirectlyAndLargerFoldersUseAMiniGrid() {
        val apps = (0..10).map { app("app$it") }
        assertEquals(apps.take(4), appLibraryPreview(apps.take(4)).direct)
        assertTrue(appLibraryPreview(apps.take(4)).miniatures.isEmpty())
        val layout = appLibraryPreview(apps)
        assertEquals(apps.take(3), layout.direct)
        assertEquals(apps.subList(3, 7), layout.miniatures)
    }

    @Test fun hidesExcludedAppsFromEveryFolderAndUsesInstallTimeNotUpdateTime() {
        val hidden = app("hidden")
        val used = app("used")
        val added = app("added")
        val older = app("older")
        val alias = added.copy(key = "example.added/.Alias")
        val unknown = app("unknown")
        val folders = appLibraryFolders(
            listOf(hidden, used, added, alias, older, unknown), setOf(hidden.key), AppDrawerConfig(),
            DeviceApp::label, listOf(hidden.key, used.key),
            mapOf("example.hidden" to 300L, "example.added" to 200L, "example.older" to 100L), emptyMap(),
        )
        assertEquals(listOf(LIBRARY_SUGGESTIONS, LIBRARY_RECENT_INSTALLS), folders.take(2).map { it.id })
        assertEquals(used, folders.first().apps.first())
        assertEquals(listOf("example.added", "example.older"), folders[1].apps.map { it.key.substringBefore('/') })
        assertFalse(folders.any { hidden in it.apps })
        assertTrue(folders.drop(2).any { unknown in it.apps })
    }

    @Test fun customAssignmentsWinOverAutomaticCategoriesAndFoldersCanBeDisabled() {
        val camera = app("camera", 3)
        val chat = app("messages", 4)
        val custom = UserDrawerCategory("school", "School")
        val config = AppDrawerConfig(
            customCategories = listOf(custom), pageOrder = listOf("school", "communication"),
            categoryOverrides = mapOf("example.camera" to "school")
        )
        fun folders(config: AppDrawerConfig) = appLibraryFolders(listOf(chat, camera), emptySet(), config,
            DeviceApp::label, emptyList(), emptyMap(), emptyMap())
        assertEquals(listOf(LIBRARY_SUGGESTIONS, "school", "communication"), folders(config).map { it.id })
        assertEquals(listOf(camera), folders(config)[1].apps)
        assertEquals(listOf(LIBRARY_SUGGESTIONS, "all"), folders(config.copy(showCategoryButtons = false)).map { it.id })
    }
    @Test fun defaultFoldersPutMailWithSocialAndCameraWithCreativity() {
        val mail = DeviceApp("com.google.android.gm/.Main", "Gmail")
        val camera = DeviceApp("com.android.camera2/.Main", "Camera", 1)
        val music = app("music", 1)
        val calculator = app("calculator", 7)
        val folders = appLibraryFolders(listOf(mail, camera, music, calculator), emptySet(), AppDrawerConfig(),
            DeviceApp::label, emptyList(), emptyMap(), emptyMap())
        assertEquals(listOf("communication", "utilities", "@creativity", "media"), folders.drop(1).map { it.id })
        assertEquals(listOf(mail, calculator, camera, music), folders.drop(1).map { it.apps.single() })
    }

}
