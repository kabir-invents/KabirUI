package com.kabirinvents.kabirlauncher

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class AppWorkspaceLayout(val items: List<HomeItem>, val dock: List<String>)

/** Owns the legacy workspace and dock preference formats. */
internal object LauncherWorkspaceStore {
    const val WORKSPACE_PREF_KEY = "workspace_v2"
    const val DOCK_PREF_KEY = "dock_v2"

    fun encodeWorkspace(items: Iterable<HomeItem>): String = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject()
                .put("id", item.id)
                .put("kind", item.kind)
                .put("key", item.key)
                .put("widgetId", item.widgetId)
                .put("page", item.page)
                .put("x", item.x)
                .put("y", item.y)
                .put("w", item.w)
                .put("h", item.h)
                .put("style", item.style)
                .put("title", item.title)
                .put("children", JSONArray(item.children))
                .put("settingsJson", item.settingsJson)
                .put("freeX", if (item.freeX.isFinite()) item.freeX else -1f)
                .put("freeY", if (item.freeY.isFinite()) item.freeY else -1f)
                .put("positionLocked", item.positionLocked)
                .put("stackId", item.stackId)
                .put("stackActive", item.stackActive))
        }
    }.toString()

    fun decodeWorkspace(raw: String?, fallbackClockSettings: String): List<HomeItem> {
        val items = mutableListOf<HomeItem>()
        runCatching {
            val rows = JSONArray(raw ?: "[]")
            repeat(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                val kind = row.getString("kind")
                if (kind in KabirUiFeatureModules.retiredWidgetKinds) return@repeat
                val style = if (kind == "clock" || kind == "battery") {
                    WidgetStyleCatalog.normalize(kind, row.optInt("style", 0))
                } else {
                    row.optInt("style", 0).coerceIn(0, 9)
                }
                var item = HomeItem(
                    row.getString("id"),
                    kind,
                    row.optString("key"),
                    row.optInt("widgetId", -1),
                    row.optInt("page"),
                    row.optInt("x"),
                    row.optInt("y"),
                    row.optInt("w", 1),
                    row.optInt("h", 1),
                    row.optString("title", "Folder"),
                    row.optJSONArray("children")?.let { children ->
                        (0 until children.length()).map { children.getString(it) }.distinct().take(36)
                    } ?: emptyList(),
                    style,
                    row.optString("settingsJson"),
                    row.optDouble("freeX", -1.0).toFloat(),
                    row.optDouble("freeY", -1.0).toFloat(),
                    row.optBoolean("positionLocked", false),
                    row.optString("stackId"),
                    row.optBoolean("stackActive", false)
                )
                if (kind == "clock" && item.settingsJson.isBlank()) {
                    item = item.copy(settingsJson = fallbackClockSettings)
                }
                items.add(item)
            }
        }
        return items
    }

    fun encodeDock(appKeys: Iterable<String>): String = JSONArray().apply {
        appKeys.forEach { put(it) }
    }.toString()

    fun decodeDock(raw: String?): List<String> {
        val appKeys = mutableListOf<String>()
        runCatching {
            val rows = JSONArray(raw ?: "[]")
            repeat(rows.length()) { index -> appKeys.add(rows.getString(index)) }
        }
        return appKeys
    }

    fun forApps(appKeys: Iterable<String>, columns: Int = 4, rows: Int = 6): AppWorkspaceLayout {
        val selected = appKeys.distinctBy { it.substringBefore('/') }.take(14)
        val items = mutableListOf<HomeItem>()
        selected.drop(4).forEach { key ->
            val item = HomeItem(UUID.randomUUID().toString(), "app", key = key, page = 0)
            WorkspaceGrid.vacant(item, items, columns, rows, 0)?.let(items::add)
        }
        return AppWorkspaceLayout(items, selected.take(4))
    }
}
