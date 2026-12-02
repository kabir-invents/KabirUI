package com.kabirinvents.kabirlauncher

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/** Density-independent workspace coordinates, shared by the UI and persistence. */
@Immutable
data class HomeItem(val id:String,val kind:String,val key:String="",val widgetId:Int=-1,
    val page:Int=0,val x:Int=0,val y:Int=0,val w:Int=1,val h:Int=1,
    val title:String="",val children:List<String> = emptyList(),val style:Int=0,val settingsJson:String="",
    val freeX:Float=-1f,val freeY:Float=-1f,val positionLocked:Boolean=false,
    val stackId:String="",val stackActive:Boolean=false)

/** Locked items keep their position, size and identity through workspace operations. */
internal fun preservesLockedItems(before:List<HomeItem>,after:List<HomeItem>):Boolean {
    val afterById=after.associateBy { it.id }
    return before.asSequence().filter { it.positionLocked }.all { old ->
        val next=afterById[old.id] ?: return@all false
        next.page==old.page && next.x==old.x && next.y==old.y && next.w==old.w && next.h==old.h &&
            next.freeX==old.freeX && next.freeY==old.freeY && next.kind==old.kind && next.key==old.key &&
            next.children==old.children && next.stackId==old.stackId
    }
}

/** Normalized, grid-independent top-left positions for optional free placement. */
internal object FreeWorkspace {
    private const val EPSILON = 0.00001f

    fun x(item:HomeItem,cols:Int):Float {
        val width=(item.w.coerceAtLeast(1).coerceAtMost(cols).toFloat()/cols).coerceIn(0f,1f)
        val stored=if(item.freeX.isFinite()&&item.freeX>=0f)item.freeX else item.x.toFloat()/cols
        return stored.coerceIn(0f,1f-width)
    }
    fun y(item:HomeItem,rows:Int):Float {
        val height=(item.h.coerceAtLeast(1).coerceAtMost(rows).toFloat()/rows).coerceIn(0f,1f)
        val stored=if(item.freeY.isFinite()&&item.freeY>=0f)item.freeY else item.y.toFloat()/rows
        return stored.coerceIn(0f,1f-height)
    }
    private fun width(item:HomeItem,cols:Int)=(item.w.coerceAtLeast(1).coerceAtMost(cols).toFloat()/cols).coerceIn(0f,1f)
    private fun height(item:HomeItem,rows:Int)=(item.h.coerceAtLeast(1).coerceAtMost(rows).toFloat()/rows).coerceIn(0f,1f)

    fun enable(items:List<HomeItem>,cols:Int,rows:Int)=items.map { item ->
        item.copy(freeX=(item.x.toFloat()/cols).coerceIn(0f,1f-width(item,cols)),freeY=(item.y.toFloat()/rows).coerceIn(0f,1f-height(item,rows)))
    }

    fun fits(item:HomeItem,others:List<HomeItem>,cols:Int,rows:Int):Boolean {
        if(item.page !in 0..7 || item.w !in 1..cols || item.h !in 1..rows)return false
        val ix=x(item,cols);val iy=y(item,rows);val ir=ix+width(item,cols);val ib=iy+height(item,rows)
        return others.none { other ->
            if(other.id==item.id||other.page!=item.page)false else {
                val ox=x(other,cols);val oy=y(other,rows)
                ix<ox+width(other,cols)-EPSILON && ir>ox+EPSILON && iy<oy+height(other,rows)-EPSILON && ib>oy+EPSILON
            }
        }
    }

