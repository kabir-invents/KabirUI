package com.kabirinvents.kabirlauncher
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class) class LauncherInstrumentedTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Before fun ready(){
  // The home backdrop intentionally animates forever. Disable only app motion in
  // instrumentation so Compose idling can observe input and finite transitions.
  androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync{
   compose.activity.systemMotionDisabled=true
   compose.activity.power=0
   // This VM is a fresh install. Accept the legal screen in test state so UI
   // tests exercise the launcher; the real first-run consent flow is tested separately.
   compose.activity.legalConsentAccepted=true
   compose.activity.getSharedPreferences("launcher",0).edit().putString("legal_consent_revision", LEGAL_CONSENT_REVISION).putBoolean("default_launcher_pending",false).apply()
   compose.activity.defaultLauncherGatePending=false
   KabirUiFeatureModules.ids.forEach(compose.activity::installKabirUiModule)
   compose.activity.completeOnboarding()
   compose.activity.initialize();compose.activity.dismissWhatsNewBanner()
  }
  compose.waitUntil(20000){compose.activity.apps.isNotEmpty()}
  compose.runOnIdle {
   val a=compose.activity
   a.legalConsentAccepted=true
   a.defaultLauncherGatePending=false
   a.items.filter{it.kind=="widget"}.forEach{a.widgetHost.deleteAppWidgetId(it.widgetId)}
   a.items.clear();a.dock.clear()
   a.items.add(HomeItem("test-clock","clock",x=0,y=0,w=4,h=2))
   a.apps.take(8).forEachIndexed{i,app->a.items.add(HomeItem("test-app-$i","app",key=app.key,x=i%4,y=4+i/4))}
   a.dock.addAll(a.apps.take(4).map{it.key})
   a.onboarded=true;a.save()
  }
 }
 @Test fun guidedWeatherRespectsSelectionSpaceAndCachedCity() {
  val a=compose.activity
  val place=WeatherPlace("Oslo",59.91,10.75)
  val cache=a.getSharedPreferences("weather_cache",0)
  val key="${place.latitude},${place.longitude}"
  val old=cache.getString(key,null)
  try {
   cache.edit().putString(key,org.json.JSONObject().put("temperature",7.0).put("code",2)
    .put("updated",System.currentTimeMillis()).toString()).commit()
   Assert.assertEquals(7.0,requireNotNull(WeatherService.current(a,place)).celsius,0.01)
   // Use the same planner as guided setup and its preview without changing
   // the activity's persisted grid or layout used by the gesture tests.
   fun plan(enabled:Boolean,clockHeight:Int=2,city:WeatherPlace?=null)=
    HomeModePresets.buildWorkspace(
     slots=emptyList(),columns=4,rows=4,dockSlots=4,clockStyle=0,batteryStyle=null,
     searchBar=false,quickApps=false,clockWidth=4,clockHeight=clockHeight,
     batteryWidth=2,batteryHeight=1,showWeather=enabled,weatherWidth=2,weatherHeight=1,
     weatherSource="manual",weatherPlace=city
    ).items
   val fallback=WeatherWidgetSettings(place=null,source="manual")
   fun weather(items:List<HomeItem>)=items.single { it.kind=="weather" }
   val default=weather(plan(true))
   Assert.assertEquals(0,default.page)
   Assert.assertNull(WeatherWidgetSettings.fromJson(default.settingsJson,fallback).place)
   Assert.assertFalse(plan(false).any { it.kind=="weather" })
   Assert.assertFalse(plan(true,clockHeight=4).any { it.kind=="weather" })
   Assert.assertEquals(place,WeatherWidgetSettings.fromJson(weather(plan(true,city=place)).settingsJson,fallback).place)
  } finally { cache.edit().putString(key,old).commit() }
 }
 @Test fun setupDoesNotAddGoogleWidgetWithoutASelection(){
  val a=compose.activity
  val shell=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
  shell.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
  val originalItems=compose.runOnIdle { a.items.toList() }
  val originalDock=compose.runOnIdle { a.dock.toList() }
  val pages=a.homePageCount
  try {
   compose.runOnIdle {
    a.onboarded=false
    a.applyGuidedHome(a.apps.take(4).map { it.key },0,0,false,false,
     gridColumns=a.columns,gridRows=a.rows,gridDockSlots=a.dockSlots)
    a.setupCelebrationWidgets=emptyList()
    a.setupCelebration=true
    a.setContent { FocusedTheme(a){ SetupCelebration(a) } }
   }
   val before=compose.runOnIdle { a.items.toList() }
   Assert.assertFalse(before.any{it.kind=="widget" || it.kind=="search_bar"})
   compose.onNodeWithTag("all_set_continue").performClick()
   compose.waitUntil(10_000){!a.setupCelebration}
   compose.runOnIdle { Assert.assertEquals(before,a.items.toList()) }
  } finally {
   shell.dropShellPermissionIdentity()
   compose.runOnIdle {
    a.items.clear();a.items.addAll(originalItems)
    a.dock.clear();a.dock.addAll(originalDock)
    a.onboarded=true;a.setupCelebration=false;a.homePageCount=pages
    a.dismissDefaultLauncherPrompt();a.save()
   }
  }
 }

 @Test fun clockDefaultsUpdateExistingClocksWithoutReplacingCustomFields(){
  val a=compose.activity
  compose.runOnIdle {
   val previous=a.clockConfig
   val itemsBefore=a.items.toList()
   try {
    val standard=ClockConfig()
    a.clockConfig=standard
    a.items.clear()
    a.items.add(HomeItem("default-clock","clock",settingsJson=ClockWidgetSettings(standard).toJson().toString()))
    a.items.add(HomeItem("custom-clock","clock",settingsJson=ClockWidgetSettings(standard.copy(alignment=2,showSeconds=true)).toJson().toString()))
    a.updateClock(standard.copy(alignment=0,showDate=false))
    val first=a.clockWidgetSettings(a.items[0]).config
    val second=a.clockWidgetSettings(a.items[1]).config
    Assert.assertEquals(0,first.alignment)
    Assert.assertFalse(first.showDate)
    Assert.assertEquals(2,second.alignment)
    Assert.assertTrue(second.showSeconds)
    Assert.assertFalse(second.showDate)
   } finally {
    a.clockConfig=previous
    a.items.clear();a.items.addAll(itemsBefore);a.save()
   }
  }
 }

 @Test fun defaultGoogleSearchDoesNotDisplaceAFilledHome(){
  val a=compose.activity
  compose.runOnIdle {
   a.items.clear()
   a.items.addAll((0 until a.rows).map{y->HomeItem("existing-$y","app",x=0,y=y)})
   val original=a.items.toList()
   a.queueSetupWidgets(emptyList(),addDefaultGoogleSearch=true)
   Assert.assertEquals(original,a.items.toList())
  }
 }

 @Test fun defaultGoogleSearchBindsWhenAvailableAndKeepsExistingItems(){
  val a=compose.activity
  val manager=android.appwidget.AppWidgetManager.getInstance(a)
  val provider=a.providers().firstOrNull{
   GoogleSearchWidget.matches(it.provider.packageName,it.provider.className,it.label.orEmpty())
  }
  Assume.assumeNotNull(provider)
  val info=requireNotNull(provider)
  Assume.assumeTrue("Google widget requires interactive provider configuration",info.configure==null)
  // Exercise the real host and provider in CI, without depending on OEM consent dialog copy.
  val probe=bindWidgetForTest(info)
  a.widgetHost.deleteAppWidgetId(probe)
  val automation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
  automation.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
  try{
   compose.runOnIdle {
    a.items.clear()
    val original=HomeItem("keep-clock","clock",w=a.columns,h=2)
    a.items.add(original)
    a.queueSetupWidgets(emptyList(),addDefaultGoogleSearch=true)
    val widget=a.items.single{it.kind=="widget"}
    Assert.assertEquals(info.provider,manager.getAppWidgetInfo(widget.widgetId)?.provider)
    Assert.assertEquals(0,widget.page)
    Assert.assertEquals(a.columns,widget.w)
    Assert.assertEquals(a.rows-widget.h,widget.y)
    Assert.assertEquals(original,a.items.single{it.kind=="clock"})
    a.queueSetupWidgets(emptyList(),addDefaultGoogleSearch=true)
    Assert.assertEquals(1,a.items.count{it.kind=="widget"})
   }
  }finally{
   automation.dropShellPermissionIdentity()
   compose.runOnIdle{
    a.items.filter{it.kind=="widget"}.forEach{a.widgetHost.deleteAppWidgetId(it.widgetId)}
    a.items.removeAll{it.kind=="widget"}
    a.save()
   }
  }
 }

 @Test fun defaultLauncherDoLaterDismissesPromptWithoutChangingHomeApp(){
  val a=compose.activity
  val prefs=a.getSharedPreferences("launcher",0)
  val wasDefault=a.isDefaultHome()
  compose.runOnIdle {
   a.defaultLauncherGatePending=true
   prefs.edit().putBoolean("default_launcher_pending",true).apply()
  }
  compose.runOnIdle { a.setupCelebration=true }
  compose.onNodeWithText("Set KabirUI as default").assertIsDisplayed()
  compose.onNodeWithText("All set").assertDoesNotExist()
  compose.onNodeWithTag("home_item_test-clock",useUnmergedTree=true).assertDoesNotExist()
  compose.onNodeWithText("Do later").performScrollTo().assertIsDisplayed().performClick()
  compose.onNodeWithText("Set KabirUI as default").assertDoesNotExist()
  compose.onNodeWithText("All set").assertIsDisplayed()
  compose.onNodeWithTag("all_set_kofi").assertDoesNotExist()
  compose.onNodeWithTag("all_set_continue").performClick()
  compose.onNodeWithTag("home_item_test-clock",useUnmergedTree=true).assertIsDisplayed()
  compose.runOnIdle {
   Assert.assertTrue(a.onboarded)
   Assert.assertFalse(prefs.getBoolean("default_launcher_pending",true))
   Assert.assertEquals(wasDefault,a.isDefaultHome())
  }
 }
 @Test fun returningFromAnAppShowsHomeWithoutReopeningDrawer(){
  val a=compose.activity
  val settings=compose.runOnIdle{a.apps.first{it.key.startsWith("com.android.settings/")}}
  swipeUpToDrawer()
  compose.onNodeWithTag("app_drawer").assertIsDisplayed()
  val search=compose.onNodeWithTag("drawer_search",useUnmergedTree=true)
  search.performClick()
  search.performTextReplacement(settings.label)
  val ui=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
  compose.onNodeWithTag("drawer_app_${settings.key}",useUnmergedTree=true).performTouchInput{click()}
  try{
   val deadline=android.os.SystemClock.uptimeMillis()+10000L
   while(ui.rootInActiveWindow?.packageName?.toString()!="com.android.settings" &&
    android.os.SystemClock.uptimeMillis()<deadline)android.os.SystemClock.sleep(50)
   Assert.assertEquals("com.android.settings",ui.rootInActiveWindow?.packageName?.toString())
  }finally{ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)}
  compose.onNodeWithTag("app_drawer").assertDoesNotExist()
  compose.onNodeWithTag("home_item_test-clock",useUnmergedTree=true).assertIsDisplayed()
 }
 @Test fun homeDockGrowsWithIconSizeAndKeepsItsSlotsSpaced(){
  val dock=compose.onNodeWithTag("home_dock",useUnmergedTree=true)
  fun slot(index:Int)=compose.onNodeWithTag("home_dock_slot_$index",useUnmergedTree=true)
  fun setScale(scale:Float)=compose.runOnIdle {
   val a=compose.activity
   a.iconConfig=a.iconConfig.copy(scale=scale)
  }
  setScale(.8f)
  val small=dock.fetchSemanticsNode().boundsInRoot
  setScale(1.3f)
  val large=dock.fetchSemanticsNode().boundsInRoot
  Assert.assertTrue("The dock should get taller with larger icons", large.height>small.height)
  Assert.assertTrue("The dock should grow upward, keeping its bottom anchor", large.top<small.top)
  compose.runOnIdle {
   val a=compose.activity
   a.dock.clear()
   a.dock.addAll(a.apps.take(5).map{it.key})
  }
  val full=dock.fetchSemanticsNode().boundsInRoot
  val slots=(0..4).map{slot(it).fetchSemanticsNode().boundsInRoot}.sortedBy{it.left}
  Assert.assertTrue("Keep padding on both sides", slots.first().left>full.left && slots.last().right<full.right)
  Assert.assertTrue("Keep gaps between all app slots", slots.zipWithNext().all{(left,right)->left.right<right.left})
  slots.forEach{Assert.assertTrue("Keep vertical padding", it.top>full.top && it.bottom<full.bottom)}
 }
 @Test fun drawerOpensOnAllAppsAndResetsAfterBrowsingACategory(){
  val a=compose.activity
  val previous=compose.runOnIdle { a.drawerConfig }
  val all=compose.onNodeWithTag("drawer_category_all")
  val communication=compose.onNodeWithTag("drawer_category_communication")
  fun reopen(){
   androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
   compose.onNodeWithTag("app_drawer").assertDoesNotExist()
   swipeUpToDrawer()
  }
  try {
   compose.runOnIdle { a.drawerConfigChanged { it.copy(showCategoryButtons=true,viewMode=DrawerViewMode.GRID,sortMode=DrawerSortMode.NAME) } }
   // The startup overlay owns pointer input until its exit transition completes.
   compose.waitUntil(10_000) {
    compose.onAllNodesWithTag("startup_loading_screen",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
   }
   swipeUpToDrawer()
   all.assert(isSelected()) { "Initial drawer page" }
   val apps=compose.runOnIdle { AppDrawerStore.sortApps(a.apps.filter{it.key !in a.hiddenApps && !KabirUiFeatureModules.isVirtualAppKey(it.key)},DrawerSortMode.NAME,a::appLabel) }
   val first=compose.onNodeWithTag("drawer_app_${apps.first().key}",useUnmergedTree=true)
   first.assertIsDisplayed()
   communication.performClick().assert(isSelected()) { "Tap Communication from All Apps" }
   all.performClick().assert(isSelected()) { "Tap All Apps from Communication" }
   communication.performClick().assert(isSelected()) { "Tap Communication a second time" }
   reopen()
   all.assert(isSelected()) { "Reopen drawer after browsing Communication" }
   first.assertIsDisplayed()

   compose.runOnIdle { a.drawerConfigChanged { it.copy(viewMode=DrawerViewMode.LIST) } }
   // The pager can precompose a neighboring category with its own list.
   val center=compose.onNodeWithTag("app_drawer").fetchSemanticsNode().boundsInRoot.center
   val visibleList=hasTestTag("drawer_list") and SemanticsMatcher("covers drawer center") { it.boundsInRoot.contains(center) }
   val lastApp=hasTestTag("drawer_app_${apps.last().key}")
   compose.onNode(visibleList).performScrollToNode(lastApp)
   compose.onNode(lastApp and hasAnyAncestor(visibleList),useUnmergedTree=true).assertIsDisplayed()
   reopen()
   all.assert(isSelected()) { "Reopen drawer after scrolling the list" }
   compose.onNode(hasTestTag("drawer_app_${apps.first().key}") and hasAnyAncestor(visibleList),useUnmergedTree=true).assertIsDisplayed()
  } finally {
   compose.runOnIdle { a.drawerConfigChanged { previous } }
  }
 }
 @Test fun dismissibleSupportBannerDoesNotMoveHomeItems(){
  val a=compose.activity
  val originalDismissed=compose.runOnIdle { a.kofiCardDismissed }
  val originalDue=compose.runOnIdle { a.kofiReminderDue }
  val originalUpdateDismissed=compose.runOnIdle { a.updateBannerDismissed }
  val prefs=a.getSharedPreferences("launcher",0)
  val originalPreference=prefs.getBoolean("kofi_home_card_dismissed",false)
  val hadPreference=prefs.contains("kofi_home_card_dismissed")
  try {
   fun bounds(tag:String)=compose.onNodeWithTag(tag,useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
   compose.runOnIdle { a.kofiCardDismissed=true; a.updateBannerDismissed=true }
   val homeBounds=listOf("home_item_test-clock","home_item_test-app-0","home_dock").associateWith(::bounds)
   compose.runOnIdle { a.kofiCardDismissed=false; a.kofiReminderDue=false }
   compose.onNodeWithTag("kofi_home_card",useUnmergedTree=true).assertDoesNotExist()
   compose.runOnIdle { a.kofiReminderDue=true }
   compose.onNodeWithTag("kofi_home_card",useUnmergedTree=true).assertIsDisplayed()
   homeBounds.forEach { (tag,before) -> Assert.assertEquals("$tag must not move when the notice appears",before,bounds(tag)) }
   compose.onNodeWithTag("kofi_home_dismiss",useUnmergedTree=true).performClick()
   compose.onNodeWithTag("kofi_home_card",useUnmergedTree=true).assertDoesNotExist()
   Assert.assertTrue(prefs.getBoolean("kofi_home_card_dismissed",false))
   homeBounds.forEach { (tag,before) -> Assert.assertEquals("$tag must not move when the notice is dismissed",before,bounds(tag)) }
  } finally {
   compose.runOnIdle {
    a.kofiCardDismissed=originalDismissed
    a.kofiReminderDue=originalDue
    a.updateBannerDismissed=originalUpdateDismissed
    val editor=prefs.edit()
    if(hadPreference)editor.putBoolean("kofi_home_card_dismissed",originalPreference) else editor.remove("kofi_home_card_dismissed")
    editor.apply()
   }
  }
 }
 @Test fun categoryTabsHaveTouchTargetsAndHideDuringGlobalSearch(){
  compose.runOnIdle { compose.activity.drawerConfigChanged { it.copy(showCategoryButtons=true,viewMode=DrawerViewMode.GRID) } }
  swipeUpToDrawer()
  val all=compose.onNodeWithTag("drawer_category_all",useUnmergedTree=true)
  val communication=compose.onNodeWithTag("drawer_category_communication",useUnmergedTree=true)
  all.assertIsSelected()
  all.assertContentDescriptionEquals(compose.activity.getString(R.string.all_apps_2))
  communication.assertContentDescriptionEquals(compose.activity.getString(R.string.communication).replaceFirstChar{it.titlecase()})
  val minTarget=48 * compose.activity.resources.displayMetrics.density
  for(tab in listOf(all,communication)){
   val bounds=tab.fetchSemanticsNode().boundsInRoot
   Assert.assertTrue(bounds.height >= minTarget-1)
   Assert.assertTrue(bounds.width >= minTarget-1)
  }
  val search=compose.onNodeWithTag("drawer_search",useUnmergedTree=true)
  val strip=compose.onNodeWithTag("drawer_category_strip",useUnmergedTree=true)
  val drawer=compose.onNodeWithTag("app_drawer",useUnmergedTree=true)
  val density=compose.activity.resources.displayMetrics.density
  val searchBounds=search.fetchSemanticsNode().boundsInRoot
  Assert.assertTrue("Search has its own row beneath the categories",searchBounds.top-strip.fetchSemanticsNode().boundsInRoot.bottom >= 8f*density-1f)
  val drawerWidth=drawer.fetchSemanticsNode().boundsInRoot.width
  Assert.assertTrue("Idle app search is a compact pill",searchBounds.width < drawerWidth*.8f)
  search.performClick().assertIsFocused()
  Assert.assertTrue("Focused app search fills the drawer within margins",search.fetchSemanticsNode().boundsInRoot.width >= drawerWidth-32f*density-1f)
  search.performTextReplacement("Calendar")
  all.assertDoesNotExist()
  compose.onNodeWithTag("drawer_search_everything").assertIsDisplayed()
  search.performTextReplacement("")
  all.assertIsSelected()
 }
 private fun swipeUpToDrawer(release:Boolean=true){
  val root=compose.onRoot()
  root.performTouchInput{
   down(androidx.compose.ui.geometry.Offset(width*.5f,height*.82f))
   moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.18f));advanceEventTime(80)
   moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.18f));advanceEventTime(80)
   if(release)up()
  }
  compose.waitForIdle()
 }
 private fun scrollToKabirApp(key: String) {
  val query = if (key == KabirUiFeatureModules.WALLPAPER_MARKET_ID) "Wallpaper" else "Settings"
  compose.onNodeWithTag("drawer_search", useUnmergedTree = true).performTextReplacement(query)
  compose.waitForIdle()
  compose.waitUntil(5000) {
   compose.onAllNodesWithTag("drawer_app_${KabirUiFeatureModules.appKey(key)}", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
  }
 }
 private fun bindWidgetForTest(provider:android.appwidget.AppWidgetProviderInfo):Int{
  Assume.assumeTrue("Shell permission adoption for native widget binding requires Android 10+",android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.Q)
  val activity=compose.activity
  val manager=android.appwidget.AppWidgetManager.getInstance(activity)
  val id=activity.widgetHost.allocateAppWidgetId()
  var allowed=manager.bindAppWidgetIdIfAllowed(id,provider.provider)
  if(!allowed){
   val automation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
   try{
    automation.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
    try{allowed=manager.bindAppWidgetIdIfAllowed(id,provider.provider)}finally{automation.dropShellPermissionIdentity()}
   }catch(_:SecurityException){allowed=false}
  }
  if(!allowed){activity.widgetHost.deleteAppWidgetId(id);Assume.assumeTrue("Emulator requires the Android widget bind consent UI",allowed)}
  return id
 }
 private fun placeBoundWidget(id:Int){
  compose.runOnIdle{
   val a=compose.activity
   val candidate=HomeItem("widget$id","widget",widgetId=id,w=2,h=2)
   val slot=WorkspaceGrid.vacant(candidate,a.items,a.columns,a.rows,0)
   Assert.assertNotNull("There must be room for the test widget",slot)
   a.items.add(slot!!);a.save()
  }
 }
 private fun openQuickSearch(){
  compose.onRoot().performTouchInput{swipe(androidx.compose.ui.geometry.Offset(width*.1f,height*.4f),androidx.compose.ui.geometry.Offset(width*.1f,height*.7f),300)}
  compose.waitForIdle()
  val input=compose.onNodeWithTag("search_input")
  input.assertIsFocused()
 }
 private fun dismissFrom(tag:String){
  val height=compose.onRoot().fetchSemanticsNode().boundsInRoot.height
  compose.onNodeWithTag(tag).performTouchInput{
   down(center);moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.35f));advanceEventTime(50)
   moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.35f));advanceEventTime(50);up()
  }
  compose.waitForIdle();compose.onNodeWithTag("quick_search").assertDoesNotExist()
 }
 @Test fun quickSearchPhoneWithKeyboard(){
  val a=compose.activity
  val automation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
  fun shell(command:String)=android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).bufferedReader().use{it.readText().trim()}
  val keyboardPref=shell("settings get secure show_ime_with_hard_keyboard")
  val original=listOf(a.searchAppsEnabled,a.searchWebEnabled,a.searchPlayStoreEnabled,a.webFirst,a.smartSuggestions)
  val originalItems=compose.runOnIdle{a.items.toList()}
  fun capture(state:String, withIme:Boolean=true){
   compose.onNodeWithTag("home_quick_search",useUnmergedTree=true).assertDoesNotExist()
   if(withIme) compose.onNodeWithTag("search_input").assertIsFocused()
   compose.waitUntil(10000){compose.runOnIdle{
    androidx.core.view.ViewCompat.getRootWindowInsets(a.window.decorView)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())==withIme
   }}
   compose.waitForIdle()
   // UiAutomation captures the display, which can lag the Compose semantics after input.
   android.os.SystemClock.sleep(250)
   val bitmap=checkNotNull(automation.takeScreenshot())
   try{java.io.File(a.getExternalFilesDir(null),"redesign-qa-phone-search-$state.png").outputStream().use{
    check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
   }}finally{bitmap.recycle()}
  }
  try{
   shell("settings put secure show_ime_with_hard_keyboard 1")
   compose.runOnIdle{
    a.searchAppsEnabled=true;a.searchWebEnabled=true;a.searchPlayStoreEnabled=true;a.webFirst=false;a.smartSuggestions=true
    a.items.clear()
    a.items.add(HomeItem("qa-home-search","search_bar",x=0,y=2,w=a.columns,h=1))
   }
   compose.waitUntil(20000){
    compose.onAllNodesWithTag("startup_loading_screen",useUnmergedTree=true).fetchSemanticsNodes().isEmpty() &&
     compose.onAllNodesWithTag("home_quick_search").fetchSemanticsNodes().isNotEmpty()
   }
   compose.waitUntil(10000){
    automation.dismissPixelLauncherAnr()
    automation.rootInActiveWindow?.packageName?.toString()==a.packageName
   }
   compose.onNodeWithTag("home_quick_search").assertIsDisplayed().performClick()
   compose.waitUntil(10000){compose.onAllNodes(hasTestTag("search_input") and isFocused()).fetchSemanticsNodes().isNotEmpty()}
   val input=compose.onNodeWithTag("search_input")
   capture("01-idle")
   compose.onNodeWithTag("search_show_more").performClick()
   compose.onNodeWithTag("quick_search_all_apps").assertIsDisplayed()
   capture("01-expanded-apps", withIme=false)
   compose.onNodeWithTag("search_show_more").performClick()
   compose.onNodeWithTag("quick_search_all_apps").assertDoesNotExist()
   input.performClick()
   val target=a.apps.firstOrNull{it.label=="Settings" && it.key !in a.hiddenApps}?:a.apps.first{it.label.length>1 && it.key !in a.hiddenApps}
   input.performTextInput(target.label.take(1))
   capture("02-typing")
   input.performTextReplacement(target.label)
   compose.onNodeWithTag("search_results").performScrollToNode(hasTestTag("search_app_${target.key}"))
   compose.onNodeWithTag("search_app_${target.key}").assertIsDisplayed()
   capture("03-matches")
   input.performTextReplacement("lunar atlas")
   compose.onNodeWithTag("search_apps").assertDoesNotExist()
   compose.onNodeWithTag("search_google").assertIsDisplayed()
   compose.onNodeWithTag("search_play_store").assertIsDisplayed()
   capture("04-no-local-match")
  }finally{
   compose.runOnIdle{a.searchAppsEnabled=original[0];a.searchWebEnabled=original[1];a.searchPlayStoreEnabled=original[2];a.webFirst=original[3];a.smartSuggestions=original[4];a.items.clear();a.items.addAll(originalItems)}
   shell(if(keyboardPref=="null")"settings delete secure show_ime_with_hard_keyboard" else "settings put secure show_ime_with_hard_keyboard $keyboardPref")
  }
 }
 @Test fun blankQuickSearchDoesNotLaunchAnApp(){
  openQuickSearch()
  val input=compose.onNodeWithTag("search_input")
  val before=compose.activity.homeSignal
  input.performImeAction()
  input.assertIsFocused()
  Assert.assertEquals(before,compose.activity.homeSignal)
 }
 @Test fun quickSearchAppSuggestionsRespectTheToggle(){
  val a=compose.activity
  val old=compose.runOnIdle{a.smartSuggestions}
  try{
   compose.runOnIdle{a.smartSuggestions=true}
   openQuickSearch()
   compose.onNodeWithTag("smart_icons").assertExists()
   compose.runOnIdle{a.smartSuggestions=false}
   compose.onNodeWithTag("smart_icons").assertDoesNotExist()
  }finally{compose.runOnIdle{a.smartSuggestions=old}}
 }
 @Test fun searchDismissesFromInputResultsAndEmptySpace(){
  openQuickSearch();dismissFrom("search_input")
  openQuickSearch();compose.onNodeWithTag("search_input").performTextInput("zzzz-no-match")
  compose.onNodeWithTag("search_results").performScrollToNode(hasTestTag("search_google"))
  dismissFrom("search_google")
  openQuickSearch();dismissFrom("search_results")
 }
 @Test fun quickSearchKeepsInputBelowResultsAndBothFieldsCanClear(){
  val density=compose.activity.resources.displayMetrics.density
  openQuickSearch()
  val quickInput=compose.onNodeWithTag("search_input")
  val quickResults=compose.onNodeWithTag("search_results")
  Assert.assertTrue(quickResults.fetchSemanticsNode().boundsInRoot.bottom <= quickInput.fetchSemanticsNode().boundsInRoot.top + 1f)
  Assert.assertTrue(quickInput.fetchSemanticsNode().boundsInRoot.height >= 58f*density-1f)
  quickInput.performTextReplacement("zzzz-no-matching-app")
  quickInput.assertTextEquals("zzzz-no-matching-app")
  compose.onNodeWithContentDescription(compose.activity.getString(R.string.clear_search)).performClick()
  quickInput.assertIsFocused()
  compose.onNodeWithContentDescription(compose.activity.getString(R.string.close_search)).performClick()
  compose.onNodeWithTag("quick_search").assertDoesNotExist()
  swipeUpToDrawer()
  val drawer=compose.onNodeWithTag("drawer_search",useUnmergedTree=true)
  val drawerSearchLabel=uiString(R.string.search_apps)
  Assert.assertTrue(drawer.fetchSemanticsNode().boundsInRoot.height >= 58f*density-1f)
  drawer.assertContentDescriptionEquals(drawerSearchLabel)
  drawer.performTextReplacement("zzzz-no-matching-app")
  drawer.assertContentDescriptionEquals(drawerSearchLabel)
  compose.onNodeWithTag("drawer_search_everything").assertExists()
  compose.onNodeWithContentDescription(compose.activity.getString(R.string.clear_app_search)).performClick()
  compose.onNodeWithTag("drawer_search_everything").assertDoesNotExist()
 }
 @Test fun quickSearchExpandedListScrollsAndItsControlsStayReachable(){
  val a=compose.activity
  val oldSmart=a.smartSuggestions
  val oldApps=a.searchAppsEnabled
  try{
   compose.runOnIdle{a.smartSuggestions=true;a.searchAppsEnabled=true}
   openQuickSearch()
   val suggestions=compose.onAllNodes(SemanticsMatcher("Quick Search suggested item"){ node ->
    node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("smart_icons_")==true
   },useUnmergedTree=true)
   Assert.assertTrue(suggestions.fetchSemanticsNodes().size in 2..4)
   val trayToggle=compose.onNodeWithTag("search_show_more")
   trayToggle.assertTextContains(uiString(R.string.quick_search_show_more)).performClick()
   trayToggle.assertTextContains(uiString(R.string.quick_search_show_less))
   val results=compose.onNodeWithTag("search_results")
   compose.onNodeWithTag("quick_search_all_apps").assertIsDisplayed()
   results.performTouchInput{swipeUp(startY=height*.8f,endY=height*.25f,durationMillis=360)}
   compose.onNodeWithTag("quick_search").assertIsDisplayed()
   results.performScrollToNode(hasTestTag("search_show_more"))
   trayToggle.assertIsDisplayed().performClick()
   compose.onNodeWithTag("quick_search_all_apps").assertDoesNotExist()
   val input=compose.onNodeWithTag("search_input")
   input.performClick()
   val app=a.apps.first{it.key !in a.hiddenApps}
   input.performTextReplacement(a.appLabel(app))
   compose.onNodeWithTag("search_apps").assertIsDisplayed()
   compose.onNodeWithTag("search_app_${app.key}",useUnmergedTree=true).assertIsDisplayed()
   val actions=compose.onNodeWithTag("search_app_${app.key}",useUnmergedTree=true)
   actions.performSemanticsAction(SemanticsActions.OnLongClick)
   compose.onNodeWithTag("app_manage_popup_content").assertIsDisplayed()
   androidx.test.espresso.Espresso.pressBack()
   compose.onNodeWithTag("search_input").assertExists()
  }finally{compose.runOnIdle{a.smartSuggestions=oldSmart;a.searchAppsEnabled=oldApps}}
 }
 @Test fun quickSearchAppTapsAndHistoryUseTheRightAppAndQuery(){
  val a=compose.activity
  val picked=java.util.concurrent.atomic.AtomicReference<String>()
  val closed=java.util.concurrent.atomic.AtomicBoolean(false)
  val history=a.getSharedPreferences("launcher_search_history",0)
  val savedHistory=history.getStringSet("searches",null)?.toSet()
  val oldSmart=a.smartSuggestions
  val oldApps=a.searchAppsEnabled
  try{
   compose.runOnIdle{
    a.smartSuggestions=true;a.searchAppsEnabled=true
    history.edit().remove("searches").apply()
    a.setContent{FocusedTheme(a){
     UniversalSearch(a,{closed.set(true)},{picked.set(it.key)},{},
      onLaunchShortcut={},onSaveShortcut={},requestFocus=false,expandPill=true)
    }}
   }
   val suggestionMatcher=SemanticsMatcher("Suggested app tile"){ node ->
    node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("smart_icons_")==true
   }
   val firstTile=compose.onAllNodes(suggestionMatcher,useUnmergedTree=true).onFirst()
   val key=firstTile.fetchSemanticsNode().config[SemanticsProperties.TestTag].removePrefix("smart_icons_")
   firstTile.performClick()
   compose.waitUntil(5000){picked.get()==key}
   val app=a.apps.single{it.key==key}
   val query=a.appLabel(app)
   Assert.assertTrue(query.length>=2)
   val input=compose.onNodeWithTag("search_input")
   input.performTextReplacement(query)
   picked.set(null)
   compose.onNodeWithTag("search_app_$key",useUnmergedTree=true).performClick()
   compose.waitUntil(5000){picked.get()==key}
   compose.onNodeWithContentDescription(uiString(R.string.clear_search)).performClick()
   val results=compose.onNodeWithTag("search_results")
   results.performScrollToNode(hasTestTag("recent_search_chip_$query"))
   compose.onNodeWithTag("recent_search_chip_$query").performClick()
   input.assertTextEquals(query)
   compose.onNodeWithContentDescription(uiString(R.string.clear_search)).performClick()
   results.performScrollToNode(hasTestTag("search_history_clear"))
   compose.onNodeWithTag("search_history_clear").performClick()
   compose.onNodeWithTag("recent_search_chip_$query").assertDoesNotExist()
   compose.onNodeWithContentDescription(uiString(R.string.close_search)).performClick()
   Assert.assertTrue(closed.get())
  }finally{
   compose.runOnIdle{
    history.edit().putStringSet("searches",savedHistory).apply()
    a.smartSuggestions=oldSmart;a.searchAppsEnabled=oldApps
   }
  }
 }
 @Test fun quickSearchWebAndStoreButtonsOpenCorrectDestinations(){
  val a=compose.activity
  val oldWeb=a.searchWebEnabled
  val oldPlay=a.searchPlayStoreEnabled
  val oldEngine=a.webSearchEngine
  val instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
  fun watch(host:String)=instrument.addMonitor(android.content.IntentFilter(android.content.Intent.ACTION_VIEW).apply {
   addDataScheme("https");addDataAuthority(host,null)
  },android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_CANCELED,null),true)
  val google=watch("www.google.com")
  val duck=watch("duckduckgo.com")
  val play=watch("play.google.com")
  try{
   compose.runOnIdle{a.searchWebEnabled=true;a.searchPlayStoreEnabled=true;a.webSearchEngine=LauncherSearchEngine.GOOGLE}
   openQuickSearch()
   val input=compose.onNodeWithTag("search_input")
   val list=compose.onNodeWithTag("search_results")
   input.performTextReplacement("lunar atlas")
   list.performScrollToNode(hasTestTag("search_google"))
   Assert.assertEquals(0,google.hits)
   compose.onNodeWithTag("search_google").performClick()
   compose.waitUntil(5000){google.hits==1}
   compose.runOnIdle{a.webSearchEngine=LauncherSearchEngine.DUCKDUCKGO}
   val web=compose.onNodeWithTag("search_google")
   web.assertTextContains("DuckDuckGo",substring=true).performClick()
   compose.waitUntil(5000){duck.hits==1}
   list.performScrollToNode(hasTestTag("search_play_store"))
   compose.onNodeWithTag("search_play_store").performClick()
   compose.waitUntil(5000){play.hits==1}
   input.performTextReplacement("2+2")
   list.performScrollToNode(hasTestTag("search_calculation"))
   compose.onNodeWithTag("search_calculation").performClick()
   compose.runOnIdle{
    val clipboard=a.getSystemService(android.content.ClipboardManager::class.java)
    Assert.assertEquals("4",clipboard?.primaryClip?.getItemAt(0)?.text?.toString())
   }
  }finally{
   listOf(google,duck,play).forEach(instrument::removeMonitor)
   compose.runOnIdle{a.searchWebEnabled=oldWeb;a.searchPlayStoreEnabled=oldPlay;a.webSearchEngine=oldEngine}
  }
 }
 @Test fun quickSearchTapAnimatesAndReducedMotionSkipsTheAnimation(){
  val a=compose.activity
  val oldPower=a.power
  val oldPreset=a.motionPresetId
  val oldDisabled=a.systemMotionDisabled
  try{
   compose.runOnIdle{a.power=540;a.motionPresetId="balanced";a.systemMotionDisabled=false}
   compose.waitForIdle()
   compose.mainClock.autoAdvance=false
   compose.onNodeWithTag("home_quick_search").performClick()
   compose.mainClock.advanceTimeBy(48)
   val search=compose.onNodeWithTag("quick_search")
   fun progress()=search.fetchSemanticsNode().config[QuickSearchGestureProgress]
   val early=progress()
   Assert.assertTrue("The tapped pill should animate rather than pop: $early",early>0 && early<1)
   compose.onNodeWithTag("home_quick_search").assertDoesNotExist()
   compose.mainClock.advanceTimeBy(420)
   Assert.assertEquals(1f,progress(),.001f)
   compose.mainClock.autoAdvance=true
   val field=compose.onNodeWithTag("search_input")
   field.assertIsFocused()
   val openedWidth=field.fetchSemanticsNode().boundsInRoot.width
   val rootWidth=compose.onRoot().fetchSemanticsNode().boundsInRoot.width
   Assert.assertTrue("The open pill must use the phone width",openedWidth>rootWidth*.80f)
   compose.mainClock.autoAdvance=false
   compose.onNodeWithContentDescription(uiString(R.string.close_search)).performClick()
   compose.mainClock.advanceTimeBy(48)
   val closing=progress()
   Assert.assertTrue("Closing should animate back to Home: $closing",closing>0 && closing<1)
   compose.mainClock.advanceTimeBy(420)
   search.assertDoesNotExist()
   compose.mainClock.autoAdvance=true
   compose.runOnIdle{a.systemMotionDisabled=true}
   compose.mainClock.autoAdvance=false
   compose.onNodeWithTag("home_quick_search").performClick()
   compose.mainClock.advanceTimeByFrame()
   Assert.assertEquals(1f,progress(),.001f)
  }finally{
   compose.mainClock.autoAdvance=true
   compose.runOnIdle{a.power=oldPower;a.motionPresetId=oldPreset;a.systemMotionDisabled=oldDisabled}
  }
 }
 @Test fun drawerActionsKeepRealControlsWithoutAdvertisingMoveApps(){
  swipeUpToDrawer()
  compose.onNodeWithContentDescription(uiString(R.string.app_drawer_actions)).performClick()
  compose.onNodeWithText("Move apps").assertDoesNotExist()
  compose.onNodeWithText(uiString(R.string.organize_categories)).assertIsDisplayed()
  compose.onNodeWithText(uiString(R.string.select_apps)).assertIsDisplayed()
  compose.onNodeWithText(uiString(R.string.app_drawer_settings)).assertIsDisplayed()
 }
 @Test fun searchResultGroupsAndRecentAppPreferencesPersist(){
  val oldCount=compose.activity.recentAppCount;val oldIcons=compose.activity.recentAppsAsIcons;val oldRecents=compose.activity.recentApps.toList()
  val oldSearch=listOf(compose.activity.searchAppsEnabled,compose.activity.searchWebEnabled,compose.activity.searchContactsEnabled,compose.activity.searchPlayStoreEnabled,compose.activity.webFirst)
  val testApps=compose.activity.apps.filter{!it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX)&&it.key !in compose.activity.hiddenApps}.take(5)
  Assume.assumeTrue(testApps.size>=5)
  try{
   compose.runOnIdle{val a=compose.activity;a.recentAppCount=3;a.recentAppsAsIcons=false;a.recentApps.clear();a.recentApps.addAll(testApps.map{it.key});a.searchAppsEnabled=true;a.searchWebEnabled=true;a.searchContactsEnabled=true;a.searchPlayStoreEnabled=true;a.webFirst=false;a.save()}
   openQuickSearch()
   compose.runOnIdle{androidx.core.view.WindowCompat.getInsetsController(compose.activity.window,compose.activity.window.decorView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
   compose.waitForIdle()
   val recentResults=compose.onNodeWithTag("search_results")
   recentResults.performScrollToNode(hasTestTag("smart_icons"))
   compose.onNodeWithTag("smart_icons",useUnmergedTree=true).assertExists()
   compose.onNodeWithTag("smart_icons_${testApps[0].key}",useUnmergedTree=true).assertExists()
   compose.onNodeWithTag("search_input").performTextInput("zzzz-no-match")
   compose.runOnIdle{val a=compose.activity;androidx.core.view.WindowCompat.getInsetsController(a.window,a.window.decorView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
   compose.waitForIdle()
   val results=compose.onNodeWithTag("search_results")
   results.performScrollToNode(hasTestTag("search_google"))
   compose.onNodeWithTag("search_google").assertExists()
   results.performScrollToNode(hasTestTag("search_play_store"))
   compose.onNodeWithTag("search_play_store").assertExists()
   listOf("search_apps", "search_contacts", "search_contacts_permission", "files_access").forEach { tag ->
    compose.onNodeWithTag(tag).assertDoesNotExist()
   }
   dismissFrom("search_input")
   swipeUpToDrawer()
   scrollToKabirApp(KabirUiFeatureModules.SETTINGS_ID)
   compose.runOnUiThread{resetSettingsNavigationState(compose.activity)}
   compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.appKey(KabirUiFeatureModules.SETTINGS_ID)}",useUnmergedTree=true).performClick()
   compose.onNodeWithText("Quick search").performScrollTo().performClick()
   compose.onNodeWithText("Recent apps").performScrollTo().performClick()
   compose.onNodeWithTag("recent_count_5").performScrollTo().performClick()
   compose.onNodeWithTag("recent_style_icons").performScrollTo().performClick()
   compose.activityRule.scenario.recreate();compose.waitForIdle()
   Assert.assertEquals(5,compose.activity.recentAppCount);Assert.assertTrue(compose.activity.recentAppsAsIcons)
   repeat(3){compose.onNodeWithContentDescription("Back").performClick()}
   openQuickSearch()
   compose.runOnIdle{androidx.core.view.WindowCompat.getInsetsController(compose.activity.window,compose.activity.window.decorView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
   compose.waitForIdle()
   compose.onNodeWithTag("search_results").performScrollToNode(hasTestTag("smart_icons"))
   compose.onNodeWithTag("smart_icons").assertExists()
  }finally{compose.runOnIdle{val a=compose.activity;a.recentAppCount=oldCount;a.recentAppsAsIcons=oldIcons;a.recentApps.clear();a.recentApps.addAll(oldRecents);a.searchAppsEnabled=oldSearch[0];a.searchWebEnabled=oldSearch[1];a.searchContactsEnabled=oldSearch[2];a.searchPlayStoreEnabled=oldSearch[3];a.webFirst=oldSearch[4];a.save()}}
 }
 @Test fun builtInWidgetResizePersistsAcrossActivityRecreation(){
  val a=compose.activity
  try{
   compose.runOnUiThread{a.systemMotionDisabled=true;a.items.clear();a.items.add(HomeItem("resize-test","clock",x=0,y=0,w=2,h=2));a.save();a.resize("resize-test",3,2)}
   Assert.assertEquals(3,a.items.single().w)
   compose.activityRule.scenario.recreate();compose.waitForIdle()
   Assert.assertEquals(3,compose.activity.items.single{it.id=="resize-test"}.w)
  }finally{compose.runOnUiThread{a.systemMotionDisabled=true}}
 }
 @Test @androidx.test.filters.SdkSuppress(minSdkVersion=29) fun nativeWidgetReceivesResponsiveSize(){
  val provider=compose.activity.providers().firstOrNull{it.configure==null}
  Assume.assumeNotNull(provider)
  val original=compose.activity.items.toList()
  var widgetId=-1
  try{
   widgetId=bindWidgetForTest(provider!!)
   compose.runOnIdle{compose.activity.items.clear()}
   placeBoundWidget(widgetId)
   compose.waitUntil(10000){compose.onAllNodesWithTag("home_item_widget$widgetId").fetchSemanticsNodes().isNotEmpty()}
   val item=compose.activity.items.first{it.kind=="widget"};widgetId=item.widgetId
   compose.runOnIdle{compose.activity.resize(item.id,3,2)};compose.waitForIdle()
   val opts=android.appwidget.AppWidgetManager.getInstance(compose.activity).getAppWidgetOptions(widgetId)
   Assert.assertTrue(opts.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)>0)
   if(android.os.Build.VERSION.SDK_INT>=31){
    val sizes=androidx.core.os.BundleCompat.getParcelableArrayList(opts,android.appwidget.AppWidgetManager.OPTION_APPWIDGET_SIZES,android.util.SizeF::class.java)
    Assert.assertEquals(1,sizes?.size)
    Assert.assertTrue(sizes!!.first().width>0 && sizes.first().height>0)
   }
  }finally{compose.runOnIdle{val a=compose.activity;if(widgetId!=-1)a.widgetHost.deleteAppWidgetId(widgetId);a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun dragAllFourWidgetCornersAndPersist(){
  val original=compose.activity.items.toList()
  val base=HomeItem("corner-test","clock",x=1,y=1,w=2,h=2)
  try {
   compose.runOnIdle{val a=compose.activity;a.locked=false;a.items.clear();a.items.add(base);a.save()}
   compose.onNodeWithTag("home_item_corner-test").performTouchInput{longClick()}
   compose.onNodeWithText("Width 2").assertDoesNotExist()
   compose.onNodeWithText("Height 2").assertDoesNotExist()
   for(edge in listOf("left","right","top","bottom")){
    compose.runOnIdle{compose.activity.resizeBounds(base)}
    val bounds=compose.onNodeWithTag("home_item_corner-test").fetchSemanticsNode().boundsInRoot
    val dx=when(edge){"left"->-bounds.width/2;"right"->bounds.width/2;else->0f}
    val dy=when(edge){"top"->-bounds.height/2;"bottom"->bounds.height/2;else->0f}
    val delta=androidx.compose.ui.geometry.Offset(dx,dy)
    compose.onNodeWithTag("resize_corner-test_$edge").performTouchInput{
     down(center);moveBy(delta/2f);advanceEventTime(50);moveBy(delta/2f);advanceEventTime(50);up()
    }
    compose.waitForIdle()
    val next=compose.activity.items.single()
    if(edge in listOf("left","right")) Assert.assertEquals(3,next.w) else Assert.assertEquals(3,next.h)
   }
   compose.activityRule.scenario.recreate();compose.waitForIdle()
   Assert.assertEquals(3,compose.activity.items.single().h)
   // Exercise compact and expanded layouts for active built-in widgets.
   for(kind in listOf("clock","battery","weather"))for(size in listOf(1 to 1,1 to 3,4 to 1,4 to 4)){
    compose.runOnIdle{val a=compose.activity;a.items.clear();a.items.add(base.copy(kind=kind,x=0,y=0,w=size.first,h=size.second));a.save()}
    compose.onNodeWithTag("home_item_corner-test").assertIsDisplayed()
   }
   compose.runOnIdle{val a=compose.activity;a.items.clear();listOf("clock","battery","weather").forEachIndexed{index,kind->a.items.add(HomeItem("compact-$kind",kind,x=index,y=0))}}
   compose.waitForIdle()
   val instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
   val screenshot=instrumentation.uiAutomation.takeScreenshot()
   val file=java.io.File(instrumentation.targetContext.getExternalFilesDir(null),"adaptive-widgets.png")
   screenshot?.let { bitmap ->
    java.io.FileOutputStream(file).use { output -> bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,output) }
   }
  } finally {compose.runOnIdle{val a=compose.activity;a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun quickSearchFollowsFingerAndAcceptsTyping(){
  val height=compose.onRoot().fetchSemanticsNode().boundsInRoot.height
  val dragStep=height*.06f
  compose.onRoot().performTouchInput{
   down(androidx.compose.ui.geometry.Offset(width*.1f,height*.4f))
   moveBy(androidx.compose.ui.geometry.Offset(0f,dragStep));advanceEventTime(50)
  }
  val overlay=compose.onNodeWithTag("quick_search")
  compose.onNodeWithTag("search_input").assertIsNotFocused()
  val idleWidth=compose.onNodeWithTag("search_input").fetchSemanticsNode().boundsInRoot.width
  fun progress()=overlay.fetchSemanticsNode().config[QuickSearchGestureProgress]
  val first=progress()
  compose.onRoot().performTouchInput{
   moveBy(androidx.compose.ui.geometry.Offset(0f,dragStep));advanceEventTime(50)
  }
  val second=progress()
  Assert.assertTrue("Search must follow both drag steps before release",first > 0f && second > first && second < 1f)
  compose.onRoot().performTouchInput{up()};compose.waitForIdle()
  val input=compose.onNodeWithTag("search_input")
  input.assertIsFocused()
  Assert.assertTrue("Quick Search expands on open without a second tap",input.fetchSemanticsNode().boundsInRoot.width > idleWidth*1.3f)
  input.performTextInput("zzzz-no-matching-app")
  compose.runOnIdle{val a=compose.activity;androidx.core.view.WindowCompat.getInsetsController(a.window,a.window.decorView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
  compose.waitForIdle()
  compose.onNodeWithTag("search_results").performScrollToNode(hasTestTag("search_google"))
  compose.onNodeWithTag("search_google").assertExists()
  // The current compact search surface has no separate drag handle. Dismissal
  // intentionally works from the input itself and the parent observes the drag.
  compose.onNodeWithTag("search_input").performTouchInput{
   down(center);moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.35f));advanceEventTime(50)
   moveBy(androidx.compose.ui.geometry.Offset(0f,-height*.35f));advanceEventTime(50);up()
  }
  compose.waitForIdle();compose.onNodeWithTag("quick_search").assertDoesNotExist()
 }
 @Test fun drawerShowsAllApps(){
  compose.runOnIdle { compose.activity.drawerConfig=AppDrawerConfig() }
  swipeUpToDrawer()
  compose.onNodeWithTag("app_library_folders").assertIsDisplayed()
  val search=compose.onNodeWithTag("drawer_search",useUnmergedTree=true).assertIsDisplayed()
  Assert.assertTrue("App Library search belongs above the folders",
   search.fetchSemanticsNode().boundsInRoot.bottom <= compose.onNodeWithTag("app_library_folders").fetchSemanticsNode().boundsInRoot.top)
  search.performClick().assertIsFocused()
  compose.onNodeWithTag("drawer_list").assertIsDisplayed()
  compose.onNodeWithTag("app_library_close").performClick()
  compose.onNodeWithTag("app_library_folders").assertIsDisplayed()
 }
 @Test fun wallpaperMarketIsInstalledByDefaultAndLaunchesFromTheDrawer(){
  swipeUpToDrawer()
  scrollToKabirApp(KabirUiFeatureModules.WALLPAPER_MARKET_ID)
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.WALLPAPER_MARKET_KEY}",useUnmergedTree=true).assertExists().performClick()
  compose.waitUntil(5000){compose.onAllNodesWithTag("page_title").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithTag("page_title").assertTextEquals("Wallpaper Market")
  compose.onNodeWithTag("wallpaper_search").assertExists()
  compose.onNodeWithTag("wallpaper_catalog_grid").assertExists()
 }
 @Test fun drawerFollowsFingerBeforeRelease(){
  swipeUpToDrawer(release=false)
  val top=compose.onNodeWithTag("app_drawer").fetchSemanticsNode().boundsInRoot.top
  val screenHeight=compose.onRoot().fetchSemanticsNode().boundsInRoot.height
  Assert.assertTrue("Drawer should be visible on upward swipe: $top",top>=0f && top<screenHeight)
  compose.onRoot().performTouchInput{up()}
  compose.waitForIdle()
 }
 @Test fun swipeOpensBeforeReleaseAndGridSwipeCloses(){
  val originalMode = compose.runOnIdle {
   compose.activity.drawerConfig.viewMode.also {
    compose.activity.drawerConfigChanged { config -> config.copy(viewMode=DrawerViewMode.GRID) }
   }
  }
  try {
   swipeUpToDrawer(release=false)
   val bounds=compose.onNodeWithTag("app_drawer").fetchSemanticsNode().boundsInRoot
   val screenHeight=compose.onRoot().fetchSemanticsNode().boundsInRoot.height
   Assert.assertTrue("Drawer must appear during upward swipe",bounds.top>=0f && bounds.top<screenHeight)
   compose.onRoot().performTouchInput{up()}
   compose.waitForIdle()
   compose.onNodeWithTag("drawer_pages").assertIsDisplayed()
   val grids=compose.onAllNodesWithTag("drawer_grid",useUnmergedTree=true)
   compose.waitUntil(5000) { grids.fetchSemanticsNodes().indices.any { grids[it].isDisplayed() } }
   val visibleGridIndex=grids.fetchSemanticsNodes().indices.first { grids[it].isDisplayed() }
   grids[visibleGridIndex].performTouchInput{swipeDown()}
   compose.waitForIdle()
   compose.onNodeWithTag("app_drawer").assertDoesNotExist()
  } finally {
   compose.runOnIdle { compose.activity.drawerConfigChanged { config -> config.copy(viewMode=originalMode) } }
  }
 }
 @Test fun dockIconsHaveVisibleSize(){
  compose.runOnIdle{if(compose.activity.dock.isEmpty()){compose.activity.dock.add(compose.activity.apps.first().key)}}
  val app=compose.activity.apps.first{it.key==compose.activity.dock.first()}
  val bounds=compose.onAllNodesWithContentDescription(app.label).fetchSemanticsNodes().map{it.boundsInRoot}
  Assert.assertTrue(bounds.any{it.width>0f && it.height>0f})
 }
 @Test fun repairsLegacyEmptyLayoutOnce(){
  compose.runOnIdle { compose.activity.getSharedPreferences("launcher",0).edit().putString("workspace_v2","[]").putString("dock_v2","[]").putBoolean("initialized_v2",true).remove("startup_save_repaired_v1").commit() }
  compose.activityRule.scenario.recreate();compose.waitForIdle()
  Assert.assertTrue(compose.activity.items.isNotEmpty());Assert.assertTrue(compose.activity.dock.isNotEmpty())
  compose.runOnIdle { val a=compose.activity;a.items.clear();a.dock.clear();a.save() }
  compose.activityRule.scenario.recreate();compose.waitForIdle()
  Assert.assertTrue(compose.activity.items.isEmpty());Assert.assertTrue(compose.activity.dock.isEmpty())
  compose.runOnIdle{val a=compose.activity;a.getSharedPreferences("launcher",0).edit().putBoolean("initialized_v2",false).commit();a.initialize()}
 }
 @Test fun holdAndDragChangesPosition(){
  val original=compose.activity.items.first{it.kind=="app"&&it.page==0&&it.y>=4}
  val tile=compose.onNodeWithTag("home_item_${original.id}")
  tile.assertIsDisplayed()
  val moveDistance=tile.fetchSemanticsNode().boundsInRoot.height*1.1f
  tile.performTouchInput{down(center);advanceEventTime(700);moveBy(androidx.compose.ui.geometry.Offset(0f,-moveDistance));advanceEventTime(100);up()}
  compose.waitForIdle()
  Assert.assertNotEquals(original.y,compose.activity.items.first{it.id==original.id}.y)
  compose.runOnIdle{compose.activity.move(original.id,original.page,original.x,original.y)}
 }
 @Test fun freePlacementDragKeepsFractionalPositionAcrossRecreation(){
  val a=compose.activity
  val oldItems=a.items.toList();val oldFree=a.freePlacementEnabled;val oldLocked=a.locked
  val app=a.apps.first{it.key !in a.dock}
  try{
   compose.runOnUiThread{
    val activity=compose.activity
    activity.items.clear()
    activity.items.add(HomeItem("free-placement-test","app",key=app.key,x=0,y=3))
    activity.locked=false
    activity.freePlacementEnabled=false
    activity.updateFreePlacement(true)
   }
   compose.onNodeWithTag("home_item_free-placement-test").performTouchInput{
    down(center);advanceEventTime(700)
    moveBy(androidx.compose.ui.geometry.Offset(width*.5f,height*.5f));advanceEventTime(100);up()
   }
   compose.waitUntil(5000){
    val item=compose.activity.items.firstOrNull{it.id=="free-placement-test"}
    item!=null && item.freeX>0f && item.freeY>0f &&
      (kotlin.math.abs(item.freeX*compose.activity.columns-kotlin.math.round(item.freeX*compose.activity.columns))>.05f &&
       kotlin.math.abs(item.freeY*compose.activity.rows-kotlin.math.round(item.freeY*compose.activity.rows))>.05f)
   }
   val moved=compose.activity.items.single{it.id=="free-placement-test"}
   val savedX=moved.freeX;val savedY=moved.freeY
   Assert.assertTrue("horizontal position should be between grid cells: $savedX",kotlin.math.abs(savedX*compose.activity.columns-kotlin.math.round(savedX*compose.activity.columns))>.05f)
   Assert.assertTrue("vertical position should be between grid cells: $savedY",kotlin.math.abs(savedY*compose.activity.rows-kotlin.math.round(savedY*compose.activity.rows))>.05f)
   compose.activityRule.scenario.recreate();compose.waitForIdle()
   val restored=compose.activity.items.single{it.id=="free-placement-test"}
   Assert.assertEquals(savedX,restored.freeX,.001f);Assert.assertEquals(savedY,restored.freeY,.001f)
   compose.runOnUiThread{compose.activity.updateFreePlacement(false)}
   val snapped=compose.activity.items.single{it.id=="free-placement-test"}
   Assert.assertEquals(-1f,snapped.freeX,0f);Assert.assertEquals(-1f,snapped.freeY,0f)
  }finally{
   compose.runOnUiThread{
    val activity=compose.activity
    activity.items.clear();activity.items.addAll(oldItems)
    activity.locked=oldLocked;activity.freePlacementEnabled=oldFree;activity.save()
   }
  }
 }
 @Test fun placementAndAppearancePersist(){var id="";compose.runOnIdle{val a=compose.activity;a.addApp(a.apps.first(),1);val item=a.items.last();id=item.id;a.move(id,2,2,2);a.round=false;a.save()};repeat(2){compose.activityRule.scenario.recreate();compose.waitForIdle();Assert.assertEquals(2,compose.activity.items.first{it.id==id}.page);Assert.assertEquals(2,compose.activity.items.first{it.id==id}.x);Assert.assertFalse(compose.activity.round)}}
 @Test fun retiredHomeModesKeepTheCurrentLayoutOnUpgrade(){
  val clock=ClockWidgetSettings(config=ClockConfig(time24=true,showDate=false,showBattery=true,scale=1.15f))
  val (current,workspace,dock)=compose.runOnIdle{
   val a=compose.activity
   a.updateClockWidgetSettings("test-clock",clock)
   val position=a.items.toList()
   Assert.assertEquals(clock,a.clockWidgetSettings(position.single{it.id=="test-clock"}))
   val p=a.getSharedPreferences("launcher",0)
   p.edit().putString(KabirUiFeatureModules.PREF_KEY,"[\"home_modes\",\"today_page\"]").commit()
   NativeSettingsMigration.apply(a)
   Assert.assertEquals(setOf("today_page"),KabirUiFeatureModules.decode(p.getString(KabirUiFeatureModules.PREF_KEY,null)))
   Triple(a.activeHomeModeId,position,a.dock.toList())
  }
  compose.activityRule.scenario.recreate()
  compose.runOnIdle{
   val restored=compose.activity
   val restoredItems=restored.items.toList()
   // A clock's serialized JSON may be normalized on load; compare the parsed configuration as well as its placement.
   fun layout(items:List<HomeItem>)=items.map{if(it.id=="test-clock")it.copy(settingsJson="") else it}
   Assert.assertEquals(current,restored.activeHomeModeId)
   Assert.assertEquals(layout(workspace),layout(restoredItems))
   Assert.assertEquals(clock,restored.clockWidgetSettings(restoredItems.single{it.id=="test-clock"}))
   Assert.assertEquals(dock,restored.dock.toList())
  }
  Assert.assertNull(KabirUiFeatureModules.settingsPageFor("home_modes"))
  Assert.assertTrue(NativeSettingsMigration.isRetiredShortcut("kabirui://home_modes"))
  Assert.assertFalse(KabirUiFeatureModules.drawerApps(setOf("home_modes")).any{it.key=="kabirui://home_modes"})
 }

 @Test fun drawerStartsOnAllAndHandsAppSearchIntoUniversalSearch(){
  val a=compose.activity;val original=a.drawerConfig
  val app=a.apps.first()
  val query=app.label.take(2)
  try{
   compose.runOnIdle{a.drawerConfigChanged{AppDrawerConfig()}}
   swipeUpToDrawer()
   compose.onNodeWithTag("drawer_pages").assertIsDisplayed()
   compose.onNodeWithTag("drawer_search",useUnmergedTree=true).performTextInput(query)
   compose.onNodeWithTag("drawer_search_everything").assertExists().performClick()
   compose.waitForIdle()
   compose.onNodeWithTag("search_input").assertTextEquals(query)
  }finally{
   compose.runOnUiThread{a.drawerConfigChanged{original};a.onBackPressedDispatcher.onBackPressed()}
  }
 }
 @Test fun drawerSearchImeActionOpensQuickSearchWithTheTypedQuery(){
  val a=compose.activity;val original=a.drawerConfig
  val query=a.apps.first().label.take(2)
  try{
   compose.runOnIdle{a.drawerConfigChanged{AppDrawerConfig()}}
   swipeUpToDrawer()
   val drawerSearch=compose.onNodeWithTag("drawer_search",useUnmergedTree=true)
   drawerSearch.performTextInput(query)
   drawerSearch.performImeAction()
   compose.waitUntil(5000){compose.onAllNodesWithTag("search_input").fetchSemanticsNodes().isNotEmpty()}
   compose.onNodeWithTag("search_input").assertTextEquals(query)
  }finally{
   compose.runOnUiThread{a.drawerConfigChanged{original};a.onBackPressedDispatcher.onBackPressed()}
  }
 }
 @Test @androidx.test.filters.SdkSuppress(minSdkVersion=29) fun nativeWidgetLifecycle(){
  val provider=compose.activity.providers().firstOrNull{it.configure==null};Assume.assumeNotNull(provider)
  val original=compose.activity.items.toList();var widgetId=-1
  try{
   widgetId=bindWidgetForTest(provider!!)
   compose.runOnIdle{compose.activity.items.clear()};placeBoundWidget(widgetId)
   compose.waitUntil(10000){compose.onAllNodesWithTag("home_item_widget$widgetId").fetchSemanticsNodes().isNotEmpty()}
   val item=compose.activity.items.last{it.kind=="widget"}
   compose.runOnIdle{compose.activity.move(item.id,2,0,3);compose.activity.resize(item.id,3,2)}
   compose.activityRule.scenario.recreate();compose.waitForIdle()
   val restored=compose.activity.items.first{it.id==item.id}
   Assert.assertEquals(3,restored.w);Assert.assertEquals(2,restored.page)
   compose.runOnIdle{compose.activity.remove(item.id)}
   Assert.assertTrue(compose.activity.items.none{it.id==item.id})
   widgetId=-1
  }finally{if(widgetId!=-1)compose.activity.widgetHost.deleteAppWidgetId(widgetId);compose.runOnIdle{val a=compose.activity;a.items.clear();a.items.addAll(original);a.save()}}
 }


}
