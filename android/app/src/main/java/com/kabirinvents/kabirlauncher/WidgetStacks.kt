package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlin.math.abs

private val nonWidgetStackKinds = setOf("app", "app_shortcut", "folder")

internal fun HomeItem.canJoinWidgetStack(): Boolean = kind !in nonWidgetStackKinds

internal fun widgetStackMembers(items: List<HomeItem>, item: HomeItem): List<HomeItem> =
    if (item.stackId.isBlank()) listOf(item) else items.filter { it.stackId == item.stackId }.ifEmpty { listOf(item) }

internal fun visibleWidgetStackMember(items: List<HomeItem>, item: HomeItem): HomeItem =
    widgetStackMembers(items, item).firstOrNull { it.stackActive }
        ?: widgetStackMembers(items, item).firstOrNull()
        ?: item

private fun stackGroupKey(item: HomeItem): String = item.stackId.ifBlank { "item:${item.id}" }

private fun detachFromWidgetStack(items: List<HomeItem>, id: String): List<HomeItem> =
    items.map { item ->
        if (item.id == id && item.stackId.isNotBlank()) item.copy(stackId = "", stackActive = false) else item
    }

private fun mergeWidgetDrop(
    items: List<HomeItem>,
    old: HomeItem,
    target: HomeItem,
    overlaps: List<HomeItem>
): List<HomeItem>? {
    if (!old.canJoinWidgetStack() || old.positionLocked) return null

    val oldGroupKey = stackGroupKey(old)
    val destinationKeys = overlaps.asSequence().map(::stackGroupKey).filter { it != oldGroupKey }.distinct().toList()
    if (destinationKeys.isEmpty()) {
        // Dropping an active stack member back onto its own shared slot is a no-op.
        return if (old.stackId.isNotBlank() && overlaps.isNotEmpty()) items else null
    }
    if (destinationKeys.size != 1) return null

    val destinationKey = destinationKeys.single()
    val destination = items.filter { stackGroupKey(it) == destinationKey }
    if (destination.isEmpty() || destination.any { !it.canJoinWidgetStack() || it.positionLocked }) return null

    val anchor = destination.firstOrNull { it.stackActive } ?: destination.first()
    if (old.w != anchor.w || old.h != anchor.h) return null
    if (target.page !in 0..7) return null

    val stackId = anchor.stackId.ifBlank { UUID.randomUUID().toString() }
    return items.map { item ->
        when {
            item.id == old.id -> item.copy(
                stackId = stackId,
                stackActive = true,
                page = anchor.page,
                x = anchor.x,
                y = anchor.y,
                w = anchor.w,
                h = anchor.h,
                freeX = anchor.freeX,
                freeY = anchor.freeY
            )
            stackGroupKey(item) == destinationKey -> item.copy(
                stackId = stackId,
                stackActive = false,
                page = anchor.page,
                x = anchor.x,
                y = anchor.y,
                w = anchor.w,
                h = anchor.h,
                freeX = anchor.freeX,
                freeY = anchor.freeY
            )
            else -> item
        }
    }
}