    fun place(item:HomeItem,items:List<HomeItem>,cols:Int,rows:Int,startPage:Int):HomeItem? {
        if(cols<1||rows<1)return null
        val sized=item.copy(w=item.w.coerceIn(1,cols),h=item.h.coerceIn(1,rows))
        val preferredX=(sized.x.toFloat()/cols).coerceIn(0f,1f-width(sized,cols))
        val preferredY=(sized.y.toFloat()/rows).coerceIn(0f,1f-height(sized,rows))
        val pages=(startPage.coerceIn(0,7)..7).toList()+(0 until startPage.coerceIn(0,7)).toList()
        for(page in pages) {
            val samePage=items.filter{it.page==page}
            val xs=buildSet {
                add(preferredX);add(0f);add(1f-width(sized,cols))
                samePage.forEach { other ->
                    val left=x(other,cols);add((left-width(sized,cols)).coerceIn(0f,1f-width(sized,cols)))
                    add((left+width(other,cols)).coerceIn(0f,1f-width(sized,cols)))
                }
            }
            val ys=buildSet {
                add(preferredY);add(0f);add(1f-height(sized,rows))
                samePage.forEach { other ->
                    val top=y(other,rows);add((top-height(sized,rows)).coerceIn(0f,1f-height(sized,rows)))
                    add((top+height(other,rows)).coerceIn(0f,1f-height(sized,rows)))
                }
            }
            val candidates=xs.flatMap { px -> ys.map { py -> px to py } }
                .sortedBy { (px,py) -> kotlin.math.abs(px-preferredX)+kotlin.math.abs(py-preferredY) }
            for((px,py) in candidates) {
                val candidate=sized.copy(page=page,freeX=px,freeY=py)
                if(fits(candidate,samePage,cols,rows))return candidate
            }
        }
        return null
    }

    fun move(items:List<HomeItem>,id:String,page:Int,freeX:Float,freeY:Float,cols:Int,rows:Int):List<HomeItem>? {
        val old=items.find{it.id==id}?:return null
        if(old.positionLocked)return null
        if(page !in 0..7)return null
        val target=old.copy(page=page,freeX=freeX.coerceIn(0f,1f-width(old,cols)),freeY=freeY.coerceIn(0f,1f-height(old,rows)))
        if(fits(target,items,cols,rows))return items.map{if(it.id==id)target else it}.takeIf{preservesLockedItems(items,it)}
        val hit=items.filter{it.id!=id&&it.page==page}.filter { other ->
            val tx=x(target,cols);val ty=y(target,rows);val ox=x(other,cols);val oy=y(other,rows)
            tx<ox+width(other,cols)-EPSILON && tx+width(target,cols)>ox+EPSILON && ty<oy+height(other,rows)-EPSILON && ty+height(target,rows)>oy+EPSILON
        }
        if(old.kind=="app"&&hit.size==1&&hit[0].kind in listOf("app","folder")) {
            val other=hit.single()
            if(other.positionLocked)return null
            val children=(if(other.kind=="folder")other.children else listOf(other.key))+old.key
            if(children.distinct().size>36)return null
            val folder=other.copy(kind="folder",key="",title=other.title.ifBlank{"Folder"},children=children.distinct(),page=page,freeX=target.freeX,freeY=target.freeY)
            return items.filter{it.id!=old.id}.map{if(it.id==other.id)folder else it}.takeIf{preservesLockedItems(items,it)}
        }
        return null
    }

    /** Return items to the nearest available grid cells when free placement is turned off. */
    fun snapToGrid(items:List<HomeItem>,cols:Int,rows:Int):List<HomeItem>? {
        val placed=mutableListOf<HomeItem>()
        for(old in items.filter{it.positionLocked}) {
            if(old.w !in 1..cols || old.h !in 1..rows)return null
            val width=old.w;val height=old.h
            val desiredX=(x(old,cols)*cols).roundToInt().coerceIn(0,cols-width)
            val desiredY=(y(old,rows)*rows).roundToInt().coerceIn(0,rows-height)
            val snapped=old.copy(x=desiredX,y=desiredY,w=width,h=height,freeX=-1f,freeY=-1f)
            if(kotlin.math.abs(x(old,cols)-desiredX.toFloat()/cols)>EPSILON ||
                kotlin.math.abs(y(old,rows)-desiredY.toFloat()/rows)>EPSILON ||
                !WorkspaceGrid.fits(snapped,placed,cols,rows))return null
            placed.add(snapped)
        }
        val priority=items.withIndex().sortedWith(compareByDescending<IndexedValue<HomeItem>>{it.value.w*it.value.h}.thenBy{it.index})
        for((_,old) in priority) {
            if(old.positionLocked)continue
            val width=old.w.coerceIn(1,cols);val height=old.h.coerceIn(1,rows)
            val desiredX=(x(old,cols)*cols).roundToInt().coerceIn(0,cols-width)
            val desiredY=(y(old,rows)*rows).roundToInt().coerceIn(0,rows-height)
            val pages=(old.page.coerceIn(0,7)..7).toList()+(0 until old.page.coerceIn(0,7)).toList()
            var found:HomeItem?=null
            for(page in pages) {
                val positions=(0..rows-height).flatMap{gy->(0..cols-width).map{gx->gx to gy}}
                    .sortedBy{(gx,gy)->kotlin.math.abs(gx-desiredX)+kotlin.math.abs(gy-desiredY)}
                found=positions.asSequence().map{(gx,gy)->old.copy(page=page,x=gx,y=gy,w=width,h=height,freeX=-1f,freeY=-1f)}
                    .firstOrNull{WorkspaceGrid.fits(it,placed,cols,rows)}
                if(found!=null)break
            }
            placed.add(found?:return null)
        }
        return placed
    }
}

