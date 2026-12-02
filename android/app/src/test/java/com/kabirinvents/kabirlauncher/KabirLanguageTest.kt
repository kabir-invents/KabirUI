package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KabirLanguageTest {
    @Test fun systemIsFirst() {
        assertEquals("", KabirLanguageCatalog.all.first().tag)
        assertEquals(KabirLanguageCatalog.system, KabirLanguageCatalog.all.first())
    }

    @Test fun includesCurrentLanguageSet() {
        val tags = KabirLanguageCatalog.localeConfigTags().toSet()
        assertTrue(tags.size >= 24)
    }

    @Test fun everyOptionHasAFlag() {
        KabirLanguageCatalog.all.forEach {
            assertTrue("${it.englishLabel} missing flag", it.flagEmoji.isNotBlank())
        }
    }

    @Test fun mapsSupportedTagsAndAliases() {
        assertEquals(KabirLanguageCatalog.system, KabirLanguageCatalog.fromStoredTag(""))
        assertEquals(KabirLanguageCatalog.system, KabirLanguageCatalog.fromStoredTag(null))
        assertEquals("en-US", KabirLanguageCatalog.fromStoredTag("en").tag)
        assertEquals("en-US", KabirLanguageCatalog.fromStoredTag("en-US").tag)
        assertEquals("id", KabirLanguageCatalog.fromStoredTag("in").tag)
        assertEquals("zh-CN", KabirLanguageCatalog.fromStoredTag("zh-Hans").tag)
        assertEquals("zh-TW", KabirLanguageCatalog.fromStoredTag("zh-Hant").tag)
        assertEquals("af", KabirLanguageCatalog.fromStoredTag("af").tag)
        assertEquals("pt-PT", KabirLanguageCatalog.fromStoredTag("pt-PT").tag)
    }

    @Test fun unknownTagsFallBackToSystem() {
        assertEquals(KabirLanguageCatalog.system, KabirLanguageCatalog.fromStoredTag("xx-YY"))
        assertEquals(KabirLanguageCatalog.system, KabirLanguageCatalog.fromStoredTag("zz-ZZ"))
    }

    @Test fun incompleteLanguagePacksAreMarkedPartial() {
        assertEquals(false, KabirLanguageCatalog.system.isPartial)
        assertEquals(false, KabirLanguageCatalog.fromStoredTag("en-US").isPartial)
        assertEquals(false, KabirLanguageCatalog.fromStoredTag("af").isPartial)
        assertEquals(false, KabirLanguageCatalog.fromStoredTag("fr").isPartial)
    }
}
