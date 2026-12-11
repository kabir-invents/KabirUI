package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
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
  compose.runOnUiThread{val a=compose.activity;resetSettingsNavigationState(a);a.power=0;a.systemMotionDisabled=true;a.legalConsentAccepted=true;a.defaultLauncherGatePending=false;a.getSharedPreferences("launcher",0).edit().putString("legal_consent_revision", LEGAL_CONSENT_REVISION).putBoolean("default_launcher_pending",false).apply();KabirUiFeatureModules.ids.forEach(a::installKabirUiModule);a.completeOnboarding()}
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
 private fun savePicture(name:String, bitmap:android.graphics.Bitmap){
  val file=File(compose.activity.getExternalFilesDir(null),"redesign-$name.png")
  file.outputStream().use{check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))}
 }
 private fun picture(name:String){
  val bitmap=runCatching{compose.onRoot().captureToImage().asAndroidBitmap()}
   .getOrElse{InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?:throw it}
  savePicture(name,bitmap)
 }
 private fun pictureForegroundWindow(name:String){
  val ui=InstrumentationRegistry.getInstrumentation().uiAutomation
  compose.waitUntil(timeoutMillis=12_000){
   ui.dismissPixelLauncherAnr()
   val window=ui.rootInActiveWindow
   window!=null && window.packageName?.toString()==compose.activity.packageName
  }
  val bitmap=checkNotNull(ui.takeScreenshot()){ "Unable to capture foreground window: "+name }
  try{savePicture(name,bitmap)}finally{bitmap.recycle()}
 }
 private fun captureSettledQaHome(name:String){
  // Wait for the actual startup overlay to exit. A particular wallpaper
  // pixel may be dark even after the launcher is fully interactive.
  compose.waitUntil(timeoutMillis=20_000){
   compose.onAllNodesWithTag("startup_loading_screen",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
  }
  compose.onNodeWithTag("home_dock_slot_3",useUnmergedTree=true).assertIsDisplayed()
  pictureForegroundWindow(name)
 }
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

 @Test fun qaCapturePortraitStudios(){
  val a=compose.activity
  compose.runOnIdle{
   a.items.clear()
   a.locked=false
   a.wallpaperStyle=-1
   a.dismissWhatsNewBanner()
  }
  show{Launcher(a)}
  captureSettledQaHome("qa-studios-home")
  fun editHome(){
   compose.onRoot().performTouchInput{longClick(center)}
  }
  editHome()
  compose.onNodeWithText(uiString(R.string.settings_wallpapers)).performClick()
  compose.waitUntil(10000){compose.onAllNodesWithTag("wallpaper_hub_sample",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithText("Aurora preview").assertIsDisplayed()
  picture("qa-studios-wallpaper-hub")
  RemoteWallpapers.restoreCache(a)
  compose.onNodeWithText("Browse collection").performClick()
  compose.onNodeWithText("Wallpaper Market").assertExists()
  val gallery = compose.onNodeWithTag("wallpaper_catalog_grid")
  gallery.performScrollToNode(hasTestTag("wallpaper_tile_83"))
  compose.onNodeWithTag("wallpaper_tile_83").assertIsDisplayed()
  Thread.sleep(500)
  picture("qa-studios-wallpaper-collection")
  compose.onNodeWithTag("wallpaper_tile_83").performClick()
  compose.onNodeWithTag("wallpaper_market_detail_scroll").assertIsDisplayed()
  Thread.sleep(500)
  picture("qa-studios-wallpaper-detail")

  show{Launcher(a)}
  captureSettledQaHome("qa-studios-home")
  editHome()
  compose.onNodeWithText(uiString(R.string.widgets)).performClick()
  compose.onNodeWithTag("widget_search").performTextReplacement("battery")
  compose.runOnIdle {
   androidx.core.view.WindowInsetsControllerCompat(a.window, a.window.decorView)
    .hide(androidx.core.view.WindowInsetsCompat.Type.ime())
  }
  compose.waitUntil(10_000) { compose.runOnIdle {
   androidx.core.view.ViewCompat.getRootWindowInsets(a.window.decorView)
    ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == false
  } }
  compose.onNodeWithTag("widget_search").performTextReplacement("")
  compose.onNodeWithTag("widget_market_list").performScrollToNode(hasTestTag("widget_battery_preview_0"))
  pictureForegroundWindow("qa-studios-widget-store-full")
  compose.onNodeWithTag("widget_search").performTextReplacement("battery")
  compose.runOnIdle {
   androidx.core.view.WindowInsetsControllerCompat(a.window, a.window.decorView)
    .hide(androidx.core.view.WindowInsetsCompat.Type.ime())
  }
  val solidPreview = "widget_battery_preview_${WidgetStyleCatalog.SOLID_BATTERY_STYLE}"
  compose.onNodeWithTag("widget_market_list").performScrollToNode(hasTestTag(solidPreview))
  val pineTile = compose.onNodeWithTag("widget_battery_preview_0").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
  val classicTile = compose.onNodeWithTag("widget_battery_preview_${WidgetStyleCatalog.CLASSIC_BATTERY_STYLE}")
   .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
  val solidTile = compose.onNodeWithTag(solidPreview).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
  Assert.assertTrue("First row should hold two battery widgets", pineTile.left < classicTile.left && pineTile.top == classicTile.top)
  Assert.assertTrue("Solid Fill should start on the next row", solidTile.top >= pineTile.bottom)
  pictureForegroundWindow("qa-studios-widget-picker")
  compose.onNodeWithTag(solidPreview).performClick()
  compose.onNodeWithTag("${solidPreview}_add").assertIsDisplayed()
  pictureForegroundWindow("qa-studios-battery-overlay")

  show{SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={})}
  compose.onNodeWithTag("settings_search_input").performTextReplacement("animations")
  compose.onNodeWithText(a.getString(R.string.settings_animations)).performClick()
  compose.onNodeWithTag("motion_studio_live_preview").assertIsDisplayed()
  pictureForegroundWindow("qa-studios-motion")
  compose.onNodeWithTag("motion_preset_quick").performScrollTo().performClick().assertIsSelected()
  compose.onNodeWithTag("motion_studio_fine_tune").performScrollTo().performClick()
  compose.onNodeWithTag("motion_studio_duration_slider").performScrollTo().assertIsDisplayed()
  picture("qa-studios-motion-fine-tune")
 }
 @Test fun qaCaptureSettingsAndTools(){
  val a=compose.activity
  fun shot(name:String){compose.waitForIdle();Thread.sleep(130);picture("qa-$name")}
  val missing=mutableListOf<SettingsPage>()
  SettingsPage.entries.filter{it!=SettingsPage.IMPORT}.forEach{page->
   try {
    show{SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={},initialPage=page)}
    shot("settings-"+page.name.lowercase())
   }catch(e:Exception){missing+=page;android.util.Log.w("KabirQa","Missing settings "+page.name,e)}
  }
  show{WallpaperHub(a,onBack={})}
  compose.waitUntil(timeoutMillis=5_000){
   listOf("wallpaper_hub_selected","wallpaper_hub_sample").any{compose.onAllNodesWithTag(it,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
  }
  shot("wallpaper-hub")
  show{WallpaperMarketScreen(a,onBack={},onApplied={})};shot("wallpaper-market")
  show{ClockSettings(a,onBack={})};shot("clock-controls")
  show{ChangeLogScreen(a,onBack={})};shot("changelog")
  show{WidgetsScreen(a,0,onBack={})};shot("widget-picker")
  check(missing.isEmpty()){ "Settings captures missing: "+missing.joinToString() }
 }
 @Test fun qaCapturePineGlassStates(){
  val a=compose.activity
  val density=a.resources.displayMetrics.density
  val wallpaper=InstrumentationRegistry.getInstrumentation().context.assets.open("aurora.webp").use {
   checkNotNull(android.graphics.BitmapFactory.decodeStream(it)).asImageBitmap()
  }
  var fontScale by mutableFloatStateOf(.85f)
  var aurora by mutableStateOf(false)
  var activated by mutableIntStateOf(0)
  show{
   CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density,fontScale)){
    FocusedTheme(a){
     Surface(Modifier.fillMaxSize(),color=androidx.compose.ui.graphics.Color.Black){
      Box{
       if(aurora) Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
       androidx.compose.foundation.layout.Column(
        modifier=Modifier.align(Alignment.Center),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
       ){
        PineGlassButton(onClick={activated++},modifier=Modifier.testTag("glass_primary")){Text("Apply changes")}
        PineGlassSecondaryButton(onClick={},modifier=Modifier.testTag("glass_secondary")){Text("Preview layout")}
        PineGlassIconButton(onClick={},modifier=Modifier.testTag("glass_icon").semantics{contentDescription="Close preview"}){
         CloseGlyph(LocalContentColor.current)
        }
        PineGlassButton(onClick={error("Disabled button was activated")},enabled=false,modifier=Modifier.testTag("glass_disabled")){Text("Apply changes")}
       }
      }
     }
    }
   }
  }
  val primary=compose.onNodeWithTag("glass_primary").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
  compose.onNodeWithTag("glass_disabled").assertIsDisplayed().assertIsNotEnabled()
  compose.onNodeWithContentDescription("Close preview").assertIsDisplayed().assertHasClickAction()
  picture("qa-glass-black-small-text")
  primary.performTouchInput{down(center)}
  compose.waitForIdle()
  picture("qa-glass-black-pressed")
  primary.performTouchInput{up()}
  compose.runOnIdle{Assert.assertEquals(1,activated);fontScale=1.45f}
  picture("qa-glass-black-large-text")
  compose.runOnIdle{aurora=true}
  picture("qa-glass-aurora-large-text")
  compose.runOnIdle{fontScale=.85f}
  picture("qa-glass-aurora-small-text")

  show{SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={})}
  compose.onNodeWithText("Icons").performScrollTo().performClick()
  val apply=compose.onNodeWithTag("settings_icons_apply").assertIsDisplayed().assertIsNotEnabled()
  picture("qa-glass-icons-apply-disabled")
  compose.onNodeWithText("Icon shape").performClick()
  val oldShape=compose.runOnIdle{a.iconConfig.shape}
  compose.onNodeWithText(if(oldShape==1)"System" else "Circle").performClick()
  picture("qa-glass-icons-apply-enabled")
  apply.assertIsEnabled().performClick()
  apply.assertIsNotEnabled()
  compose.runOnIdle{
   Assert.assertEquals(if(oldShape==1)0 else 1,a.iconConfig.shape)
   a.updateIcons(a.iconConfig.copy(shape=oldShape))
  }
  show{SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={},initialPage=SettingsPage.BACKUP)}
  val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
  val chooser = android.os.ParcelFileDescriptor.AutoCloseInputStream(
   ui.executeShellCommand("cmd package resolve-activity --brief -a android.intent.action.OPEN_DOCUMENT -c android.intent.category.OPENABLE -t '*/*'")
  ).bufferedReader().use { it.readLines().last().substringBefore('/') }
  Assert.assertTrue("Expected a separate Android document picker, resolved $chooser", chooser.contains('.') && chooser != a.packageName)
  compose.waitUntil(12_000) {
   ui.dismissPixelLauncherAnr()
   ui.rootInActiveWindow?.packageName?.toString() == a.packageName
  }
  compose.onNodeWithText("Restore a backup").performScrollTo().performClick()
  try {
   compose.waitUntil(15_000) {
    ui.dismissPixelLauncherAnr()
    ui.rootInActiveWindow?.packageName?.toString() == chooser
   }
   android.util.Log.i("KabirBackupQa", "Restore entry opened Android document picker: $chooser")
   println("Restore entry opened Android document picker: $chooser")
   val screenshot = checkNotNull(ui.takeScreenshot())
   try { savePicture("qa-glass-backup-chooser", screenshot) } finally { screenshot.recycle() }
  } finally {
   ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
  }
  compose.waitUntil(10_000) { ui.rootInActiveWindow?.packageName?.toString() == a.packageName }
  compose.onNodeWithText("Restore a backup").assertIsDisplayed()
 }
 @Test fun qaCapturePineGlassDestinations(){
  val a=compose.activity
  fun shot(name:String){compose.waitForIdle();picture("qa-glass-"+name)}
  val iconSections=listOf("Icon shape","Icon size","App labels","Icon pack","Notification badges")
  for(section in iconSections){
   show{key(section){SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={},initialPage=SettingsPage.ICONS)}}
   compose.onNodeWithText(section).performScrollTo().performClick()
   compose.onNodeWithTag("settings_icons_apply").assertIsDisplayed()
   shot("icons-"+section.lowercase().replace(' ','-'))
  }
  for(page in ClockPage.entries.filter{it!=ClockPage.ROOT}){
   show{key(page){ClockSettings(a,onBack={})}}
   compose.onNodeWithText(page.title).performScrollTo().performClick()
   compose.onNodeWithTag("page_title").assertTextEquals(page.title)
   shot("clock-"+page.name.lowercase())
  }
  show{FocusedTheme(a){FolderEditor(a,folder=null,page=0,onClose={})}}
  compose.onNodeWithText("Save").assertIsDisplayed().assertIsNotEnabled()
  pictureForegroundWindow("qa-glass-folder-editor")
  show{FocusedTheme(a){HomeLayoutEditor(a,minimumPageCount=1,onDismiss={},onApply={_,_,_,_,_,_->true})}}
  compose.onNodeWithTag("home_layout_apply").performScrollTo().assertIsDisplayed()
  pictureForegroundWindow("qa-glass-home-layout-editor")
  show{FocusedTheme(a){FocusedPage("Weather city",onBack={}){WeatherLocationEditor(a,source="manual")}}}
  compose.onNodeWithText("Search cities").assertExists()
  shot("weather-editor")
 }
 @Test fun backupReviewDescribesSelectedFileBeforeRestore(){
  val a=compose.activity
  val original=compose.runOnIdle{a.power=PerformanceScore.MIN;a.save();a.homeModes}
  val fixture=original.first{!it.isPrivate}.copy(name="Travel layout")
  val file=File.createTempFile("review-", ".zip",a.cacheDir)
  try{
   val uri=android.net.Uri.fromFile(file)
   LauncherBackup.export(a,a.getSharedPreferences("launcher",0),listOf(fixture),fixture.id,emptyList(),uri)
   show{SettingsScreen(a,back={},onSetup={},onIntro={},onChangelog={},initialPage=SettingsPage.BACKUP)}
   compose.runOnIdle{a.reviewLauncherBackup(uri)}
   compose.waitUntil(10000){a.backupReview!=null}
   compose.onNodeWithText("Travel layout").assertIsDisplayed()
   compose.onNodeWithText("Set up on this device").assertIsDisplayed()
   pictureForegroundWindow("qa-review-backup")
   val stage=checkNotNull(a.backupReview).stageDirectory
   compose.onNodeWithText("Cancel").performClick()
   compose.runOnIdle{
    Assert.assertNull(a.backupReview)
    Assert.assertFalse(stage.exists())
    Assert.assertEquals(original,a.homeModes)
   }
   compose.runOnIdle{a.reviewLauncherBackup(uri)}
   compose.waitUntil(10000){a.backupReview!=null}
   compose.onAllNodesWithText("Restore a backup").onLast().performClick()
   compose.waitUntil(30000){a.homeModeRepository.modes().any{it.name=="Travel layout"}}
  }finally{file.delete()}
 }
 @Test fun qaCaptureOnboarding(){
  val a=compose.activity
  val finished=mutableStateOf(false)
  show{HomeSetup(a,showIntro=true,onComplete={finished.value=true})}
  fun shot(name:String){compose.waitForIdle();picture("qa-"+name)}
  fun click(name:String)=compose.onNodeWithText(name).performClick()
  shot("intro-01-language")
  click("Continue")
  if(compose.onAllNodesWithText("Continue with ",substring=true).fetchSemanticsNodes().isNotEmpty()){
   shot("intro-02-performance")
   compose.onNodeWithText("Continue with ",substring=true).performClick()
  }
  compose.waitUntil(timeoutMillis=10_000){
   compose.onAllNodesWithTag("intro_aurora_backdrop",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
  }
  val hero = compose.onNodeWithTag("intro_fullscreen_welcome", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
  val aurora = compose.onNodeWithTag("intro_aurora_backdrop", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
  val root = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
  org.junit.Assert.assertEquals(root, hero)
  org.junit.Assert.assertEquals(hero, aurora)
  compose.onNodeWithTag("intro_welcome_back").assertIsDisplayed()
  compose.onNodeWithTag("intro_welcome_next").assertIsDisplayed()
  shot("intro-03-welcome")
  click("Next");shot("intro-04-whats-new")
  compose.onNodeWithText("Built-in tools").performScrollTo();shot("intro-05-comparison")
  compose.runOnIdle{a.legalConsentAccepted=false}
  // Both the previous benchmark build and the revised comparison CTA are
  // supported so the same harness can be applied to either QA branch.
  val comparisonAction=if(compose.onAllNodesWithText("See photos").fetchSemanticsNodes().isNotEmpty()) "See photos" else "Continue"
  click(comparisonAction);shot("intro-06-legal")
  val legal=compose.onAllNodesWithText("I agree to the Privacy Policy",substring=true).fetchSemanticsNodes()
  if(legal.isNotEmpty()){
   click("I agree to the Privacy Policy");click("I agree to the Terms of Use");shot("intro-06-legal-enabled");click("Agree and continue")
  }
  fun checkGalleryPage(photo: String) {
   compose.onNodeWithTag("intro_photo_$photo").assertIsDisplayed()
   compose.onNodeWithText("FIRST LOOK", substring = true, useUnmergedTree = true).assertDoesNotExist()
  }
  checkGalleryPage("home");shot("intro-07-photo-home");click("Continue")
  checkGalleryPage("drawer");shot("intro-08-photo-drawer");click("Continue")
  checkGalleryPage("search");shot("intro-09-photo-search");click("Start setup");shot("setup-01-choice")
  click("Choose myself")
  compose.waitUntil(10_000) { compose.onAllNodesWithTag("setup_aurora_backdrop",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
  shot("setup-02-pick-apps")
  val list=compose.onNodeWithTag("setup_app_selection_list")
  if(!compose.onNodeWithText("Arrange apps").fetchSemanticsNode().config.contains(SemanticsActions.OnClick) || compose.onAllNodes(hasText("Arrange apps") and isEnabled()).fetchSemanticsNodes().isEmpty()){
   val name=a.apps.first{it.label.isNotBlank()}.label
   list.performScrollToNode(hasText(name));compose.onNodeWithText(name).performClick()
  }
  click("Arrange apps");shot("setup-03-arrange")
  fun has(name:String)=compose.onAllNodes(hasText(name) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
  val presets=compose.onAllNodes(hasText("Use this layout") and hasClickAction())
  if(presets.fetchSemanticsNodes().isNotEmpty()) presets.onFirst().performClick() else if(has("Next: Widgets")) click("Next: Widgets")
  else error("Setup did not reach the layout choice")
  shot("setup-05-clock");click("Next")
  compose.onNodeWithTag("setup_widget_battery_style_${WidgetStyleCatalog.CLASSIC_BATTERY_STYLE}").assertIsDisplayed()
  val gaugeLayout = mutableListOf<TextLayoutResult>()
  val pine = hasTestTag("setup_widget_battery_style_0")
  compose.onNode(hasTestTag("battery_gauge_reading") and hasAnyAncestor(pine),useUnmergedTree=true)
   .assertTextEquals("88%").assertIsDisplayed()
   .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(gaugeLayout)) }
  check(!gaugeLayout.single().isLineEllipsized(0)) { "Setup clips the Pine Glass percentage" }
  compose.onNodeWithTag("setup_aurora_backdrop",useUnmergedTree=true).assertIsDisplayed()
  shot("setup-06-battery");click("Next")
  shot("setup-07-weather");click("Next")
  for(i in 1..20){
   val titles=compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Text),useUnmergedTree=true)
   val vals=titles.fetchSemanticsNodes().flatMap{it.config[androidx.compose.ui.semantics.SemanticsProperties.Text]}.map{it.text}
   val name=vals.firstOrNull{it in setOf("Clock settings","Weather city","Other widgets","Icon style","Wallpapers","Review setup")} ?: vals.getOrNull(1) ?: "details"
   shot("setup-%02d-%s".format(7+i,name.lowercase().replace(Regex("[^a-z0-9]+"),"-")))
   if(compose.onAllNodesWithTag("setup_apply").fetchSemanticsNodes().isNotEmpty()){
    Assert.assertEquals(compose.onRoot().fetchSemanticsNode().boundsInRoot,compose.onNodeWithTag("setup_review").fetchSemanticsNode().boundsInRoot)
    compose.onNodeWithText("Make changes").performClick()
    compose.onNodeWithText("Continue").performClick()
    compose.onNodeWithTag("setup_apply").assertIsDisplayed()
    val dock = compose.onNodeWithTag("setup_preview_dock",useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val warning = compose.onNodeWithText(a.getString(R.string.this_will_replace_your_current_home_screen_layout)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    Assert.assertTrue("Setup warning overlaps the preview dock", dock.bottom <= warning.top)
    pictureForegroundWindow("qa-review-final-home")
    compose.onNodeWithTag("setup_apply").performClick()
    compose.waitUntil(timeoutMillis=30_000){finished.value}
    check(compose.runOnIdle{a.setupCelebration}){"Setup completed without its confirmation screen"}
    // Render the same completion composable that Launcher mounts in the
    // callback, without the unrelated launcher splash or default-home prompt.
    show{FocusedTheme(a){SetupCelebration(a)}}
    compose.waitUntil(timeoutMillis=10_000){
     compose.onAllNodesWithText("All set").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("All set").assertIsDisplayed()
    compose.onNodeWithText("1 app added to your home screen").assertIsDisplayed()
    fun waitForCompletionBackdrop() {
     compose.waitUntil(timeoutMillis=10_000) {
      compose.onAllNodesWithTag("setup_aurora_backdrop",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
     }
     compose.onNodeWithTag("setup_aurora_backdrop",useUnmergedTree=true).assertIsDisplayed()
    }
    waitForCompletionBackdrop()
    shot("setup-30-all-set")
    show{FocusedTheme(a){DefaultLauncherGate(a)}}
    waitForCompletionBackdrop()
    compose.onNodeWithText("Set KabirUI as default").assertIsDisplayed()
    shot("setup-31-default-launcher")
    return
   }
   if(has("Next")) click("Next") else if(has("Continue")) click("Continue") else break
  }
  error("Setup did not reach an enabled Finish setup action")
 }
 @Test fun qaCaptureWidgetsOnHome() {
  val a = compose.activity
  val apps = a.apps.filter { it.key !in a.hiddenApps && !KabirUiFeatureModules.isVirtualAppKey(it.key) }.take(8)
  Assert.assertEquals("Home needs eight installed apps", 8, apps.size)
  val wallpaper = a.assets.open("wallpapers/aurora.webp").use {
   checkNotNull(android.graphics.BitmapFactory.decodeStream(it)).asImageBitmap()
  }
  val city = WeatherPlace("Singapore", 1.3521, 103.8198)
  val cache = a.getSharedPreferences("weather_cache", 0)
  val cacheKey = "${city.latitude},${city.longitude}"
  val previous = cache.getString(cacheKey, null)
  val reading = setupPreviewWeatherReading()
  val hours = org.json.JSONArray()
  reading.nextHours.forEach { hour ->
   hours.put(org.json.JSONObject().put("time", hour.timeMillis)
    .put("temperature", hour.celsius).put("code", hour.code))
  }
  val sample = org.json.JSONObject().put("temperature", reading.celsius).put("code", reading.code)
   .put("updated", System.currentTimeMillis()).put("humidity", reading.humidity)
   .put("nextHours", hours)
  cache.edit().putString(cacheKey, sample.toString()).apply()

  val daily = listOf(
   HomeItem("qa-home-clock","clock",x=0,y=0,w=2,h=2,
    settingsJson=ClockWidgetSettings(place=city).toJson().toString()),
   HomeItem("qa-home-weather","weather",x=2,y=0,w=2,h=2,
    settingsJson=WeatherWidgetSettings(place=city).toJson().toString()),
   HomeItem("qa-home-pine","battery",x=0,y=2,w=2,h=2)
  )
  val more = listOf(
   HomeItem("qa-home-classic","battery",x=0,y=0,w=2,h=2,style=WidgetStyleCatalog.CLASSIC_BATTERY_STYLE),
   HomeItem("qa-home-solid","battery",x=2,y=0,w=2,h=2,style=WidgetStyleCatalog.SOLID_BATTERY_STYLE),
   HomeItem("qa-home-release","changelog",x=0,y=2,w=2,h=2)
  )
  val icons = apps.mapIndexed { index, app ->
   val x = if (index < 4) 2 + index % 2 else index - 4
   val y = if (index < 4) 2 + index / 2 else 4
   HomeItem("qa-home-icon-$index","app",key=app.key,x=x,y=y)
  }
  val oldItems = a.items.toList()
  val oldConfig = Triple(a.columns, a.rows, a.homePageCount)
  val oldFree = a.freePlacementEnabled
  val oldDock = a.homeDockVisibilityOverride
  val oldLabels = a.labels
  try {
   compose.runOnIdle {
    a.setupCelebration=false
    a.dismissWhatsNewBanner()
    a.columns=4; a.rows=6; a.homePageCount=1
    a.setHomeDockVisibility(false); a.freePlacementEnabled=false; a.labels=false
    a.items.clear(); a.items.addAll(daily + icons)
   }
   show {
    Box(Modifier.fillMaxSize()) {
     Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
     Launcher(a)
    }
   }
   compose.waitUntil(timeoutMillis=20_000) {
    compose.onAllNodesWithTag("startup_loading_screen",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
   }
   fun verify(widgets: List<HomeItem>, batteryCount: Int, appIcons: List<HomeItem> = icons) {
    (widgets + appIcons).forEach { item ->
     compose.onNodeWithTag("home_item_${item.id}",useUnmergedTree=true).assertIsDisplayed()
    }
    compose.onNodeWithTag("home_dock").assertDoesNotExist()
    if (InstrumentationRegistry.getArguments().getString("qa_widget_level") == "88") {
     compose.onAllNodesWithText("88%",useUnmergedTree=true).assertCountEquals(batteryCount)
    }
   }
   compose.waitUntil(timeoutMillis=15_000) {
    compose.onAllNodesWithTag("weather_current_temperature",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
   }
   verify(daily, 1)
   compose.onNodeWithTag("weather_current_temperature",useUnmergedTree=true).assertTextEquals("22°")
   pictureForegroundWindow("qa-widgets-home-daily")
   val wide = listOf(daily[0].copy(w=4), daily[1].copy(y=2,h=1), daily[2].copy(h=1))
   val wideIcons = icons.mapIndexed { index, item -> item.copy(x=index % 4,y=3+index/4) }
   compose.runOnIdle { a.items.clear(); a.items.addAll(wide + wideIcons) }
   verify(wide, 1, wideIcons)
   compose.onNodeWithTag("clear_face_background",useUnmergedTree=true).assertDoesNotExist()
   compose.onNodeWithTag("clear_face_date_weather",useUnmergedTree=true).assertIsDisplayed()
   compose.onNodeWithText("22°C",useUnmergedTree=true).assertIsDisplayed()
   Assert.assertTrue(compose.runOnIdle { a.items.none { it.kind=="widget" } })
   val weatherFace = compose.onNodeWithTag("weather_face_wide",useUnmergedTree=true)
    .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
   val weatherCity = compose.onNodeWithTag("weather_wide_city",useUnmergedTree=true)
    .assertTextEquals("Singapore").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
   val rangeLayout = mutableListOf<TextLayoutResult>()
   val weatherRange = compose.onNodeWithTag("weather_temperature_range",useUnmergedTree=true)
    .assertTextEquals("H 24°  L 20°").assertIsDisplayed()
    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(rangeLayout)) }
    .fetchSemanticsNode().boundsInRoot
   val gap = weatherFace.height * .065f
   check(weatherCity.top >= weatherFace.top + gap) { "Weather city touches the top on Home" }
   check(weatherRange.bottom <= weatherFace.bottom - gap) { "Weather range touches the bottom on Home" }
   check(!rangeLayout.single().isLineEllipsized(0)) { "Weather range is clipped on Home" }
   val conditionLayouts = mutableListOf<TextLayoutResult>()
   compose.onNodeWithTag("weather_wide_condition",useUnmergedTree=true)
    .assertTextEquals("Partly cloudy").assertIsDisplayed()
    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(conditionLayouts)) }
   val conditionLayout = conditionLayouts.single()
   check((0 until conditionLayout.lineCount).none(conditionLayout::isLineEllipsized)) { "Weather condition is clipped on Home" }
   pictureForegroundWindow("qa-widgets-home-clock-reference")
   compose.runOnIdle { a.items.clear(); a.items.addAll(more + icons) }
   verify(more, 2)
   compose.onNodeWithTag("whats_new_widget",useUnmergedTree=true).assertIsDisplayed()
   pictureForegroundWindow("qa-widgets-home-battery")
  } finally {
   compose.runOnIdle {
    a.items.clear(); a.items.addAll(oldItems)
    a.columns=oldConfig.first; a.rows=oldConfig.second; a.homePageCount=oldConfig.third
    a.freePlacementEnabled=oldFree; a.setHomeDockVisibility(oldDock); a.labels=oldLabels
   }
   val edit = cache.edit()
   if (previous == null) edit.remove(cacheKey) else edit.putString(cacheKey, previous)
   edit.apply()
  }
 }
 private fun captureSettledAuroraSearchHome(name: String) {
  val ui=InstrumentationRegistry.getInstrumentation().uiAutomation
  var capture: android.graphics.Bitmap?=null
  // Compose semantics can be idle one frame before the display compositor.
  // Require the known Aurora backdrop, not just disappearance of the splash node.
  compose.waitUntil(12000) {
   ui.dismissPixelLauncherAnr()
   if(ui.rootInActiveWindow?.packageName?.toString()!=compose.activity.packageName) return@waitUntil false
   val frame=ui.takeScreenshot() ?: return@waitUntil false
   val auroraSamples=(1..8).sumOf { column ->
    (1..6).count { row ->
     val c=frame.getPixel(frame.width*column/9,frame.height*row/14)
     val ri=android.graphics.Color.red(c)
     val gi=android.graphics.Color.green(c)
     val bi=android.graphics.Color.blue(c)
     maxOf(ri,gi,bi)-minOf(ri,gi,bi)>18 && maxOf(gi,bi)>30
    }
   }
   if(auroraSamples>=10) {
    capture=frame
    true
   } else {
    frame.recycle()
    false
   }
  }
  val frame=checkNotNull(capture)
  try { savePicture(name,frame) } finally { frame.recycle() }
 }
 @Test fun qaCaptureHomeGlassSearchPill() {
  org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33)
  val a=compose.activity
  val apps=a.apps.filter{it.key !in a.hiddenApps}.take(12)
  Assert.assertTrue(apps.size >= 8)
  val aurora=a.assets.open("wallpapers/aurora.webp").use {
   checkNotNull(android.graphics.BitmapFactory.decodeStream(it,null,
    android.graphics.BitmapFactory.Options().apply { inSampleSize=2 }))
  }
  val image=aurora.asImageBitmap()
  val oldDockVisibility=compose.runOnIdle { a.homeDockVisibilityOverride }
  val oldItems=compose.runOnIdle { a.items.toList() }
  val oldDock=compose.runOnIdle { a.dock.toList() }
  val oldHighContrast=compose.runOnIdle { a.highContrast }
  val oldSwipeUp=compose.runOnIdle { a.swipeUpAction }
  try {
   compose.runOnIdle {
    a.highContrast=false
    a.swipeUpAction="drawer"
    a.onboarded=true; a.defaultLauncherGatePending=false; a.legalConsentAccepted=true; a.dismissWhatsNewBanner()
    a.items.clear()
    a.items.add(HomeItem("glass-home-clock","clock",x=0,y=0,w=4,h=2))
    apps.take(8).forEachIndexed { index, app ->
     a.items.add(HomeItem("glass-home-$index","app",key=app.key,x=index%4,y=2+index/4))
    }
    a.dock.clear(); a.dock.addAll(apps.take(4).map { it.key }); a.setHomeDockVisibility(false)
   }
   show {
    Box(Modifier.fillMaxSize()) {
     Image(image,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
     CompositionLocalProvider(LocalHomeSearchTestWallpaper provides aurora) { Launcher(a) }
    }
   }
   compose.waitUntil(20000) {
    compose.onAllNodesWithTag("startup_loading_screen",useUnmergedTree=true).fetchSemanticsNodes().isEmpty() &&
     compose.onAllNodesWithTag("home_search_refraction",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
   }
   val pill=compose.onNodeWithTag("home_quick_search").assertIsDisplayed().assertHasClickAction()
   val firstBounds=pill.fetchSemanticsNode().boundsInRoot
   val rootBounds=compose.onRoot().fetchSemanticsNode().boundsInRoot
   val pxPerDp=a.resources.displayMetrics.density
   Assert.assertTrue(firstBounds.height >= 48f * pxPerDp - 1f)
   Assert.assertEquals(rootBounds.center.x,firstBounds.center.x,2f)
   captureSettledAuroraSearchHome("qa-home-glass-search-no-dock")
   compose.runOnIdle { a.setHomeDockVisibility(true) }
   val dock=compose.onNodeWithTag("home_dock").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
   Assert.assertTrue("Quick Search must be above the dock",pill.fetchSemanticsNode().boundsInRoot.bottom < dock.top)
   captureSettledAuroraSearchHome("qa-home-glass-search-with-dock")
   pill.performClick()
   compose.waitUntil(10000) { compose.onAllNodes(hasTestTag("search_input") and isFocused()).fetchSemanticsNodes().isNotEmpty() }
   compose.onNodeWithTag("home_quick_search",useUnmergedTree=true).assertDoesNotExist()
   compose.onNodeWithTag("quick_search_backdrop").assertIsDisplayed()
   compose.onNodeWithTag("quick_search_optical_panel").assertDoesNotExist()
   val opticalPill=SemanticsMatcher.expectValue(SearchPillOpticalLens,true)
   val quickInput=compose.onNodeWithTag("search_input").assert(opticalPill).assertIsFocused()
   quickInput.performTextReplacement("Settings")
   compose.onNodeWithTag("search_apps").assertIsDisplayed()
   android.os.SystemClock.sleep(250)
   pictureForegroundWindow("qa-glass-quick-search-panel")
   compose.runOnIdle { a.onBackPressedDispatcher.onBackPressed() }
   compose.waitUntil(10000) { compose.onAllNodesWithTag("home_quick_search").fetchSemanticsNodes().size == 1 }
   compose.onRoot().performTouchInput {
    swipe(androidx.compose.ui.geometry.Offset(width*.52f,height*.78f),androidx.compose.ui.geometry.Offset(width*.52f,height*.32f),300)
   }
   compose.waitUntil(10000) { compose.onAllNodesWithTag("app_drawer").fetchSemanticsNodes().isNotEmpty() }
   val drawerInput=compose.onNodeWithTag("drawer_search",useUnmergedTree=true).assertIsDisplayed().assert(opticalPill)
   android.os.SystemClock.sleep(250)
   pictureForegroundWindow("qa-glass-drawer-search-idle")
   drawerInput.performTextReplacement("cal")
   drawerInput.assertIsFocused().assert(opticalPill)
   android.os.SystemClock.sleep(250)
   pictureForegroundWindow("qa-glass-drawer-search-expanded")
   compose.runOnIdle { a.onBackPressedDispatcher.onBackPressed() }
   compose.waitUntil(10000) { compose.onAllNodesWithTag("home_quick_search").fetchSemanticsNodes().size == 1 }
   compose.runOnIdle { a.highContrast=true }
   compose.onNodeWithTag("home_search_refraction",useUnmergedTree=true).assertDoesNotExist()
   compose.onNodeWithTag("home_quick_search").assertIsDisplayed().assertHasClickAction()
   pictureForegroundWindow("qa-home-glass-search-solid-fallback")
   compose.runOnIdle { a.items.add(HomeItem("glass-before-old-search","search_bar",x=0,y=4,w=4,h=1)) }
   compose.onAllNodesWithTag("home_quick_search",useUnmergedTree=true).assertCountEquals(1)
  } finally {
   compose.runOnIdle {
    a.items.clear();a.items.addAll(oldItems);a.dock.clear();a.dock.addAll(oldDock)
    a.setHomeDockVisibility(oldDockVisibility);a.highContrast=oldHighContrast;a.swipeUpAction=oldSwipeUp
   }
  }
 }
 @Test fun qaCaptureLiveLauncher(){
  val a=compose.activity
  val apps=a.apps.filter{it.key !in a.hiddenApps}
  val wallpaper=a.assets.open("wallpapers/aurora.webp").use {
   checkNotNull(android.graphics.BitmapFactory.decodeStream(it)).asImageBitmap()
  }
  compose.runOnIdle {
   a.onboarded=true;a.defaultLauncherGatePending=false;a.legalConsentAccepted=true;a.dismissWhatsNewBanner()
   a.items.clear()
   a.items.add(HomeItem("qa-clock","clock",x=0,y=0,w=4,h=2))
   a.items.add(HomeItem("qa-battery","battery",x=0,y=2,w=2,h=1))
   a.items.add(HomeItem("qa-weather","weather",x=2,y=2,w=2,h=1))
   a.widgetWeather["qa-weather"] = setupPreviewWeatherReading()
   apps.drop(5).take(8).forEachIndexed{i,app->a.items.add(HomeItem("qa-app-$i","app",key=app.key,x=i%4,y=3+i/4))}
   a.dock.clear();a.dock.addAll(apps.take(4).map{it.key})
   a.iconConfig=IconConfig()
   a.drawerConfig=AppDrawerConfig()
  }
  show{Box(Modifier.fillMaxSize()){Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop);Launcher(a)}}
  fun shot(name:String){compose.waitForIdle();Thread.sleep(400);picture("qa-"+name)}
  captureSettledQaHome("qa-home-01-default")
  compose.runOnIdle {
   val index = a.items.indexOfFirst { it.id == "qa-battery" }
   a.items[index] = a.items[index].copy(style=WidgetStyleCatalog.CLASSIC_BATTERY_STYLE)
  }
  shot("home-battery-classic")
  compose.runOnIdle {
   val index = a.items.indexOfFirst { it.id == "qa-battery" }
   a.items[index] = a.items[index].copy(style=0)
  }
  compose.runOnIdle{a.iconConfig=a.iconConfig.copy(scale=1.3f);a.dock.add(apps[4].key)}
  shot("home-02-largest-five-apps")
  compose.runOnIdle{a.iconConfig=IconConfig();a.dock.removeAt(4)}
  val originalDockVisibility = compose.runOnIdle { a.homeDockVisibilityOverride }
  val dockBefore = compose.runOnIdle { a.dock.toList() }
  try {
   compose.runOnIdle { a.setHomeDockVisibility(false) }
   compose.onNodeWithTag("home_dock").assertDoesNotExist()
   shot("home-dock-hidden")
   compose.runOnIdle { a.setHomeDockVisibility(true) }
   compose.onNodeWithTag("home_dock_slot_3").assertIsDisplayed()
   Assert.assertEquals(dockBefore, compose.runOnIdle { a.dock.toList() })
  } finally {
   compose.runOnIdle { a.setHomeDockVisibility(originalDockVisibility) }
  }
  compose.onRoot().performTouchInput{swipe(androidx.compose.ui.geometry.Offset(width*.5f,height*.82f),androidx.compose.ui.geometry.Offset(width*.5f,height*.40f),250)}
  compose.onNodeWithTag("app_drawer").assertExists()
  compose.onNodeWithTag("app_library_folders").assertIsDisplayed()
  shot("home-03-drawer")
  compose.onNodeWithTag("app_library_folder_@suggestions").performClick()
  compose.onNodeWithTag("app_library_open_folder").assertIsDisplayed()
  shot("home-drawer-library-folder")
  compose.onNodeWithTag("app_library_close").performClick()
  compose.runOnIdle { a.drawerConfig = a.drawerConfig.copy(viewMode = DrawerViewMode.GRID) }
  compose.onNodeWithTag("drawer_category_all").assertIsSelected()
  for (tab in listOf("communication","media","games","utilities","all")){
   compose.onNodeWithTag("drawer_category_$tab").performScrollTo().performClick().assertIsSelected()
   if(tab!="all") shot("home-drawer-$tab")
  }
  compose.onNodeWithTag("drawer_search",useUnmergedTree=true).performTextInput("cal")
  shot("home-04-drawer-search")
  show{Box(Modifier.fillMaxSize()){Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop);FocusedTheme(a){UniversalSearch(a,onBack={},onLaunch={},onHold={},onLaunchShortcut={},onSaveShortcut={},initialQuery="cal",requestFocus=false)}}}
  shot("home-05-quick-search")
  show{Box(Modifier.fillMaxSize()){Image(wallpaper,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop);FocusedTheme(a){UniversalSearch(a,onBack={},onLaunch={},onHold={},onLaunchShortcut={},onSaveShortcut={},requestFocus=false)}}}
  shot("home-06-quick-search-idle")
 }
 private fun openIntroGallery(){
  show{HomeSetup(compose.activity,showIntro=true)}
  compose.onNodeWithText("System default").assertExists()
  compose.onNodeWithText("Continue").performClick()
  if (compose.onAllNodesWithText("Continue with ", substring=true).fetchSemanticsNodes().isNotEmpty()) {
   compose.onNodeWithText("Continue with ", substring=true).performClick()
  }
  compose.onNodeWithContentDescription("Introducing KabirUI 6").assertIsDisplayed()
  picture("onboarding-aurora")
  compose.onNodeWithText("Next").performClick()
  compose.onNodeWithTag("intro_whats_new").assertIsDisplayed()
  compose.onAllNodesWithText("5.2.0").onFirst().assertIsDisplayed()
  compose.onAllNodesWithText("6.0.0").onFirst().assertIsDisplayed()
  compose.onNodeWithText("Built-in tools").performScrollTo().assertIsDisplayed()
  picture("onboarding-comparison")
  compose.onNodeWithText("See photos").assertDoesNotExist()
  compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
  compose.onNodeWithTag("intro_photo_home").assertIsDisplayed()
 }
 @Test fun onboardingShowsPhotosAndGoesStraightToSetup(){
  openIntroGallery()
  picture("onboarding-photo")
  compose.onNodeWithText("Continue").performClick()
  compose.onNodeWithTag("intro_photo_drawer").assertIsDisplayed()
  compose.onNodeWithText("Continue").performClick()
  compose.onNodeWithTag("intro_photo_search").assertIsDisplayed()
  compose.onNodeWithText("Try gestures").assertDoesNotExist()
  compose.onNodeWithText("Start setup").performClick()
  compose.onNodeWithTag("setup_app_suggestions").assertIsDisplayed()
  compose.onNodeWithTag("page_title").assertTextEquals("Pick your most-used apps")
  compose.onNodeWithText("Auto (Digital Wellbeing)").assertIsDisplayed()
  compose.onNodeWithText("Choose myself").assertIsDisplayed()
 }
 @Test fun onboardingCanSkipPhotosWithoutSkippingSetup(){
  openIntroGallery()
  compose.onNodeWithText("Start setup").performClick()
  compose.onNodeWithTag("intro_photo_gallery").assertDoesNotExist()
  compose.onNodeWithText("Choose myself").assertExists().performClick()
  compose.onNodeWithTag("setup_app_selection_list").assertIsDisplayed()
 }
 @Test fun clearFaceShowsAndHidesClockDetails(){
  val off=ClockConfig(showDate=false,showWeather=false,showCondition=false,showLocation=false,showBattery=false)
  val config=mutableStateOf(off)
  val date=Date(1_796_640_000_000L)
  val place=WeatherPlace("Singapore",1.29,103.85)
  val weather=WeatherReading(26.0,0,0L)
  val expectedDate=java.text.SimpleDateFormat("dd / MM / yyyy",java.util.Locale.getDefault()).format(date)
  show{FocusedTheme(compose.activity){
   Box(Modifier.size(210.dp,68.dp)){
    ClockStyleFace(0,date,94,config.value,weather,place,instanceScoped=true)
   }
  }}
  compose.onNodeWithText("Singapore",substring=true).assertDoesNotExist()
  compose.runOnIdle{config.value=off.copy(showDate=true,showLocation=true,showBattery=true,dateFormat=2)}
  listOf(expectedDate,"Singapore","94%").forEach{
   compose.onNodeWithText(it,substring=true).assertIsDisplayed()
  }
  compose.runOnIdle{config.value=off.copy(showWeather=true,showCondition=true)}
  compose.onNodeWithText("26°",substring=true).assertIsDisplayed()
  compose.onNodeWithText(weather.condition,substring=true).assertIsDisplayed()
  listOf(expectedDate,"Singapore","94%").forEach{
   compose.onNodeWithText(it,substring=true).assertDoesNotExist()
  }
 }
 @Test fun setupOffersClearFaceAndBothReleasedBatteryStyles(){
  for ((kind, clock) in listOf("clock" to true,"battery" to false)) {
   show{FocusedTheme(compose.activity){StyleGallery(clock,0,Date()){}}}
   compose.onNodeWithTag("setup_widget_${kind}_style_0").assertExists()
   compose.onNodeWithTag("setup_widget_${kind}_style_1").assertDoesNotExist()
   val classic=compose.onNodeWithTag("setup_widget_${kind}_style_${WidgetStyleCatalog.CLASSIC_BATTERY_STYLE}")
   if(clock)classic.assertDoesNotExist() else {
    classic.assertExists()
    compose.onNodeWithTag("battery_classic_charging",useUnmergedTree=true).assertDoesNotExist()
    compose.onAllNodesWithText("88%",useUnmergedTree=true).onFirst().assertExists()
   }
   compose.onNodeWithTag("setup_widget_${kind}_group_all").assertDoesNotExist()
   picture("setup-widget-default-$kind")
  }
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
   show{DrawerCategoryManager(a,{})}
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
 @Test fun spanishWidgetSearchFindsAllBatteryStylesAndEnglishKeywords(){
  val context = compose.activity.applicationContext
  val original = KabirLanguages.activeLanguageTags(context)
  try {
   compose.runOnUiThread { KabirLanguages.apply(context, "es-ES") }
   compose.waitForIdle()
   show { WidgetsScreen(compose.activity, 0, onBack = {}) }
   val search = compose.onNodeWithTag("widget_search")
   val list = compose.onNodeWithTag("widget_market_list")
   for (query in listOf("batería", "power")) {
    search.performTextReplacement(query)
    for (style in WidgetStyleCatalog.pickerBatteryStyles) {
     val tag = "widget_battery_preview_$style"
     list.performScrollToNode(hasTestTag(tag))
     compose.onNodeWithTag(tag).assertIsDisplayed()
     compose.onNodeWithTag("${tag}_add").assertDoesNotExist()
    }
    compose.onNodeWithTag("widget_battery_preview_60").assertDoesNotExist()
   }
   search.performTextReplacement("zzzz")
   compose.onNodeWithTag("widget_empty_built_in_search").assertIsDisplayed()
  } finally {
   compose.runOnUiThread { KabirLanguages.apply(context, original) }
  }
 }
 @Test fun widgetMarketOffersQuickAppsAndSearchBuiltIns(){
  val original=compose.activity.items.toList()
  val a=compose.activity
  val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  fun shell(command:String)=android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).bufferedReader().use{it.readText().trim()}
  val keyboardPref=shell("settings get secure show_ime_with_hard_keyboard")
  fun awaitKeyboard(visible:Boolean){
   compose.waitUntil(10_000){compose.runOnIdle{
    androidx.core.view.ViewCompat.getRootWindowInsets(a.window.decorView)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())==visible
   }}
   compose.waitForIdle()
  }
  try{
   shell("settings put secure show_ime_with_hard_keyboard 1")
   compose.runOnUiThread{compose.activity.items.clear();compose.activity.save()}
   show{WidgetsScreen(compose.activity,0,onBack={})}
   val widgetList=compose.onNodeWithTag("widget_market_list")
   compose.onNodeWithTag("widget_tab_built_in").performClick()
   for (kind in listOf("clock", "weather", "changelog")) {
    show{WidgetsScreen(compose.activity,0,onBack={})}
    compose.onNodeWithTag("widget_tab_built_in").performClick()
    val tag = "widget_store_preview_$kind"
    widgetList.performScrollToNode(hasTestTag(tag))
    val tile = compose.onNodeWithTag(tag).assertIsDisplayed()
    val bounds = tile.fetchSemanticsNode().boundsInRoot
    Assert.assertEquals(bounds.width, bounds.height, 1f)
    compose.onNodeWithTag("${tag}_add").assertDoesNotExist()
    tile.performClick()
    Assert.assertEquals("$tag moved when opening Add", bounds, tile.fetchSemanticsNode().boundsInRoot)
    compose.onNodeWithTag("${tag}_add").assertIsDisplayed().performClick()
    Assert.assertTrue("$kind should be placed at 2 × 2", compose.runOnIdle {
     compose.activity.items.any { it.kind == kind && it.w == 2 && it.h == 2 }
    })
   }
   compose.runOnUiThread{compose.activity.items.clear();compose.activity.save()}
   WidgetStyleCatalog.pickerBatteryStyles.forEach{style->
    val name=WidgetStyleCatalog.batteryNames[style]
    show{WidgetsScreen(compose.activity,0,onBack={})}
    compose.onNodeWithTag("widget_tab_built_in").performClick()
    val search=compose.onNodeWithTag("widget_search")
    search.performClick().performTextReplacement("battery")
    awaitKeyboard(true)
    val keepKeyboard=style!=WidgetStyleCatalog.SOLID_BATTERY_STYLE
    if (!keepKeyboard) {
     search.performImeAction()
     awaitKeyboard(false)
    }
    val tag = "widget_battery_preview_$style"
    widgetList.performScrollToNode(hasTestTag(tag))
    val preview = compose.onNodeWithTag(tag).assertIsDisplayed()
    val originalBounds = preview.fetchSemanticsNode().boundsInRoot
    compose.onNodeWithTag("${tag}_add").assertDoesNotExist()
    val before = compose.runOnIdle { compose.activity.items.count { it.kind == "battery" } }
    preview.performClick()
    awaitKeyboard(keepKeyboard)
    Assert.assertEquals("$tag moved with IME visible=$keepKeyboard", originalBounds, preview.fetchSemanticsNode().boundsInRoot)
    Assert.assertEquals(before, compose.runOnIdle { compose.activity.items.count { it.kind == "battery" } })
    compose.onNodeWithTag("${tag}_overlay", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("${tag}_add").assertIsDisplayed().performClick()
    Assert.assertTrue("${name} should be added at 2 × 2", compose.runOnIdle {
     compose.activity.items.any { it.kind == "battery" && it.style == style && it.w == 2 && it.h == 2 }
    })
   }
  }finally{
   shell(if(keyboardPref=="null") "settings delete secure show_ime_with_hard_keyboard" else "settings put secure show_ime_with_hard_keyboard $keyboardPref")
   compose.runOnUiThread{a.items.clear();a.items.addAll(original);a.save()}
  }
 }
 @Test fun productivityWidgetsCanBeAddedAndKeepTheirIndividualSettings(){
  val a=compose.activity;val original=a.items.toList()
  try{
   compose.runOnUiThread{a.items.clear();a.save()}
   compose.runOnUiThread{
    a.addBuiltInWidget("clock",4,2,0)
    a.addBuiltInWidget("battery",2,2,0)
    a.addBuiltInWidget("weather",2,2,0)
   }
   Assert.assertTrue(a.items.any{it.kind=="clock"})
   Assert.assertTrue(a.items.any{it.kind=="battery"})
   Assert.assertTrue(a.items.any{it.kind=="weather"})
  }finally{compose.runOnUiThread{a.items.clear();a.items.addAll(original);a.save()}}
 }
 @Test fun hiddenAppProtectionKeepsViewConcealedOnFailureAndResetsEachSession(){
  val a=compose.activity;val originalConfig=a.drawerConfig;val originalHidden=a.hiddenApps.toList();val app=a.apps.first{!it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX)};val authCalls=java.util.concurrent.atomic.AtomicInteger()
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
   compose.onNodeWithTag("drawer_search",useUnmergedTree=true).performTextReplacement(app.label)
   compose.waitForIdle()
   Assert.assertFalse(compose.onAllNodesWithTag("drawer_app_${app.key}",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty())
   compose.onNodeWithText("End session").performClick()
   compose.onNodeWithText("Start session").performClick()
   compose.onNodeWithTag("drawer_search",useUnmergedTree=true).performTextReplacement(app.label)
   compose.waitForIdle()
   Assert.assertFalse(compose.onAllNodesWithTag("drawer_app_${app.key}",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty())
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
  compose.onNodeWithText("KabirUI Market").assertDoesNotExist()
  compose.onNodeWithText("Wallpapers").performScrollTo().assertExists()
  compose.onNodeWithText("Wallpaper Market").assertDoesNotExist()
  picture("settings")
  compose.onNodeWithText("Quick search").performScrollTo().performClick()
  compose.onNodeWithTag("page_title").assertTextEquals("Quick search")
  compose.onNodeWithText("What to search").performScrollTo().performClick()
  compose.onNodeWithText("Device settings").assertExists()
  compose.onNodeWithContentDescription("Back").performClick()
  compose.onNodeWithText("What to search").assertExists()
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
  compose.onNodeWithTag("drawer_pages").assertIsDisplayed()
  compose.onNodeWithTag("drawer_search",useUnmergedTree=true).assertIsDisplayed()
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.MARKET_KEY}").assertDoesNotExist()
  compose.onNodeWithTag("drawer_search",useUnmergedTree=true).performTextReplacement("Wallpaper")
  compose.waitForIdle()
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.WALLPAPER_MARKET_KEY}",useUnmergedTree=true).assertExists().performClick()
  Assert.assertEquals(listOf(KabirUiFeatureModules.WALLPAPER_MARKET_KEY),launched)
  compose.onNodeWithTag("drawer_app_${KabirUiFeatureModules.WALLPAPER_MARKET_KEY}",useUnmergedTree=true).performTouchInput{longClick()}
  Assert.assertEquals(listOf(KabirUiFeatureModules.WALLPAPER_MARKET_KEY),managed)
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
  Assert.assertEquals(listOf("today_page","universal_font"),ids.take(2))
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
  val app=KabirUiFeatureModules.drawerApps(setOf("today_page")).first{it.key==KabirUiFeatureModules.appKey("today_page")}
  show{
   MaterialTheme{
    AppManagePopup(a,app,androidx.compose.ui.geometry.Rect(90f,90f,160f,150f),null,{}, {}, {},onKabirManage={id->managed.add(id)})
   }
  }
  compose.onNodeWithTag("app_manage_popup_content").performScrollToNode(hasTestTag("kabirui_manage_features_today_page"))
  compose.onNodeWithTag("kabirui_manage_features_today_page").assertIsDisplayed().performClick()
  compose.waitUntil(10000){managed.toList()==listOf("today_page")}
  Assert.assertEquals(listOf("today_page"),managed.toList())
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
  show { SettingsScreen(a, {}, {}, {}, {}, initialPage = SettingsPage.FEATURES) }
  compose.onNodeWithTag("page_title").assertTextEquals("Features")
  val destinations = mapOf("today_page" to "Google News", "universal_font" to "Font")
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
  compose.onNodeWithText("More settings").performScrollTo().performClick()
  compose.onNodeWithText("Saved looks", substring = false).performScrollTo().performClick()
  listOf("Home grid" to "layout_studio","App drawer" to "drawer_studio","Icons" to "icon_studio","Quick search" to "search_studio","Gestures" to "gesture_studio","Accessibility" to "accessibility_kit").forEach{(title,id)->
   compose.onNodeWithText(title, substring = false).performScrollTo().performClick()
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
  compose.onNodeWithText("More settings").performScrollTo().performClick()
  compose.onNodeWithText("Font").performScrollTo().assertExists()
  compose.onNodeWithText("Saved looks").performScrollTo().performClick()
  compose.onNodeWithText("Home grid").performScrollTo().performClick()
  compose.onNodeWithTag("studio_profiles_layout_studio").assertExists()
 }
 @Test fun customizationControlsAreNativeSettings(){
  show{SettingsScreen(compose.activity,{},{},{},{})}
  compose.onNodeWithText("More settings").performScrollTo().performClick()
  listOf("Motion","Home screen","App drawer","Icons","Quick search","Gestures","Accessibility","Visual effects","Font","Google News","Wallpapers","About & support").forEach{
   compose.onAllNodesWithText(it, substring = false).onFirst().performScrollTo().assertExists()
  }
  compose.onNodeWithText("Adaptive Home").assertDoesNotExist()
  compose.onNodeWithText("Backup & transfer").performScrollTo().assertExists()
  compose.onNodeWithText("Saved looks").performScrollTo().assertExists()
  compose.onNodeWithText("Wallpaper Market").assertDoesNotExist()
 }
 @Test fun marketAppsAreListedOnSettingsRoot(){
  show{SettingsScreen(compose.activity,{},{},{},{})}
  compose.onNodeWithText("More settings").performScrollTo().performClick()
  listOf("Google News","Font").forEach{
   compose.onNodeWithText(it, substring = false).performScrollTo().assertExists()
  }
  compose.onNodeWithText("Adaptive Home").assertDoesNotExist()
 }
 @Test fun guidedFlowKeepsChoicesInADraftAndHasOneQuestionPerPage(){
  val original=compose.activity.iconConfig
  val originalNewsTopic=compose.activity.todayNewsTopic
  show{HomeSetup(compose.activity)}
  compose.onNodeWithText("Enable usage access").assertDoesNotExist()
  compose.onNodeWithText("Start guided setup").performClick()
  compose.onNodeWithText("Choose what to show on your Today page").assertDoesNotExist()
  Assert.assertEquals("Home setup leaves Google News settings untouched",originalNewsTopic,compose.activity.todayNewsTopic)
  if(compose.onAllNodesWithText("Choose myself").fetchSemanticsNodes().isNotEmpty()){
   compose.onNodeWithText("Choose myself").performClick()
  }else if(compose.onAllNodesWithText("Next").fetchSemanticsNodes().isNotEmpty()){
   compose.onNodeWithText("Next").performClick()
  }
  compose.waitUntil(5000){compose.onAllNodesWithTag("setup_app_selection_list").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithTag("setup_app_selection_list").assertIsDisplayed()
  picture("setup-app-selection")
  Assert.assertEquals("Setup must not change saved icon settings before confirmation",original,compose.activity.iconConfig)
 }
 @Test fun wallpaperManagementLivesBehindTheHomeWallpaperHub(){
  val a=compose.activity;val old=a.wallpaperStyle
  try{
   compose.runOnUiThread{a.wallpaperStyle=6}
   show{WallpaperHub(a,{})}
   compose.onNodeWithText("Browse collection").performClick()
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
  val wallpaper=RemoteWallpapers.entries.single{it.slug=="jade-orbit"}
  val availableResolutions=wallpaperResolutions.indices.filter{RemoteWallpapers.hasResolution(wallpaper.id,it)}
  val resolutionIndex=availableResolutions.last()
  val selected=mutableIntStateOf(-1)
  val resolution=mutableIntStateOf(availableResolutions.first())
  Assert.assertNotEquals("The bundled wallpaper must offer two distinct resolutions",resolutionIndex,resolution.intValue)
  show{WallpaperMarketContent(a,selected.intValue,{selected.intValue=it},{id,_->selected.intValue=id},resolution=resolution.intValue,onResolution={resolution.intValue=it},footer={PremiumButton("Continue",{})})}
  val compactLandscape=compose.activity.resources.configuration.screenWidthDp>=600 && compose.activity.resources.configuration.screenHeightDp<600
  compose.onNodeWithText("All",ignoreCase=true).performClick()
  val tileTag="wallpaper_tile_${wallpaper.id}"
  val gallery=compose.onNodeWithTag("wallpaper_catalog_grid")
  gallery.performScrollToNode(hasTestTag(tileTag))
  compose.onNodeWithTag(tileTag).assertIsDisplayed().performClick()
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
  gallery.assertIsDisplayed()
  compose.onNodeWithText("Selected").assertExists()
  Assert.assertEquals(wallpaper.id,selected.intValue)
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
  compose.onNodeWithText("Enter a city").assertExists()
  compose.onNodeWithText("Device location").assertDoesNotExist()
  compose.onNodeWithText("IP address").assertDoesNotExist()
  picture("clock-weather")
 }
}