object WorkspaceGrid {
    fun overlaps(a:HomeItem,b:HomeItem)=a.page==b.page && a.x<b.x+b.w && a.x+a.w>b.x && a.y<b.y+b.h && a.y+a.h>b.y
    fun fits(item:HomeItem,items:List<HomeItem>,cols:Int,rows:Int)=item.page in 0..7 && item.w>0 && item.h>0 && item.x>=0 && item.y>=0 && item.x+item.w<=cols && item.y+item.h<=rows && items.none{it.id!=item.id && overlaps(item,it)}
    fun vacant(item:HomeItem,items:List<HomeItem>,cols:Int,rows:Int,startPage:Int):HomeItem? {
        val sized=item.copy(w=item.w.coerceIn(1,cols),h=item.h.coerceIn(1,rows))
        for(page in (startPage..7).toList()+(0 until startPage).toList()) for(y in 0..rows-sized.h) for(x in 0..cols-sized.w) {
            val candidate=sized.copy(page=page,x=x,y=y);if(fits(candidate,items,cols,rows))return candidate
        };return null
    }
    fun move(items:List<HomeItem>,id:String,page:Int,x:Int,y:Int,cols:Int,rows:Int):List<HomeItem>? {
        val old=items.find{it.id==id}?:return null
        if(old.positionLocked)return null
        val target=old.copy(page=page,x=x.coerceIn(0,(cols-old.w).coerceAtLeast(0)),y=y.coerceIn(0,(rows-old.h).coerceAtLeast(0)))
        if(fits(target,items,cols,rows))return items.map{if(it.id==id)target else it}.takeIf{preservesLockedItems(items,it)}
        val hit=items.filter{it.id!=id && overlaps(target,it)}
        if(old.kind=="app" && hit.size==1 && hit[0].kind in listOf("app","folder")) {
            val other=hit[0]
            if(other.positionLocked)return null
            val children=(if(other.kind=="folder")other.children else listOf(other.key)) + old.key
            if(children.distinct().size>36)return null
            val folder=other.copy(kind="folder",key="",title=other.title.ifBlank{"Folder"},children=children.distinct(),w=1,h=1)
            return items.filter{it.id!=old.id}.map{if(it.id==other.id)folder else it}.takeIf{preservesLockedItems(items,it)}
        }
        // Shift non-locked overlapping items to nearby vacant cells on the same page so space opens up live.
        if (hit.isNotEmpty() && hit.none { it.positionLocked }) {
            val working = items.map { if (it.id == id) target else it }.toMutableList()
            val fixedIds = hashSetOf(id)
            var shiftedAll = true
            for (mover in hit) {
                val others = working.filter { it.id != mover.id }
                val candidates = (0..rows - mover.h).flatMap { cy ->
                    (0..cols - mover.w).map { cx -> cx to cy }
                }.sortedBy { (cx, cy) -> kotlin.math.abs(cx - mover.x) + kotlin.math.abs(cy - mover.y) }
                val spot = candidates.firstNotNullOfOrNull { (cx, cy) ->
                    val candidate = mover.copy(page = page, x = cx, y = cy)
                    if (fits(candidate, others, cols, rows) && others.none { it.id in fixedIds && overlaps(candidate, it) }) candidate else null
                }
                if (spot == null) {
                    shiftedAll = false
                    break
                }
                val idx = working.indexOfFirst { it.id == mover.id }
                if (idx >= 0) working[idx] = spot
                fixedIds.add(mover.id)
            }
            if (shiftedAll) return working.takeIf { preservesLockedItems(items, it) }
        }
        return null
    }
    /** Move the dragged edges while keeping the opposite corner anchored. */
    fun resizeCorner(item:HomeItem, dx:Int, dy:Int, left:Boolean, top:Boolean,
                     cols:Int, rows:Int, minW:Int=1, minH:Int=1, maxW:Int=cols, maxH:Int=rows):HomeItem {
        if(item.positionLocked)return item
        val right=item.x+item.w; val bottom=item.y+item.h
        val minimumW=minW.coerceIn(1,item.w.coerceAtLeast(1))
        val minimumH=minH.coerceIn(1,item.h.coerceAtLeast(1))
        val maximumW=maxW.coerceAtLeast(item.w); val maximumH=maxH.coerceAtLeast(item.h)
        val x=if(left)(item.x+dx).coerceIn((right-maximumW).coerceAtLeast(0),right-minimumW) else item.x
        val y=if(top)(item.y+dy).coerceIn((bottom-maximumH).coerceAtLeast(0),bottom-minimumH) else item.y
        val r=if(left)right else (right+dx).coerceIn(x+minimumW,minOf(cols,x+maximumW))
        val b=if(top)bottom else (bottom+dy).coerceIn(y+minimumH,minOf(rows,y+maximumH))
        return item.copy(x=x,y=y,w=r-x,h=b-y)
    }
    fun reflow(items:List<HomeItem>,cols:Int,rows:Int):List<HomeItem>? {
        if(cols<1||rows<1)return null
        val placed=items.filter{it.positionLocked}.toMutableList()
        for(locked in placed) {
            if(locked.w !in 1..cols || locked.h !in 1..rows ||
                !fits(locked,placed.filterNot{it.id==locked.id},cols,rows))return null
        }
        for(old in items.filterNot{it.positionLocked}.sortedByDescending{it.w*it.h}) {
            val sized=old.copy(w=old.w.coerceAtMost(cols),h=old.h.coerceAtMost(rows))
            val next=if(fits(sized,placed,cols,rows))sized else vacant(sized,placed,cols,rows,old.page)?:return null
            placed.add(next)
        };return placed.takeIf{preservesLockedItems(items,it)}
    }
}

