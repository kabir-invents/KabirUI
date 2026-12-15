package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherSearchEngineTest {
    @Test fun defaultAndUnknownEngineUseGoogle() {
        assertEquals(LauncherSearchEngine.GOOGLE, LauncherSearchEngine.fromId(null))
        assertEquals(LauncherSearchEngine.GOOGLE, LauncherSearchEngine.fromId("removed"))
    }

    @Test fun selectedEngineEncodesTheQueryAndKeepsItsOwnDomain() {
        val query = "cats & dogs"
        assertEquals("https://www.google.com/search?q=cats+%26+dogs", LauncherSearchEngine.fromId("google").urlFor(query))
        assertEquals("https://duckduckgo.com/?q=cats+%26+dogs", LauncherSearchEngine.fromId("duckduckgo").urlFor(query))
        assertEquals("https://www.bing.com/search?q=cats+%26+dogs", LauncherSearchEngine.fromId("bing").urlFor(query))
    }
}
