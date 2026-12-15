package com.kabirinvents.kabirlauncher

import android.content.Intent
import androidx.core.graphics.drawable.toBitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.util.*

private data class SetupAndroidWidget(val component:String,val name:String,val appName:String,val info:android.appwidget.AppWidgetProviderInfo)

internal enum class SetupPage(val title:String,val description:String="") {
 LANGUAGE("Language"), WELCOME("Welcome"), WHATS_NEW("Release notes"), LEGAL("Legal"), HOME_FEATURE("Home"), PHILOSOPHY("Apps"), SEARCH_INTRO("Quick search"), SHOWCASE("Widgets"), HOME_MODES_INTRO("Home Modes"),
 // Retained only so Android can restore saved setup state from versions that showed the tuning page.
 OPTIMIZE("Performance"), SEARCH_APPEARANCE("Quick search"),
 CHOICE("Set up home screen","Pick your apps, widgets, and wallpaper."),
 SUGGEST("Set up your home screen.","Pick your apps, choose a layout, done."),
 APPS("Pick your apps","Choose up to 14 apps. You can change this anytime."),
 PLACE("Choose a layout","Pick a layout or build your own with apps, widgets, and wallpaper."), PLACE_CITY("Weather city","Set the city for your weather forecast."),
 DRAWER("App drawer"), ALL_SET("All set"),
 CLOCK("Clock widget","Pick a clock style, or turn it off."),
 BATTERY("Battery widget","Pick a battery style, or turn it off."),
 WEATHER("Weather widget","Pick a weather size, or turn it off."),
 EXTRAS("Other widgets","Add widgets from your installed apps, or skip."),
 ICONS("Icon style"), CLOCK_OPTIONS("Clock settings"), WALLPAPER("Wallpapers"), REVIEW("Review setup","Check your setup before finishing.")
}
internal val SetupPage.isIntroduction:Boolean
 get()=this in setOf(SetupPage.LANGUAGE,SetupPage.WELCOME,SetupPage.WHATS_NEW,SetupPage.LEGAL,SetupPage.HOME_FEATURE,SetupPage.PHILOSOPHY,SetupPage.SEARCH_INTRO,SetupPage.SHOWCASE,SetupPage.HOME_MODES_INTRO,SetupPage.OPTIMIZE,SetupPage.SEARCH_APPEARANCE)
internal fun restoreSetupPage(saved:Any?):SetupPage{
 val name=when(saved){is SetupPage->saved.name;is String->saved;else->""}
 return when(name){
  // Today Page is an optional app; old setup sessions should resume at app selection.
  "DISCOVER","INTRO_FEEDBACK"->SetupPage.SUGGEST
  "KABIRWATCH_INTRO","KABIRUI_APPS"->SetupPage.REVIEW
  // Let setup sessions saved before the shorter intro finish the performance step.
  "SHOWCASE","HOME_MODES_INTRO","SEARCH_APPEARANCE","ADAPTIVE_HOME"->SetupPage.CHOICE
  "IMPORT"->SetupPage.CHOICE
  else->runCatching{SetupPage.valueOf(name)}.getOrDefault(SetupPage.WELCOME)
 }
}
internal fun previousSetupPage(history:MutableList<String>,current:SetupPage):SetupPage?{
 while(history.lastOrNull()?.let{restoreSetupPage(it)}==current)history.removeAt(history.lastIndex)
 return if(history.isEmpty())null else restoreSetupPage(history.removeAt(history.lastIndex))
}
private val setupPageStateSaver=Saver<SetupPage,Any>(save={it.name},restore={restoreSetupPage(it)})
internal fun initialHomeSetupPage(onboarded: Boolean, showIntro: Boolean, creatingMode: Boolean) = when {
 !onboarded && !showIntro && !creatingMode -> SetupPage.WELCOME
 onboarded && !showIntro -> SetupPage.CHOICE
 else -> SetupPage.LANGUAGE
}

internal fun firstRunAppSelectionPage(legalAccepted: Boolean) =
 if (legalAccepted) SetupPage.APPS else SetupPage.LEGAL

// Replaying the tour uses the same short picker. Run home setup still opens the full editor.
internal fun useEverydaySetup(onboarded:Boolean, showIntro:Boolean, creatingMode:Boolean) =
 !creatingMode && (!onboarded || showIntro)

internal fun restoreFirstRunStep(page:SetupPage, legalAccepted:Boolean, hasSelection:Boolean):SetupPage = when {
 page == SetupPage.WELCOME || page == SetupPage.LANGUAGE -> SetupPage.WELCOME
 !legalAccepted || page == SetupPage.LEGAL -> SetupPage.LEGAL
 (page == SetupPage.PLACE_CITY || page == SetupPage.DRAWER) && hasSelection -> page
 else -> SetupPage.APPS
}

internal fun restoreTourStep(page:SetupPage, legalAccepted:Boolean, hasSelection:Boolean):SetupPage = when(page){
 SetupPage.LANGUAGE,SetupPage.WELCOME,SetupPage.WHATS_NEW,SetupPage.LEGAL -> page
 SetupPage.HOME_FEATURE,SetupPage.ALL_SET -> if(legalAccepted) page else SetupPage.LEGAL
 else -> restoreFirstRunStep(page,legalAccepted,hasSelection)
}

internal fun firstRunAppKeys(chosen: List<String>, installedVisibleKeys: Set<String>): List<String> =
 chosen.asSequence().filter { it in installedVisibleKeys }.distinct().take(14).toList()

