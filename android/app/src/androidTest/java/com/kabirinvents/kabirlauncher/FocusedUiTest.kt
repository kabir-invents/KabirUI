package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.runner.RunWith
import java.io.File
import java.util.Date

@RunWith(AndroidJUnit4::class)
class FocusedUiTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Before fun ready(){
  compose.runOnUiThread{val a=compose.activity;a.power=0;a.systemMotionDisabled=true;a.legalConsentAccepted=true;a.defaultLauncherGatePending=false;a.getSharedPreferences("launcher",0).edit().putString("legal_consent_revision", LEGAL_CONSENT_REVISION).putBoolean("default_launcher_pending",false).apply();KabirUiFeatureModules.ids.forEach(a::installKabirUiModule);a.completeOnboarding()}
  compose.waitUntil(20000){compose.activity.apps.isNotEmpty()}
 }
 private fun show(content:@Composable ()->Unit){compose.runOnUiThread{compose.activity.setContent(content=content)};compose.waitForIdle()}
 private fun scrollToKabirApp(key: String) {
  val collapsed = hasTestTag("drawer_kabirui_apps_toggle") and
   SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
  if (compose.onAllNodes(collapsed).fetchSemanticsNodes().isNotEmpty()) {
   compose.onNode(collapsed).performClick()
  }
  val listTag = if (compose.activity.drawerConfig.viewMode == DrawerViewMode.LIST) "drawer_list" else "drawer_grid"
  compose.onNodeWithTag(listTag).performScrollToNode(hasTestTag("drawer_app_${KabirUiFeatureModules.appKey(key)}"))
 }
 private fun picture(name:String){val bitmap=runCatching{compose.onRoot().captureToImage().asAndroidBitmap()}.getOrElse{InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?:throw it};val file=File(compose.activity.getExternalFilesDir(null),"redesign-$name.png");file.outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
 @Test fun captureRealLauncherHomeAndQuickSearchPreviews(){
  val a=compose.activity
  val apps=a.apps.filter{it.key !in a.hiddenApps}.take(16)
  Assert.assertTrue("The emulator needs installed apps for the onboarding preview",apps.size>=12)
  val oldItems=a.items.toList();val oldDock=a.dock.toList();val wasOnboarded=a.onboarded
  val searchOptions=listOf(a.searchWebEnabled,a.searchContactsEnabled,a.searchFilesEnabled,a.searchPlayStoreEnabled)
  val wallpaper=LauncherWallpapers.bitmap(a,0,1080,2400).asImageBitmap()
  try{
   compose.runOnUiThread{
    a.onboarded=true;a.defaultLauncherGatePending=false;a.legalConsentAccepted=true
    a.items.clear()
    a.items.add(HomeItem("capture-clock","clock",x=0,y=0,w=4,h=2))
    apps.drop(4).forEachIndexed{index,app->a.items.add(HomeItem("capture-app-$index","app",key=app.key,x=index%4,y=2+index/4))}
    a.dock.clear();a.dock.addAll(apps.take(4).map{it.key})
    a.recentApps.clear()
    a.searchWebEnabled=false;a.searchContactsEnabled=false;a.searchFilesEnabled=false;a.searchPlayStoreEnabled=false
   }
   show{Box(Modifier.fillMaxSize()){Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop);Launcher(a)}}
   compose.waitForIdle();Thread.sleep(900)
   picture("onboarding-apps-real")
   show{Box(Modifier.fillMaxSize()){Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop);FocusedTheme(a){UniversalSearch(a,onBack={},onLaunch={},onHold={},onLaunchShortcut={},onSaveShortcut={},initialQuery=apps.first().label,requestFocus=false)}}}
   compose.onNodeWithTag("search_input").assertExists()
   compose.waitForIdle();Thread.sleep(400)
   picture("onboarding-search-real")
  }finally{compose.runOnUiThread{a.items.clear();a.items.addAll(oldItems);a.dock.clear();a.dock.addAll(oldDock);a.onboarded=wasOnboarded;a.searchWebEnabled=searchOptions[0];a.searchContactsEnabled=searchOptions[1];a.searchFilesEnabled=searchOptions[2];a.searchPlayStoreEnabled=searchOptions[3]}}
 }
 @Test fun onboardingShowsTwoRealFeaturePreviewsThenStartsSetup(){
  show{HomeSetup(compose.activity,showIntro=true)}
  compose.onNodeWithText("System default").assertExists()
  compose.onNodeWithText("Continue").performClick()
  compose.waitUntil(20000) {
   compose.onAllNodesWithText("Continue with ", substring=true).fetchSemanticsNodes().isNotEmpty()
  }
  compose.onNodeWithText("Continue with ", substring=true).performClick()
  compose.onNodeWithText("Welcome to KabirUI").assertExists()
  compose.onNodeWithText("Space for your apps").assertDoesNotExist()
  compose.onNodeWithContentDescription("KabirUI home screen with a clock and app icons on a Dusk wallpaper.").assertExists()
  picture("onboarding-home-intro")
  compose.onNodeWithText("Next").performClick()
  compose.onNodeWithText("Find it in a swipe").assertExists()
  compose.onNodeWithContentDescription("KabirUI Quick Search showing a matching app.").assertExists()
  picture("onboarding-search-intro")
  compose.onNodeWithText("Start setup").performClick()
  compose.onNodeWithText("Start guided setup").assertExists()
 }
 @Test fun setupWidgetStylePickerShowsTheFullCatalogAndNewLooks(){
  val pickedClock=mutableStateOf(-1)
  show{FocusedTheme(compose.activity){StyleGallery(true,0,Date()){pickedClock.value=it}}}
  compose.onNodeWithText("Start with Featured · browse All if you want every face").assertExists()
  picture("setup-widget-gallery-clock")
  compose.onNodeWithTag("setup_widget_clock_group_all").assertExists()
  compose.onNodeWithTag("setup_widget_clock_group_new").performClick()
  picture("setup-widget-gallery-clock-new")
  compose.onNodeWithTag("setup_widget_clock_style_48").assertExists()
  compose.onNodeWithTag("setup_widget_clock_styles").performScrollToNode(hasTestTag("setup_widget_clock_style_57"))
  compose.onNodeWithTag("setup_widget_clock_style_57").performClick()
  Assert.assertEquals(57,pickedClock.value)

  show{FocusedTheme(compose.activity){StyleGallery(false,0,Date()){}}}
  compose.onNodeWithText("Start with Featured · browse All if you want every face").assertExists()
  compose.onNodeWithTag("setup_widget_battery_group_new").performClick()
  picture("setup-widget-gallery-battery-new")
  compose.onNodeWithTag("setup_widget_battery_style_48").assertExists()
  compose.onNodeWithTag("setup_widget_battery_styles").performScrollToNode(hasTestTag("setup_widget_battery_style_57"))
  compose.onNodeWithTag("setup_widget_battery_style_57").assertExists()
 }
 @Test fun setupSizePickerOffersCommonShapesThroughFourByFour(){
  val selected=mutableStateOf(2 to 1)
  show{FocusedTheme(compose.activity){WidgetSizeChoice(selected.value.first,selected.value.second){w,h->selected.value=w to h}}}
  picture("setup-widget-size-picker")
  listOf("1x1","2x1","2x2","3x1","3x2","4x2","4x4").forEach{size->
   compose.onNodeWithTag("setup_widget_size_$size").assertExists()
  }
  compose.onNodeWithTag("setup_widget_size_4x4").performClick()
  Assert.assertEquals(4 to 4,selected.value)
 }
 @Test fun appDrawerSettingsSaveLayoutAndCategoryChanges(){
  val a=compose.activity;val original=a.drawerConfig
  try{
   compose.runOnIdle{a.drawerConfigChanged{it.copy(customCategories=emptyList())}}
   show{SettingsScreen(a,{},{},{},{},initialPage=SettingsPage.APP_DRAWER)}
   compose.onNodeWithText("Grid").assertExists()
   compose.onNodeWithText("List").performClick()
   compose.onNodeWithText("Compact").performScrollTo().performClick()
   Assert.assertEquals(DrawerViewMode.LIST,a.drawerConfig.viewMode)
   Assert.assertEquals(DrawerDensity.COMPACT,a.drawerConfig.density)
   compose.onNodeWithText("Manage categories").performScrollTo().performClick()
   val categoryList=compose.onNodeWithTag("drawer_category_manager_list")
   val createCategory=compose.onNodeWithText("Create category")
   for(attempt in 0..3){
    if(runCatching{createCategory.assertIsDisplayed();true}.getOrDefault(false))break
    categoryList.performTouchInput{swipeUp()}
   }
   createCategory.assertIsDisplayed().performClick()
   compose.waitUntil(3000){compose.onAllNodesWithTag("category_name_input").fetchSemanticsNodes().isNotEmpty()}
   compose.onNodeWithTag("category_name_input").performTextInput("Study")
   compose.onNodeWithText("Save").performClick()
   compose.onNodeWithText("Study").assertExists()
   Assert.assertEquals("Study",a.drawerConfig.customCategories.single().name)
  }finally{compose.runOnUiThread{a.drawerConfigChanged{original}}}
 }
 @Test fun widgetMarketOffersQuickAppsAndSearchBuiltIns(){
  val original=compose.activity.items.toList()
  try{
   compose.runOnUiThread{compose.activity.items.clear();compose.activity.save()}
   show{WidgetsScreen(compose.activity,0,onBack={})}
   val widgetList=compose.onNodeWithTag("widget_market_list")
   compose.onNodeWithTag("widget_tab_built_in").performClick()
   widgetList.performScrollToNode(hasContentDescription("Add Quick apps widget"))
   compose.onNodeWithContentDescription("Add Quick apps widget").performClick()
   Assert.assertTrue(compose.activity.items.any{it.kind=="quick_apps"})
   compose.onNodeWithTag("widget_tab_built_in").performClick()
   widgetList.performScrollToNode(hasContentDescription("Add Search bar widget"))
   compose.onNodeWithContentDescription("Add Search bar widget").performClick()
   Assert.assertTrue(compose.activity.items.any{it.kind=="search_bar"})
   compose.onNodeWithTag("widget_tab_built_in").performClick()
   widgetList.performScrollToNode(hasText("Quick apps"))
   compose.onNodeWithText("Quick apps").assertExists()
   widgetList.performScrollToNode(hasText("Search bar"))
   compose.onNodeWithText("Search bar").assertExists()
   widgetList.performScrollToNode(hasText("Row of dock and recent apps"))
   compose.onNodeWithText("Row of dock and recent apps").assertExists()
   widgetList.performScrollToNode(hasText("Quick search shortcut"))
   compose.onNodeWithText("Quick search shortcut").assertExists()
  }finally{compose.runOnUiThread{val a=compose.activity;a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun productivityWidgetsCanBeAddedAndKeepTheirIndividualSettings(){
  val a=compose.activity;val original=a.items.toList()
  try{
   compose.runOnUiThread{a.items.clear();a.save()}
   show{WidgetsScreen(a,0,onBack={})}
   compose.onNodeWithTag("widget_tab_built_in").performClick()
   compose.waitForIdle()
   val widgetList=compose.onNodeWithTag("widget_market_list")
   widgetList.performScrollToNode(hasContentDescription("Add Countdown widget"))
   compose.onNodeWithContentDescription("Add Countdown widget").performClick()
   compose.waitForIdle()
   widgetList.performScrollToNode(hasContentDescription("Add Quick note widget"))
   compose.onNodeWithContentDescription("Add Quick note widget").performClick()
   compose.waitForIdle()
   widgetList.performScrollToNode(hasContentDescription("Add Focus timer widget"))
   compose.onNodeWithContentDescription("Add Focus timer widget").performClick()
   compose.runOnUiThread{
    a.items.first{it.kind=="timer"}.let{a.updateProductivityWidgetSettings(it.id,"timer",TimerWidgetSettings(title="Study",durationSeconds=45*60L,remainingSeconds=45*60L).toJson().toString())}
    a.items.first{it.kind=="countdown"}.let{a.updateProductivityWidgetSettings(it.id,"countdown",CountdownWidgetSettings("Launch day",1_900_000_000_000L).toJson().toString())}
    a.items.first{it.kind=="quick_note"}.let{a.updateProductivityWidgetSettings(it.id,"quick_note",QuickNoteWidgetSettings("Reminder","Pack the charger").toJson().toString())}
   }
   Assert.assertEquals("Study",TimerWidgetSettings.fromJson(a.items.first{it.kind=="timer"}.settingsJson).title)
   Assert.assertEquals("Launch day",CountdownWidgetSettings.fromJson(a.items.first{it.kind=="countdown"}.settingsJson).title)
   Assert.assertEquals("Pack the charger",QuickNoteWidgetSettings.fromJson(a.items.first{it.kind=="quick_note"}.settingsJson).note)
   val saved=a.getSharedPreferences("launcher",0).getString("workspace_v2","")
   Assert.assertTrue(saved.orEmpty().contains("quick_note"))
  }finally{compose.runOnUiThread{a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun productivitySettingsPersistAndExposeDateAndVoiceActions(){
  val a=compose.activity;val original=a.items.toList()
  try{
   compose.runOnUiThread{
    a.items.clear()
    a.items.add(HomeItem("timer-settings","timer",w=2,h=2,settingsJson=TimerWidgetSettings().toJson().toString()))
    a.items.add(HomeItem("countdown-settings","countdown",w=2,h=2,settingsJson=CountdownWidgetSettings().toJson().toString()))
    a.items.add(HomeItem("note-settings","quick_note",w=4,h=2,settingsJson=QuickNoteWidgetSettings().toJson().toString()))
    a.save()
   }
   val timer=a.items.first{it.kind=="timer"}
   show{TimerWidgetSettingsPage(a,timer,onBack={})}
   compose.onNodeWithTag("timer_widget_title").performTextClearance()
   compose.onNodeWithTag("timer_widget_title").performTextInput("Study")
   Assert.assertEquals("Study",TimerWidgetSettings.fromJson(a.items.first{it.kind=="timer"}.settingsJson).title)
   val countdown=a.items.first{it.kind=="countdown"}
   show{CountdownWidgetSettingsPage(a,countdown,onBack={})}
   compose.onNodeWithText("Choose date and time").assertExists()
   val note=a.items.first{it.kind=="quick_note"}
   show{QuickNoteWidgetSettingsPage(a,note,onBack={})}
   compose.onNodeWithTag("quick_note_widget_body").performTextInput("Remember the meeting")
   compose.onNodeWithText("Dictate note",substring=true).assertExists()
   Assert.assertEquals("Remember the meeting",QuickNoteWidgetSettings.fromJson(a.items.first{it.kind=="quick_note"}.settingsJson).note)
  }finally{compose.runOnUiThread{a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun hiddenAppProtectionKeepsViewConcealedOnFailureAndResetsEachSession(){
  val a=compose.activity;val originalConfig=a.drawerConfig;val originalHidden=a.hiddenApps.toList();val app=a.apps.first();val authCalls=java.util.concurrent.atomic.AtomicInteger()
  try{
   compose.runOnUiThread{a.drawerConfigChanged{AppDrawerConfig(protectHiddenApps=true)};a.hiddenApps.clear();a.hiddenApps.add(app.key);a.hiddenAppsAuthOverride={result->authCalls.incrementAndGet();result(false)}}
   show{
    MaterialTheme{
     var open by remember{mutableStateOf(true)}
     Box(Modifier.fillMaxSize()){
      Drawer(a,isOpen=open,onBack={open=false},onLaunch={},onHold={},onSearchEverything={},onOpenSettings={},onDrawerDrag={},onDrawerDragEnd={})
      Button(onClick={open=false},modifier=Modifier.align(Alignment.TopStart)){Text("End session")}
      Button(onClick={open=true},modifier=Modifier.align(Alignment.TopEnd)){Text("Start session")}
     }
    }
   }
   compose.onNodeWithTag("drawer_category_hidden").performScrollTo().performClick()
   Assert.assertFalse(compose.onAllNodesWithText(app.label).fetchSemanticsNodes().isNotEmpty())
   Assert.assertEquals(1,authCalls.get())
   repeat(5){compose.onNodeWithTag("drawer_pages").performTouchInput{swipeLeft()};compose.waitForIdle()}
   compose.onNodeWithText("Hidden apps are locked").assertExists()
   compose.runOnUiThread{a.hiddenAppsAuthOverride={result->authCalls.incrementAndGet();result(true)}}
   compose.onNodeWithTag("unlock_hidden_apps").performClick()
   compose.waitUntil(5000){compose.onAllNodesWithText("Hidden apps are locked").fetchSemanticsNodes().isEmpty()}
   val hiddenListTag=if(a.drawerConfig.viewMode==DrawerViewMode.LIST)"drawer_list" else "drawer_grid"
   compose.onNodeWithTag(hiddenListTag).performScrollToNode(hasTestTag("drawer_app_${app.key}"))
   compose.onNodeWithTag("drawer_app_${app.key}").assertExists()
   compose.onNodeWithText("End session").performClick()
   compose.onNodeWithText("Start session").performClick()
   compose.runOnUiThread{a.hiddenAppsAuthOverride={result->authCalls.incrementAndGet();result(false)}}
   compose.onNodeWithTag("drawer_category_hidden").performScrollTo().performClick()
   Assert.assertEquals(3,authCalls.get())
   Assert.assertFalse(compose.onAllNodesWithText(app.label).fetchSemanticsNodes().isNotEmpty())
   repeat(5){compose.onNodeWithTag("drawer_pages").performTouchInput{swipeLeft()};compose.waitForIdle()}
   compose.onNodeWithText("Hidden apps are locked").assertExists()
  }finally{
   compose.runOnUiThread{a.hiddenAppsAuthOverride=null;a.drawerConfigChanged{originalConfig};a.hiddenApps.clear();a.hiddenApps.addAll(originalHidden);a.save()}
  }
 }
 @Test fun settingsSeparateLauncherControlsFromWallpaperAndWidgets(){
  val a=compose.activity
  compose.runOnUiThread{a.installedKabirUiModules=emptySet()}
  show{SettingsScreen(a,{},{},{},{})}
  compose.onNodeWithText("Daily Dashboard").assertDoesNotExist()
  compose.onNodeWithText("Customize clock & weather").assertDoesNotExist()
  compose.onNodeWithText("Browse Wallpaper Market").assertDoesNotExist()
  compose.onNodeWithText("Features").assertExists()
  compose.onNodeWithText("KabirUI Market").assertDoesNotExist()
  compose.onNodeWithText("Wallpapers").assertExists()
  compose.onNodeWithText("Wallpaper Market").assertDoesNotExist()
  picture("settings")
  compose.onNodeWithText("Quick search").performScrollTo().performClick()
  compose.onNodeWithTag("page_title").assertTextEquals("Quick search")
  compose.onNodeWithText("Result types").performScrollTo().performClick()
  compose.onNodeWithText("Device settings").assertExists()
  compose.onNodeWithContentDescription("Back").performClick()
  compose.onNodeWithText("Result types").assertExists()
  compose.onNodeWithContentDescription("Back").performClick()
  compose.onNodeWithText("Icons").performScrollTo().performClick()
  compose.onNodeWithText("Icon shape").performClick()
  compose.onNodeWithText("Circle").assertExists()
  compose.onNodeWithText("Choose a folder to search").assertDoesNotExist()
  picture("icon-shape")
 }
 @Test fun settingsEnableOpenAndConfirmTurningOffAFeature(){
  val a = compose.activity
  val original = a.installedKabirUiModules
  val id = "today_page"
  try {
   compose.runOnUiThread {
    a.installedKabirUiModules = emptySet()
    a.getSharedPreferences("launcher", 0).edit().remove(KabirUiFeatureModules.PREF_KEY).apply()
   }
   show { SettingsScreen(a, {}, {}, {}, {}, initialPage = SettingsPage.FEATURES) }
   val toggle = compose.onNodeWithTag("settings_feature_toggle_$id")
   val open = compose.onNodeWithTag("settings_feature_open_$id")
   toggle.performScrollTo().assertIsOff()
   open.assertDoesNotExist()
   toggle.performClick().assertIsOn()
   Assert.assertTrue(a.isKabirUiModuleInstalled(id))
   open.performScrollTo().performClick()
   compose.onNodeWithTag("page_title").assertTextEquals("Google News")
   compose.onNodeWithContentDescription("Back").performClick()
   compose.onNodeWithTag("page_title").assertTextEquals("Features")
   toggle.performScrollTo().performClick()
   compose.onNodeWithText("Keep enabled").performClick()
   toggle.assertIsOn()
   toggle.performClick()
   compose.onNodeWithTag("settings_feature_disable_$id").performClick()
   compose.waitUntil(5000) { !a.isKabirUiModuleInstalled(id) }
   toggle.assertIsOff()
   open.assertDoesNotExist()
   Assert.assertFalse(a.isKabirUiModuleInstalled(id))
   Assert.assertFalse(KabirUiFeatureModules.drawerApps(a.installedKabirUiModules).any { it.key == KabirUiFeatureModules.appKey(id) })
  } finally {
   compose.runOnUiThread {
    a.installedKabirUiModules = original
    a.getSharedPreferences("launcher", 0).edit()
     .putString(KabirUiFeatureModules.PREF_KEY, KabirUiFeatureModules.encode(original)).apply()
   }
  }
 }
 @Test fun drawerStartsWithInstalledAppsAndExpandsKabirUiTools(){
  val a=compose.activity
  val launched=mutableListOf<String>()
  val managed=mutableListOf<String>()
  show{
   Drawer(
    a, true, {}, {}, {}, {}, {}, {}, {},
    kabirApps=KabirUiFeatureModules.drawerApps(a.installedKabirUiModules),
    onKabirApp={launched+=it.key},
    onKabirHold={managed+=it.key}
   )
  }
  val tools = compose.onNodeWithTag("drawer_kabirui_apps_toggle")
  val today = compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.appKey("today_page")}")
  tools.assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
  today.assertDoesNotExist()
  compose.onNodeWithTag("drawer_app_${a.apps.first().key}").assertIsDisplayed()
  scrollToKabirApp("settings")
  tools.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.MARKET_KEY}").assertDoesNotExist()
  scrollToKabirApp("wallpaper_market")
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.WALLPAPER_MARKET_KEY}").assertExists()
  picture("kabirui-apps")
  scrollToKabirApp("today_page")
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.appKey("today_page")}").performClick()
  Assert.assertEquals(listOf(KabirUiFeatureModules.appKey("today_page")),launched)
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.appKey("today_page")}").performTouchInput{longClick()}
  Assert.assertEquals(listOf(KabirUiFeatureModules.appKey("today_page")),managed)
  tools.performClick()
  today.assertDoesNotExist()
 }

 @Test fun removedStandaloneAppsStayOutOfDrawerRoutes(){
  val drawerIds=KabirUiFeatureModules.drawerApps(KabirUiFeatureModules.ids.toSet())
   .mapNotNull{KabirUiFeatureModules.idForAppKey(it.key)}
  Assert.assertTrue(KabirUiFeatureModules.drawerShortcutIds.isEmpty())
  Assert.assertFalse("App Pairs must not have a drawer route",drawerIds.contains("app_pairs"))
  Assert.assertNull(KabirUiFeatureModules.featureFor("app_pairs"))
 }
 @Test fun everydayKabirUiAppsAppearBeforeGeneralStudioTools(){
  val apps=KabirUiFeatureModules.drawerApps(KabirUiFeatureModules.ids.toSet())
  val ids=apps.mapNotNull{KabirUiFeatureModules.idForAppKey(it.key)}
  Assert.assertEquals(listOf("today_page","home_modes","universal_font"),ids.take(3))
  Assert.assertTrue(ids.none { it in KabirUiFeatureModules.retiredAppIds })
  Assert.assertFalse(ids.any { it in KabirUiFeatureModules.retiredWidgetKinds })
  Assert.assertTrue(apps.takeLast(2).map{it.key}.containsAll(listOf(KabirUiFeatureModules.SETTINGS_KEY,KabirUiFeatureModules.WALLPAPER_MARKET_KEY)))
 }
 @Test fun upgradeRemovesSavedAppPairsAndOldDrawerOptIn(){
  val prefs=compose.activity.getSharedPreferences("launcher",0)
  prefs.edit().putString("kabir_app_pairs_v1", "[{\"name\":\"Work\"}]")
   .putString(KabirUiFeatureModules.PREF_KEY, "[\"app_pairs\",\"today_page\"]").commit()
  NativeSettingsMigration.apply(compose.activity)
  Assert.assertFalse("Legacy app-pair records must be erased on upgrade",prefs.contains("kabir_app_pairs_v1"))
  Assert.assertEquals(setOf("today_page"),KabirUiFeatureModules.decode(prefs.getString(KabirUiFeatureModules.PREF_KEY,null)))
 }
 @Test fun deviceBatteryTrioKeepsUnsupportedAccessoryLevelsHonest(){
  show{BatteryTrioWidget(compose.activity,Modifier.fillMaxSize(),preview=true)}
  compose.onNodeWithText("Phone").assertExists()
  compose.onNodeWithText("Watch Ultra").assertExists()
  compose.onNodeWithText("Earbuds").assertExists()
  compose.onNodeWithContentDescription("Watch Ultra battery",substring=true).assertExists()
  compose.onNodeWithContentDescription("Earbuds battery",substring=true).assertExists()
  picture("device-battery-trio")
 }
 @Test fun deviceBatterySettingsOfferTheNothingCompanionApp(){
  show{BatteryTrioSettingsScreen(compose.activity,back={})}
  compose.onNodeWithText("Open Nothing X").assertExists()
 }
 @Test fun batteryTrioRecognizesOnlySupportedAccessoryTargets(){
  Assert.assertEquals("watch",batteryTrioTarget("Kabir's Galaxy Watch Ultra"))
  Assert.assertEquals("watch",batteryTrioTarget("SM-L705F"))
  Assert.assertEquals("earbuds",batteryTrioTarget("Nothing Ear (a)"))
  Assert.assertNull(batteryTrioTarget("Galaxy Buds3 Pro"))
  Assert.assertNull(batteryTrioTarget("Galaxy Buds4 Pro"))
  Assert.assertNull(batteryTrioTarget("Nothing Ear (2)"))
 }
 @Test fun kabirUiManageMenuRoutesToFeatureSettings(){
  val a=compose.activity
  val managed=java.util.concurrent.CopyOnWriteArrayList<String>()
  val app=KabirUiFeatureModules.drawerApps(setOf("home_modes")).first{it.key==KabirUiFeatureModules.appKey("home_modes")}
  show{
   MaterialTheme{
    AppManagePopup(a,app,androidx.compose.ui.geometry.Rect(90f,90f,160f,150f),null,{}, {}, {},onKabirManage={id->managed.add(id)})
   }
  }
  compose.onNodeWithTag("app_manage_popup_content").performScrollToNode(hasTestTag("kabirui_manage_features_home_modes"))
  compose.onNodeWithTag("kabirui_manage_features_home_modes").assertIsDisplayed().performClick()
  compose.waitUntil(10000){managed.toList()==listOf("home_modes")}
  Assert.assertEquals(listOf("home_modes"),managed.toList())
 }
 @Test fun wallpaperMarketIsDefaultInstalledAndOpensFromKabirUiApps(){
  val coreApps=KabirUiFeatureModules.drawerApps(emptySet())
  Assert.assertEquals(listOf(KabirUiFeatureModules.SETTINGS_KEY,KabirUiFeatureModules.WALLPAPER_MARKET_KEY),coreApps.map{it.key})
  Assert.assertEquals("Wallpaper Market",coreApps.last().label)
  Assert.assertEquals("KabirUI Settings",coreApps.first().label)
  Assert.assertTrue(KabirUiFeatureModules.isVirtualAppKey(KabirUiFeatureModules.WALLPAPER_MARKET_KEY))
  val opened=mutableListOf<String>()
  show{MaterialTheme{AppManagePopup(compose.activity,coreApps.last(),androidx.compose.ui.geometry.Rect(90f,90f,160f,150f),null,{}, {}, {},onKabirOpen={opened+=it})}}
  compose.onNodeWithTag("kabirui_manage_open_wallpaper_market").performClick()
  compose.waitForIdle()
  Assert.assertEquals(listOf(KabirUiFeatureModules.WALLPAPER_MARKET_ID),opened)
 }
 @Test fun allOptionalFeaturesOpenTheirSettings(){
  val a = compose.activity
  show { SettingsScreen(a, {}, {}, {}, {}) }
  compose.onNodeWithText("Features").performScrollTo().performClick()
  compose.onNodeWithTag("page_title").assertTextEquals("Features")
  val destinations = mapOf("today_page" to "Google News", "home_modes" to "Home Modes", "universal_font" to "Font")
  Assert.assertEquals(KabirUiFeatureModules.ids.toSet(), destinations.keys)
  destinations.forEach { (id, title) ->
   compose.onNodeWithTag("settings_feature_toggle_$id").performScrollTo().assertIsOn()
   compose.onNodeWithTag("settings_feature_open_$id").performScrollTo().performClick()
   compose.onNodeWithTag("page_title").assertTextEquals(title)
   compose.onNodeWithContentDescription("Back").performClick()
   compose.onNodeWithTag("page_title").assertTextEquals("Features")
  }
 }
 @Test fun settingsOpenFullPresetEditorsWithoutPlugins(){
  val a=compose.activity
  compose.runOnUiThread{a.installedKabirUiModules=emptySet()}
  show{SettingsScreen(a,{},{},{},{})}
  compose.onNodeWithTag("settings_page_scroll").performScrollToNode(hasText("Saved looks", substring = false))
  compose.onNodeWithText("Saved looks", substring = false).performClick()
  listOf("Home grid" to "layout_studio","App drawer" to "drawer_studio","Icons" to "icon_studio","Quick search" to "search_studio","Gestures" to "gesture_studio","Accessibility" to "accessibility_kit").forEach{(title,id)->
   compose.onNodeWithTag("settings_page_scroll").performScrollToNode(hasText(title, substring = false))
   compose.onNodeWithText(title, substring = false).performClick()
   android.util.Log.i("PresetNavTest", "Opening $title ($id)")
   try {
    compose.waitUntil(20_000){compose.onAllNodesWithTag("studio_profiles_$id").fetchSemanticsNodes().isNotEmpty()}
   } catch (error: Throwable) {
    val hierarchy = runCatching { compose.onRoot(useUnmergedTree = true).printToString() }.getOrDefault("<semantics tree unavailable>")
    throw AssertionError("Settings did not open the '$title' editor ($id). Current UI:\n$hierarchy", error)
   }
   android.util.Log.i("PresetNavTest", "Opened $title ($id)")
   compose.onNodeWithTag("studio_profiles_$id").assertExists()
   compose.onNodeWithText("Adjust individual settings").assertIsDisplayed()
   picture("settings-preset-$id")
   compose.onNodeWithContentDescription("Back").performClick()
  }
 }
 @Test fun nativeStylesAndFontsAreAccessibleWithoutInstallingApps(){
  val a=compose.activity
  compose.runOnUiThread{a.installedKabirUiModules=emptySet()}
  show{SettingsScreen(a,{},{},{},{})}
  compose.onNodeWithText("Font").assertExists()
  compose.onNodeWithText("Saved looks").performScrollTo().performClick()
  compose.onNodeWithText("Home grid").performClick()
  compose.onNodeWithTag("studio_profiles_layout_studio").assertExists()
 }
 @Test fun customizationControlsAreNativeSettings(){
  show{SettingsScreen(compose.activity,{},{},{},{})}
  listOf("Motion","Home screen","App drawer","Icons","Quick search","Gestures","Accessibility","Performance","Font","Google News","Home Modes","Wallpapers","Features","About & support").forEach{
   compose.onNodeWithTag("settings_page_scroll").performScrollToNode(hasText(it, substring = false))
   compose.onNodeWithText(it).assertExists()
  }
  compose.onNodeWithText("Adaptive Home").assertDoesNotExist()
  compose.onNodeWithText("Backup & transfer").assertExists()
  compose.onNodeWithText("Saved looks").assertExists()
  compose.onNodeWithText("Wallpaper Market").assertDoesNotExist()
 }
 @Test fun marketAppsAreListedOnSettingsRoot(){
  show{SettingsScreen(compose.activity,{},{},{},{})}
  listOf("Google News","Home Modes","Font").forEach{
   compose.onNodeWithTag("settings_page_scroll").performScrollToNode(hasText(it, substring = false))
   compose.onNodeWithText(it).assertExists()
  }
  compose.onNodeWithText("Adaptive Home").assertDoesNotExist()
 }
 @Test fun guidedFlowKeepsChoicesInADraftAndHasOneQuestionPerPage(){
  val original=compose.activity.iconConfig
  val originalNewsTopic=compose.activity.todayNewsTopic
  show{HomeSetup(compose.activity)}
  compose.onNodeWithText("Enable usage access").assertDoesNotExist()
  compose.onNodeWithText("Start guided setup").performClick()
  compose.onNodeWithTag("page_title").assertTextEquals("Pick your apps")
  compose.onNodeWithText("Choose what to show on your Today page").assertDoesNotExist()
  Assert.assertEquals("Home setup leaves Google News settings untouched",originalNewsTopic,compose.activity.todayNewsTopic)
  compose.onAllNodesWithText("Pick your most-used apps").onFirst().assertExists()
  compose.onNodeWithTag("setup_suggestions_scroll").performScrollToNode(hasText("Choose myself"))
  compose.onNodeWithText("Choose myself").assertIsDisplayed().performClick()
  compose.onNodeWithTag("setup_app_selection_list").assertIsDisplayed()
  if(compose.activity.resources.configuration.screenWidthDp>=600&&compose.activity.resources.configuration.screenHeightDp<600){
   compose.onNodeWithText("Search apps").assertIsDisplayed()
   compose.onNodeWithText("All apps").assertIsDisplayed()
   compose.onAllNodesWithTag("setup_first_app_row").onFirst().assertIsDisplayed()
  }
  picture("setup-app-selection")
  Assert.assertEquals("Setup must not change saved icon settings before confirmation",original,compose.activity.iconConfig)
 }
 @Test fun wallpaperManagementLivesBehindTheHomeWallpaperHub(){
  val a=compose.activity;val old=a.wallpaperStyle
  try{
   compose.runOnUiThread{a.wallpaperStyle=6}
   show{WallpaperHub(a,{})}
   compose.onNodeWithText("Change wallpaper").performClick()
   compose.onNodeWithText("Wallpaper Market").assertExists()
   compose.onNodeWithText("Dusk").assertExists()
   picture("wallpaper-market")
  }finally{compose.runOnUiThread{a.wallpaperStyle=old}}
 }
 @Test fun photoPickerContentUriStagesAnImageForTheActiveHomeMode(){
  val a=compose.activity;val modeId=a.activeHomeModeId;val pending=a.pendingWallpaperPhotoFile(modeId)
  val oldPending=pending.takeIf{it.isFile}?.readBytes();val fixture=File(a.cacheDir,"wallpaper-import-fixture.jpg")
  var sourceUri:android.net.Uri?=null
  val bitmap=android.graphics.Bitmap.createBitmap(600,900,android.graphics.Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.rgb(52,86,112))}
  try{
   if(android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.Q){
    val values=android.content.ContentValues().apply{
     put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,"kabirui-photo-picker-${System.currentTimeMillis()}.jpg")
     put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/jpeg")
     put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,"${android.os.Environment.DIRECTORY_PICTURES}/KabirUITest")
     put(android.provider.MediaStore.Images.Media.IS_PENDING,1)
    }
    sourceUri=a.contentResolver.insert(android.provider.MediaStore.Images.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY),values)
    Assert.assertNotNull("A fixture image should be writable to the emulator's MediaStore",sourceUri)
    a.contentResolver.openOutputStream(sourceUri!!)?.use{Assert.assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it))}?:error("Could not write fixture image")
    val ready=android.content.ContentValues().apply{put(android.provider.MediaStore.Images.Media.IS_PENDING,0)}
    a.contentResolver.update(sourceUri!!,ready,null,null)
   }else{
    fixture.outputStream().use{Assert.assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it))}
    sourceUri=android.net.Uri.fromFile(fixture)
   }
   val imported=PersonalWallpaper.stage(a,sourceUri?:error("Fixture image URI was not created"),modeId)
   Assert.assertEquals(pending,imported)
   Assert.assertTrue("Imported image should be a non-empty WebP file",imported.length()>12)
   Assert.assertNotNull("Imported photo must be preview-decodable",PersonalWallpaper.decodePreview(imported))
  }finally{
   bitmap.recycle();sourceUri?.let{runCatching{a.contentResolver.delete(it,null,null)}};fixture.delete();pending.delete()
   if(oldPending!=null){pending.parentFile?.mkdirs();pending.writeBytes(oldPending)}
  }
 }
 @Test fun wallpaperStudioShowsHomePreviewAndEditingControls(){
  val a=compose.activity
  val pending=a.pendingWallpaperPhotoFile()
  val oldPending=pending.takeIf{it.isFile}?.readBytes()
  try{
   pending.parentFile?.mkdirs()
   val source=android.graphics.Bitmap.createBitmap(720,1280,android.graphics.Bitmap.Config.ARGB_8888)
   android.graphics.Canvas(source).apply{
    drawColor(android.graphics.Color.rgb(52,86,112))
    val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.rgb(111,158,119)}
    drawCircle(470f,420f,330f,paint)
   }
   pending.outputStream().use{source.compress(android.graphics.Bitmap.CompressFormat.WEBP,90,it)}
   source.recycle()
   show{
    var selected by remember{mutableIntStateOf(PersonalWallpaper.STYLE)}
    WallpaperMarketContent(a,selected,{selected=it},{_,_->},onPickPhoto={})
   }
   compose.waitUntil(10000){compose.onAllNodesWithTag("wallpaper_studio_preview").fetchSemanticsNodes().isNotEmpty()}
   compose.onNodeWithText("Wallpaper Studio").assertExists()
   compose.onNodeWithText("Zoom").assertExists()
   compose.onNodeWithTag("wallpaper_studio_zoom").assertExists()
   compose.onNodeWithTag("wallpaper_studio_dim").assertExists()
   val tabletLayout = a.resources.configuration.screenWidthDp >= 720 && a.resources.configuration.screenHeightDp >= 480
   val compactLayout = !tabletLayout && a.resources.configuration.screenHeightDp <= 420
   if(tabletLayout){
    compose.onNodeWithTag("wallpaper_studio_tablet_layout").assertIsDisplayed()
    val frame=compose.onNodeWithTag("wallpaper_studio_tablet_layout").fetchSemanticsNode().boundsInRoot
    val preview=compose.onNodeWithTag("wallpaper_studio_preview").fetchSemanticsNode().boundsInRoot
    Assert.assertTrue("Tablet wallpaper preview should stay inside the sticky-action content area",preview.top>=frame.top&&preview.bottom<=frame.bottom)
   }
   if(compactLayout){
    compose.onNodeWithTag("wallpaper_studio_compact_layout").assertIsDisplayed()
    val frame=compose.onNodeWithTag("wallpaper_studio_compact_layout").fetchSemanticsNode().boundsInRoot
    val preview=compose.onNodeWithTag("wallpaper_studio_preview").fetchSemanticsNode().boundsInRoot
    Assert.assertTrue("Compact wallpaper preview should stay fully above the sticky Apply action",preview.top>=frame.top&&preview.bottom<=frame.bottom)
   }
   picture(if(tabletLayout)"wallpaper-studio-tablet" else if(compactLayout)"wallpaper-studio-compact" else "wallpaper-studio")
   compose.onNodeWithTag("wallpaper_tone_warm").performScrollTo().performClick()
   compose.onNodeWithText("Natural").assertExists()
  }finally{
   pending.delete()
   if(oldPending!=null){pending.parentFile?.mkdirs();pending.writeBytes(oldPending)}
  }
 }
 @Test fun wallpaperStudioRendersCropToneAndDimWhilePreservingTheOriginal(){
  val a=compose.activity;val modeId=a.activeHomeModeId
  val pending=a.pendingWallpaperPhotoFile(modeId);val sourceFile=PersonalWallpaper.sourceFile(a,modeId)
  val oldPending=pending.takeIf{it.isFile}?.readBytes();val oldSource=sourceFile.takeIf{it.isFile}?.readBytes()
  try{
   pending.parentFile?.mkdirs()
   val original=android.graphics.Bitmap.createBitmap(400,800,android.graphics.Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.WHITE)}
   pending.outputStream().use{Assert.assertTrue(original.compress(android.graphics.Bitmap.CompressFormat.WEBP,100,it))};original.recycle()
   val settings=WallpaperStudioSettings(zoom=1.2f,dim=.2f,tone="warm")
   val expected=wallpaperCropBounds(400,800,a.resources.displayMetrics.widthPixels.toFloat()/a.resources.displayMetrics.heightPixels,settings)
   PersonalWallpaper.renderStudio(a,modeId,settings)
   val rendered=android.graphics.BitmapFactory.decodeFile(pending.absolutePath)!!
   Assert.assertEquals(expected.width,rendered.width);Assert.assertEquals(expected.height,rendered.height)
   Assert.assertTrue("Tone and dim controls should affect the applied pixels",android.graphics.Color.blue(rendered.getPixel(rendered.width/2,rendered.height/2))<230)
   rendered.recycle()
   val untouched=android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath)!!
   Assert.assertEquals(400,untouched.width);Assert.assertEquals(800,untouched.height)
   Assert.assertTrue(android.graphics.Color.blue(untouched.getPixel(untouched.width/2,untouched.height/2))>245)
   untouched.recycle()
  }finally{
   pending.delete();sourceFile.delete()
   if(oldPending!=null){pending.parentFile?.mkdirs();pending.writeBytes(oldPending)}
   if(oldSource!=null){sourceFile.parentFile?.mkdirs();sourceFile.writeBytes(oldSource)}
  }
 }
 @Test fun wallpaperMarketDetailsOwnResolutionAndReturnToGallery(){
  val a=compose.activity
  RemoteWallpapers.restoreCache(a)
  val wallpaper=RemoteWallpapers.entries.firstOrNull{it.id>0}?:error("No remote wallpapers are available")
  val resolutionIndex=wallpaperResolutions.indices.firstOrNull{RemoteWallpapers.hasResolution(wallpaper.id,it)}?:error("No available resolution for ${wallpaper.name}")
  val selected=mutableIntStateOf(-1)
  val resolution=mutableIntStateOf(resolutionIndex)
  show{WallpaperMarketContent(a,selected.intValue,{selected.intValue=it},{id,_->selected.intValue=id},resolution=resolution.intValue,onResolution={resolution.intValue=it},footer={PremiumButton("Continue",{})})}
  val compactLandscape=compose.activity.resources.configuration.screenWidthDp>=600 && compose.activity.resources.configuration.screenHeightDp<600
  val wallpaperTile=compose.onNodeWithTag("wallpaper_tile_${wallpaper.id}")
  compose.waitUntil(10000){compose.onAllNodesWithTag("wallpaper_tile_${wallpaper.id}").fetchSemanticsNodes().isNotEmpty()}
  wallpaperTile.assertHasClickAction()
  wallpaperTile.performScrollTo().performTouchInput{click()}
  compose.waitUntil(5000){compose.onAllNodesWithText("Resolution").fetchSemanticsNodes().isNotEmpty()}
  val resolutionLink=compose.onNodeWithText("Resolution")
  if(compactLandscape)resolutionLink.assertIsDisplayed().performClick()else resolutionLink.performScrollTo().performClick()
  picture("wallpaper-resolution")
  val resolutionLabel=wallpaperResolutions[resolutionIndex].label
  val resolutionOption=compose.onNodeWithText(resolutionLabel)
  if(compactLandscape){
   resolutionOption.assertIsDisplayed().performClick()
  }else{
   resolutionOption.performScrollTo().performClick()
  }
  Assert.assertEquals(resolutionIndex,resolution.value)
  compose.onNodeWithContentDescription("Back").performClick()
  val apply=compose.onNodeWithTag("wallpaper_apply_selected").assert(hasAnyAncestor(hasTestTag("wallpaper_selected_preview")))
  if(compactLandscape)apply.assertIsDisplayed().performClick()else apply.performScrollTo().performClick()
  compose.onNodeWithText("Selected").assertExists()
  picture("wallpaper-market")
 }
 @Test fun wallpaperCatalogRemainsVisibleOnShortWideDisplays(){
  val config=compose.activity.resources.configuration
   if(config.screenWidthDp<600 || config.screenHeightDp>=600)return
  val a=compose.activity
  show{var selected by remember{mutableIntStateOf(-1)};WallpaperMarketContent(a,selected,{selected=it},{id,_->selected=id},onPickPhoto={},footer={PremiumButton("Apply wallpaper",{})})}
  compose.waitUntil(10000){compose.onAllNodesWithTag("wallpaper_tile_0").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithTag("wallpaper_search").assertIsDisplayed()
  compose.onNodeWithText("Keep current").assertIsDisplayed()
  compose.onNodeWithTag("wallpaper_catalog_grid").assertIsDisplayed()
  compose.onNodeWithTag("wallpaper_tile_0").assertIsDisplayed()
 }
 @Test fun clockEditorHasFocusedPagesAndDraftPreview(){
  val original=compose.activity.clockConfig
  show{var c by remember{mutableStateOf(original)};ClockSettings(compose.activity,{},onContinue={},config=c,onConfigChange={c=it})}
  compose.onNodeWithText("Time format").assertExists()
  compose.onNodeWithText("24-hour time").performClick()
  Assert.assertEquals(original,compose.activity.clockConfig)
  show{ClockSettings(compose.activity,{})}
  compose.onNodeWithText("Weather").performClick()
  compose.onNodeWithText("Choose a city").assertExists()
  compose.onNodeWithText("Device location").assertDoesNotExist()
  compose.onNodeWithText("IP address").assertDoesNotExist()
  picture("clock-weather")
 }
}