internal fun placeSetupWeather(weather: HomeItem, items: List<HomeItem>, cols: Int = 4, rows: Int = 6): HomeItem? {
    val desired = weather.copy(
        w = weather.w.coerceIn(1, cols),
        h = weather.h.coerceIn(1, rows)
    )
    val clock = items.firstOrNull { it.kind == "clock" }
    val battery = items.firstOrNull { it.kind == "battery" }
    val candidates = buildList {
        if (clock != null && battery != null && battery.page == clock.page) {
            if (battery.y == clock.y + clock.h) {
                add(desired.copy(page = battery.page, x = battery.x + battery.w, y = battery.y))
                if (desired.h != battery.h) {
                    add(desired.copy(page = battery.page, x = battery.x + battery.w, y = battery.y, h = battery.h.coerceIn(1, rows)))
                }
            } else {
                add(desired.copy(page = battery.page, x = battery.x, y = battery.y + battery.h))
            }
        }
        if (battery != null) {
            add(desired.copy(page = battery.page, x = battery.x + battery.w, y = battery.y))
            add(desired.copy(page = battery.page, x = battery.x - desired.w, y = battery.y))
            add(desired.copy(page = battery.page, x = battery.x, y = battery.y + battery.h))
        }
        if (clock != null) {
            add(desired.copy(page = clock.page, x = clock.x, y = clock.y + clock.h))
            add(desired.copy(page = clock.page, x = clock.x + clock.w, y = clock.y))
        }
    }
    return candidates.firstOrNull { WorkspaceGrid.fits(it, items, cols, rows) }
        ?: WorkspaceGrid.vacant(desired, items, cols, rows, 0)
        ?: WorkspaceGrid.vacant(desired.copy(w = minOf(desired.w, 2), h = 1), items, cols, rows, 0)
        ?: WorkspaceGrid.vacant(desired.copy(w = 1, h = 1), items, cols, rows, 0)
}
