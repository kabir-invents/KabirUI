package com.kabirinvents.kabirlauncher

import org.junit.Assert.*
import org.junit.Test

class HomeStudioDraftTest {
    @Test fun selectedItemsFitAndBottomPromptChangesPlacement() {
        val apps = (1..8).map { "fixture-$it" }
        fun generate(prompt: String) =
            generateStudioDraft("mode", 4, 6, -1, apps, HomeDraftWidget.entries.toSet(), prompt)!!
        val top = generate("")
        val bottom = generate("Apps near the bottom")
        assertTrue(validStudioLayout(top.items, 4, 6))
        assertTrue(validStudioLayout(bottom.items, 4, 6))
        assertEquals(apps, top.items.filter { it.kind == "app" }.map { it.key })
        assertEquals(top.items.first().y, bottom.items.first().y)
        assertTrue(bottom.items.first { it.kind == "app" }.y > top.items.first { it.kind == "app" }.y)
        assertNull(generateStudioDraft("mode", 4, 6, -1, apps + "extra", emptySet(), ""))
    }

    @Test fun scopedEditsLeaveOtherItemsUntouchedAndKeepUndo() {
        val before = generateStudioDraft("mode", 4, 6, -1, listOf("camera", "calendar"), setOf(HomeDraftWidget.Clock), "")!!
        val selected = before.items.last()
        val moved = before.editItem(selected.id, "move")!!
        assertNotEquals(selected, moved.items.last())
        assertEquals(before.items.dropLast(1), moved.items.dropLast(1))
        assertEquals(before.items, moved.previous)
        val removed = before.editItem(selected.id, "remove")!!
        assertEquals(before.items.dropLast(1), removed.items)
        assertNull(before.editItem(selected.id, "replace everything"))
        assertNull(before.editItem("unknown", "remove"))
    }
}