private fun moveWidgetStackAware(
    items: List<HomeItem>,
    id: String,
    page: Int,
    columns: Int,
    rows: Int,
    gridX: Int? = null,
    gridY: Int? = null,
    freeX: Float? = null,
    freeY: Float? = null
): List<HomeItem>? {
    val old = items.firstOrNull { it.id == id } ?: return null
    if (old.positionLocked || columns < 1 || rows < 1 || page !in 0..7) return null

    val gridMode = gridX != null && gridY != null
    val target = if (gridMode) {
        old.copy(
            page = page,
            x = gridX!!.coerceIn(0, (columns - old.w).coerceAtLeast(0)),
            y = gridY!!.coerceIn(0, (rows - old.h).coerceAtLeast(0))
        )
    } else {
        old.copy(page = page, freeX = freeX ?: FreeWorkspace.x(old, columns), freeY = freeY ?: FreeWorkspace.y(old, rows))
    }

    val overlaps = items.filter { other ->
        if (other.id == id || other.page != page) false
        else if (gridMode) WorkspaceGrid.overlaps(target, other)
        else freeWorkspaceOverlaps(target, other, columns, rows)
    }

    if (old.canJoinWidgetStack()) {
        val stacked = if (overlaps.isNotEmpty()) mergeWidgetDrop(items, old, target, overlaps) else null
        if (stacked != null) return stacked

        // An overlap was either with the existing stack slot (handled as a no-op) or
        // an invalid target. Do not let the base workspace mover split a stack silently.
        val ownStackOnly = old.stackId.isNotBlank() && overlaps.isNotEmpty() && overlaps.all { it.stackId == old.stackId }
        val destinationGroups = overlaps.map(::stackGroupKey).filter { it != stackGroupKey(old) }.distinct()
        if (ownStackOnly) return items
        if (destinationGroups.isNotEmpty()) return null
    }

    val detached = detachFromWidgetStack(items, id)
    return if (gridMode) {
        WorkspaceGrid.move(detached, id, page, gridX!!, gridY!!, columns, rows)
    } else {
        FreeWorkspace.move(detached, id, page, target.freeX, target.freeY, columns, rows)
    }
}

internal fun moveGridItemWithWidgetStacks(
    items: List<HomeItem>, id: String, page: Int, x: Int, y: Int, columns: Int, rows: Int
): List<HomeItem>? = moveWidgetStackAware(
    items, id, page, columns, rows, gridX = x, gridY = y
)

internal fun moveFreeItemWithWidgetStacks(
    items: List<HomeItem>, id: String, page: Int, x: Float, y: Float, columns: Int, rows: Int
): List<HomeItem>? = moveWidgetStackAware(
    items, id, page, columns, rows, freeX = x, freeY = y
)

private fun freeWorkspaceOverlaps(a: HomeItem, b: HomeItem, columns: Int, rows: Int): Boolean {
    if (a.page != b.page || columns < 1 || rows < 1) return false
    val aw = (a.w.coerceAtLeast(1).coerceAtMost(columns).toFloat() / columns).coerceIn(0f, 1f)
    val ah = (a.h.coerceAtLeast(1).coerceAtMost(rows).toFloat() / rows).coerceIn(0f, 1f)
    val bw = (b.w.coerceAtLeast(1).coerceAtMost(columns).toFloat() / columns).coerceIn(0f, 1f)
    val bh = (b.h.coerceAtLeast(1).coerceAtMost(rows).toFloat() / rows).coerceIn(0f, 1f)
    val ax = FreeWorkspace.x(a, columns)
    val ay = FreeWorkspace.y(a, rows)
    val bx = FreeWorkspace.x(b, columns)
    val by = FreeWorkspace.y(b, rows)
    return ax < bx + bw - 0.00001f && ax + aw > bx + 0.00001f &&
        ay < by + bh - 0.00001f && ay + ah > by + 0.00001f
}

internal fun stackAwareGridFits(item: HomeItem, items: List<HomeItem>, columns: Int, rows: Int): Boolean {
    val otherItems = if (item.stackId.isBlank()) items else items.filterNot { it.stackId == item.stackId }
    return WorkspaceGrid.fits(item, otherItems, columns, rows)
}

internal fun MainActivity.moveHomeItemWithStacks(
    id: String,
    page: Int,
    x: Int,
    y: Int,
    freeX: Float,
    freeY: Float,
    useFreePlacement: Boolean
): Boolean {
    if (locked) return false
    val currentItems = items.toList()
    val next = if (useFreePlacement) {
        moveFreeItemWithWidgetStacks(currentItems, id, page, freeX, freeY, columns, rows)
    } else {
        moveGridItemWithWidgetStacks(currentItems, id, page, x, y, columns, rows)
    } ?: return false
    val beforeState = items.toList()
    if (next == beforeState || !preservesLockedItems(beforeState, next)) return next == beforeState
    val before = captureHomeEdit()
    items.clear()
    items.addAll(next)
    save()
    recordHomeEdit(before)
    return true
}