@Composable internal fun HomeSetup(a:MainActivity,onComplete:()->Unit={},onCancel:(()->Unit)?=null,showIntro:Boolean=false,creatingMode:Boolean=false){
 val quickFirstRun = !a.onboarded && !showIntro && !creatingMode
 val everydaySetup = useEverydaySetup(a.onboarded,showIntro,creatingMode)
 var page by rememberSaveable(stateSaver=setupPageStateSaver){mutableStateOf(initialHomeSetupPage(a.onboarded,showIntro,creatingMode))}
 var modeName by rememberSaveable { mutableStateOf("") }
 val validModeName = !creatingMode || (modeName.isNotBlank() && a.homeModes.none { it.name.equals(modeName.trim(), true) } && a.homeModes.size < HomeModeRepository.MAX_MODES)
 var drawerMode by rememberSaveable{mutableStateOf(if(a.onboarded) a.drawerConfig.viewMode else DrawerViewMode.GRID)}
 var setupLanguage by remember{mutableStateOf(KabirLanguages.currentOption(a))}
 val editorStates=rememberSaveableStateHolder()
 val history=rememberSaveable(saver=listSaver<SnapshotStateList<String>,String>(save={it.toList()},restore={it.toMutableStateList()})){mutableStateListOf<String>()}
 fun go(next:SetupPage){
  if(!quickFirstRun && history.lastOrNull()?.let{restoreSetupPage(it)}!=page)history.add(page.name)
  page=next
 }
 val apps=remember(a.apps,a.hiddenApps.toList()){a.apps.filter{it.key !in a.hiddenApps}}
 val chosen=rememberSaveable(saver=listSaver<SnapshotStateList<String>,String>(save={it.toList()},restore={it.toMutableStateList()})){mutableStateListOf<String>()}
 val slots=rememberSaveable(saver=listSaver<SnapshotStateList<String?>,String>(save={it.map{key->key.orEmpty()}},restore={it.map{key->key.takeIf{it.isNotBlank()}}.toMutableStateList()})){mutableStateListOf<String?>()}
 var slot by rememberSaveable{mutableIntStateOf(0)}
 var query by rememberSaveable{mutableStateOf("")}
 var widgetQuery by rememberSaveable{mutableStateOf("")}
 var clock by rememberSaveable{mutableStateOf(true)}
 var battery by rememberSaveable{mutableStateOf(true)}
 var weather by rememberSaveable{mutableStateOf(true)}
 var clockStyle by rememberSaveable{mutableIntStateOf(0)}
 var batteryStyle by rememberSaveable{mutableIntStateOf(0)}
 var clockWidth by rememberSaveable{mutableIntStateOf(4)}
 var clockHeight by rememberSaveable{mutableIntStateOf(2)}
 var batteryWidth by rememberSaveable{mutableIntStateOf(2)}
 var batteryHeight by rememberSaveable{mutableIntStateOf(1)}
 var weatherWidth by rememberSaveable{mutableIntStateOf(2)}
 var weatherHeight by rememberSaveable{mutableIntStateOf(1)}
 var searchBar by rememberSaveable{mutableStateOf(false)}
 var quickApps by rememberSaveable{mutableStateOf(false)}
 var wallpaper by rememberSaveable{mutableIntStateOf(-1)}
 var resolution by rememberSaveable{mutableIntStateOf(a.wallpaperResolution)}
 var placementStyle by rememberSaveable{mutableIntStateOf(0)}
 var showPlacementOptions by rememberSaveable{mutableStateOf(true)}
 var gridColumns by rememberSaveable{mutableIntStateOf(4)}
 var gridRows by rememberSaveable{mutableIntStateOf(6)}
 var gridDockSlots by rememberSaveable{mutableIntStateOf(4)}
 var chosenPresetName by rememberSaveable{mutableStateOf<String?>(null)}
 var iconJson by rememberSaveable{mutableStateOf(a.iconConfig.toJson().toString())}
 var badgeJson by rememberSaveable{mutableStateOf(a.badgeConfig.toJson().toString())}
 var clockJson by rememberSaveable{mutableStateOf(a.clockConfig.toJson().toString())}
 var pack by rememberSaveable{mutableStateOf(a.iconPack)}
 var labels by rememberSaveable{mutableStateOf(a.labels)}
 var weatherSource by rememberSaveable{mutableStateOf(if(everydaySetup) "auto" else a.weatherSource)}
 var locationDenied by rememberSaveable{mutableStateOf(false)}
 var weatherPlaceJson by rememberSaveable{mutableStateOf(a.weatherPlace?.toJson()?.toString())}
 var weatherRefreshMinutes by rememberSaveable{mutableIntStateOf(a.weatherRefreshMinutes)}
 val icons=IconConfig.fromJson(org.json.JSONObject(iconJson));val badges=BadgeConfig.fromJson(org.json.JSONObject(badgeJson));val clockConfig=ClockConfig.fromJson(org.json.JSONObject(clockJson))
 val weatherPlace=weatherPlaceJson?.let{WeatherPlace.fromJson(org.json.JSONObject(it))}
 var androidWidgets by remember{mutableStateOf<List<SetupAndroidWidget>>(emptyList())}
 val selectedWidgets=rememberSaveable(saver=listSaver<SnapshotStateList<String>,String>(save={it.toList()},restore={it.toMutableStateList()})){mutableStateListOf<String>()}
 var providerLoading by remember{mutableStateOf(false)}
 var providerError by remember{mutableStateOf(false)}
 var placing by remember{mutableStateOf(false)}
 var applying by remember{mutableStateOf(false)}
 var applyError by remember{mutableStateOf<String?>(null)}
 val entrance=remember{Animatable(1f)}
 val scope=rememberCoroutineScope();val now=remember{Date()}
 val remaining=chosen.filter{key->key !in slots && apps.any{it.key==key}}
 fun back(){
  if(applying || placing)return
  if(quickFirstRun){
   when(page){
    SetupPage.DRAWER->page=SetupPage.PLACE_CITY
    SetupPage.PLACE_CITY->page=SetupPage.APPS
    SetupPage.APPS,SetupPage.LEGAL->page=SetupPage.WELCOME
    else->Unit
   }
   return
  }
  val previous=previousSetupPage(history,page)
  if(previous!=null)page=previous else onCancel?.invoke()
 }
 BackHandler(enabled = !quickFirstRun || page != SetupPage.WELCOME){back()}
 if(everydaySetup){
  val restored=if(quickFirstRun)restoreFirstRunStep(page,a.legalConsentAccepted,chosen.isNotEmpty())
   else restoreTourStep(page,a.legalConsentAccepted,chosen.isNotEmpty())
  if(restored!=page){
   LaunchedEffect(restored){page=restored}
   return
  }
 }
 LaunchedEffect(a.wallpaperPhotoRevision){if(a.pendingWallpaperPhotoFile(a.activeHomeModeId).isFile)wallpaper=PersonalWallpaper.STYLE}
 LaunchedEffect(page){if(page==SetupPage.EXTRAS && androidWidgets.isEmpty()){
  providerLoading=true
  try{androidWidgets=withContext(Dispatchers.IO){a.providers().map{SetupAndroidWidget(it.provider.flattenToString(),it.loadLabel(a.packageManager),runCatching{a.packageManager.getApplicationLabel(a.packageManager.getApplicationInfo(it.provider.packageName,0)).toString()}.getOrDefault(it.provider.packageName),it)}};providerError=false}
  catch(e:CancellationException){throw e}catch(_:Exception){providerError=true}finally{providerLoading=false}
 }}
 fun place(key:String){if(placing || slot !in slots.indices)return;placing=true;scope.launch{
  entrance.snapTo(0f);slots[slot]=key;entrance.animateTo(1f,if(a.reducedMotion)snap()else tween(a.motionDuration(220)))
  val left=chosen.filter{it !in slots && apps.any{app->app.key==it}}
  if(left.isEmpty())go(SetupPage.CLOCK)else{slot=(slot+1 until slots.size).firstOrNull{slots[it]==null}?:slots.indices.first{slots[it]==null}}
  placing=false
 }}
 fun finish(){if(applying || !validModeName)return;applying=true;applyError=null;scope.launch{
  var phase="prepare setup";var wallpaperApplied=false
  val originalMode = a.activeHomeModeId
  var draftMode: HomeMode? = null
  try{
   if (creatingMode) {
    a.save()
    draftMode = checkNotNull(a.homeModeRepository.create(modeName))
   }
   val wallpaperMode = draftMode?.id ?: originalMode
   if(wallpaper!=-1){val res=wallpaperResolutions[resolution.coerceIn(0,wallpaperResolutions.lastIndex)];phase="set system wallpaper";withContext(Dispatchers.IO){when{wallpaper==PersonalWallpaper.STYLE->{if (wallpaperMode != originalMode) {
      a.pendingWallpaperPhotoFile(originalMode).copyTo(PersonalWallpaper.pendingFile(a, wallpaperMode), overwrite = true)
      val sourcePhoto = PersonalWallpaper.sourceFile(a, originalMode)
      if (sourcePhoto.isFile) sourcePhoto.copyTo(PersonalWallpaper.sourceFile(a, wallpaperMode), overwrite = true)
     }
     PersonalWallpaper.commitAndApply(a,wallpaperMode);RemoteWallpapers.clearActiveDownload(a)};wallpaper>0->RemoteWallpapers.downloadAndApply(a,wallpaper,resolution){file->LauncherWallpapers.applyDownloadedFile(a,file)};else->{LauncherWallpapers.apply(a,wallpaper,res.width,res.height);RemoteWallpapers.clearActiveDownload(a)}}};wallpaperApplied=true}
   phase="save setup preferences"
   draftMode?.let {
    checkNotNull(a.homeModeRepository.activate(it.id))
    a.homeModeRevision++
   }
   a.iconConfig=icons;a.badgeConfig=badges;a.iconPack=pack;a.labels=labels;a.clockConfig=clockConfig
   a.weatherSource=weatherSource;a.weatherPlace=weatherPlace;a.manualWeatherPlace=weatherPlace
   a.updateWeatherRefresh(weatherRefreshMinutes)
   a.wallpaperResolution=resolution
   if(wallpaper!=-1 || creatingMode)a.wallpaperStyle=wallpaper
   if(wallpaper!=PersonalWallpaper.STYLE)a.pendingWallpaperPhotoFile(a.activeHomeModeId).delete()
   a.setupCelebrationWidgets=selectedWidgets.toList()
   a.setupCelebration=true
   phase="build home layout";a.applyGuidedHome(slots.toList(),if(clock)clockStyle else null,if(battery)batteryStyle else null,searchBar,quickApps,placementStyle,clockWidth,clockHeight,batteryWidth,batteryHeight,preservePreviousModeWidgets=creatingMode,showWeather=weather,weatherWidth=weatherWidth,weatherHeight=weatherHeight,gridColumns=gridColumns,gridRows=gridRows,gridDockSlots=gridDockSlots,chosenPresetName=if(creatingMode) null else chosenPresetName)
   a.save()
   onComplete()
  }catch(e:CancellationException){throw e}catch(e:Exception){android.util.Log.e("HomeSetup","Failed during $phase (wallpaperApplied=$wallpaperApplied)",e);applyError=when{wallpaperApplied->uiText("Your wallpaper was applied, but home setup did not finish. Your choices are saved; tap Finish to retry.");wallpaper==-1->uiText("Home setup did not finish. Your choices are saved; tap Finish to retry.");else->uiString(R.string.setup_wallpaper_apply_error)};applying=false}finally{
   draftMode?.let { if (a.activeHomeModeId != it.id) a.homeModeRepository.delete(it.id) }
   applying=false
  }
 }}
 @Composable fun preview(){CompositionLocalProvider(LocalPreviewIcons provides icons,LocalPreviewClock provides clockConfig,LocalPreviewPack provides pack,LocalPreviewLabels provides labels,LocalPreviewBadges provides badges){GuidedHomePreview(a,slots.toList(),wallpaper,if(clock)clockStyle else null,if(battery)batteryStyle else null,searchBar,quickApps,placementStyle,clockWidth,clockHeight,batteryWidth,batteryHeight,weather=weather,weatherWidth=weatherWidth,weatherHeight=weatherHeight,weatherPlace=weatherPlace,weatherSource=weatherSource,large=page==SetupPage.REVIEW,columns=gridColumns,rows=gridRows,dockSlots=gridDockSlots)}}
 if(page==SetupPage.ALL_SET){
  FocusedTheme(a){SetupCelebration(a,onReplayComplete=onComplete)}
  return
 }
 if(page==SetupPage.REVIEW){
  FocusedTheme(a){
   Box(Modifier.fillMaxSize().testTag("setup_review")){
    Column(Modifier.fillMaxSize()){
     Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()){
      preview()
      Surface(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top=6.dp),
       shape=CircleShape,color=Color(0xF0172927)){
       Row(Modifier.padding(horizontal=12.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)){
        val signature by produceState<ImageBitmap?>(null){
         value=withContext(Dispatchers.IO){runCatching{a.assets.open("wallpapers/aurora.webp").use{
          android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply{inSampleSize=8})
         }?.asImageBitmap()}.getOrNull()}
        }
        signature?.let{Image(it,null,Modifier.size(22.dp).clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)}
        Text(uiString(R.string.home_screen_preview),fontSize=12.sp,color=Color.White)
       }
      }
     }
     Column(Modifier.fillMaxWidth().opticalChrome(RoundedCornerShape(topStart=20.dp,topEnd=20.dp), Color.Black).navigationBarsPadding()
      .verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp),
      horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
      if(a.onboarded && !creatingMode)Text(uiString(R.string.this_will_replace_your_current_home_screen_layout),color=Color.White,fontSize=13.sp)
      applyError?.let{Text(it,color=Color.White)}
      FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),verticalArrangement=Arrangement.spacedBy(4.dp)){
       PineGlassSecondaryButton(onClick={back()},enabled=!applying){Text(stringResource(R.string.setup_make_changes))}
       PineGlassButton(onClick={finish()},enabled=!applying && validModeName,modifier=Modifier.testTag("setup_apply")){Text(uiString(R.string.apply))}
      }
     }
    }
    if(applying)KabirLoadingOverlay(a=a,status=uiString(R.string.applying_setup),modifier=Modifier.fillMaxSize())
   }
  }
  return
 }
 if(page==SetupPage.ICONS){editorStates.SaveableStateProvider("icons"){IconSettingsScreen(a,onBack={back()},preview={preview()},onContinue={go(SetupPage.WALLPAPER)},config=icons,badges=badges,pack=pack,labels=labels,onConfig={iconJson=it.toJson().toString()},onBadges={badgeJson=it.toJson().toString()},onPack={pack=it},onLabels={labels=it})};return}
 if(page==SetupPage.CLOCK_OPTIONS){editorStates.SaveableStateProvider("clock"){ClockSettings(a,onBack={back()},onContinue={go(if(weather || clockConfig.showWeather)SetupPage.PLACE_CITY else SetupPage.EXTRAS)},config=clockConfig,onConfigChange={clockJson=it.toJson().toString()},source=weatherSource,place=weatherPlace)};return}
  if(page==SetupPage.WALLPAPER){WallpaperMarketContent(a,wallpaper,{wallpaper=it},{id,res->wallpaper=id;resolution=wallpaperResolutions.indexOf(res).coerceAtLeast(0)},onBack={back()},onPickPhoto={a.chooseWallpaperPhoto()},resolution=resolution,onResolution={resolution=it},footer={PremiumButton(uiString(R.string.s_continue),{go(SetupPage.REVIEW)})});return}
  if(page==SetupPage.HOME_FEATURE){
   FocusedTheme(a){
    androidx.activity.compose.BackHandler{back()}
    PhotoLauncherIntro(a,onStartSetup={go(if(everydaySetup) firstRunAppSelectionPage(a.legalConsentAccepted) else SetupPage.SUGGEST)})
   }
   return
  }
 fun finishFirstRun(){
  if(applying)return
  if(!a.legalConsentAccepted){go(SetupPage.LEGAL);return}
  val keys = everydayHomeKeys(chosen,apps)
  if(keys.isEmpty()){chosen.clear();page=SetupPage.APPS;return}
  applying=true
  try {
   val everyday = HomeModePresets.all.first { it.id == HomeModeRepository.EVERYDAY_ID }
   a.iconConfig=a.iconConfig.copy(scale=1.15f)
   a.labels=false
   a.clockConfig=a.clockConfig.copy(time24=android.text.format.DateFormat.is24HourFormat(a))
   a.weatherSource=weatherSource
   a.weatherPlace=weatherPlace
   a.manualWeatherPlace=weatherPlace
   a.setupCelebrationWidgets=emptyList()
   a.setupCelebration=true
   a.applyGuidedHome(keys,everyday.clockStyle.takeIf{everyday.clock},everyday.batteryStyle.takeIf{everyday.battery},
    searchBar=everyday.searchBar,quickApps=everyday.quickApps,
    clockWidth=everyday.clockWidth,clockHeight=everyday.clockHeight,
    batteryWidth=everyday.batteryWidth,batteryHeight=everyday.batteryHeight,
    showWeather=everyday.weather,weatherWidth=everyday.weatherWidth,weatherHeight=everyday.weatherHeight,
    gridColumns=everyday.columns,gridRows=5,gridDockSlots=everyday.dockSlots,promptForDefaultHome=false,freshEveryday=true)
   a.drawerConfigChanged{it.copy(viewMode=drawerMode)}
   onComplete()
  } catch(e:Exception) {
   a.setupCelebration=false
   android.util.Log.e("HomeSetup","Failed to apply Everyday setup",e)
   applyError=uiText("Home setup did not finish. Your choices are saved; tap Finish to retry.")
  } finally {
   applying=false
  }
 }
 fun completeEveryday(){
  if(!a.legalConsentAccepted){go(SetupPage.LEGAL);return}
  if(!a.onboarded){finishFirstRun();return}
  go(SetupPage.ALL_SET)
 }
 val requestWeatherPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
  if(page==SetupPage.PLACE_CITY && everydaySetup && weatherSource=="auto"){
   if(granted || hasWeatherLocationPermission(a))go(SetupPage.DRAWER) else locationDenied=true
  }
 }
 fun next(){
  if(everydaySetup && page==SetupPage.DRAWER){completeEveryday();return}
  if(everydaySetup && page==SetupPage.APPS){
   if(!a.legalConsentAccepted){go(SetupPage.LEGAL);return}
   if(chosen.isNotEmpty())go(SetupPage.PLACE_CITY)
   return
  }
  if(quickFirstRun){
   when(page){
    SetupPage.WELCOME,SetupPage.LEGAL->go(firstRunAppSelectionPage(a.legalConsentAccepted))
    else->go(SetupPage.WELCOME)
   }
   return
  }
  when(page){
   SetupPage.LANGUAGE->go(SetupPage.WELCOME);SetupPage.OPTIMIZE->go(SetupPage.WELCOME);SetupPage.WELCOME->go(SetupPage.WHATS_NEW);SetupPage.WHATS_NEW->go(if(a.legalConsentAccepted)SetupPage.HOME_FEATURE else SetupPage.LEGAL);SetupPage.LEGAL->go(SetupPage.HOME_FEATURE);SetupPage.HOME_FEATURE->go(SetupPage.SUGGEST);SetupPage.PHILOSOPHY->go(SetupPage.SUGGEST);SetupPage.SEARCH_INTRO->go(SetupPage.SUGGEST);SetupPage.SHOWCASE,SetupPage.HOME_MODES_INTRO,SetupPage.SEARCH_APPEARANCE->go(SetupPage.SUGGEST)
  SetupPage.SUGGEST->go(SetupPage.APPS)
  SetupPage.APPS->{chosen.removeAll{key->apps.none{it.key==key}};val valid=chosen.toSet();for(i in slots.indices)if(slots[i] !in valid)slots[i]=null;while(slots.size<maxOf(8,chosen.size))slots.add(null);slot=slots.indexOfFirst{it==null}.coerceAtLeast(0);go(if(chosen.all{it in slots})SetupPage.WALLPAPER else SetupPage.PLACE)}
  SetupPage.CLOCK->go(SetupPage.BATTERY);SetupPage.BATTERY->go(SetupPage.WEATHER);SetupPage.WEATHER->go(if(clock)SetupPage.CLOCK_OPTIONS else if(weather)SetupPage.PLACE_CITY else SetupPage.EXTRAS);SetupPage.PLACE_CITY->go(SetupPage.EXTRAS);SetupPage.EXTRAS->go(SetupPage.ICONS);else->Unit
 }}
 if(page==SetupPage.WELCOME){
  FocusedTheme(a){
   androidx.activity.compose.BackHandler(enabled = !quickFirstRun){back()}
   WelcomeScreen(a,onBack=if(quickFirstRun)null else ::back,onNext={next()})
  }
  return
 }
 val compactAppSelection=page==SetupPage.APPS && LocalConfiguration.current.screenWidthDp>=600 && LocalConfiguration.current.screenHeightDp<600
  val setupTitle=when{
   page==SetupPage.LANGUAGE->stringResource(R.string.setup_language_title)
   page==SetupPage.SUGGEST || (everydaySetup && page==SetupPage.APPS)->uiString(R.string.pick_your_most_used_apps)
   page==SetupPage.DRAWER->uiString(R.string.settings_app_drawer)
   page==SetupPage.WEATHER->uiString(R.string.weather_widget)
   page==SetupPage.PLACE && showPlacementOptions->uiString(R.string.choose_a_layout)
   page==SetupPage.PLACE && !showPlacementOptions->uiString(R.string.arrange_apps)
   page==SetupPage.OPTIMIZE->""
   page.isIntroduction->""
   else->uiText(page.title)
  }
  val setupDescription=when{
   compactAppSelection || page==SetupPage.LANGUAGE || page==SetupPage.OPTIMIZE -> ""
   page==SetupPage.DRAWER -> uiString(R.string.drawer_layout_and_categories_description)
   page==SetupPage.APPS && everydaySetup -> uiString(if(a.onboarded) R.string.everyday_setup_replay else R.string.everyday_setup_apps)
   page==SetupPage.WEATHER -> uiString(R.string.setup_weather_description)
   page==SetupPage.PLACE && showPlacementOptions -> uiString(R.string.pick_from_five_preset_layouts)
   page==SetupPage.PLACE && !showPlacementOptions -> uiString(R.string.setup_pick_apps_or_layout)
   page==SetupPage.SUGGEST -> ""
   else -> uiText(page.description)
  }
  val continueLabel=stringResource(R.string.language_continue)
  val nextLabel=stringResource(R.string.action_next)
  val startSetupLabel=uiString(R.string.start_setup)
  val arrangeAppsLabel=uiString(R.string.arrange_apps)
  val applyingSetupLabel=uiString(R.string.applying_setup)
  val setupFooter:(@Composable ()->Unit)?=when {
   page in listOf(SetupPage.CHOICE,SetupPage.PLACE,SetupPage.OPTIMIZE,SetupPage.LEGAL) || compactAppSelection -> null
   everydaySetup && page==SetupPage.PLACE_CITY -> {{
    val auto=weatherSource=="auto"
    PremiumButton(uiString(if(auto) R.string.weather_use_device_location else R.string.s_continue),{
     if(auto && !hasWeatherLocationPermission(a)){
      locationDenied=false
      requestWeatherPermission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
     }else go(SetupPage.DRAWER)
    },enabled=!applying && (auto || weatherPlace!=null))
   }}
   page==SetupPage.WHATS_NEW || page==SetupPage.DRAWER -> {{PremiumButton(continueLabel,{next()},enabled=!applying)}}
   else -> {{PremiumButton(when(page){SetupPage.LANGUAGE->continueLabel;SetupPage.SEARCH_INTRO->uiString(R.string.setup_start_guided);SetupPage.SHOWCASE,SetupPage.HOME_MODES_INTRO,SetupPage.SEARCH_APPEARANCE->startSetupLabel;SetupPage.APPS->if(everydaySetup)uiString(R.string.s_continue)else arrangeAppsLabel;else->nextLabel},{next()},enabled=!applying && !placing && (page!=SetupPage.APPS || chosen.isNotEmpty()))}}
  }
  FocusedTheme(a){Box(Modifier.fillMaxSize()){CompositionLocalProvider(LocalPreviewClock provides clockConfig){FocusedPage(setupTitle,setupDescription,onBack={back()},footer=setupFooter){
  @OptIn(ExperimentalSharedTransitionApi::class)
  SharedTransitionLayout {
   AnimatedContent(
    page,
    transitionSpec={
     if (a.reducedMotion) {
      fadeIn(snap()) togetherWith fadeOut(snap())
     } else if (a.power < 120) {
      fadeIn(tween(180)) togetherWith fadeOut(tween(150))
     } else {
      val forward = targetState.ordinal >= initialState.ordinal
      (scaleIn(initialScale = 0.88f, animationSpec = tween(a.motionDuration(480), easing = FastOutSlowInEasing)) +
       slideInHorizontally(animationSpec = tween(a.motionDuration(480), easing = FastOutSlowInEasing)) { if (forward) it / 3 else -it / 3 } +
       fadeIn(animationSpec = tween(a.motionDuration(400)))) togetherWith
       (scaleOut(targetScale = 0.92f, animationSpec = tween(a.motionDuration(320), easing = FastOutSlowInEasing)) +
        slideOutHorizontally(animationSpec = tween(a.motionDuration(320), easing = FastOutSlowInEasing)) { if (forward) -it / 4 else it / 4 } +
        fadeOut(animationSpec = tween(a.motionDuration(260))))
     }
    },
    label="setup_page"
   ){current->
    val morphTransform = { _: androidx.compose.ui.geometry.Rect, _: androidx.compose.ui.geometry.Rect ->
     if (a.reducedMotion || a.power < 120) snap<androidx.compose.ui.geometry.Rect>()
     else spring<androidx.compose.ui.geometry.Rect>(dampingRatio = 0.84f, stiffness = 220f)
    }
    val titleMod = Modifier.sharedBounds(
     rememberSharedContentState(key = "intro_3d_title"),
     animatedVisibilityScope = this@AnimatedContent,
     boundsTransform = morphTransform
    )
    val stageMod = Modifier.sharedBounds(
     rememberSharedContentState(key = "intro_3d_stage"),
     animatedVisibilityScope = this@AnimatedContent,
     boundsTransform = morphTransform
    )
    when(current){
   SetupPage.LANGUAGE->LanguagePickerContent(
    selected=setupLanguage,
    onSelect={
     setupLanguage=it
     KabirLanguages.apply(a,it.tag)
    }
   )
   SetupPage.OPTIMIZE->ExperienceTierSetup(a,onContinue={next()})
   SetupPage.WELCOME->Unit // Rendered by the full-screen path above.
   SetupPage.WHATS_NEW->WhatsNewInSix()
   SetupPage.LEGAL->LegalConsentScreen(
    activity = a,
    onAccept = {
     a.acceptLegalConsent()
     next()
    },
    embedded = true
   )
   SetupPage.HOME_FEATURE->Unit // Rendered by the full-screen path above.
   SetupPage.PHILOSOPHY->PhilosophyScreen(a, titleMod, stageMod)
   SetupPage.SEARCH_INTRO->SearchIntroScreen(a, titleMod, stageMod)
   SetupPage.SHOWCASE,SetupPage.HOME_MODES_INTRO->HomeFeatureScreen(a, titleMod, stageMod)
   SetupPage.SEARCH_APPEARANCE->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
    IntroLabel(uiString(R.string.search_style))
    IntroTitle(uiString(R.string.search_background))
    IntroCopy(uiString(R.string.choose_a_clear_or_frosted_background_when_search_is_open_you))
    SearchAppearancePreviews(a.searchFrosted){a.searchFrosted=it;a.save()}
   }
   SetupPage.CHOICE->Column(Modifier.verticalScroll(rememberScrollState())){
    Text(stringResource(R.string.setup_choice_copy),fontSize=14.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(bottom=20.dp))
    if (creatingMode) {
     OutlinedTextField(modeName, { modeName = it.take(24) }, label = { Text(uiString(R.string.mode_name)) },
         singleLine = true, isError = modeName.isNotBlank() && !validModeName,
         modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
    }
    PremiumButton(stringResource(R.string.setup_start_guided),{go(SetupPage.SUGGEST)},enabled=validModeName)
   TextButton(enabled=validModeName,onClick={
     if (creatingMode) {
      a.save()
      val mode = a.homeModeRepository.create(modeName) ?: return@TextButton
      if (a.homeModeRepository.activate(mode.id) == null) return@TextButton
      a.homeModeRevision++
      a.wallpaperStyle = -1
     }
     a.startManualHome(preservePreviousModeWidgets=creatingMode)
     onComplete()
    },modifier=Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp)){
     Text(stringResource(R.string.setup_start_blank),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
   }
   SetupPage.DRAWER->Column(Modifier.fillMaxSize()){
    applyError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
    SetupDrawerOptions(drawerMode){drawerMode=it}
   }
   SetupPage.PLACE_CITY->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
    WeatherLocationEditor(a,weatherSource,weatherPlace,onSelection={mode,city->
     weatherSource=mode
     weatherPlaceJson=city?.toJson()?.toString()
     locationDenied=false
    },refreshMinutes=weatherRefreshMinutes,onRefresh={weatherRefreshMinutes=it},cityOnly=everydaySetup)
    if(everydaySetup){
     if(locationDenied)Text(uiString(R.string.weather_device_location_denied),color=MaterialTheme.colorScheme.error)
     TextButton(onClick={
      weatherSource=if(a.onboarded)a.weatherSource else "manual"
      weatherPlaceJson=if(a.onboarded)a.weatherPlace?.toJson()?.toString() else null
      go(SetupPage.DRAWER)
     },modifier=Modifier.align(Alignment.CenterHorizontally).heightIn(min=48.dp)){Text(uiString(R.string.do_later))}
    }
   }
   SetupPage.SUGGEST->UsageSuggestions(
    a,apps,chosen.toList(),
    onChoose={suggested->chosen.clear();chosen.addAll(suggested)},
    onManual={go(SetupPage.APPS)}
   )
   SetupPage.APPS->Column(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }){
       applyError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
       val selectionScroll=rememberLazyListState()
       Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(uiFormat(R.string.setup_selected_apps_limit,"count" to chosen.size,"max" to 14),modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
        if(compactAppSelection){
         if(chosen.isNotEmpty())TextButton(onClick={scope.launch{selectionScroll.animateScrollToItem(0)}}){Text(uiString(R.string.view_selected))}
         PineGlassButton(onClick={next()},enabled=chosen.isNotEmpty()&&!applying,modifier=Modifier.heightIn(min=48.dp),shape=RoundedCornerShape(15.dp),contentPadding=PaddingValues(horizontal=16.dp,vertical=8.dp)){Text(uiString(if(everydaySetup)R.string.s_continue else R.string.arrange_apps),fontSize=13.sp,fontWeight=FontWeight.SemiBold)}
        }else if(chosen.isNotEmpty())TextButton(onClick={scope.launch{selectionScroll.animateScrollToItem(0)}}){Text(uiString(R.string.view_selected))}
       }
       LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("setup_app_selection_list"),state=selectionScroll,verticalArrangement=Arrangement.spacedBy(10.dp)){
        if(everydaySetup) item("setup_auto_pick"){
         FirstRunAutoPick(a,apps,chosen.toList()) { keys -> chosen.clear();chosen.addAll(keys) }
        }
        item("selected_apps"){
         if(chosen.isEmpty()){Spacer(Modifier.height(2.dp))}
         else Surface(Modifier.fillMaxWidth().animateContentSize(tween(a.motionDuration(180))),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceVariant,border=BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=.25f))){
          Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
           Text(uiFormat(R.string.setup_selected_apps_count,"count" to chosen.size),style=MaterialTheme.typography.titleMedium)
           Text(uiString(R.string.tap_an_app_to_remove_it),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
           chosen.mapNotNull{key->apps.find{it.key==key}}.chunked(4).forEach{group->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
             group.forEach{app->
              Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable{chosen.remove(app.key)}.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
               Box{
                AppIcon(app,a.round,Modifier.size(44.dp))
                Box(Modifier.align(Alignment.TopEnd).size(17.dp).background(MaterialTheme.colorScheme.primary,CircleShape),contentAlignment=Alignment.Center){Text("-",fontSize=13.sp,color=MaterialTheme.colorScheme.onPrimary)}
               }
               Text(a.appLabel(app),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=6.dp))
              }
             }
             repeat(4-group.size){Spacer(Modifier.weight(1f))}
            }
           }
         }
         }
        }
        item("find_app"){
         OutlinedTextField(query,onValueChange={query=it},singleLine=true,label={Text(uiString(R.string.search_apps))},modifier=Modifier.fillMaxWidth())
         Text(uiString(R.string.all_apps),fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(top=14.dp))
         if(AppCatalog.isLoading && apps.isEmpty())LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        items(apps.filter{it.label.contains(query,true)||a.appLabel(it).contains(query,true)},key={it.key}){app->val selected=app.key in chosen
         Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if(selected)MaterialTheme.colorScheme.primary.copy(alpha=.12f) else Color.Transparent).clickable(enabled=selected || chosen.size<14){if(selected)chosen.remove(app.key)else chosen.add(app.key)}.padding(horizontal=10.dp,vertical=9.dp).testTag("setup_first_app_row"),verticalAlignment=Alignment.CenterVertically){
          AppIcon(app,a.round,Modifier.size(38.dp));Text(a.appLabel(app),modifier=Modifier.weight(1f).padding(horizontal=14.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
          Checkbox(selected,onCheckedChange=null,enabled=selected || chosen.size<14)
         }
        }
       }
      }

   SetupPage.PLACE->if(showPlacementOptions)Column(Modifier.fillMaxSize()){
       LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
        items(HomeModePresets.all,key={it.id}){preset->
         SetupHomeModeOption(a,chosen.toList(),preset,wallpaper){
          chosenPresetName=null
          placementStyle=preset.index
          gridColumns=preset.columns
          gridRows=preset.rows
          gridDockSlots=preset.dockSlots
          val ordered=HomeModePresets.resolveApps(apps,chosen.toList(),preset){a.appLabel(it)}
          slots.clear();repeat(maxOf(8,ordered.size)){slots.add(null)};ordered.forEachIndexed{index,key->if(index in slots.indices)slots[index]=key}
          showPlacementOptions=false
          go(SetupPage.CLOCK)
         }
        }
       }
       Spacer(Modifier.height(10.dp))
       Surface(
        onClick={chosenPresetName=null;showPlacementOptions=false},
        shape=RoundedCornerShape(18.dp),
        color=MaterialTheme.colorScheme.primary.copy(alpha=0.16f),
        border=BorderStroke(1.5.dp,MaterialTheme.colorScheme.primary.copy(alpha=0.55f))
       ){
        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
         Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
          Text(uiString(R.string.setup_custom_home_layout),fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
          Text(uiString(R.string.build_your_own_home_mode_desc),fontSize=12.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         }
         Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primary){
          Text(uiString(R.string.customize),fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onPrimary,modifier=Modifier.padding(horizontal=14.dp,vertical=8.dp))
         }
        }
       }
      }else Column(Modifier.fillMaxSize()){
       Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
        Text(uiFormat(R.string.setup_placement_progress,"current" to (slots.count{it!=null}+if(placing)0 else 1),"total" to chosen.size,"spot" to if(slot<gridDockSlots)uiFormat(R.string.setup_dock_spot,"number" to slot+1) else uiFormat(R.string.setup_home_spot,"number" to slot-gridDockSlots+1)),fontSize=13.sp,color=MaterialTheme.colorScheme.primary,modifier=Modifier.weight(1f))
        TextButton(onClick={showPlacementOptions=true},enabled=!placing){Text(uiString(R.string.setup_optional_choose_layout),fontSize=12.sp)}
       }
       Row(Modifier.fillMaxWidth().padding(top=4.dp,bottom=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(uiString(R.string.grid),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(Triple(3,5,3),Triple(4,6,4),Triple(5,6,5)).forEach{(c,r,d)->
         val selected=gridColumns==c && gridRows==r
         FilterChip(selected=selected,onClick={gridColumns=c;gridRows=r;gridDockSlots=d},label={Text("${c}×$r",fontSize=12.sp)})
        }
       }
       SetupSlotsPreview(a,slots,slot,{entrance.value},Modifier.fillMaxWidth().height(200.dp).padding(vertical=6.dp),gridColumns,gridDockSlots)
       if(!placing && remaining.isNotEmpty())Text(uiString(R.string.tap_an_app_to_place_it_here),fontSize=14.sp,fontWeight=FontWeight.Medium)
       LazyColumn(Modifier.weight(1f)){
        items(remaining,key={it}){key->apps.find{it.key==key}?.let{app->
         Row(Modifier.fillMaxWidth().clickable(enabled=!placing){place(key)}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){AppIcon(app,a.round,Modifier.size(36.dp));Text(a.appLabel(app),modifier=Modifier.weight(1f).padding(start=14.dp));Text(uiString(R.string.place),color=MaterialTheme.colorScheme.primary,fontSize=13.sp)}
        }}
       }
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        if(slots.count{it==null}>remaining.size && !placing)TextButton(onClick={slot=(slot+1 until slots.size).firstOrNull{slots[it]==null}?:slots.indices.first{slots[it]==null}}){Text(uiString(R.string.skip_spot))}
        else Spacer(Modifier.width(1.dp))
        PineGlassButton(onClick={go(SetupPage.CLOCK)},enabled=!placing){Text(uiString(R.string.next_widgets))}
       }
      }

  SetupPage.CLOCK->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
    FocusToggle(uiString(R.string.show_clock_widget),clock,onChange={clock=it})
    if(clock)StyleGallery(true,clockStyle,now,clockWidth,clockHeight,gridColumns,gridRows,clockConfig,
     a.weather?:remember{setupPreviewWeatherReading()},if(weatherSource=="auto")a.deviceWeatherPlace?:weatherPlace else weatherPlace){clockStyle=it}
    if(clock)WidgetSizeChoice(clockWidth,clockHeight){w,h->clockWidth=w;clockHeight=h}
   }
   SetupPage.BATTERY->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
    FocusToggle(uiString(R.string.show_battery_widget),battery,onChange={battery=it})
    if(battery)StyleGallery(false,batteryStyle,now,batteryWidth,batteryHeight,gridColumns,gridRows){batteryStyle=it}
    if(battery)WidgetSizeChoice(batteryWidth,batteryHeight){w,h->batteryWidth=w;batteryHeight=h}
   }
   SetupPage.WEATHER->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
    val sampleWeather=remember{setupPreviewWeatherReading()}
    val previewPlace=if(weatherSource=="auto")a.deviceWeatherPlace?:weatherPlace else weatherPlace
    FocusToggle(uiString(R.string.show_weather_widget),weather,onChange={weather=it})
    if(weather){
     Surface(
      modifier=Modifier.fillMaxWidth().padding(top=12.dp).testTag("setup_weather_preview"),
      shape=RoundedCornerShape(16.dp),
      color=MaterialTheme.colorScheme.surfaceVariant,
      border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)
     ){
      BoxWithConstraints(
       modifier=Modifier.fillMaxWidth().padding(16.dp).heightIn(min=104.dp),
       contentAlignment=Alignment.Center
      ){
       val tileWidth=minOf(maxWidth,72.dp*weatherWidth)
       val tileHeight=minOf(240.dp,72.dp*weatherHeight)
       Box(Modifier.size(tileWidth,tileHeight)){
        WeatherWidget(
         a.weather?:sampleWeather,
         WeatherWidgetSettings(
          place=previewPlace?:WeatherPlace(uiString(R.string.weather_nearby_location),0.0,0.0),
          fahrenheit=clockConfig.fahrenheit,
          source=weatherSource
         ),
         reducedMotion=a.reducedMotion
        )
       }
      }
     }
     WidgetSizeChoice(weatherWidth,weatherHeight){w,h->weatherWidth=w;weatherHeight=h}
     Text(uiString(R.string.temperature),fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(top=16.dp,bottom=8.dp))
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      FilterChip(!clockConfig.fahrenheit,onClick={clockJson=clockConfig.copy(fahrenheit=false).toJson().toString()},label={Text(uiString(R.string.celsius_c))},modifier=Modifier.weight(1f))
      FilterChip(clockConfig.fahrenheit,onClick={clockJson=clockConfig.copy(fahrenheit=true).toJson().toString()},label={Text(uiString(R.string.fahrenheit_f))},modifier=Modifier.weight(1f))
     }
    }
   }
   SetupPage.EXTRAS->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
       Text(uiString(R.string.app_widgets),fontSize=20.sp,fontWeight=FontWeight.Medium)
       Text(uiString(R.string.search_for_an_app_to_add_its_widgets_or_skip_for_now),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))
       OutlinedTextField(widgetQuery,onValueChange={widgetQuery=it},singleLine=true,label={Text(uiString(R.string.search_apps_e_g_spotify))},modifier=Modifier.fillMaxWidth().padding(vertical=12.dp))
       if(providerLoading)LinearProgressIndicator(Modifier.fillMaxWidth())
       if(providerError)Text(uiString(R.string.couldnt_load_widgets_you_can_add_them_later_from_the_home_sc),fontSize=13.sp)
       val matches=androidWidgets.filter{it.appName.contains(widgetQuery.trim(),true) || it.name.contains(widgetQuery.trim(),true)}
       if(widgetQuery.isNotBlank() && matches.isEmpty() && !providerLoading)Text(uiString(R.string.no_widgets_found_for_that_app),fontSize=13.sp)
       if(widgetQuery.isNotBlank())matches.forEach{widget->
        val selected=widget.component in selectedWidgets
        Surface(Modifier.fillMaxWidth().padding(bottom=12.dp),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant){
         Column(Modifier.clickable(enabled=selected || selectedWidgets.size<4){if(selected)selectedWidgets.remove(widget.component)else selectedWidgets.add(widget.component)}.padding(14.dp)){
          Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(widget.appName,fontWeight=FontWeight.Medium);Text(widget.name,fontSize=13.sp)};Checkbox(selected,onCheckedChange=null,enabled=selected || selectedWidgets.size<4)}
          AppWidgetPreview(a,widget.info)
         }
        }
       }
       Text(uiFormat(R.string.setup_widgets_selected_count,"count" to selectedWidgets.size),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)

   }
   else->Unit
    }
   }
  }
 }}
 if(applying){
  KabirLoadingOverlay(a=a,status=applyingSetupLabel,modifier=Modifier.fillMaxSize())
 }
 }}
}

