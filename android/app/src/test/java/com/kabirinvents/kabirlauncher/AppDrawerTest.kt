package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDrawerTest {
    @Test fun alphabetJumpAccessibilityLabelsIncludeTheSelectedLetter() {
        val template = "Jump to \$letter apps"
        val label = alphabetJumpAccessibilityLabel(template, 'M')
        assertEquals("Jump to M apps", label)
        assertFalse(label.contains("\$letter"))
    }

    @Test fun defaultsKeepAllFirstWithAppLibraryComfortableAndAlphabeticalSorting() {
        val config = AppDrawerConfig()
        assertEquals(DrawerViewMode.LIBRARY, config.viewMode)
        assertEquals(DrawerDensity.COMFORTABLE, config.density)
        assertEquals(DrawerSortMode.NAME, config.sortMode)
        assertFalse(config.showMostUsed)
        assertEquals("all", AppDrawerStore.categories(config).first().id)
        assertEquals("All Apps", AppDrawerStore.categories(config).first().title)
    }

    @Test fun createAssignReorderAndDeleteCategoriesFallsBackToAutomatic() {
        var config = AppDrawerStore.createCategory(AppDrawerConfig(), "School")
        val school = config.customCategories.single()
        val app = DeviceApp("com.example.notes/.Main", "Notes")
        assertEquals("utilities", AppDrawerStore.categoryIdFor(config, app))

        config = AppDrawerStore.assign(config, listOf(app.key), school.id)
        assertEquals(school.id, AppDrawerStore.categoryIdFor(config, app))
        assertEquals("all", AppDrawerStore.categories(config).first().id)

        config = AppDrawerStore.moveCategory(config, school.id, 0)
        assertEquals(school.id, AppDrawerStore.categories(config)[1].id)
        config = AppDrawerStore.deleteCategory(config, school.id)
        assertTrue(config.customCategories.isEmpty())
        assertEquals("utilities", AppDrawerStore.categoryIdFor(config, app))
    }

    @Test fun assignmentAppliesToTheWholeInstalledAppPackage() {
        val config = AppDrawerStore.createCategory(AppDrawerConfig(), "Creative")
        val categoryId = config.customCategories.single().id
        val oneActivity = DeviceApp("com.example.editor/.Main", "Editor")
        val anotherActivity = DeviceApp("com.example.editor/.Shortcut", "Editor shortcut")
        val assigned = AppDrawerStore.assign(config, listOf(oneActivity.key), categoryId)
        assertEquals(categoryId, AppDrawerStore.categoryIdFor(assigned, oneActivity))
        assertEquals(categoryId, AppDrawerStore.categoryIdFor(assigned, anotherActivity))
        assertEquals(1, assigned.categoryOverrides.size)
    }

    @Test fun customCategoryNamesAreBoundedUniqueAndNonblank() {
        var config = AppDrawerStore.createCategory(AppDrawerConfig(), "School")
        assertThrows(IllegalArgumentException::class.java) { AppDrawerStore.createCategory(config, " school ") }
        assertThrows(IllegalArgumentException::class.java) { AppDrawerStore.createCategory(config, " ") }
        assertThrows(IllegalArgumentException::class.java) { AppDrawerStore.createCategory(config, "A category name that is too long") }
        repeat(AppDrawerStore.MAX_CUSTOM_CATEGORIES - 1) { index ->
            config = AppDrawerStore.createCategory(config, "Group ${index + 1}")
        }
        assertEquals(AppDrawerStore.MAX_CUSTOM_CATEGORIES, config.customCategories.size)
        assertThrows(IllegalArgumentException::class.java) { AppDrawerStore.createCategory(config, "Another") }
    }

    @Test fun categoryNormalizationDropsInvalidAssignmentsAndRestoresMissingPages() {
        val safe = AppDrawerStore.normalize(AppDrawerConfig(
            pageOrder = listOf("games", "games", "not-a-category"),
            categoryOverrides = mapOf("com.example" to "removed-category", "com.editor/.Main" to "games"),
            customCategories = listOf(UserDrawerCategory("custom-media", "Media"))
        ))
        assertEquals(listOf("games", "communication", "media", "utilities"), safe.pageOrder)
        assertEquals(mapOf("com.editor" to "games"), safe.categoryOverrides)
        assertTrue(safe.customCategories.isEmpty())
    }

    @Test fun sortsByVisibleNameInstallTimeAndForegroundTime() {
        val alpha = DeviceApp("com.alpha/.Main", "Original Zulu")
        val beta = DeviceApp("com.beta/.Main", "Beta")
        val apps = listOf(alpha, beta)
        val labels = mapOf(alpha.key to "Aardvark", beta.key to "Zulu")
        val byName = AppDrawerStore.sortApps(apps, DrawerSortMode.NAME, { labels.getValue(it.key) })
        assertEquals(listOf(alpha, beta), byName)

        val byInstall = AppDrawerStore.sortApps(apps, DrawerSortMode.NEWEST, { it.label }, mapOf("com.alpha" to 10L, "com.beta" to 20L))
        assertEquals(listOf(beta, alpha), byInstall)
        val byUsage = AppDrawerStore.sortApps(apps, DrawerSortMode.MOST_USED, { it.label }, foregroundTime = mapOf("com.alpha" to 50L, "com.beta" to 200L))
        assertEquals(listOf(beta, alpha), byUsage)
    }

    @Test fun recentAndMostUsedShelvesOnlyShowEligibleInstalledApps() {
        val now = 1_800_000_000_000L
        val sevenDays = 7L * 24 * 60 * 60 * 1000
        val recent = DeviceApp("com.recent/.Main", "Recently installed")
        val old = DeviceApp("com.old/.Main", "Old app")
        val zeroUse = DeviceApp("com.zero/.Main", "Unused")
        val apps = listOf(old, recent, zeroUse)
        val installs = mapOf("com.recent" to now - sevenDays, "com.old" to now - sevenDays - 1, "com.zero" to now + 1)
        assertEquals(listOf(recent), AppDrawerStore.recentlyAdded(apps, installs, now))
        assertEquals(listOf(recent, old), AppDrawerStore.mostUsed(apps, mapOf("com.old" to 10L, "com.recent" to 90L, "com.zero" to 0L)))
        assertTrue(AppDrawerStore.mostUsed(apps, emptyMap()).isEmpty())
    }

    @Test fun transferSettingsExcludeHiddenAuthenticationAndRoundTripDrawerPreferences() {
        val config = AppDrawerStore.createCategory(AppDrawerConfig(), "Study").copy(
            viewMode = DrawerViewMode.LIST,
            density = DrawerDensity.LARGE,
            sortMode = DrawerSortMode.NEWEST,
            showMostUsed = true,
            protectHiddenApps = true
        )
        val raw = AppDrawerStore.encodeForTransfer(config)
        val restored = AppDrawerStore.decode(raw)
        assertEquals(DrawerViewMode.LIST, restored.viewMode)
        assertEquals(DrawerDensity.LARGE, restored.density)
        assertEquals(DrawerSortMode.NEWEST, restored.sortMode)
        assertTrue(restored.showMostUsed)
        assertEquals(config.customCategories, restored.customCategories)
        assertFalse(restored.protectHiddenApps)
        assertTrue(AppDrawerStore.isValidTransferConfig(raw))
        assertFalse(AppDrawerStore.isValidTransferConfig(AppDrawerStore.encode(config)))
        assertFalse(AppDrawerStore.isValidTransferConfig("{\"view\":\"GRID\",\"unrecognized\":true}"))
    }
}