internal fun MainActivity.activateWidgetStackMember(stackId: String, memberId: String): Boolean {
    if (stackId.isBlank()) return false
    val members = items.filter { it.stackId == stackId }
    if (members.size < 2 || members.none { it.id == memberId }) return false
    if (members.firstOrNull { it.stackActive }?.id == memberId) return true

    val before = captureHomeEdit()
    items.indices.forEach { index ->
        val item = items[index]
        if (item.stackId == stackId) items[index] = item.copy(stackActive = item.id == memberId)
    }
    save()
    recordHomeEdit(before)
    return true
}

internal fun MainActivity.stepWidgetStack(itemId: String, direction: Int): Boolean {
    val item = items.firstOrNull { it.id == itemId } ?: return false
    if (item.stackId.isBlank()) return false
    val members = items.filter { it.stackId == item.stackId }
    if (members.size < 2) return false
    val activeIndex = members.indexOfFirst { it.stackActive }.takeIf { it >= 0 }
        ?: members.indexOfFirst { it.id == itemId }.coerceAtLeast(0)
    val nextIndex = (activeIndex + if (direction >= 0) 1 else -1).mod(members.size)
    return activateWidgetStackMember(item.stackId, members[nextIndex].id)
}

internal fun MainActivity.resizeHomeWidgetStack(item: HomeItem): Boolean {
    val beforeState = items.toList()
    val current = beforeState.firstOrNull { it.id == item.id } ?: return false
    val members = widgetStackMembers(beforeState, current)
    if (members.any { it.positionLocked }) return false
    if (!stackAwareGridFits(item, beforeState, columns, rows)) return false

    val memberIds = members.mapTo(hashSetOf()) { it.id }
    val next = beforeState.map { existing ->
        if (existing.id in memberIds) existing.copy(page = item.page, x = item.x, y = item.y, w = item.w, h = item.h)
        else existing
    }
    if (next == beforeState || !preservesLockedItems(beforeState, next)) return next == beforeState
    val before = captureHomeEdit()
    items.clear()
    items.addAll(next)
    save()
    recordHomeEdit(before)
    return true
}

internal fun Modifier.widgetStackSwipe(
    stackKey: String,
    enabled: Boolean,
    threshold: Float,
    onSwipe: (direction: Int) -> Unit
): Modifier = if (!enabled) this else pointerInput(stackKey, threshold) {
    var distance = 0f
    var switched = false
    detectHorizontalDragGestures(
        onDragStart = { distance = 0f; switched = false },
        onHorizontalDrag = { change, delta ->
            distance += delta
            if (!switched && abs(distance) >= threshold) {
                onSwipe(if (distance < 0f) 1 else -1)
                switched = true
            }
            if (switched) change.consume()
        }
    )
}

@Composable
internal fun WidgetStackIndicator(
    memberIds: List<String>,
    activeId: String,
    onSelect: (String) -> Unit,
    onSwipe: (direction: Int) -> Unit,
    threshold: Float,
    modifier: Modifier = Modifier
) {
    if (memberIds.size < 2) return
    Surface(
        modifier = modifier.widgetStackSwipe(
            stackKey = memberIds.joinToString("|"),
            enabled = true,
            threshold = threshold,
            onSwipe = onSwipe
        ),
        color = Color.Black.copy(alpha = .46f),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = .22f))
    ) {
        Row(
            modifier = Modifier,
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            memberIds.forEachIndexed { index, id ->
                val selected = id == activeId
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .semantics { contentDescription = "Widget ${index + 1} of ${memberIds.size}" }
                        .clickable(role = Role.Tab) { onSelect(id) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .width(if (selected) 12.dp else 5.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = .62f))
                    )
                }
            }
        }
    }
}