@Composable internal fun WidgetSizeChoice(width:Int,height:Int,onChange:(Int,Int)->Unit){
 Column(Modifier.fillMaxWidth().padding(top=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(uiString(R.string.widget_size),fontSize=14.sp,fontWeight=FontWeight.Medium)
  listOf(1 to 1,2 to 1,2 to 2,3 to 1,3 to 2,4 to 2,4 to 4).chunked(4).forEach{sizes->
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    sizes.forEach{(w,h)->
     val selected=width==w&&height==h
     Surface(onClick={onChange(w,h)},modifier=Modifier.weight(1f).heightIn(min=44.dp).testTag("setup_widget_size_${w}x$h"),shape=RoundedCornerShape(14.dp),color=if(selected)MaterialTheme.colorScheme.primary.copy(alpha=.2f)else MaterialTheme.colorScheme.surfaceVariant,border=BorderStroke(if(selected)2.dp else 1.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){
      Box(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=11.dp),contentAlignment=Alignment.Center){Text("${w}×$h",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurface)}
     }
    }
    repeat(4-sizes.size){Spacer(Modifier.weight(1f))}
   }
  }
 }
}

@Composable private fun SetupToggle(title:String,value:Boolean,change:(Boolean)->Unit){FocusToggle(title,value,onChange=change)}
@Composable internal fun StyleGallery(
 clock:Boolean,selected:Int,now:Date,
 spanWidth:Int=if(clock)4 else 2,spanHeight:Int=if(clock)2 else 1,columns:Int=4,rows:Int=6,
 config:ClockConfig?=null,weather:WeatherReading?=null,place:WeatherPlace?=null,pick:(Int)->Unit
){
 val kind=if(clock)"clock" else "battery"
 val names=if(clock)clockNames else batteryNames
 val groups=remember(kind){WidgetStyleCatalog.groups(kind)}
 var selectedGroup by remember(kind){mutableStateOf(groups.first())}
 val styleIds=remember(kind,selectedGroup){WidgetStyleCatalog.stylesInGroup(kind,selectedGroup)}
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
  if(groups.size>1) {
   Text(uiString(R.string.choose_a_style),fontSize=14.sp,fontWeight=FontWeight.Medium)
   Text(uiString(R.string.start_with_featured_browse_all_if_you_want_every_face),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
   WidgetStyleCategories(
    kind = kind,
    selected = selectedGroup,
    onSelect = { selectedGroup = it },
    chipModifier = { group -> Modifier.testTag("setup_widget_${kind}_group_${group.lowercase().replace(' ', '_')}") },
    label = { group ->
     when (group) {
      "All" -> uiFormat(R.string.setup_all_count, "count" to WidgetStyleCatalog.stylesInGroup(kind, group).size)
      "New" -> uiFormat(R.string.setup_new_count, "count" to WidgetStyleCatalog.stylesInGroup(kind, group).size)
      else -> uiText(group)
     }
    }
   )
  }
  LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(end=4.dp),modifier=Modifier.testTag("setup_widget_${kind}_styles")){
   items(styleIds.size,key={styleIds[it]}){index->
    val style=styleIds[index]
    val tileWidth = if (clock) Modifier.width(170.dp) else Modifier.fillParentMaxWidth(.48f)
    Column(tileWidth.border(if(selected==style)2.dp else 1.dp,if(selected==style)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(18.dp)).clickable{pick(style)}.padding(6.dp).testTag("setup_widget_${kind}_style_$style")){
     Box(Modifier.fillMaxWidth().height(105.dp),contentAlignment=Alignment.Center){
      WidgetSpanPreview(spanWidth,spanHeight,columns,rows) {
       if(clock)ClockStyleFace(style,now,BATTERY_PREVIEW_PERCENT,config,weather,place,instanceScoped=config!=null)
       else BatteryChoicePreview(style)
      }
     }
     Text(uiText(names[style])+if(selected==style)" ✓"else"",fontSize=13.sp,modifier=Modifier.padding(5.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
    }
   }
  }
 }
}
@Composable private fun SetupSlotsPreview(a:MainActivity,slots:List<String?>,active:Int,progress:()->Float,modifier:Modifier,columns:Int=4,dockSlots:Int=4){
 val cols=columns.coerceIn(3,5)
 val dockCount=dockSlots.coerceIn(3,5)
 Surface(modifier,shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceVariant){
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   repeat(3){row->Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    repeat(cols){col->val index=dockCount+row*cols+col
     SetupSlot(a,slots.getOrNull(index),index==active,progress,Modifier.weight(1f).fillMaxHeight(),index<slots.size)
    }
   }}
   HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
   Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    repeat(dockCount){index->SetupSlot(a,slots.getOrNull(index),index==active,progress,Modifier.weight(1f).fillMaxHeight(),true)}
   }
  }
 }
}
@Composable private fun SetupSlot(a:MainActivity,key:String?,active:Boolean,progress:()->Float,modifier:Modifier,enabled:Boolean){
 Box(modifier.background(if(active)MaterialTheme.colorScheme.primaryContainer else  MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(10.dp)).border(if(active)2.dp else 1.dp,if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){
  if(key!=null)a.apps.find{it.key==key}?.let{AppIcon(it,a.round,Modifier.size(30.dp).graphicsLayer{if(active){alpha=progress();scaleX=.65f+.35f*progress();scaleY=scaleX}})}
  else if(active)Text("+",color=MaterialTheme.colorScheme.primary,fontSize=22.sp)
  else if(enabled)Text("•",color=MaterialTheme.colorScheme.outline)
 }
}
@Composable private fun SetupHomeModeOption(a:MainActivity,chosen:List<String>,preset:HomeModePresetSpec,currentWallpaper:Int,select:()->Unit){
 val resolvedKeys=remember(a.apps,chosen,preset){HomeModePresets.resolveApps(a.apps,chosen,preset){a.appLabel(it)}}
 val workspace=remember(resolvedKeys,preset){
  HomeModePresets.buildWorkspace(
   slots=resolvedKeys,
   columns=preset.columns,
   rows=preset.rows,
   dockSlots=preset.dockSlots,
   clockStyle=if(preset.clock) preset.clockStyle else null,
   batteryStyle=if(preset.battery) preset.batteryStyle else null,
   searchBar=preset.searchBar,
   quickApps=preset.quickApps,
   clockWidth=preset.clockWidth,
   clockHeight=preset.clockHeight,
   batteryWidth=preset.batteryWidth,
   batteryHeight=preset.batteryHeight,
   showWeather=preset.weather,
   weatherWidth=preset.weatherWidth,
   weatherHeight=preset.weatherHeight
  )
 }
 val wallpaperId=if(currentWallpaper!=-1) currentWallpaper else a.wallpaperStyle
 val wallpaper by produceState<ImageBitmap?>(null,wallpaperId){
  value=withContext(Dispatchers.IO){
   runCatching{
    when{
     wallpaperId==PersonalWallpaper.STYLE->LauncherWallpapers.bitmap(a,wallpaperId,360,640).asImageBitmap()
     wallpaperId>0->{
      if(RemoteWallpapers.entries.isEmpty())RemoteWallpapers.restoreCache(a)
      if(RemoteWallpapers.entries.none{it.id==wallpaperId})RemoteWallpapers.loadCatalog(a)
      RemoteWallpapers.preview(a,wallpaperId)?.asImageBitmap()
     }
     wallpaperId==0->LauncherWallpapers.bitmap(a,0,360,640).asImageBitmap()
     else->null
    }
   }.getOrNull()
  }
 }
 val appsByKey=remember(a.apps){a.apps.associateBy{it.key}}
 val configuration=LocalConfiguration.current
 val now=remember{Date()}
 val sampleWeather=remember{setupPreviewWeatherReading()}
 val widgetCount=listOf(preset.clock,preset.battery,preset.weather,preset.searchBar).count{it}
 Surface(onClick=select,shape=RoundedCornerShape(22.dp),color=Color(0xFF111111),border=BorderStroke(1.dp,Color.White.copy(alpha=0.14f))){
  Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
   BoxWithConstraints(
    Modifier.height(206.dp).aspectRatio(0.54f).clip(RoundedCornerShape(16.dp)).background(KabirDesign.chromeRaised).border(1.dp,Color.White.copy(alpha=0.22f),RoundedCornerShape(16.dp))
   ){
    val fullWidth=configuration.screenWidthDp.dp
    val previewScale=maxWidth/fullWidth
    val fullHeight=maxHeight/previewScale
    Box(Modifier.requiredSize(fullWidth,fullHeight).graphicsLayer{scaleX=previewScale;scaleY=previewScale}){
     wallpaper?.let{Image(it,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)}
     Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=0.22f)))
     val cellWidth=(fullWidth-24.dp)/preset.columns
     val cellHeight=(fullHeight-92.dp)/preset.rows
     workspace.items.filter{it.page==0}.forEach{item->
      Box(Modifier.offset(12.dp+cellWidth*item.x,cellHeight*item.y).size(cellWidth*item.w,cellHeight*item.h),contentAlignment=Alignment.Center){
       when(item.kind){
        "clock"->ClockStyleFace(item.style,now,72)
        "battery"->BatteryChoicePreview(item.style)
        "weather"->WeatherWidget(a.weather?:sampleWeather,WeatherWidgetSettings(place=a.weatherPlace?:WeatherPlace(uiString(R.string.weather_nearby_location),0.0,0.0),fahrenheit=a.clockConfig.fahrenheit,source=a.weatherSource),reducedMotion=true)
        "app"->appsByKey[item.key]?.let{app->Column(horizontalAlignment=Alignment.CenterHorizontally){AppIcon(app,a.round,Modifier.size(if(preset.columns>=5) 48.dp else 56.dp));if(a.labels)Text(a.appLabel(app),fontSize=13.sp,lineHeight=15.sp,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.fillMaxWidth().padding(top=3.dp),textAlign=TextAlign.Center)}}
        "search_bar"->Surface(Modifier.fillMaxWidth().padding(6.dp),shape=RoundedCornerShape(30.dp),color=Color.White.copy(alpha=.16f)){Text(uiString(R.string.search_apps_and_more),color=Color.White,modifier=Modifier.padding(14.dp))}
       }
      }
     }
     Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).height(70.dp).background(Color.White.copy(alpha=.14f),RoundedCornerShape(28.dp)),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
      workspace.dock.take(preset.dockSlots).forEach{key->Box(Modifier.weight(1f),contentAlignment=Alignment.Center){appsByKey[key]?.let{AppIcon(it,a.round,Modifier.size(if(preset.columns>=5) 48.dp else 56.dp))}}}
     }
    }
   }
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Text(uiString(preset.nameRes),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
    Text(uiString(preset.descriptionRes),fontSize=12.5.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    Text(uiFormat(R.string.home_mode_layout_summary,"cols" to preset.columns,"rows" to preset.rows,"count" to widgetCount),fontSize=11.5.sp,color=MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(2.dp))
    Surface(
     onClick=select,
     shape=RoundedCornerShape(12.dp),
     color=Color(0xFF151515),
     border=BorderStroke(1.dp,Color.White.copy(alpha=0.28f))
    ){
     Text(uiString(R.string.setup_use_layout),fontSize=12.5.sp,fontWeight=FontWeight.SemiBold,color=Color.White,modifier=Modifier.padding(horizontal=12.dp,vertical=8.dp))
    }
   }
  }
 }
}
