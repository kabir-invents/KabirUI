package com.kabirinvents.kabirlauncher

import org.json.JSONObject
import java.util.UUID

internal enum class HomeDraftWidget(val kind: String, val label: String, val width: Int, val height: Int) {
    Clock("clock", "Clock", 4, 2),
    Battery("battery", "Battery", 2, 1),
    Weather("weather", "Weather", 2, 1),
}

internal data class HomeStudioDraft(
    val modeId: String,
    val columns: Int,
    val rows: Int,
    val wallpaper: Int,
    val items: List<HomeItem>,
    val previous: List<HomeItem>? = null,
) {
    fun encode() = JSONObject().apply {
        put("mode", modeId)
        put("columns", columns)
        put("rows", rows)
        put("wallpaper", wallpaper)
        put("items", LauncherWorkspaceStore.encodeWorkspace(items))
        previous?.let { put("previous", LauncherWorkspaceStore.encodeWorkspace(it)) }
    }.toString()

    fun editItem(id: String, request: String): HomeStudioDraft? {
        val target = items.firstOrNull { it.id == id } ?: return null
        val others = items.filterNot { it.id == id }
        if (request.trim().equals("remove", ignoreCase = true)) {
            return takeIf { others.isNotEmpty() }?.copy(items = others, previous = items)
        }
        if (!request.trim().equals("move", ignoreCase = true)) return null
        val (x, y) = (0 until rows).flatMap { row -> (0 until columns).map { col -> col to row } }
            .reversed().firstOrNull { (col, row) ->
                (col != target.x || row != target.y) &&
                    WorkspaceGrid.fits(target.copy(x = col, y = row), others, columns, rows)
            } ?: return null
        return copy(items = items.map { if (it.id == id) it.copy(x = x, y = y) else it }, previous = items)
    }

    companion object {
        fun decode(raw: String?): HomeStudioDraft? = raw?.let { encoded ->
            runCatching {
                val data = JSONObject(encoded)
                val columns = data.getInt("columns")
                val rows = data.getInt("rows")
                val items = LauncherWorkspaceStore.decodeWorkspace(data.getString("items"), "")
                val previous = data.optString("previous").takeIf(String::isNotEmpty)
                    ?.let { LauncherWorkspaceStore.decodeWorkspace(it, "") }
                require(validStudioLayout(items, columns, rows))
                require(previous == null || validStudioLayout(previous, columns, rows))
                HomeStudioDraft(data.getString("mode"), columns, rows, data.getInt("wallpaper"), items, previous)
            }.getOrNull()
        }
    }
}

internal fun validStudioLayout(items: List<HomeItem>, columns: Int, rows: Int): Boolean {
    if (columns !in 3..6 || rows !in 4..8 || items.isEmpty()) return false
    if (items.map { it.id }.distinct().size != items.size) return false
    val apps = items.filter { it.kind == "app" }
    if (apps.size > 8 || apps.any { it.key.isBlank() } || apps.map { it.key }.distinct().size != apps.size) return false
    return items.all { item ->
        item.page == 0 && (item.kind == "app" || HomeDraftWidget.entries.any { it.kind == item.kind }) &&
            WorkspaceGrid.fits(item, items, columns, rows)
    }
}

internal fun generateStudioDraft(
    modeId: String,
    columns: Int,
    rows: Int,
    wallpaper: Int,
    appKeys: List<String>,
    widgets: Set<HomeDraftWidget>,
    prompt: String,
): HomeStudioDraft? {
    if (columns !in 3..6 || rows !in 4..8 || appKeys.size > 8) return null
    val items = mutableListOf<HomeItem>()
    val candidates = HomeDraftWidget.entries.filter { it in widgets }.map {
        HomeItem("studio-${UUID.randomUUID()}", it.kind, w = it.width.coerceAtMost(columns), h = it.height)
    } + appKeys.map { HomeItem("studio-${UUID.randomUUID()}", "app", key = it) }
    val cells = (0 until rows).flatMap { y -> (0 until columns).map { x -> x to y } }
    val appsAtBottom = prompt.contains("bottom", ignoreCase = true)
    for (item in candidates) {
        val orderedCells = if (item.kind == "app" && appsAtBottom) cells.asReversed() else cells
        val placed = orderedCells.firstNotNullOfOrNull { (x, y) ->
            item.copy(x = x, y = y).takeIf { WorkspaceGrid.fits(it, items, columns, rows) }
        } ?: return null
        items.add(placed)
    }
    return HomeStudioDraft(modeId, columns, rows, wallpaper, items)
        .takeIf { validStudioLayout(items, columns, rows) }
}
