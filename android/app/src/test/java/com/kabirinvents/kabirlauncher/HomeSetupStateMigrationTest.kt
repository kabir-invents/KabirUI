package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSetupStateMigrationTest {
    @Test
    fun legacyIntroductionPagesSkipToSetupChoice() {
        assertEquals(SetupPage.OPTIMIZE, restoreSetupPage(SetupPage.OPTIMIZE))
        assertEquals(SetupPage.OPTIMIZE, restoreSetupPage("OPTIMIZE"))
        assertEquals(SetupPage.CHOICE, restoreSetupPage("SHOWCASE"))
        assertEquals(SetupPage.CHOICE, restoreSetupPage("HOME_MODES_INTRO"))
        assertEquals(SetupPage.PHILOSOPHY, restoreSetupPage("PHILOSOPHY"))
    }

    @Test
    fun legacyTodayPageSetupSkipsToAppSelection() {
        assertEquals(SetupPage.SUGGEST, restoreSetupPage("DISCOVER"))
    }

    @Test
    fun currentPageNamesRestoreNormally() {
        assertEquals(SetupPage.SEARCH_INTRO, restoreSetupPage("SEARCH_INTRO"))
        assertEquals(SetupPage.CHOICE, restoreSetupPage("SEARCH_APPEARANCE"))
        assertEquals(SetupPage.CHOICE, restoreSetupPage("ADAPTIVE_HOME"))
    }

    @Test
    fun unknownSavedPageFallsBackSafely() {
        assertEquals(SetupPage.WELCOME, restoreSetupPage("REMOVED_PAGE"))
        assertEquals(SetupPage.WELCOME, restoreSetupPage(null))
    }

    @Test
    fun backNavigationReturnsThroughTheShortIntroduction() {
        val history = mutableListOf("WELCOME", "SEARCH_INTRO")

        assertEquals(SetupPage.SEARCH_INTRO, previousSetupPage(history, SetupPage.CHOICE))
        assertEquals(listOf("WELCOME"), history)
    }
}
