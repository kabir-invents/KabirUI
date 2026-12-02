package com.kabirinvents.kabirlauncher
import org.junit.Assert.*
import org.junit.Test
class WorkspaceGridTest {
 @Test fun setupWeatherFitsBesideBatteryBelowClock(){
  val clock=HomeItem("clock","clock",w=4,h=2)
  val battery=HomeItem("battery","battery",y=2,w=2,h=1)
  val weather=HomeItem("weather","weather",w=2,h=1,settingsJson="weather settings")
  assertEquals(weather.copy(x=2,y=2,w=2),placeSetupWeather(weather,listOf(clock,battery)))
 }
 @Test fun setupWeatherHandlesMissingClockOrBatteryAndCrowdedSpace(){
  val clock=HomeItem("clock","clock",w=4,h=2)
  val battery=HomeItem("battery","battery",y=2,w=2,h=1)
  val weather=HomeItem("weather","weather",w=2,h=1)
  assertEquals(weather.copy(x=0,y=2,w=2,h=1),placeSetupWeather(weather,listOf(clock)))
  assertEquals(weather.copy(x=2,y=2,w=2,h=1),placeSetupWeather(weather,listOf(battery)))
  assertEquals(weather.copy(x=0,y=0,w=2,h=1),placeSetupWeather(weather,emptyList()))
  assertEquals(weather.copy(x=0,y=3,w=2,h=1),placeSetupWeather(weather,listOf(clock,battery.copy(w=4))))
  assertTrue(placeSetupWeather(weather,listOf(clock,battery,HomeItem("app","app",x=2,y=2)))!=null)
 }
 @Test fun collisionsAndBounds(){val a=HomeItem("a","widget",w=2,h=2);assertFalse(WorkspaceGrid.fits(a.copy(x=3),listOf(a),4,6));assertFalse(WorkspaceGrid.fits(HomeItem("b","app",x=1,y=1),listOf(a),4,6));assertTrue(WorkspaceGrid.fits(HomeItem("b","app",x=2),listOf(a),4,6))}
 @Test fun appsFormFolderButWidgetsDoNot(){val a=HomeItem("a","app",key="app.a");val b=HomeItem("b","app",key="app.b",x=1);val next=WorkspaceGrid.move(listOf(a,b),"a",0,1,0,4,6)!!;assertEquals(1,next.size);assertEquals("folder",next.single().kind);assertEquals(listOf("app.b","app.a"),next.single().children);assertEquals(1,next.single().x);val shifted=WorkspaceGrid.move(listOf(a,b.copy(kind="widget")),"a",0,1,0,4,6)!!;assertEquals(2,shifted.size);assertTrue(shifted.none{it.kind=="folder"})}
 @Test fun resizingGridPreservesEveryItemWithoutOverlap(){val items=(0..23).map{HomeItem("$it","app",x=it%6,y=it/6)};val next=WorkspaceGrid.reflow(items,4,4)!!;assertEquals(24,next.size);next.forEach{assertTrue(WorkspaceGrid.fits(it,next,4,4))};assertTrue(next.any{it.page>0})}
 @Test fun everyCornerKeepsOppositeCornerAnchored(){
  val item=HomeItem("w","clock",x=1,y=1,w=2,h=2)
  for(left in listOf(false,true))for(top in listOf(false,true)){
   val next=WorkspaceGrid.resizeCorner(item,if(left)-1 else 1,if(top)-1 else 1,left,top,6,7)
   assertEquals(3,next.w);assertEquals(3,next.h)
   assertEquals(if(left)0 else 1,next.x);assertEquals(if(top)0 else 1,next.y)
   assertTrue(WorkspaceGrid.fits(next,listOf(item),6,7))
  }
 }
 @Test fun resizeClampsToGridAndMinimumSize(){
  val item=HomeItem("w","widget",x=1,y=1,w=3,h=3)
  val small=WorkspaceGrid.resizeCorner(item,100,100,true,true,6,7,2,2)
  assertEquals(2,small.w);assertEquals(2,small.h);assertEquals(4,small.x+small.w);assertEquals(4,small.y+small.h)
  val large=WorkspaceGrid.resizeCorner(item,100,100,false,false,6,7)
  assertEquals(6,large.x+large.w);assertEquals(7,large.y+large.h)
 }
 @Test fun cornerResizeCannotOverlapNeighbor(){
  val item=HomeItem("w","clock",w=2,h=2)
  val neighbor=HomeItem("a","app",x=2,y=1)
  val next=WorkspaceGrid.resizeCorner(item,1,0,false,false,4,6)
  assertFalse(WorkspaceGrid.fits(next,listOf(item,neighbor),4,6))
 }
 @Test fun resizeHonorsProviderMaximum(){
  val item=HomeItem("w","widget",x=1,y=1,w=2,h=2)
  val next=WorkspaceGrid.resizeCorner(item,100,100,false,false,6,7,maxW=3,maxH=4)
  assertEquals(3,next.w);assertEquals(4,next.h)
 }
 @Test fun freePlacementMovesWithoutSnappingAndRejectsOccupiedSpace(){
  val app=HomeItem("a","app",freeX=.07f,freeY=.12f)
  val other=HomeItem("b","widget",w=2,h=2,freeX=.5f,freeY=.5f)
  val moved=FreeWorkspace.move(listOf(app,other),"a",0,.21f,.33f,4,6)!!
  assertEquals(.21f,moved.first{it.id=="a"}.freeX,.0001f)
  assertEquals(.33f,moved.first{it.id=="a"}.freeY,.0001f)
  assertNull(FreeWorkspace.move(moved,"a",0,.5f,.5f,4,6))
 }
 @Test fun freePlacementCanBeRestoredToAnUncollidedGrid(){
  val gridItems=listOf(HomeItem("a","app",x=0,y=0),HomeItem("b","app",x=2,y=0),HomeItem("c","widget",x=0,y=2,w=2,h=2))
  val free=FreeWorkspace.enable(gridItems,4,6).mapIndexed{index,item->item.copy(freeX=listOf(.16f,.63f,.31f)[index],freeY=listOf(.12f,.54f,.4f)[index])}
  val snapped=FreeWorkspace.snapToGrid(free,4,6)!!
  assertEquals(gridItems.size,snapped.size)
  snapped.forEach{assertTrue(WorkspaceGrid.fits(it,snapped,4,6));assertEquals(-1f,it.freeX)}
 }
 @Test fun gridRestoreGivesLargeWidgetsSpaceBeforeSmallIcons(){
  val items=listOf(
   HomeItem("a","app",freeX=0f,freeY=0f),
   HomeItem("b","app",freeX=.25f,freeY=0f),
   HomeItem("c","app",freeX=.5f,freeY=0f),
   HomeItem("widget","widget",w=2,h=2,freeX=0f,freeY=0f)
  )
  val snapped=FreeWorkspace.snapToGrid(items,4,2)!!
  assertEquals(0,snapped.single{it.id=="widget"}.page)
  assertEquals(2,snapped.single{it.id=="widget"}.w)
  assertEquals(2,snapped.single{it.id=="widget"}.h)
  snapped.forEach{assertTrue(WorkspaceGrid.fits(it,snapped,4,2))}
 }
 @Test fun freePlacementAddsItemsAtTheNearestAvailablePosition(){
  val existing=HomeItem("a","app",freeX=0f,freeY=0f)
  val added=FreeWorkspace.place(HomeItem("b","app"),listOf(existing),4,6,0)!!
  assertTrue(FreeWorkspace.fits(added,listOf(existing),4,6))
 }
 @Test fun freePlacementKeepsAppDropFolderBehavior(){
  val dragged=HomeItem("a","app",key="app.a",freeX=0f,freeY=0f)
  val target=HomeItem("b","app",key="app.b",freeX=.3f,freeY=.3f)
  val moved=FreeWorkspace.move(listOf(dragged,target),"a",0,.2f,.2f,4,6)!!
  assertEquals(1,moved.size)
  assertEquals("folder",moved.single().kind)
  assertEquals(listOf("app.b","app.a"),moved.single().children)
 }
}
