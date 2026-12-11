package com.kabirinvents.kabirlauncher

import org.junit.Assert.*
import org.junit.Test

class QuickSearchPresentationTest {
    @Test fun anExactRenamedAppWinsOverPrefixAndSubstring() {
        assertEquals(0, quickSearchLabelRank("Browser", "Atlas", " atlas "))
        assertEquals(1, quickSearchLabelRank("Atlas Tools", "Browser", "ATLAS"))
        assertEquals(2, quickSearchLabelRank("My Atlas", "Browser", "atlas"))
        assertNull(quickSearchLabelRank("Browser", "Calendar", "atlas"))
        assertNull(quickSearchLabelRank("Browser", "Calendar", " "))
    }

    @Test fun trayReflowsForNarrowPhonesAndLargeType() {
        assertEquals(4, quickSearchTrayColumns(368f, 1f, false))
        assertEquals(3, quickSearchTrayColumns(288f, 1f, false))
        assertEquals(2, quickSearchTrayColumns(288f, 1.4f, true))
        assertEquals(4, quickSearchTrayColumns(680f, 1f, false))
    }
}
