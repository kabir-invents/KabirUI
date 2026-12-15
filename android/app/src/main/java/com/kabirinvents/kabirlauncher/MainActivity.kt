package com.kabirinvents.kabirlauncher

import android.appwidget.*
import android.content.*
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
data class ContactItem(val name: String, val number: String)
@Immutable data class AppCustomization(val label:String="",val showLabel:Boolean=true,val iconUri:String="",val shape:Int=-1,val scale:Float=1f) {
 fun isDefault()=label.isBlank() && showLabel && iconUri.isBlank() && shape==-1 && scale==1f
}

private const val PREF_MONOCHROME_ACCENT_MIGRATED = "monochrome_accent_default_migrated_v1"
private const val REQUEST_CONFIGURE_APP_WIDGET = 0x4B10
private const val REQUEST_EDIT_APP_WIDGET = 0x4B11

class MainActivity: AppCompatActivity() {
 private val prefs by lazy { PrivateModePreferences(getSharedPreferences("launcher", MODE_PRIVATE)) }
 internal val homeModeRepository by lazy { HomeModeRepository(this) }
 internal val homeModes get() = homeModeRepository.modes()
 internal val homeModeSchedules get() = homeModeRepository.schedules()
 internal val activeHomeModeId get() = homeModeRepository.activeId()
 internal val activeHomeModeName get() = homeModeRepository.activeMode()?.name ?: "Everyday"
 internal var homeModeRevision by mutableIntStateOf(0)
 internal var pendingScheduledModeId by mutableStateOf<String?>(null)
 internal var homeInteractionActive by mutableStateOf(true)
 internal var backupBusy by mutableStateOf(false)
 internal var backupReview by mutableStateOf<LauncherBackup.ParsedBackup?>(null)
  private set
 internal var backupStatus by mutableStateOf<String?>(null)
 val apps get()=AppCatalog.apps
 val items=mutableStateListOf<HomeItem>()
 val dock=mutableStateListOf<String>()
 val recentApps=mutableStateListOf<String>()
 internal var installedKabirUiModules by mutableStateOf<Set<String>>(emptySet())
 internal var drawerConfig by mutableStateOf(AppDrawerConfig())
 internal var hiddenAppsAuthOverride: (((Boolean) -> Unit) -> Unit)? = null
 val hiddenApps=mutableStateListOf<String>()
 val lockedApps=mutableStateListOf<String>()
 var recentAppCount by mutableIntStateOf(3)
 var recentAppsAsIcons by mutableStateOf(false)
 var smartSuggestions by mutableStateOf(true)
 var searchWebEnabled by mutableStateOf(true)
 internal var webSearchEngine by mutableStateOf(LauncherSearchEngine.GOOGLE)
 /** When KabirUI Browser (beta) is installed, prefer in-launcher browsing. */
 var searchAppsEnabled by mutableStateOf(true)
 var searchContactsEnabled by mutableStateOf(true)
 var searchSettingsEnabled by mutableStateOf(true)
 var searchFilesEnabled by mutableStateOf(true)
 var searchPlayStoreEnabled by mutableStateOf(true)
 var webFirst by mutableStateOf(false)
 var searchFrosted by mutableStateOf(true)
 var doubleTapAction by mutableStateOf("search")
 var swipeDownAction by mutableStateOf("search")
 var swipeUpAction by mutableStateOf("drawer")
 var accessibilityTextScale by mutableFloatStateOf(1f)
 var universalFontIndex by mutableIntStateOf(KABIR_DEFAULT_FONT_INDEX)
 var largeTouchTargets by mutableStateOf(false)
 var highContrast by mutableStateOf(false)
 var liquidGlassControls by mutableStateOf(true)
 var clockConfig by mutableStateOf(ClockConfig())
 var weatherSource by mutableStateOf("manual")
 var weatherRefreshMinutes by mutableIntStateOf(10)
 var weatherRefreshRequest by mutableIntStateOf(0)
 var deviceWeatherPlace by mutableStateOf<WeatherPlace?>(null)
 var manualWeatherPlace:WeatherPlace? = null
 var weatherPlace by mutableStateOf<WeatherPlace?>(null)
 var weather by mutableStateOf<WeatherReading?>(null)
 var weatherError by mutableStateOf(false)
 internal var todayNewsTopic by mutableStateOf("For you")
 internal var todayNewsInterests by mutableStateOf<Set<String>>(emptySet())
 internal var todayRevision by mutableIntStateOf(0)
 internal val widgetWeather=mutableStateMapOf<String,WeatherReading>()
 internal val widgetWeatherError=mutableStateMapOf<String,Boolean>()
 internal var availableLauncherUpdate by mutableStateOf<LauncherRelease?>(null)
 internal var latestLauncherRelease by mutableStateOf<LauncherRelease?>(null)
 internal val changelogRelease: LauncherRelease? get() = releaseForInstalledVersion(launcherVersionName, installedVersionCode(), latestLauncherRelease)
 internal val changelogVersionName: String get() = launcherVersionName
 internal val changelogChanges: List<ReleaseChange> get() = changelogChangesForInstalledVersion(
  launcherVersionName, installedVersionCode(), latestLauncherRelease
 )
 var updateBannerDismissed by mutableStateOf(false)
 var showImportantUpdatePopup by mutableStateOf(false)
 internal var whatsNewBannerDismissed by mutableStateOf(false)
 internal var kofiCardDismissed by mutableStateOf(false)
 internal var kofiReminderDue by mutableStateOf(false)
 internal val launcherVersionName: String by lazy {
  runCatching { packageManager.getPackageInfo(packageName, 0).versionName }
   .getOrNull()?.takeIf { it.isNotBlank() } ?: KabirUIChangelog.VERSION_NAME
 }
 var wallpaperStyle by mutableIntStateOf(-1)
 var wallpaperResolution by mutableIntStateOf(1)
 internal var wallpaperFavorites by mutableStateOf<Set<Int>>(emptySet())
 internal var wallpaperPhotoRevision by mutableIntStateOf(0)
 internal var wallpaperPhotoError by mutableStateOf<String?>(null)
 internal var wallpaperStudioSettings by mutableStateOf(WallpaperStudioSettings())
 var palette by mutableIntStateOf(0)
 var labels by mutableStateOf(true)
 /** Home edit tray: show Wallpaper/Widgets/… text under each icon. */
 var editTrayLabels by mutableStateOf(true)
 var round by mutableStateOf(true)
 var columns by mutableIntStateOf(4)
 var rows by mutableIntStateOf(6)
 var homePageCount by mutableIntStateOf(3)
 var dockSlots by mutableIntStateOf(4)
 internal var dockOutlineEnabled by mutableStateOf(false)
  private set
 internal fun setDockOutlineEnabled(enabled: Boolean) {
  dockOutlineEnabled = enabled
  prefs.edit().putBoolean("dock_outline_enabled", enabled).apply()
 }
 internal var homeDockVisibilityOverride by mutableStateOf<Boolean?>(null)
  private set
 internal val showHomeDock: Boolean
  get() = homeDockVisibilityOverride ?: dock.any { it.isNotBlank() }
 internal fun setHomeDockVisibility(visible: Boolean?) {
  homeDockVisibilityOverride = visible
  val editor = prefs.edit()
  if (visible == null) editor.remove("show_home_dock") else editor.putBoolean("show_home_dock", visible)
  editor.apply()
 }
 private val homeEditHistory=mutableListOf<HomeEditSnapshot>()
 private val undoWidgetIds=mutableSetOf<Int>()
 internal var homeUndoRevision by mutableIntStateOf(0)
 internal val canUndoHomeEdit get()=homeEditHistory.isNotEmpty()
 var freePlacementEnabled by mutableStateOf(false)
 var locked by mutableStateOf(false)
 internal val deviceProfile by lazy { DeviceProfile.read(this) }
 /** Performance score 1–1000 — drives motion, glass, blur, frost, ambient. */
 var power by mutableIntStateOf(500)
 var rootBoost by mutableStateOf(false)
 internal var experienceTier by mutableStateOf(KabirExperienceTier.MED)
 internal var recommendedExperienceTier by mutableStateOf(KabirExperienceTier.MED)
 internal var experienceScore by mutableIntStateOf(500)
 internal var suggestionSlots by mutableIntStateOf(3)
 internal var motionPresetId by mutableStateOf(MotionPresetCatalog.DEFAULT_ID)
 internal var motionDurationScale by mutableStateOf(1f)
 internal var motionIntensityScale by mutableStateOf(1f)
 var systemMotionDisabled by mutableStateOf(false)
 val reducedMotion get() = power <= 1 || systemMotionDisabled || MotionPresetCatalog.get(motionPresetId).reducedMotion
 val motionIntensity get() = MotionPresetCatalog.tunedIntensity(motionPresetId, power, systemMotionDisabled, motionIntensityScale)
 internal val visualQuality get() = PerformanceScore.visual(power)
 fun motionDuration(base:Int):Int = MotionPresetCatalog.tunedDuration(base, motionPresetId, power, systemMotionDisabled, motionDurationScale)
 internal fun setMotionPreset(id:String){motionPresetId=MotionPresetCatalog.normalize(id);prefs.edit().putString("motion_preset",motionPresetId).apply()}
 internal fun setMotionTuning(duration:Float,intensity:Float){motionDurationScale=duration.coerceIn(.5f,1.5f);motionIntensityScale=intensity.coerceIn(.25f,1.5f);prefs.edit().putFloat("motion_duration_scale",motionDurationScale).putFloat("motion_intensity_scale",motionIntensityScale).apply()}
 fun setPower(value:Int,persist:Boolean=true){
  power=PerformanceScore.coerce(value)
  if(persist){
   prefs.edit()
    .putInt("power",power)
    .putBoolean(PerformanceScore.PREF_SCALE_V2,true)
    .putString(DeviceOptimization.PREF_TIER,PerformanceScore.closestTier(power).id)
    .apply()
   experienceTier=PerformanceScore.closestTier(power)
   save()
  }
 }
 internal fun hasExperienceTierPref():Boolean = prefs.contains(DeviceOptimization.PREF_TIER)
 internal fun ensurePerformanceScoreScale(){
  rootBoost=prefs.getBoolean("root_boost",false)
  if(prefs.getBoolean(PerformanceScore.PREF_SCALE_V2,false)){
   power=PerformanceScore.coerce(prefs.getInt("power",power))
   return
  }
  val raw=if(prefs.contains("power"))prefs.getInt("power",50) else deviceProfile.recommendedScore()
  power=PerformanceScore.migrateLegacyPower(raw)
  prefs.edit().putInt("power",power).putBoolean(PerformanceScore.PREF_SCALE_V2,true).apply()
 }
 internal fun setRootBoost(enabled:Boolean){
  rootBoost=enabled
  prefs.edit().putBoolean("root_boost",enabled).apply()
  lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO){
   val pid=android.os.Process.myPid()
   val cmd=if(enabled){
    "echo -900 > /proc/$pid/oom_score_adj; renice -n -10 -p $pid; appops set $packageName GET_USAGE_STATS allow; settings put global window_animation_scale 0.75; settings put global transition_animation_scale 0.5; settings put global animator_duration_scale 0.75"
   } else {
    "echo 0 > /proc/$pid/oom_score_adj; settings put global window_animation_scale 1.0; settings put global transition_animation_scale 1.0; settings put global animator_duration_scale 1.0"
   }
   val ok=runCatching{
    val proc=ProcessBuilder("su","-c",cmd).redirectErrorStream(true).start()
    proc.waitFor()==0
   }.getOrDefault(false)
   kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main){
    if(enabled && !ok){
     rootBoost=false
     prefs.edit().putBoolean("root_boost",false).apply()
     message("Root access (su) is not available on this device.")
    } else if(ok){
     message(if(enabled) "Root boost enabled" else "Root boost turned off")
    }
   }
  }
 }
 internal fun loadExperienceTierFromPrefs(){
  experienceTier=KabirExperienceTier.fromId(prefs.getString(DeviceOptimization.PREF_TIER,null))
  recommendedExperienceTier=KabirExperienceTier.fromId(
   prefs.getString(DeviceOptimization.PREF_RECOMMENDED,deviceProfile.recommendedTier().id)
  )
  experienceScore=prefs.getInt(DeviceOptimization.PREF_SCORE,deviceProfile.capabilityScore())
  suggestionSlots=prefs.getInt(DeviceOptimization.PREF_SLOTS,3).coerceIn(1,3)
 }
 internal fun applyExperiencePlan(plan:OptimizationPlan){
  power=PerformanceScore.coerce(plan.score)
  motionPresetId=MotionPresetCatalog.normalize(plan.motionPresetId)
  motionDurationScale=plan.motionDurationScale
  motionIntensityScale=plan.motionIntensityScale
  wallpaperResolution=plan.wallpaperResolutionIndex.coerceIn(0,wallpaperResolutions.lastIndex)
  smartSuggestions=plan.smartSuggestions
  suggestionSlots=plan.suggestionSlots.coerceIn(1,3)
  searchFrosted=plan.searchFrosted
  experienceTier=plan.tier
  recommendedExperienceTier=deviceProfile.recommendedTier()
  experienceScore=deviceProfile.capabilityScore()
  prefs.edit()
   .putInt("power",power)
   .putBoolean(PerformanceScore.PREF_SCALE_V2,true)
   .putString("motion_preset",motionPresetId)
   .putFloat("motion_duration_scale",motionDurationScale)
   .putFloat("motion_intensity_scale",motionIntensityScale)
   .putInt("wallpaper_resolution",wallpaperResolution)
   .putBoolean("smart_app_suggestions",smartSuggestions)
   .putBoolean("search_frosted",searchFrosted)
   .putInt(DeviceOptimization.PREF_SLOTS,suggestionSlots)
   .putString(DeviceOptimization.PREF_TIER,plan.tier.id)
   .putInt(DeviceOptimization.PREF_SCORE,experienceScore)
   .putString(DeviceOptimization.PREF_RECOMMENDED,recommendedExperienceTier.id)
   .apply()
 }
 var setupCelebration by mutableStateOf(false)
 var setupCelebrationWidgets:List<String> = emptyList()
 var defaultLauncherGatePending by mutableStateOf(false)
 var defaultLauncherMessage by mutableStateOf<String?>(null)
 var onboarded by mutableStateOf(false)
 var legalConsentAccepted by mutableStateOf(false)
 internal var appMenuAnchor=androidx.compose.ui.geometry.Rect.Zero
 var iconConfig by mutableStateOf(IconConfig())
 val appCustomizations=mutableStateMapOf<String,AppCustomization>()
 var badgeConfig by mutableStateOf(BadgeConfig())
 var dynamicTheme by mutableStateOf(false)
 var iconPack by mutableStateOf("")
 var fileIndexVersion by mutableIntStateOf(0)
 var accessVersion by mutableIntStateOf(0)
 val fileRoots=mutableStateListOf<String>()
 var homeSignal by mutableIntStateOf(0)
 internal val widgetHost by lazy { EditableWidgetHost(this,1024) }
 private val manager by lazy { AppWidgetManager.getInstance(this) }
 private val widgetQueue=java.util.ArrayDeque<String>()
 private var queuedDefaultGoogleMode:String?=null
 private var pendingDefaultGoogleMode:String?=null
 private var pending=-1
 private var pendingPage=0
 private var pendingImportedWidgetId: String? = null
 private var pendingImportedWidgetMode: String? = null
 private var pendingWidgetStoreDefault = false
 private var pendingIconKey:String?=null
 private var pendingWallpaperPhotoModeId:String?=null
 private val requestHomeRole=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){
  if(isDefaultHome())dismissDefaultLauncherPrompt()
  else defaultLauncherMessage=uiString(R.string.default_home_unchanged)
 }
 private val chooseAppIcon=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  val key=pendingIconKey;pendingIconKey=null
  if(uri!=null && key!=null)runCatching{
   contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
   val current=appCustomizations[key]?:AppCustomization()
   updateAppCustomization(key,current.copy(iconUri=uri.toString()))
  }.onFailure{message(uiString(R.string.couldn_t_keep_access_to_that_image_try_choosing_it_again))}
 }
 private val chooseWallpaperPhotoPicker=registerForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->
  val modeId=pendingWallpaperPhotoModeId?:activeHomeModeId
  pendingWallpaperPhotoModeId=null
  if(uri!=null)lifecycleScope.launch{
   wallpaperPhotoError=null
   try{
    withContext(kotlinx.coroutines.Dispatchers.IO){PersonalWallpaper.stage(this@MainActivity,uri,modeId)}
    wallpaperPhotoRevision++
   }catch(error:Exception){
        val sourceInfo="scheme=${uri.scheme}, authority=${uri.authority}, mime=${runCatching{contentResolver.getType(uri)}.getOrNull()}"
        android.util.Log.e("WallpaperMarket","Could not import selected photo ($sourceInfo)",error)
    wallpaperPhotoError="Couldn’t use that photo. Choose another image and try again."
    wallpaperPhotoRevision++
   }
  }
 }
 private val bind=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){
  if(it.resultCode==RESULT_OK) configureWidget()
  else {
   if(pending!=-1 && pendingDefaultGoogleMode==null) message("Widget permission wasn’t granted")
   cancelWidget()
  }
 }
 // Preserve this legacy registry slot so results saved by older versions keep their callback mapping.
 private val configure=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){if(it.resultCode==RESULT_OK) finishWidget() else cancelWidget()}
 private var pendingWallpaperSaveImage:Pair<Int,WallpaperResolution>?=null
 private val createWallpaperDocument=registerForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")){uri->
  val request=pendingWallpaperSaveImage;pendingWallpaperSaveImage=null
  if(uri!=null&&request!=null){lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO){runCatching{val (id,res)=request;val image=LauncherWallpapers.bitmap(this@MainActivity,id,res.width,res.height);try{contentResolver.openOutputStream(uri)?.use{if(!image.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,it))error("Encode failed")}?:error("File could not be opened")}finally{image.recycle()};runOnUiThread{message(uiString(R.string.wallpaper_saved))}}.onFailure{runOnUiThread{message(uiString(R.string.couldn_t_save_the_wallpaper_try_again))}}}}
 }
 private val createLauncherBackupDocument=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
  if(uri!=null)writeLauncherBackup(uri)
 }
 private val restoreLauncherBackupDocument=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)reviewLauncherBackup(uri)
 }
 val requestContactsPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){accessVersion++;save()}
 val chooseFileFolder=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
  if(uri!=null)runCatching{contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);if(uri.toString() !in fileRoots)fileRoots.add(uri.toString());save()}.onFailure{message(uiString(R.string.couldn_t_save_access_to_that_folder_try_again))}
 }
 private val clockReceiver=object:BroadcastReceiver(){override fun onReceive(c:Context?,i:Intent?){accessVersion++;AppCatalog.load(this@MainActivity,true)}}
 private val receiver=object:BroadcastReceiver(){override fun onReceive(c:Context?,i:Intent?){sanitizeWorkspace();AppCatalog.load(this@MainActivity,true)}}
 private val homeModeReceiver=object:BroadcastReceiver(){override fun onReceive(c:Context?,i:Intent?){pendingScheduledModeId=homeModeRepository.pendingScheduledModeId()}}
  @Suppress("DEPRECATION")
 private fun setLegacyNavigationBarColor(){window.navigationBarColor=android.graphics.Color.BLACK}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  KabirLanguages.applyStored(this)
  LegacyAssistantRemoval.cleanupLauncherState(this);lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO){LegacyAssistantRemoval.purgeStoredData(applicationContext)};NativeSettingsMigration.apply(this);homeModeRepository.migrateGeistSansDefault();homeModeRepository.encryptLegacyPrivateModes();homeModeRepository.restorePublicModeAfterProcessRestart();window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);enableEdgeToEdge();androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply{isAppearanceLightStatusBars=false;isAppearanceLightNavigationBars=false};if(android.os.Build.VERSION.SDK_INT<android.os.Build.VERSION_CODES.Q)setLegacyNavigationBarColor()else window.isNavigationBarContrastEnforced=false
  state?.getStringArrayList("widget_queue")?.forEach{widgetQueue.add(it)}
  queuedDefaultGoogleMode=state?.getString("queued_default_google_mode")
  pendingDefaultGoogleMode=state?.getString("pending_default_google_mode")
  setupCelebration=state?.getBoolean("setup_celebration")?:false
  setupCelebrationWidgets=state?.getStringArrayList("setup_celebration_widgets").orEmpty()
  pendingIconKey=state?.getString("pending_icon_key")
  pendingWallpaperPhotoModeId=state?.getString("pending_wallpaper_photo_mode")
  state?.getInt("pending_download_id",-1)?.takeIf{it >= 0}?.let{id->pendingWallpaperSaveImage=id to wallpaperResolutions[(state.getInt("pending_download_resolution",1)).coerceIn(0,wallpaperResolutions.lastIndex)]}
  pending=state?.getInt("pending_widget_id",state.getInt("pending",-1))?:-1;pendingPage=state?.getInt("pendingPage",0)?:0
  pendingImportedWidgetId = state?.getString("pending_import_widget")
  pendingImportedWidgetMode = state?.getString("pending_import_widget_mode")
  pendingWidgetStoreDefault = state?.getBoolean("pending_widget_store_default") ?: false
  recentAppCount=prefs.getInt("recent_app_count",3).coerceIn(1,5);recentAppsAsIcons=prefs.getBoolean("recent_apps_as_icons",false)
  todayNewsTopic=prefs.getString("today_news_topic","For you")?.takeIf{it in googleNewsTopics}?: "For you"
  val savedNewsInterests=prefs.getStringSet("today_news_interests",null)
  todayNewsInterests=normalizeGoogleNewsInterests(savedNewsInterests?.toSet()?:setOf(todayNewsTopic))
  if(savedNewsInterests==null)prefs.edit().putStringSet("today_news_interests",todayNewsInterests).apply()
  // Drop unused Today brief leftovers from older builds.
  prefs.edit()
   .remove("today_modules").remove("today_tasks").remove("today_rss_url")
   .remove("today_title").remove("today_density")
   .apply()
  prefs.getString("today_photo_uri","")?.takeIf{it.isNotBlank()}?.let{uri->
   runCatching{contentResolver.releasePersistableUriPermission(android.net.Uri.parse(uri),Intent.FLAG_GRANT_READ_URI_PERMISSION)}
   prefs.edit().remove("today_photo_uri").apply()
  }
  smartSuggestions=prefs.getBoolean("smart_app_suggestions",true)
  searchWebEnabled=prefs.getBoolean("search_web_enabled",true);searchAppsEnabled=prefs.getBoolean("search_apps_enabled",true)
  searchContactsEnabled=prefs.getBoolean("search_contacts_enabled",true);searchSettingsEnabled=prefs.getBoolean("search_settings_enabled",true)
  searchFilesEnabled=prefs.getBoolean("search_files_enabled",true);searchPlayStoreEnabled=prefs.getBoolean("search_play_store_enabled",true)
  webSearchEngine=LauncherSearchEngine.fromId(prefs.getString("web_search_engine",null))
  webFirst=prefs.getBoolean("search_web_first",false)
  searchFrosted=prefs.getBoolean("search_frosted",true)
  doubleTapAction=configuredDoubleTapAction(prefs.getString("double_tap_action", null))
  runCatching{val arr=JSONArray(prefs.getString("locked_apps_v1","[]"));repeat(arr.length()){val k=arr.optString(it);if(k.isNotBlank()&&k !in lockedApps)lockedApps.add(k)}}
  swipeDownAction=prefs.getString("swipe_down_action","search")?.takeIf{it in listOf("search","drawer")}?:"search"
  swipeUpAction=prefs.getString("swipe_up_action","drawer")?.takeIf{it in homeSwipeActions}?:"drawer"
  accessibilityTextScale=prefs.getFloat("accessibility_text_scale",1f).coerceIn(.85f,1.35f)
  universalFontIndex=prefs.getInt("universal_font",KABIR_DEFAULT_FONT_INDEX).coerceIn(0,kabirFontNames.lastIndex)
  largeTouchTargets=prefs.getBoolean("large_touch_targets",false);highContrast=prefs.getBoolean("high_contrast",false);liquidGlassControls=prefs.getBoolean("liquid_glass_controls",true)
  iconConfig=runCatching{IconConfig.fromJson(JSONObject(prefs.getString("icon_config","{}")?:"{}"))}.getOrDefault(IconConfig())
  runCatching{val custom=JSONArray(prefs.getString("app_customizations","[]"));repeat(custom.length()){val item=custom.getJSONObject(it);val key=item.optString("key");if(key.isNotBlank())appCustomizations[key]=AppCustomization(item.optString("label"),item.optBoolean("showLabel",true),item.optString("iconUri"),item.optInt("shape",-1).coerceIn(-1,5),item.optDouble("scale",1.0).toFloat().coerceIn(.75f,1.25f))}}
  badgeConfig=runCatching{BadgeConfig.fromJson(JSONObject(prefs.getString("badge_config","{}")?:"{}"))}.getOrDefault(BadgeConfig())
  dynamicTheme=prefs.getBoolean("dynamic_theme",false)
  if(!prefs.getBoolean(PREF_MONOCHROME_ACCENT_MIGRATED,false)){
   // Old releases enabled wallpaper matching by default; saved true alone is not an opt-in.
   dynamicTheme=false
   prefs.edit().putBoolean("dynamic_theme",false).putBoolean(PREF_MONOCHROME_ACCENT_MIGRATED,true).apply()
  }
  iconPack=prefs.getString("icon_pack","")?:""
  runCatching{val roots=JSONArray(prefs.getString("file_roots","[]"));repeat(roots.length()){fileRoots.add(roots.getString(it))}}
  clockConfig=runCatching{ClockConfig.fromJson(JSONObject(prefs.getString("clock_config","{}")?:"{}"))}.getOrDefault(ClockConfig())
  weatherPlace=runCatching{WeatherPlace.fromJson(JSONObject(prefs.getString("weather_place",null)?:return@runCatching null))}.getOrNull()
  weatherSource=normalizeWeatherSource(prefs.getString("weather_source","manual").orEmpty())
  weatherRefreshMinutes=normalizeWeatherRefresh(prefs.getInt("weather_refresh_minutes",10))
  manualWeatherPlace=runCatching{WeatherPlace.fromJson(JSONObject(prefs.getString("manual_weather_place",null)?:return@runCatching null))}.getOrNull()?:weatherPlace?.takeIf{weatherSource=="manual"}
  wallpaperResolution=prefs.getInt("wallpaper_resolution",1).coerceIn(0,wallpaperResolutions.lastIndex)
  wallpaperFavorites=WallpaperFavorites.decode(prefs.getString("wallpaper_favorites",null))
  val rawWallpaperStyle=prefs.getInt("wallpaper_style",-1)
  val migratingStaticWallpapers=!prefs.getBoolean("static_wallpapers_migration_v1",false)
  if(migratingStaticWallpapers){
   androidx.work.WorkManager.getInstance(this).cancelUniqueWork("daily_dashboard_tick")
   androidx.work.WorkManager.getInstance(this).cancelUniqueWork("daily_dashboard_refresh")
   val replaceRemovedWallpaper=prefs.getBoolean("daily_wallpaper_enabled",false)||rawWallpaperStyle in 6..23
   val migratedStyle=when(rawWallpaperStyle){in 7..15->rawWallpaperStyle-1;6->5;in 16..23->5;else->rawWallpaperStyle.coerceIn(PersonalWallpaper.STYLE,1024)}
   val edit=prefs.edit().putInt("wallpaper_style",if(replaceRemovedWallpaper)5 else migratedStyle).putBoolean("static_wallpapers_migration_v1",true)
   listOf("daily_wallpaper_enabled","daily_wallpaper_mode","daily_weather_refresh_minutes","daily_color_intensity","daily_animation_speed","daily_grass_height","daily_show_celestial","daily_show_clouds","daily_weather_moods","daily_forecast_cues","daily_seasonal_scenes","daily_tap_details","daily_battery_aware_motion","daily_animation_enabled","daily_wallpaper_placement","live_wallpaper_speed","pending_live_wallpaper_style").forEach(edit::remove)
   edit.apply()
   if(replaceRemovedWallpaper)lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO){runCatching{LauncherWallpapers.apply(this@MainActivity,5,wallpaperResolutions[wallpaperResolution.coerceIn(0,wallpaperResolutions.lastIndex)].width,wallpaperResolutions[wallpaperResolution.coerceIn(0,wallpaperResolutions.lastIndex)].height)}}
  }
  homeModeRepository.migrateLegacyState()
  pendingScheduledModeId=homeModeRepository.pendingScheduledModeId()
  wallpaperStyle=prefs.getInt("wallpaper_style",-1).coerceIn(PersonalWallpaper.STYLE,1024)
  wallpaperStudioSettings=WallpaperStudioSettings.fromJson(prefs.getString("wallpaper_studio",null))
  palette=prefs.getInt("palette",0).coerceIn(0,3);labels=prefs.getBoolean("labels",true);editTrayLabels=prefs.getBoolean("edit_tray_labels",true);round=prefs.getBoolean("round",true)
  columns=prefs.getInt("columns",4).coerceIn(3,6);rows=prefs.getInt("rows",6).coerceIn(4,8)
  freePlacementEnabled=prefs.getBoolean("free_placement_enabled",false)
   locked=prefs.getBoolean("locked",false)
  ensurePerformanceScoreScale()
  if(!prefs.contains("power")&&prefs.getBoolean("reduced",false))power=PerformanceScore.MIN
  else if(!prefs.contains("power"))power=deviceProfile.recommendedScore()
  motionPresetId=MotionPresetCatalog.normalize(prefs.getString("motion_preset",MotionPresetCatalog.DEFAULT_ID));motionDurationScale=prefs.getFloat("motion_duration_scale",1f).coerceIn(.5f,1.5f);motionIntensityScale=prefs.getFloat("motion_intensity_scale",1f).coerceIn(.25f,1.5f);onboarded=prefs.getBoolean("onboard_v2",false)
  DeviceOptimization.migrateExistingUserIfNeeded(this)
  if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
   intent?.takeIf{it.hasExtra("qa_power_override")}?.let{
    val overrideScore=it.getIntExtra("qa_power_override",-1)
    if(overrideScore in PerformanceScore.MIN..PerformanceScore.MAX){
     power=PerformanceScore.coerce(overrideScore)
     prefs.edit().putInt("power",power).putBoolean(PerformanceScore.PREF_SCALE_V2,true).apply()
    }
   }
  }
   legalConsentAccepted=prefs.getString("legal_consent_revision",null)==LEGAL_CONSENT_REVISION
  whatsNewBannerDismissed=!KabirUIChangelog.shouldShowWhatsNewBanner(prefs.getInt("whats_new_banner_dismissed_code",-1),installedVersionCode())
  kofiCardDismissed=prefs.getBoolean("kofi_home_card_dismissed",false)
  refreshKofiReminder()
  defaultLauncherGatePending=prefs.getBoolean("default_launcher_pending",false) && !isDefaultHome()
  if(isDefaultHome())prefs.edit().putBoolean("default_launcher_pending",false).apply()
  androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
  runCatching {
   val fallbackClockSettings=ClockWidgetSettings(clockConfig,weatherSource,weatherPlace).toJson().toString()
   LauncherWorkspaceStore.decodeWorkspace(prefs.getString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY,"[]"),fallbackClockSettings).forEach{item->
    if(item.kind!="widget")items.add(item)
    else if(manager.getAppWidgetInfo(item.widgetId)!=null)items.add(item)
    else widgetHost.deleteAppWidgetId(item.widgetId)
   }
  }
  runCatching {dock.addAll(LauncherWorkspaceStore.decodeDock(prefs.getString(LauncherWorkspaceStore.DOCK_PREF_KEY,"[]")))}
  homeDockVisibilityOverride = if (prefs.contains("show_home_dock")) prefs.getBoolean("show_home_dock", false) else null
  dockOutlineEnabled = prefs.getBoolean("dock_outline_enabled", false)
  val inferredHomePageCount=maxOf(3,(items.maxOfOrNull{it.page}?:0)+2).coerceAtMost(8)
  homePageCount=prefs.getInt("home_page_count",inferredHomePageCount).coerceIn(((items.maxOfOrNull{it.page}?:0)+1).coerceIn(1,8),8)
  dockSlots=prefs.getInt("dock_slots",dock.size.takeIf{it in 1..5}?:4).coerceIn(1,5)
  if(dock.isNotEmpty()&&dock.size<dockSlots)repeat(dockSlots-dock.size){dock.add("")}
  runCatching {val r=JSONArray(prefs.getString("recent_apps","[]"));repeat(r.length()){recentApps.add(r.getString(it))}}
  val storedKabirUiModules=prefs.getString(KabirUiFeatureModules.PREF_KEY,null)
  installedKabirUiModules=KabirUiFeatureModules.decode(storedKabirUiModules)
  val normalizedKabirUiModules=KabirUiFeatureModules.encode(installedKabirUiModules)
  if(storedKabirUiModules!=null&&storedKabirUiModules!=normalizedKabirUiModules)prefs.edit().putString(KabirUiFeatureModules.PREF_KEY,normalizedKabirUiModules).apply()
  // Retired StandBy / charging screensaver module — drop leftover apps and prefs.
  val retiredStandByKey=KabirUiFeatureModules.appKey("charging_screen_saver")
  items.removeAll{it.kind=="app" && it.key==retiredStandByKey}
  dock.removeAll{it==retiredStandByKey}
  hiddenApps.remove(retiredStandByKey)
  prefs.edit()
   .remove("charging_screen_saver")
   .remove("standby_night_mode")
   .remove("standby_keep_display_on")
   .remove("standby_motion_wake")
   .remove("standby_face")
   .remove("standby_accent")
   .remove("standby_show_battery")
   .remove("standby_show_date")
   .remove("standby_battery_style")
   .remove("standby_live_battery")
   .apply()
  homeModeRepository.clearPendingSchedule();pendingScheduledModeId=null
  drawerConfig=AppDrawerStore.decode(prefs.getString(AppDrawerStore.PREF_KEY,null))
  runCatching {val h=JSONArray(prefs.getString("hidden_v2","[]"));repeat(h.length()){hiddenApps.add(h.getString(it))}}
  // Repair the empty preferences left by versions that saved before restoring.
  // Mark every migrated install so deliberately clearing the layout stays respected.
  if(!prefs.getBoolean("startup_save_repaired_v1",false)) {
   val repair=prefs.edit().putBoolean("startup_save_repaired_v1",true)
   if(items.isEmpty() && dock.isEmpty())repair.putBoolean("initialized_v2",false)
   repair.apply()
  }
  if(items.isNotEmpty()||dock.isNotEmpty())prefs.edit().putBoolean("initialized_v2",true).apply()
  androidx.core.content.ContextCompat.registerReceiver(this,receiver,IntentFilter().apply{addAction(Intent.ACTION_PACKAGE_ADDED);addAction(Intent.ACTION_PACKAGE_REMOVED);addAction(Intent.ACTION_PACKAGE_CHANGED);addDataScheme("package")},androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
  androidx.core.content.ContextCompat.registerReceiver(this,clockReceiver,IntentFilter().apply{addAction(Intent.ACTION_DATE_CHANGED);addAction(Intent.ACTION_TIME_CHANGED);addAction(Intent.ACTION_TIMEZONE_CHANGED)},androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
  androidx.core.content.ContextCompat.registerReceiver(this,homeModeReceiver,IntentFilter(HomeModeRepository.ACTION_PENDING_MODE),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
  HomeModeScheduler.cancel(this);SmartHomeTriggerScheduler.sync(this)
  restoreCachedLauncherRelease()
   AppCatalog.load(this);setContent{if(!onboarded || legalConsentAccepted)Launcher(this)else androidx.compose.runtime.CompositionLocalProvider(LocalLauncherOptics provides rememberLauncherOpticalMaterial(this)) { LegalConsentScreen(this,::acceptLegalConsent) }}
 }

 fun initialize(){if(!onboarded||prefs.getBoolean("initialized_v2",false)||apps.isEmpty())return
  items.add(HomeItem("clock","clock",w=4,h=2,settingsJson=ClockWidgetSettings(clockConfig,weatherSource,weatherPlace).toJson().toString()))
  val phoneApp=apps.find{it.key.contains("dialer")||it.key.contains("phone")||it.label.equals("Phone",true)}?:apps.getOrNull(0)
  val cameraApp=apps.find{it.key.contains("camera")||it.label.equals("Camera",true)}?:apps.getOrNull(1)
  val msgApp=apps.find{it.key.contains("messaging")||it.key.contains("mms")||it.label.contains("Message",true)}?:apps.getOrNull(2)
  val browserApp=apps.find{it.key.contains("chrome")||it.key.contains("browser")||it.label.contains("Browser",true)}?:apps.getOrNull(3)
  val galleryApp=apps.find{it.key.contains("gallery")||it.key.contains("photos")||it.label.contains("Gallery",true)}?:apps.getOrNull(4)
  val musicApp=apps.find{it.key.contains("music")||it.key.contains("spotify")||it.label.contains("Music",true)}?:apps.getOrNull(5)
  val defaultList=listOfNotNull(msgApp,cameraApp,browserApp,galleryApp,phoneApp,musicApp).distinct()
  defaultList.take(8).forEachIndexed{i,a->items.add(HomeItem(UUID.randomUUID().toString(),"app",a.key,x=i%4,y=4+i/4))}
  if(dock.isEmpty())dock.addAll(defaultList.take(4).map{it.key})
  prefs.edit().putBoolean("initialized_v2",true).apply()
  save()
 }
 fun restoreEmptyHome(){if(items.isNotEmpty())return;prefs.edit().putBoolean("initialized_v2",false).apply();initialize()}
 fun queryContacts(query:String):List<ContactItem>{
  if(androidx.core.content.ContextCompat.checkSelfPermission(this,android.Manifest.permission.READ_CONTACTS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return emptyList()
  if(query.isBlank())return emptyList()
  val list=mutableListOf<ContactItem>()
  try{
   val uri=android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
   val proj=arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
   val sel="${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
   val args=arrayOf("%$query%","%$query%")
   val cursor=contentResolver.query(uri,proj,sel,args,"${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC")
   cursor?.use{
    val nIdx=it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
    val numIdx=it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
    while(it.moveToNext()&&list.size<5){
     val n=it.getString(nIdx)?:continue
     val num=it.getString(numIdx)?:continue
     list.add(ContactItem(n,num))
    }
   }
  }catch(_:Exception){}
  return list
 }
 fun sanitizeWorkspace(){if(apps.isEmpty()||!prefs.getBoolean("initialized_v2",false))return
  val keys=apps.map{it.key}.toSet()
  fun keepAppKey(key:String):Boolean{
   if(key in keys)return true
   // KabirUI feature shortcuts are virtual — keep live ones, drop retired Adaptive Home / studios.
   val id=KabirUiFeatureModules.idForAppKey(key)?:return false
   if(id in KabirUiFeatureModules.retiredAppIds)return false
   return KabirUiFeatureModules.isVirtualAppKey(key)
  }
  val invalidWidgets=items.filter{it.kind=="widget"&&manager.getAppWidgetInfo(it.widgetId)==null}
  invalidWidgets.forEach{runCatching{widgetHost.deleteAppWidgetId(it.widgetId)}}
  val removedItems=items.removeAll{(it.kind=="app"&&!keepAppKey(it.key))||it in invalidWidgets}
  var removedDock=false;dock.indices.forEach{index->if(dock[index].isNotBlank() && !keepAppKey(dock[index])){dock[index]="";removedDock=true}}
  if(removedItems||removedDock)save()
 }
 @Suppress("DEPRECATION")
 private fun legacyInstalledVersionCode(info:android.content.pm.PackageInfo):Int=info.versionCode
 private fun installedVersionCode():Int {
  val info=packageManager.getPackageInfo(packageName,0)
  return if(android.os.Build.VERSION.SDK_INT>=28)info.longVersionCode.toInt()else legacyInstalledVersionCode(info)
 }
 private fun rememberLauncherRelease(release:LauncherRelease){
  latestLauncherRelease=release
  prefs.edit().putString("launcher_changelog_release_cache",release.toJson().toString()).apply()
  val current=release.takeIf{it.versionCode>installedVersionCode()}
  availableLauncherUpdate=current
  if(current==null){
   updateBannerDismissed=false;showImportantUpdatePopup=false
   prefs.edit().remove("launcher_version_cache").remove("launcher_update_banner_dismissed_code").remove("launcher_update_popup_snoozed_code").remove("launcher_update_popup_snoozed_until").apply()
   return
  }
  prefs.edit().putString("launcher_version_cache",release.toJson().toString()).apply()
  updateBannerDismissed=prefs.getInt("launcher_update_banner_dismissed_code",-1)==current.versionCode
  val now=System.currentTimeMillis()
  val snoozedCode=prefs.getInt("launcher_update_popup_snoozed_code",-1)
  val snoozedUntil=prefs.getLong("launcher_update_popup_snoozed_until",0L)
  showImportantUpdatePopup=shouldShowImportantLauncherUpdate(current,now,snoozedCode,snoozedUntil)
 }
 private fun restoreCachedLauncherRelease(){
  val raw=prefs.getString("launcher_changelog_release_cache",null) ?: prefs.getString("launcher_version_cache",null) ?: return
  runCatching{LauncherRelease.parse(raw)}.onSuccess(::rememberLauncherRelease).onFailure{prefs.edit().remove("launcher_version_cache").apply()}
 }
 private fun checkLauncherVersion(){
  val now=System.currentTimeMillis();val interval=LAUNCHER_VERSION_CHECK_INTERVAL_MILLIS
  val installedCode=installedVersionCode()
  if(!shouldCheckLauncherVersion(now,prefs.getLong("launcher_version_last_check",0L),prefs.getInt("launcher_version_checked_for_installed_code",-1),installedCode,interval))return
  prefs.edit().putLong("launcher_version_last_check",now).apply()
  lifecycleScope.launch{
   val release=runCatching{kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){LauncherUpdateService.fetch()}}.getOrNull()
   if(release==null){prefs.edit().putLong("launcher_version_last_check",System.currentTimeMillis()-interval+60L*60L*1000L).putInt("launcher_version_checked_for_installed_code",installedCode).apply();return@launch}
   rememberLauncherRelease(release)
   prefs.edit().putInt("launcher_version_checked_for_installed_code",installedCode).apply()
  }
 }
 fun dismissLauncherUpdateBanner(){
  val version=availableLauncherUpdate?.versionCode?:return
  prefs.edit().putInt("launcher_update_banner_dismissed_code",version).apply();updateBannerDismissed=true
 }
 fun dismissWhatsNewBanner(){
  prefs.edit().putInt("whats_new_banner_dismissed_code",installedVersionCode()).apply()
  whatsNewBannerDismissed=true
 }
 private var kofiReminderWake: kotlinx.coroutines.Job? = null
 private fun refreshKofiReminder(){
  kofiReminderWake?.cancel()
  if(!onboarded || kofiCardDismissed){kofiReminderDue=false;return}
  val now=System.currentTimeMillis()
  val started=prefs.getLong("kofi_reminder_started_at",0L).takeIf{it>0L}?:now.also{
   prefs.edit().putLong("kofi_reminder_started_at",it).apply()
  }
  kofiReminderDue=isKofiReminderDue(started,now)
  if(!kofiReminderDue){
   kofiReminderWake=lifecycleScope.launch{
    kotlinx.coroutines.delay((KOFI_REMINDER_DELAY_MILLIS-(now-started).coerceAtLeast(0)).coerceAtLeast(1L))
    refreshKofiReminder()
   }
  }
 }
 fun dismissKofiCard(){
  prefs.edit().putBoolean("kofi_home_card_dismissed",true).apply()
  kofiCardDismissed=true
  kofiReminderWake?.cancel()
  kofiReminderDue=false
 }
 fun openKofi(){
  open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://ko-fi.com/Q6L6265ON7")))
 }
 fun deferImportantLauncherUpdate(){
  val release=availableLauncherUpdate?:return
  val until=System.currentTimeMillis()+release.popupReminderDays.toLong()*24L*60L*60L*1000L
  prefs.edit().putInt("launcher_update_popup_snoozed_code",release.versionCode).putLong("launcher_update_popup_snoozed_until",until).apply()
  showImportantUpdatePopup=false
 }
 fun openLauncherUpdate(){
  val address=availableLauncherUpdate?.updateUrl?:return
  showImportantUpdatePopup=false
  open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(address)))
 }
 private data class ResumeAccessSnapshot(
  val notificationAccess: Boolean,
  val usageAccess: Boolean,
  val contactsAccess: Boolean,
  val defaultHome: Boolean,
 )
 private var lastResumeAccessSnapshot: ResumeAccessSnapshot? = null
 private var resumeChecks: kotlinx.coroutines.Job? = null
 private var preferredDisplayChecked=false

 override fun onResume() {
  super.onResume()
  resumeChecks?.cancel()
  resumeChecks=lifecycleScope.launch {
   // Prioritize the first home frames; refresh non-visual data after the return settles.
   kotlinx.coroutines.delay(280)
   if(!preferredDisplayChecked){requestSmoothDisplay();preferredDisplayChecked=true}
   refreshKofiReminder()
   kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    if (rootBoost) {
     val pid = android.os.Process.myPid()
     runCatching { ProcessBuilder("su", "-c", "echo -900 > /proc/$pid/oom_score_adj; renice -n -10 -p $pid").start().waitFor() }
    }
    val nextPendingModeId: String? = null
    val nextSystemMotionDisabled = runCatching {
     android.provider.Settings.Global.getFloat(
      contentResolver,
      android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
      1f
     ) == 0f
    }.getOrDefault(false)
    val nextAccess = ResumeAccessSnapshot(
     notificationAccess = MusicPlaybackRepository.notificationAccessGranted(this@MainActivity),
     usageAccess = hasUsageAccess(),
     contactsAccess = androidx.core.content.ContextCompat.checkSelfPermission(
      this@MainActivity,
      android.Manifest.permission.READ_CONTACTS
     ) == android.content.pm.PackageManager.PERMISSION_GRANTED,
     defaultHome = isDefaultHome()
    )
    checkLauncherVersion()
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
     // A toggle can change while checkLauncherVersion suspends. Read the current
     // preference on the UI thread so a resume cannot restore an older selection.
     val nextModules = KabirUiFeatureModules.decode(prefs.getString(KabirUiFeatureModules.PREF_KEY, null))
     val modulesChanged = installedKabirUiModules != nextModules
     if (modulesChanged) installedKabirUiModules = nextModules
     if (pendingScheduledModeId != nextPendingModeId) pendingScheduledModeId = nextPendingModeId
     if (systemMotionDisabled != nextSystemMotionDisabled) systemMotionDisabled = nextSystemMotionDisabled
     val prevAccess = lastResumeAccessSnapshot
     lastResumeAccessSnapshot = nextAccess
     if(nextAccess.defaultHome && defaultLauncherGatePending)dismissDefaultLauncherPrompt()
     if (prevAccess != null) {
      if (prevAccess.notificationAccess != nextAccess.notificationAccess) {
       MusicPlaybackRepository.accessChanged()
      }
      if (prevAccess != nextAccess || modulesChanged) {
       accessVersion++
      }
     }
    }
   }
  }
 }
 override fun onPause(){resumeChecks?.cancel();super.onPause()}
  override fun onStart(){super.onStart();widgetHost.startListening();}
  override fun onStop(){widgetHost.stopListening();super.onStop()}
 override fun onDestroy(){dismissBackupReview();unregisterReceiver(receiver);unregisterReceiver(clockReceiver);unregisterReceiver(homeModeReceiver);super.onDestroy()}
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);homeSignal++}
 override fun onSaveInstanceState(outState:Bundle){outState.putString("queued_default_google_mode",queuedDefaultGoogleMode);outState.putString("pending_default_google_mode",pendingDefaultGoogleMode);outState.putBoolean("setup_celebration",setupCelebration);outState.putStringArrayList("setup_celebration_widgets",ArrayList(setupCelebrationWidgets));outState.putInt("pending_widget_id",pending);outState.putInt("pendingPage",pendingPage);outState.putString("pending_import_widget",pendingImportedWidgetId);outState.putString("pending_import_widget_mode",pendingImportedWidgetMode);outState.putBoolean("pending_widget_store_default",pendingWidgetStoreDefault);outState.putStringArrayList("widget_queue",ArrayList(widgetQueue));outState.putString("pending_icon_key",pendingIconKey);outState.putString("pending_wallpaper_photo_mode",pendingWallpaperPhotoModeId);pendingWallpaperSaveImage?.let{outState.putInt("pending_download_id",it.first);outState.putInt("pending_download_resolution",wallpaperResolutions.indexOf(it.second).coerceAtLeast(0))};super.onSaveInstanceState(outState)}
 internal fun updateWallpaperStudioSettings(value: WallpaperStudioSettings) {
  wallpaperStudioSettings=value.normalized()
  prefs.edit().putString("wallpaper_studio",wallpaperStudioSettings.toJson().toString()).apply()
  homeModeRepository.saveActiveSnapshot()
 }
 internal fun currentWallpaperStudioSettings() = WallpaperStudioSettings.fromJson(prefs.getString("wallpaper_studio",null))
 fun save(){val workspaceJson=LauncherWorkspaceStore.encodeWorkspace(items);val dockJson=LauncherWorkspaceStore.encodeDock(dock);val custom=JSONArray();appCustomizations.forEach{(key,value)->custom.put(JSONObject().put("key",key).put("label",value.label).put("showLabel",value.showLabel).put("iconUri",value.iconUri).put("shape",value.shape).put("scale",value.scale))};prefs.edit().putString("icon_config",iconConfig.toJson().toString()).putString("badge_config",badgeConfig.toJson().toString()).putBoolean("dynamic_theme",dynamicTheme).putString("icon_pack",iconPack).putString("app_customizations",custom.toString()).putString("file_roots",JSONArray(fileRoots.toList()).toString()).putString("clock_config",clockConfig.toJson().toString()).putString("weather_place",weatherPlace?.toJson()?.toString()).putString("weather_source",weatherSource).putString("manual_weather_place",manualWeatherPlace?.toJson()?.toString()).putInt("wallpaper_style",wallpaperStyle).putInt("wallpaper_resolution",wallpaperResolution).putString(LauncherWorkspaceStore.WORKSPACE_PREF_KEY,workspaceJson).putString(LauncherWorkspaceStore.DOCK_PREF_KEY,dockJson).putInt("dock_slots",dockSlots).putInt("home_page_count",homePageCount).putString("hidden_v2",JSONArray(hiddenApps.toList()).toString()).putString("locked_apps_v1",JSONArray(lockedApps.toList()).toString()).putString("recent_apps",JSONArray(recentApps.toList()).toString()).putInt("recent_app_count",recentAppCount).putBoolean("recent_apps_as_icons",recentAppsAsIcons).putBoolean("smart_app_suggestions",smartSuggestions).putBoolean("search_web_enabled",searchWebEnabled).putString("web_search_engine",webSearchEngine.id).putBoolean("search_apps_enabled",searchAppsEnabled).putBoolean("search_contacts_enabled",searchContactsEnabled).putBoolean("search_settings_enabled",searchSettingsEnabled).putBoolean("search_files_enabled",searchFilesEnabled).putBoolean("search_play_store_enabled",searchPlayStoreEnabled).putBoolean("search_web_first",webFirst).putBoolean("search_frosted",searchFrosted).putString("double_tap_action",doubleTapAction).putString("swipe_down_action",swipeDownAction).putString("swipe_up_action",swipeUpAction).putFloat("accessibility_text_scale",accessibilityTextScale).putInt("universal_font",universalFontIndex).putBoolean("large_touch_targets",largeTouchTargets).putBoolean("high_contrast",highContrast).putBoolean("liquid_glass_controls",liquidGlassControls).putInt("palette",palette).putBoolean("labels",labels).putBoolean("edit_tray_labels",editTrayLabels).putBoolean("round",round).putInt("columns",columns).putInt("rows",rows).putBoolean("free_placement_enabled",freePlacementEnabled).putBoolean("locked",locked).putInt("power",power).putBoolean("onboard_v2",onboarded).apply();homeModeRepository.saveActiveSnapshot()}
 internal fun captureHomeEdit()=HomeEditSnapshot(
  modeId=activeHomeModeId,
  items=items.map{it.copy(children=it.children.toList())},
  dock=dock.toList(),
  columns=columns,
  rows=rows,
  homePageCount=homePageCount,
  dockSlots=dockSlots,
  iconScale=iconConfig.scale,
  labels=labels,
  freePlacementEnabled=freePlacementEnabled
 )
 internal fun recordHomeEdit(before:HomeEditSnapshot){
  if(before.modeId!=activeHomeModeId)return
  if(homeEditHistory.lastOrNull()?.modeId?.let{it!=activeHomeModeId}==true)homeEditHistory.clear()
  val after=captureHomeEdit()
  if(before==after)return
  homeEditHistory.add(before)
  if(homeEditHistory.size>20)homeEditHistory.removeAt(0)
  homeUndoRevision++
  pruneUndoWidgetIds()
 }
 internal fun clearHomeEditHistory(){
  if(homeEditHistory.isNotEmpty()){homeEditHistory.clear();homeUndoRevision++}
  pruneUndoWidgetIds()
 }
 internal fun undoHomeEdit():Boolean{
  val index=homeEditHistory.lastIndex
  if(index<0)return false
  val snapshot=homeEditHistory.removeAt(index)
  if(snapshot.modeId!=activeHomeModeId){homeEditHistory.clear();homeUndoRevision++;pruneUndoWidgetIds();return false}
  items.clear();items.addAll(snapshot.items.map{it.copy(children=it.children.toList())})
  dock.clear();dock.addAll(snapshot.dock)
  columns=snapshot.columns
  rows=snapshot.rows
  homePageCount=snapshot.homePageCount
  dockSlots=snapshot.dockSlots
  iconConfig=iconConfig.copy(scale=snapshot.iconScale)
  labels=snapshot.labels
  freePlacementEnabled=snapshot.freePlacementEnabled
  save()
  homeUndoRevision++
  pruneUndoWidgetIds()
  return true
 }
 private fun pruneUndoWidgetIds(){
  val keep=(items.asSequence()+homeEditHistory.asSequence().flatMap{it.items.asSequence()})
   .filter{it.kind=="widget"&&it.widgetId>=0}.map{it.widgetId}.toSet()+
   homeModes.flatMap{homeModeRepository.widgetIds(it)}
  (undoWidgetIds-keep).forEach{id->runCatching{widgetHost.deleteAppWidgetId(id)}}
  undoWidgetIds.clear();undoWidgetIds.addAll(keep)
 }

 internal fun isKabirUiModuleInstalled(id:String)=id in KabirUiFeatureModules.nativeIds || id in installedKabirUiModules

 internal fun installKabirUiModule(id:String){
  if(id !in KabirUiFeatureModules.ids)return
  installedKabirUiModules=KabirUiFeatureModules.install(installedKabirUiModules,id)
  prefs.edit().putString(KabirUiFeatureModules.PREF_KEY,KabirUiFeatureModules.encode(installedKabirUiModules)).apply()
 }

 internal suspend fun uninstallKabirUiModule(id:String){
  if(id !in installedKabirUiModules || KabirUiFeatureModules.isAlwaysIncluded(id))return
  installedKabirUiModules=KabirUiFeatureModules.uninstall(installedKabirUiModules,id)
  prefs.edit().putString(KabirUiFeatureModules.PREF_KEY,KabirUiFeatureModules.encode(installedKabirUiModules)).apply()
  when(id){
    "today_page"->{
    todayNewsTopic="For you";todayNewsInterests=emptySet();todayRevision++
    prefs.edit()
     .putString("today_news_topic","For you")
     .putStringSet("today_news_interests",emptySet())
     .remove("today_modules").remove("today_tasks").remove("today_rss_url")
     .remove("today_photo_uri").remove("today_title").remove("today_density")
     .apply()
   }
  }
  val appKey=KabirUiFeatureModules.appKey(id)
  items.removeAll{it.kind=="app" && it.key==appKey}
  dock.indices.forEach{if(dock[it]==appKey)dock[it]=""}
  hiddenApps.remove(appKey)
  recentApps.remove(appKey)
  appCustomizations.remove(appKey)
  save()
 }

 internal fun chooseBackupDestination(){
  if(backupBusy)return
  backupStatus=null
  runCatching{createLauncherBackupDocument.launch("KabirUI backup.zip")}.onFailure{error->
   backupStatus=error.message?:"KabirUI couldn’t open the backup location."
  }
 }
 internal fun chooseBackupToRestore(){if(!backupBusy){backupStatus=null;restoreLauncherBackupDocument.launch(arrayOf("application/zip","application/octet-stream","*/*"))}}
 private fun writeLauncherBackup(destination:android.net.Uri){
  if(backupBusy)return
  backupBusy=true;backupStatus="Creating your backup…"
  lifecycleScope.launch{
   val result=runCatching{
    save()
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){LauncherBackup.export(this@MainActivity,prefs,homeModes,activeHomeModeId,homeModeSchedules,destination)}
   }
   backupBusy=false
   result.onSuccess{summary->
    backupStatus=if(summary.appWidgetPlacementsSkipped>0)"Backup created. ${summary.appWidgetPlacementsSkipped} app widget placements will need to be added again after transfer." else "Backup created and ready to transfer."
    if (homeModes.any { it.isPrivate }) backupStatus += "\n" + uiString(R.string.private_home_backup_skipped)
    }.onFailure{error->backupStatus=error.message?:"KabirUI couldn’t create the backup."}
  }
 }
 internal fun dismissBackupReview(){
  backupReview?.stageDirectory?.deleteRecursively()
  backupReview=null
 }
 internal fun reviewLauncherBackup(source:android.net.Uri){
  if(backupBusy || backupReview!=null)return
  if(homeModes.any{it.isPrivate}){message(uiString(R.string.private_home_restore_blocked));return}
  backupBusy=true
  backupStatus=getString(R.string.backup_reading)
  lifecycleScope.launch{
   var staged:LauncherBackup.ParsedBackup?=null
   try{
    withContext(kotlinx.coroutines.Dispatchers.IO){staged=LauncherBackup.readAndValidate(this@MainActivity,source)}
    backupReview=staged
    staged=null
    backupStatus=null
   }catch(e:kotlinx.coroutines.CancellationException){throw e}
   catch(e:Exception){backupStatus=e.localizedMessage;message(backupStatus?:getString(R.string.restore_backup))}
   finally{staged?.stageDirectory?.deleteRecursively();backupBusy=false}
  }
 }
 internal fun restoreReviewedBackup(){
  val reviewed=backupReview?:return
  if(backupBusy)return
  if(homeModes.any { it.isPrivate }) {
   dismissBackupReview()
   message(uiString(R.string.private_home_restore_blocked))
   return
  }
  backupReview=null
  save()
  val oldModes=homeModes
  val oldWidgetIds=oldModes.flatMap{homeModeRepository.widgetIds(it)}.toSet()
  val oldIconUris=oldModes.flatMap{homeModeRepository.iconUris(it)}.toSet()
  backupBusy=true;backupStatus="Restoring your backup…"
  lifecycleScope.launch{
   val result=runCatching{kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
    val summary=LauncherBackup.restore(this@MainActivity,prefs,reviewed)
    val active=homeModeRepository.activeMode()?:error("The active home mode could not be opened.")
    homeModeRepository.restoreWallpaper(active)
    summary
   }}
   backupBusy=false
   result.onFailure{error->backupStatus=error.message?:"KabirUI couldn’t restore that backup.";message(backupStatus!!)}
   result.onSuccess{summary->
    PersonalWallpaper.clearAllPending(this@MainActivity)
    val restoredModeIds=homeModes.map{it.id}.toSet()
    oldModes.filterNot{it.id in restoredModeIds}.forEach{HomeModeRepository.modeWallpaperFile(this@MainActivity,it.id).delete();PersonalWallpaper.sourceFile(this@MainActivity,it.id).delete()}
    val activeWidgetIds=homeModes.flatMap{homeModeRepository.widgetIds(it)}.toSet()
    
    oldWidgetIds.filterNot{it in activeWidgetIds}.forEach{id->runCatching{widgetHost.deleteAppWidgetId(id)}}
    val restoredIconUris=homeModes.flatMap{homeModeRepository.iconUris(it)}.toSet()
    oldIconUris.filterNot{it in restoredIconUris}.filter{runCatching{android.net.Uri.parse(it).scheme=="content"}.getOrDefault(false)}.forEach{releaseIconIfUnused(it)}
    LauncherBackup.cleanupUnusedBackupIconDirectories(this@MainActivity,restoredIconUris)
    HomeModeScheduler.reschedule(this@MainActivity)
    pendingScheduledModeId=homeModeRepository.pendingScheduledModeId()
    homeModeRevision++
    backupStatus=if(summary.appWidgetPlacementsSkipped>0)"Backup restored. Add ${summary.appWidgetPlacementsSkipped} app widget placements again on this device." else uiString(R.string.backup_restored_launcher_data)
    message(backupStatus!!)
    recreate()
   }
  }
 }
 internal fun downloadWallpaper(index:Int,resolution:WallpaperResolution){pendingWallpaperSaveImage=index to resolution;val clean=LauncherWallpapers.name(index).replace(Regex("[^A-Za-z0-9_-]"),"_");createWallpaperDocument.launch("Kabir_Launcher_$clean.jpg")}
 internal fun chooseWallpaperPhoto(){
  pendingWallpaperPhotoModeId=activeHomeModeId
  wallpaperPhotoError=null
  chooseWallpaperPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
 }
 internal fun pendingWallpaperPhotoFile(modeId:String=activeHomeModeId)=PersonalWallpaper.pendingFile(this,modeId)
 fun appLabel(app:DeviceApp)=appCustomizations[app.key]?.label?.trim()?.takeIf{it.isNotEmpty()}?:app.label
 internal fun canAuthenticateHiddenApps():Boolean {
  val secure=runCatching{getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure==true}.getOrDefault(false)
  return secure || runCatching{BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)==BiometricManager.BIOMETRIC_SUCCESS}.getOrDefault(false)
 }
 internal fun authenticateHiddenApps(onResult:(Boolean)->Unit) {
  hiddenAppsAuthOverride?.let{it(onResult);return}
  authenticateLauncherAction(uiText("Unlock hidden apps"), uiText("Confirm it’s you to view apps hidden in KabirUI."), onResult)
 }
 internal fun authenticateLauncherAction(title: String, subtitle: String, onResult: (Boolean) -> Unit) {
  if(!canAuthenticateHiddenApps()){onResult(false);return}
  var delivered=false
  fun finish(success:Boolean){if(!delivered){delivered=true;onResult(success)}}
  runCatching {
   val secure=runCatching{getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure==true}.getOrDefault(false)
  val builder=BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle)
   if(android.os.Build.VERSION.SDK_INT>=30) {
    val authenticators=BiometricManager.Authenticators.BIOMETRIC_WEAK or if(secure) BiometricManager.Authenticators.DEVICE_CREDENTIAL else 0
    builder.setAllowedAuthenticators(authenticators)
    if(!secure)builder.setNegativeButtonText(uiString(R.string.cancel))
   } else configureLegacyDeviceCredential(builder,secure)
   val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback(){
    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){finish(true)}
    override fun onAuthenticationError(errorCode:Int,errString:CharSequence){finish(false)}
   })
   prompt.authenticate(builder.build())
  }.onFailure{finish(false)}
 }
 @Suppress("DEPRECATION")
 private fun configureLegacyDeviceCredential(builder:BiometricPrompt.PromptInfo.Builder,secure:Boolean){
  if(secure)builder.setDeviceCredentialAllowed(true)else builder.setNegativeButtonText(uiString(R.string.cancel))
 }
 fun updateAppCustomization(key:String,value:AppCustomization){val old=appCustomizations[key]?.iconUri; if(value.isDefault())appCustomizations.remove(key)else appCustomizations[key]=value;save();if(!old.isNullOrBlank()&&old!=value.iconUri)releaseIconIfUnused(old)}
 fun resetAppCustomization(key:String){val old=appCustomizations[key]?.iconUri;appCustomizations.remove(key);save();if(!old.isNullOrBlank())releaseIconIfUnused(old)}
 fun pickAppIcon(key:String){pendingIconKey=key;runCatching{chooseAppIcon.launch(arrayOf("image/*"))}.onFailure{pendingIconKey=null;message(uiString(R.string.couldn_t_open_your_photos_try_again))}}
 fun toggleHideApp(key:String){if(hiddenApps.contains(key))hiddenApps.remove(key) else hiddenApps.add(key);save()}
 fun toggleLockApp(key:String){
  if(lockedApps.contains(key)){
   authenticateLauncherAction(uiString(R.string.app_lock_prompt_title),uiString(R.string.app_lock_remove_sub)){ok->
    if(ok){lockedApps.remove(key);save()}
   }
  }else{
   if(!canAuthenticateHiddenApps()){message(uiString(R.string.app_lock_requires_security));return}
   lockedApps.add(key);save()
  }
 }
 fun startManualHome(preservePreviousModeWidgets:Boolean=false){clearHomeEditHistory();if(!onboarded)requireDefaultHome();if(!preservePreviousModeWidgets)items.filter{it.kind=="widget"}.forEach{widgetHost.deleteAppWidgetId(it.widgetId)};items.clear();dock.clear();items.add(HomeItem(UUID.randomUUID().toString(),"changelog",page=0,w=columns.coerceIn(1,6),h=1));onboarded=true;locked=false;prefs.edit().putBoolean("initialized_v2",true).apply();refreshKofiReminder();save()}
 fun completeOnboarding(){onboarded=true;refreshKofiReminder();save()}
  internal fun acceptLegalConsent(){prefs.edit().putString("legal_consent_revision",LEGAL_CONSENT_REVISION).putLong("legal_consent_accepted_at",System.currentTimeMillis()).apply();legalConsentAccepted=true}
 fun isDefaultHome():Boolean=runCatching{
  if(android.os.Build.VERSION.SDK_INT>=29){val roles=getSystemService(android.app.role.RoleManager::class.java);roles?.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)==true}
  else packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName==packageName
 }.getOrDefault(false)
 fun requireDefaultHome(){if(isDefaultHome())return;defaultLauncherGatePending=true;defaultLauncherMessage=null;prefs.edit().putBoolean("default_launcher_pending",true).apply()}
 internal fun dismissDefaultLauncherPrompt(){
  defaultLauncherGatePending=false
  defaultLauncherMessage=null
  prefs.edit().putBoolean("default_launcher_pending",false).apply()
 }
 fun openDefaultHomeSettings(){
  val intent=if(android.os.Build.VERSION.SDK_INT>=29){val roles=getSystemService(android.app.role.RoleManager::class.java);if(roles?.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)==true)roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME)else Intent(android.provider.Settings.ACTION_HOME_SETTINGS)}else Intent(android.provider.Settings.ACTION_HOME_SETTINGS)
  runCatching{requestHomeRole.launch(intent)}.onFailure{defaultLauncherMessage="Android could not open the Home app chooser. Open your phone's Default apps settings and choose KabirUI."}
 }
 fun addApp(app:DeviceApp,page:Int){place(HomeItem(UUID.randomUUID().toString(),"app",app.key,page=page),page)}
 private fun vacantForLayout(item:HomeItem,page:Int):HomeItem?=if(freePlacementEnabled)FreeWorkspace.place(item,items,columns,rows,page)else WorkspaceGrid.vacant(item,items,columns,rows,page)
 fun addBuiltInWidget(kind:String,w:Int,h:Int,page:Int,style:Int=0):Boolean{if(kind in KabirUiFeatureModules.retiredWidgetKinds)return false;val settings=when(kind){"clock"->ClockWidgetSettings(clockConfig,weatherSource,weatherPlace).toJson().toString();"weather"->WeatherWidgetSettings(weatherPlace,clockConfig.fahrenheit,source=weatherSource).toJson().toString();else->""};val slot=vacantForLayout(HomeItem(UUID.randomUUID().toString(),kind,w=w,h=h,page=page,style=WidgetStyleCatalog.normalize(kind,style),settingsJson=settings),page);if(slot!=null){val before=captureHomeEdit();items.add(slot);save();recordHomeEdit(before);message(uiString(R.string.widget_added));return true};message(uiString(R.string.there_s_no_room_for_that_move_or_remove_something_first));return false}
 internal fun addOptimizedWidget(kind:String,w:Int,h:Int):HomeItem?{
  if(optimizedWidgetTemplates.none{it.kind==kind})return null
  val settings=when(kind){"weather"->WeatherWidgetSettings(weatherPlace,clockConfig.fahrenheit,source=weatherSource).toJson().toString();else->""}
  val candidate=HomeItem(UUID.randomUUID().toString(),kind,w=w.coerceIn(1,columns),h=h.coerceIn(1,rows),settingsJson=settings)
  val lastPage=(items.maxOfOrNull{it.page}?:0).coerceIn(0,7)
  val slot=(0..(lastPage+1).coerceAtMost(7)).firstNotNullOfOrNull{page->vacantForLayout(candidate.copy(page=page),page)}
  if(slot==null){message(uiString(R.string.couldn_t_find_space_for_that_widget_try_a_smaller_size));return null}
  val before=captureHomeEdit();items.add(slot);save();recordHomeEdit(before);return slot
 }
 fun place(item:HomeItem,page:Int){val slot=vacantForLayout(item,page);if(slot==null)message(uiString(R.string.there_s_no_room_for_that_move_or_remove_something_first)) else{val before=captureHomeEdit();items.add(slot);save();recordHomeEdit(before)}}
 fun move(id:String,page:Int,x:Int,y:Int){val old=items.find{it.id==id}?:return;if(old.positionLocked){message(uiString(R.string.position_is_locked));return};val next=WorkspaceGrid.move(items,id,page,x,y,columns,rows);if(next!=null){val before=captureHomeEdit();items.clear();items.addAll(next);save();recordHomeEdit(before)}else message(uiString(R.string.that_spot_is_already_in_use))}
 fun moveFree(id:String,page:Int,x:Float,y:Float){if(locked){message(uiString(R.string.unlock_your_home_screen_to_make_changes));return};val old=items.find{it.id==id}?:return;if(old.positionLocked){message(uiString(R.string.position_is_locked));return};val next=FreeWorkspace.move(items,id,page,x,y,columns,rows);if(next!=null){val before=captureHomeEdit();items.clear();items.addAll(next);save();recordHomeEdit(before)}else message(uiString(R.string.that_spot_is_already_in_use))}
 fun updateFreePlacement(enabled:Boolean){
  if(enabled==freePlacementEnabled)return
  val before=captureHomeEdit()
  if(enabled){val enabledItems=FreeWorkspace.enable(items.toList(),columns,rows);items.clear();items.addAll(enabledItems);freePlacementEnabled=true}
  else {
   val snapped=FreeWorkspace.snapToGrid(items.toList(),columns,rows)
   if(snapped==null){message(uiString(if(items.any{it.positionLocked})R.string.locked_items_must_fit_grid else R.string.there_isn_t_enough_room_to_restore_the_grid_yet));return}
   items.clear();items.addAll(snapped);freePlacementEnabled=false
  }
  save();recordHomeEdit(before)
 }
 fun applyGuidedHome(slots:List<String?>,clockStyle:Int?,batteryStyle:Int?,searchBar:Boolean,quickApps:Boolean,placementStyle:Int=0,clockWidth:Int=4,clockHeight:Int=2,batteryWidth:Int=2,batteryHeight:Int=1,preservePreviousModeWidgets:Boolean=false,showWeather:Boolean=true,weatherWidth:Int=2,weatherHeight:Int=1,gridColumns:Int=4,gridRows:Int=6,gridDockSlots:Int=4,chosenPresetName:String?=null,promptForDefaultHome:Boolean=true,freshEveryday:Boolean=false){
  clearHomeEditHistory()
  val cols=gridColumns.coerceIn(3,6)
  val rws=gridRows.coerceIn(4,8)
  val dockCount=gridDockSlots.coerceIn(3,6)
  val workspace=HomeModePresets.buildWorkspace(
   slots=slots,
   columns=cols,
   rows=rws,
   dockSlots=dockCount,
   clockStyle=clockStyle,
   batteryStyle=batteryStyle,
   searchBar=searchBar,
   quickApps=quickApps,
   clockWidth=clockWidth,
   clockHeight=clockHeight,
   batteryWidth=batteryWidth,
   batteryHeight=batteryHeight,
   showWeather=showWeather,
   weatherWidth=weatherWidth,
   weatherHeight=weatherHeight,
   clockConfig=clockConfig,
   weatherSource=weatherSource,
   weatherPlace=weatherPlace,
   validKeys=apps.map{it.key}.toSet(),
   includeChangelog=true,
   placeAllAppsOnHome=!freshEveryday && !onboarded && !preservePreviousModeWidgets && homeDockVisibilityOverride != true,
   freshEveryday=freshEveryday
  )
  if(!preservePreviousModeWidgets)items.filter{it.kind=="widget"}.forEach{widgetHost.deleteAppWidgetId(it.widgetId)}
  items.clear();items.addAll(workspace.items);dock.clear();dock.addAll(workspace.dock)
  columns=cols;rows=rws;homePageCount=3;dockSlots=dockCount;locked=false
  if (!onboarded) {
   if(promptForDefaultHome)requireDefaultHome() else dismissDefaultLauncherPrompt()
  }
  onboarded=true;prefs.edit().putBoolean("initialized_v2",true).apply();refreshKofiReminder();save()
 }
 private fun isGoogleSearchProvider(info:AppWidgetProviderInfo):Boolean =
  GoogleSearchWidget.matches(info.provider.packageName,info.provider.className,info.label.orEmpty())
 fun queueSetupWidgets(components:List<String>,addDefaultGoogleSearch:Boolean=false){
  widgetQueue.addAll(components.distinct())
  if(addDefaultGoogleSearch && manager.installedProviders.none{
   it.provider.flattenToString() in components && isGoogleSearchProvider(it)
  })queuedDefaultGoogleMode=activeHomeModeId
  startNextSetupWidget()
 }
 internal fun setupGoogleWidgetHeight(selectedWidgets:List<String>,cols:Int,rows:Int):Int?{
  val providers=manager.installedProviders.filter(::isGoogleSearchProvider)
  if(providers.any{it.provider.flattenToString() in selectedWidgets})return null
  return providers.firstOrNull()?.let{appWidgetGridSize(this,it,cols,rows).second}
 }
 private fun homeGoogleSearchSlot(provider:AppWidgetProviderInfo,widgetId:Int):HomeItem?{
  if(items.any{it.kind=="widget" && manager.getAppWidgetInfo(it.widgetId)?.let(::isGoogleSearchProvider)==true})return null
  val (_,height)=appWidgetGridSize(this,provider)
  return GoogleSearchWidget.setupSlot(widgetId,height,items,columns,rows)
 }
 private fun startNextSetupWidget(){
  if(pending!=-1)return
  while(widgetQueue.isNotEmpty()){
   val component=widgetQueue.removeFirst()
   val provider=manager.installedProviders.find{it.provider.flattenToString()==component}
   if(provider!=null){addWidget(provider,0);return}
  }
  val mode=queuedDefaultGoogleMode?:return
  queuedDefaultGoogleMode=null
  if(mode!=activeHomeModeId)return
  val provider=manager.installedProviders.firstOrNull(::isGoogleSearchProvider)?:return
  if(homeGoogleSearchSlot(provider,AppWidgetManager.INVALID_APPWIDGET_ID)!=null)
   addWidget(provider,0,defaultGoogle=true)
 }
 fun applyHomeSetup(keys:List<String>,clock:Boolean,battery:Boolean,clockStyle:Int,batteryStyle:Int,newPalette:Int,showLabels:Boolean,weather:Boolean=true){
  clearHomeEditHistory()
  val chosen=keys.distinct().filter{key->apps.any{it.key==key}}.take(16)
  val next=mutableListOf<HomeItem>()
  fun add(item:HomeItem){WorkspaceGrid.vacant(item,next,4,6,0)?.let{next.add(it)}}
  if(clock)add(HomeItem(UUID.randomUUID().toString(),"clock",w=4,h=2,style=0,settingsJson=ClockWidgetSettings(clockConfig,weatherSource,weatherPlace).toJson().toString()))
  if(battery)add(HomeItem(UUID.randomUUID().toString(),"battery",w=2,h=2,style=0,settingsJson=BatteryWidgetSettings().toJson().toString()))
  if(weather)placeSetupWeather(HomeItem(UUID.randomUUID().toString(),"weather",w=2,h=2,settingsJson=WeatherWidgetSettings(weatherPlace,clockConfig.fahrenheit,source=weatherSource).toJson().toString()),next)?.let(next::add)
  chosen.drop(4).forEach{key->add(HomeItem(UUID.randomUUID().toString(),"app",key=key))}
  WorkspaceGrid.vacant(HomeItem(UUID.randomUUID().toString(),"changelog",page=1,w=4,h=1),next,4,6,1)?.let(next::add)
  items.filter{it.kind=="widget"}.forEach{widgetHost.deleteAppWidgetId(it.widgetId)}
  items.clear();items.addAll(next);dock.clear();dock.addAll(chosen.take(4))
  columns=4;rows=6;homePageCount=3;dockSlots=4;palette=newPalette.coerceIn(0,3);dynamicTheme=false;labels=showLabels;locked=false;onboarded=true
  prefs.edit().putBoolean("initialized_v2",true).apply();save()
 }
 internal fun openSearchFile(file:SearchFile){open(Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(file.uri),file.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}
 fun openDeviceSetting(action:String){try{startActivity(Intent(action))}catch(_:Exception){open(Intent(android.provider.Settings.ACTION_SETTINGS))}}
 fun updateIcons(config:IconConfig){iconConfig=config;save()}
 fun updateBadges(config:BadgeConfig){badgeConfig=config;save()}
 fun removeFileFolder(root:String){runCatching{contentResolver.releasePersistableUriPermission(android.net.Uri.parse(root),Intent.FLAG_GRANT_READ_URI_PERMISSION)};fileRoots.remove(root);save()}
 fun updateClock(config:ClockConfig){
  val before=clockConfig.toJson()
  val after=config.toJson()
  val changed=after.keys().asSequence().filter{before.opt(it)!=after.opt(it)}.toList()
  if(changed.isEmpty())return
  // Clocks following a default field keep following it; per-widget overrides survive.
  for(index in items.indices){
   val item=items[index]
   if(item.kind!="clock"||item.settingsJson.isBlank())continue
   val settings=clockWidgetSettings(item)
   val values=settings.config.toJson()
   var updated=false
   for(field in changed)if(values.opt(field)==before.opt(field)){
    values.put(field,after.get(field))
    updated=true
   }
   if(updated)items[index]=item.copy(settingsJson=settings.copy(config=ClockConfig.fromJson(values)).toJson().toString())
  }
  clockConfig=config
  save()
 }
 internal fun setWallpaperFavorite(id:Int,isFavorite:Boolean){
  if(id !in 0..WallpaperFavorites.MAX_WALLPAPER_ID)return
  wallpaperFavorites=if(isFavorite)wallpaperFavorites+id else wallpaperFavorites-id
  prefs.edit().putString("wallpaper_favorites",WallpaperFavorites.encode(wallpaperFavorites)).apply()
 }
 fun clockWidgetSettings(item:HomeItem):ClockWidgetSettings=ClockWidgetSettings.fromJson(item.settingsJson,ClockWidgetSettings(clockConfig,weatherSource,weatherPlace))
 fun updateClockWidgetSettings(id:String,settings:ClockWidgetSettings){val index=items.indexOfFirst{it.id==id&&it.kind=="clock"};if(index>=0){items[index]=items[index].copy(settingsJson=settings.toJson().toString());save()}}
 fun weatherWidgetSettings(item:HomeItem):WeatherWidgetSettings=WeatherWidgetSettings.fromJson(item.settingsJson,WeatherWidgetSettings(weatherPlace,clockConfig.fahrenheit,source=weatherSource))
 fun updateWeatherWidgetSettings(id:String,settings:WeatherWidgetSettings){val index=items.indexOfFirst{it.id==id&&it.kind=="weather"};if(index>=0){items[index]=items[index].copy(settingsJson=settings.toJson().toString());save()}}
 internal fun batteryWidgetSettings(item:HomeItem):BatteryWidgetSettings=BatteryWidgetSettings.fromJson(item.settingsJson)
 internal fun updateBatteryWidgetSettings(id:String,settings:BatteryWidgetSettings){val index=items.indexOfFirst{it.id==id&&it.kind=="battery"};if(index>=0){items[index]=items[index].copy(settingsJson=settings.toJson().toString());save()}}
 internal fun musicWidgetSettings(item:HomeItem):MusicWidgetSettings=MusicWidgetSettings.fromJson(item.settingsJson)
 internal fun updateMusicWidgetSettings(id:String,settings:MusicWidgetSettings){val index=items.indexOfFirst{it.id==id&&it.kind=="music"};if(index>=0){items[index]=items[index].copy(settingsJson=settings.toJson().toString());save()}}
 internal fun updateProductivityWidgetSettings(id:String,kind:String,settingsJson:String){val index=items.indexOfFirst{it.id==id&&it.kind==kind};if(index>=0){items[index]=items[index].copy(settingsJson=settingsJson);save()}}
 fun setUniversalFont(index:Int){universalFontIndex=index.coerceIn(0,kabirFontNames.lastIndex);save()}
 fun updateWeatherSelection(source:String,place:WeatherPlace?){
  weatherSource=normalizeWeatherSource(source)
  weatherPlace=place
  manualWeatherPlace=place
  weather=null
  weatherError=false
  save()
 }
 fun updateWeatherRefresh(minutes:Int){
  weatherRefreshMinutes=normalizeWeatherRefresh(minutes)
  prefs.edit().putInt("weather_refresh_minutes",weatherRefreshMinutes).apply()
 }
 internal fun saveGoogleNewsTopic(topic:String){
  todayNewsTopic=topic.takeIf{it in googleNewsTopics}?:"For you"
  prefs.edit().putString("today_news_topic",todayNewsTopic).apply()
  todayRevision++
 }
 internal fun saveGoogleNewsInterests(topics:Set<String>){
  todayNewsInterests=normalizeGoogleNewsInterests(topics)
  prefs.edit().putStringSet("today_news_interests",todayNewsInterests).apply()
  todayRevision++
 }
 fun setWidgetStyle(id:String,style:Int){val index=items.indexOfFirst{it.id==id && it.kind in listOf("clock","battery")};if(index>=0){items[index]=items[index].copy(style=WidgetStyleCatalog.normalize(items[index].kind,style));save()}}
 fun saveFolder(id:String?,title:String,children:List<String>,page:Int):Boolean {
  if(locked){message(uiString(R.string.unlock_your_home_screen_to_make_changes));return false}
  val keys=children.distinct().take(36)
  if(keys.isEmpty()){message(uiString(R.string.choose_an_app_to_continue));return false}
  val name=title.trim().take(40).ifBlank{"Folder"}
  val index=items.indexOfFirst{it.id==id && it.kind=="folder"}
  if(index>=0){
   val folder=items[index]
   if(folder.positionLocked&&folder.children!=keys){message(uiString(R.string.position_is_locked));return false}
   val before=captureHomeEdit();items[index]=folder.copy(title=name,children=keys);save();recordHomeEdit(before);return true
  }
  else {
   if(items.any{it.positionLocked&&it.kind=="app"&&it.key in keys}){message(uiString(R.string.position_is_locked));return false}
   val folder=HomeItem(UUID.randomUUID().toString(),"folder",title=name,children=keys,page=page)
   val slot=vacantForLayout(folder,page)
   if(slot==null){message(uiString(R.string.there_s_no_room_for_that_move_or_remove_something_first));return false}
   val before=captureHomeEdit()
   items.add(slot)
   // Creating a folder from home apps should move those icons into it, not leave duplicates.
   items.removeAll{it.kind=="app" && it.key in keys}
   save();recordHomeEdit(before)
  }
  return true
 }
 fun resize(id:String,w:Int,h:Int){val i=items.indexOfFirst{it.id==id};if(i<0)return;if(items[i].positionLocked){message(uiString(R.string.position_is_locked));return};val n=items[i].copy(w=w.coerceIn(1,columns),h=h.coerceIn(1,rows));if(WorkspaceGrid.fits(n,items,columns,rows)){val before=captureHomeEdit();items[i]=n;save();recordHomeEdit(before)}else message(uiString(R.string.make_room_on_your_home_screen_before_resizing))}
 fun resizeBounds(item:HomeItem){val i=items.indexOfFirst{it.id==item.id};if(i<0||locked)return
  if(items[i].positionLocked){message(uiString(R.string.position_is_locked));return}
  val next=items[i].copy(x=item.x,y=item.y,w=item.w,h=item.h)
  if(WorkspaceGrid.fits(next,items,columns,rows)){val before=captureHomeEdit();items[i]=next;save();recordHomeEdit(before)}
 }
 fun grid(c:Int,r:Int):Boolean {
  if(freePlacementEnabled)return false
  val next=WorkspaceGrid.reflow(items,c,r)?:run{message(uiString(if(items.any{it.positionLocked})R.string.locked_items_must_fit_grid else R.string.there_isn_t_enough_room_to_restore_the_grid_yet));return false}
  val before=captureHomeEdit();columns=c;rows=r;items.clear();items.addAll(next);save();recordHomeEdit(before);return true
 }
 fun applyHomeLayout(newColumns:Int,newRows:Int,newIconScale:Float,newLabels:Boolean,newDockSlots:Int,newHomePageCount:Int):Boolean {
  val targetColumns=newColumns.coerceIn(4,6);val targetRows=newRows.coerceIn(4,7)
  val targetDockSlots=newDockSlots.coerceIn(1,5);val targetPages=newHomePageCount.coerceIn(1,8)
  val minPages=maxOf(1,(items.maxOfOrNull{it.page}?:0)+1)
  if(targetPages<minPages)return false
  if(dock.drop(targetDockSlots).any{it.isNotBlank()})return false
  val nextItems=if(targetColumns!=columns||targetRows!=rows){
   if(freePlacementEnabled)return false
   WorkspaceGrid.reflow(items.toList(),targetColumns,targetRows)?:run{message(uiString(if(items.any{it.positionLocked})R.string.locked_items_must_fit_grid else R.string.there_isn_t_enough_room_to_restore_the_grid_yet));return false}
  }else null
  val before=captureHomeEdit()
  columns=targetColumns;rows=targetRows
  nextItems?.let{items.clear();items.addAll(it)}
  iconConfig=iconConfig.copy(scale=newIconScale.coerceIn(.8f,1.3f))
  labels=newLabels
  dockSlots=targetDockSlots
  if(dock.isNotEmpty()){
   while(dock.size>dockSlots)dock.removeAt(dock.lastIndex)
   while(dock.size<dockSlots)dock.add("")
  }
  homePageCount=targetPages
  save();recordHomeEdit(before);return true
 }
 internal fun addHomePage() {
  if (locked || homePageCount >= 8) return
  val before = captureHomeEdit()
  homePageCount++
  save()
  recordHomeEdit(before)
 }

 internal fun deleteHomePage(page:Int):Boolean{
  if(locked){message(uiString(R.string.unlock_your_home_screen_to_make_changes));return false}
  if(homePageCount<=1||page !in 0 until homePageCount)return false
  if(items.any{it.positionLocked&&it.page>=page}){message(uiString(R.string.unlock_items_before_deleting_this_page));return false}
  val before=captureHomeEdit()
  val next=items.filterNot{it.page==page}.map{if(it.page>page)it.copy(page=it.page-1)else it}
  items.clear();items.addAll(next)
  homePageCount--
  save();recordHomeEdit(before)
  return true
 }
 fun remove(id:String){if(items.none{it.id==id})return;val before=captureHomeEdit();items.removeAll{it.id==id};save();recordHomeEdit(before)}
 internal fun setItemPositionLocked(id:String,positionLocked:Boolean){val index=items.indexOfFirst{it.id==id};if(index<0||items[index].positionLocked==positionLocked)return;val before=captureHomeEdit();items[index]=items[index].copy(positionLocked=positionLocked);save();recordHomeEdit(before)}
 private var launchTouchTime = -1000L
 private var launchTouchX = 0
 private var launchTouchY = 0
 private var launchIconBoundsTime: Long = 0L
 internal var launchIconBounds: android.graphics.Rect? = null
  set(value) {
   field = value
   if (value != null) launchIconBoundsTime = android.os.SystemClock.uptimeMillis()
  }

 override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
  if (event.actionMasked == android.view.MotionEvent.ACTION_UP) {
   launchTouchTime = event.eventTime
   launchTouchX = event.x.toInt()
   launchTouchY = event.y.toInt()
  }
  return super.dispatchTouchEvent(event)
 }

 internal var lastLaunchThumbnailBounds: android.graphics.Rect? = null
  private set
 private fun iconScaleOptions(bounds:android.graphics.Rect):Bundle? {
  val source=window.decorView
  val from=android.graphics.Rect(bounds)
  if(!from.intersect(0,0,source.width,source.height))return null
  return android.app.ActivityOptions.makeScaleUpAnimation(source,from.left,from.top,from.width(),from.height()).toBundle()
 }
 internal fun appLaunchOptions(): android.os.Bundle? {
  val now = android.os.SystemClock.uptimeMillis()
  val icon = launchIconBounds?.takeIf { (now - launchIconBoundsTime) in 0L..450L }
  launchIconBounds = null
  val hasRecentTap = (now - launchTouchTime) in 0L..450L
  launchTouchTime = -1000L
  if (reducedMotion) return android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
  if (icon == null && !hasRecentTap) return null

  val size = (48 * resources.displayMetrics.density).toInt().coerceAtLeast(1)
  val from = icon ?: android.graphics.Rect(
   launchTouchX - size / 2, launchTouchY - size / 2,
   launchTouchX - size / 2 + size, launchTouchY - size / 2 + size,
  )
  return iconScaleOptions(from)
 }

 fun launch(a:DeviceApp){
  if(a.key in lockedApps){
   authenticateLauncherAction(uiString(R.string.app_lock_prompt_title),uiFormat(R.string.app_lock_prompt_sub,"app" to appLabel(a))){ok->
    if(ok)launchNow(a)
   }
   return
  }
  launchNow(a)
 }
 private fun launchNow(a:DeviceApp){
  recentApps.remove(a.key)
  recentApps.add(0,a.key)
  while(recentApps.size>5)recentApps.removeAt(recentApps.lastIndex)
  prefs.edit().putString("recent_apps",JSONArray(recentApps.toList()).toString()).apply()
  val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
   .setComponent(ComponentName.unflattenFromString(a.key))
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
  lastLaunchThumbnailBounds=null
  val origin=launchIconBounds?.takeIf{(android.os.SystemClock.uptimeMillis()-launchIconBoundsTime) in 0L..450L}
  if(!reducedMotion && origin!=null){
   val custom=appCustomizations[a.key]
   val shape=custom?.shape?.takeIf{it>=0}?:iconConfig.shape
   val icon=custom?.iconUri?.takeIf{it.isNotBlank()}?.let(AppCatalog::getCachedCustomIcon)
    ?: AppCatalog.getCachedIcon(a.key,iconPack,shape!=0)
   if(icon!=null){
    val options=runCatching{iconThumbnailOptions(window.decorView,origin,icon.asAndroidBitmap(),launcherIconShape(shape))}.getOrNull()
    if(options!=null && runCatching{startActivity(intent,options.toBundle())}.isSuccess){
     lastLaunchThumbnailBounds=android.graphics.Rect(origin)
     launchIconBounds=null
     launchTouchTime=-1000L
     homeSignal++
     return
    }
   }
  }
  runCatching{startActivity(intent,appLaunchOptions())}
   .onSuccess{homeSignal++}
   .onFailure{message(uiString(R.string.that_app_isn_t_available_right_now))}
 }
 fun searchWeb(query:String){
  openHttpUrl(webSearchEngine.urlFor(query), from="search")
 }
 /** Open http(s) in the system browser. */
 fun openHttpUrl(url:String, from:String="home"){
  open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))
 }
 fun appendPocketEntry(kind:String, title:String, body:String){
  val prefs=getSharedPreferences("kabir_pocket_apps_v1", MODE_PRIVATE)
  val existing=runCatching{
   val arr=JSONArray(prefs.getString(kind,"[]")?:"[]")
   (0 until arr.length()).map{arr.getJSONObject(it)}
  }.getOrDefault(emptyList())
  val next=JSONArray()
  next.put(JSONObject().put("id",java.util.UUID.randomUUID().toString()).put("title",title.take(80)).put("body",body.take(2000)).put("checked",false).put("target",0L).put("apps",JSONArray()).put("pinned",false).put("last_done_day","").put("streak",0))
  existing.take(299).forEach{next.put(it)}
  prefs.edit().putString(kind,next.toString()).apply()
  accessVersion++
 }
 suspend fun webSuggestions(query:String):List<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
  runCatching {
   val encoded=java.net.URLEncoder.encode(query,"UTF-8")
   val connection=(java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&q=$encoded").openConnection() as java.net.HttpURLConnection).apply{connectTimeout=1800;readTimeout=1800;setRequestProperty("User-Agent","KabirUI/1.0 (Android)")}
   try { org.json.JSONArray(connection.inputStream.bufferedReader().use{it.readText()}).optJSONArray(1)?.let{array->(0 until array.length()).map{array.optString(it)}.filter{it.isNotBlank()}.distinct().take(4)}?:emptyList() } finally { connection.disconnect() }
  }.getOrDefault(emptyList())
 }
 fun searchPlayStore(query:String){open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://play.google.com/store/search?q="+java.net.URLEncoder.encode(query,"UTF-8")+"&c=apps")))}
 fun dialPhone(number:String){open(Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:$number")))}
 fun messageContact(number:String){open(Intent(Intent.ACTION_SENDTO,android.net.Uri.parse("smsto:${android.net.Uri.encode(number)}")))}
 fun open(i:Intent){
  try {
   val options = if (i.hasCategory(Intent.CATEGORY_LAUNCHER)) appLaunchOptions() else null
   startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
  } catch(_:Exception){message(uiString(R.string.that_app_isn_t_available_right_now))}
 }
 internal fun openClockApp(){
  val alarm=Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  if(alarm.resolveActivity(packageManager)!=null){open(alarm);return}
  val clockApp=apps.firstOrNull{it.key.contains("clock",true) || it.label.equals("Clock",true)}
  if(clockApp!=null)launch(clockApp) else open(alarm)
 }
 internal fun openBatterySettings(){
  val usage=Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  if(usage.resolveActivity(packageManager)!=null){open(usage);return}
  open(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS))
 }
 internal fun openWeatherApp(){
  val selector=Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_WEATHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  if(selector.resolveActivity(packageManager)!=null){open(selector);return}
  val knownPackages=listOf("com.sec.android.daemonapp","com.google.android.apps.weather")
  for(pkg in knownPackages){
   packageManager.getLaunchIntentForPackage(pkg)?.let{open(it);return}
  }
  val weatherApp=apps.firstOrNull{it.label.contains("weather",true) || it.key.contains("weather",true)}
  if(weatherApp!=null)launch(weatherApp) else searchWeb("weather")
 }
 fun message(s:String){Toast.makeText(this,s,Toast.LENGTH_SHORT).show()}
 fun providers()=manager.installedProviders.sortedBy{it.loadLabel(packageManager).lowercase()}
 // Preserve the old registry slot for any edit flow restored across an app update.
 private val editExistingWidget=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){}
 @Suppress("DEPRECATION")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==REQUEST_CONFIGURE_APP_WIDGET){if(resultCode==RESULT_OK)finishWidget()else cancelWidget()}
 }
 @Suppress("DEPRECATION")
 private fun widgetConfigureOptions(): Bundle? {
  val options = android.app.ActivityOptions.makeBasic()
  if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
   options.setPendingIntentBackgroundActivityStartMode(
    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
   )
  }
  return options.toBundle()
 }
 private fun isWidgetConfigOptional(info: AppWidgetProviderInfo): Boolean =
  android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P &&
   (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
 fun editWidget(id:Int):Boolean{val info=manager.getAppWidgetInfo(id)
  if(info?.configure==null)return false
  return runCatching{widgetHost.startAppWidgetConfigureActivityForResult(this,id,0,REQUEST_EDIT_APP_WIDGET,widgetConfigureOptions());true}.getOrElse{message(uiString(R.string.couldn_t_open_the_widget_settings));true}
 }
 fun addWidget(provider: AppWidgetProviderInfo, page: Int, importWidgetId: String? = null, defaultGoogle:Boolean=false, fromWidgetStore:Boolean=false): Boolean {
  if (pending != -1) cancelWidget(startNext = false)
  if (importWidgetId != null) {
   val slot = items.firstOrNull { it.id == importWidgetId && it.kind == "import_widget" } ?: return false
   val (width, height) = appWidgetGridSize(this, provider)
   if (width > slot.w || height > slot.h) {
    message(uiString(R.string.import_widget_too_large))
    return false
   }
  }
  pendingPage = page
  pendingDefaultGoogleMode = activeHomeModeId.takeIf { defaultGoogle }
  pendingImportedWidgetId = importWidgetId
  pendingImportedWidgetMode = importWidgetId?.let { activeHomeModeId }
  pendingWidgetStoreDefault = fromWidgetStore && importWidgetId == null && !defaultGoogle
  return try {
   pending = widgetHost.allocateAppWidgetId()
   if (manager.bindAppWidgetIdIfAllowed(pending, provider.profile, provider.provider, null)) configureWidget()
   else bind.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile))
   true
  } catch (_: Exception) {
   message("Couldn’t add that widget")
   cancelWidget()
   false
  }
 }
 private fun configureWidget() {
  val id = pending
  val info = manager.getAppWidgetInfo(id) ?: run {
   message(uiString(R.string.this_widget_is_no_longer_available))
   cancelWidget()
   return
  }
  if (info.configure != null) {
   try {
    widgetHost.startAppWidgetConfigureActivityForResult(
     this, id, 0, REQUEST_CONFIGURE_APP_WIDGET, widgetConfigureOptions()
    )
   } catch (_: Exception) {
    if (isWidgetConfigOptional(info)) finishWidget()
    else {
     message(uiString(R.string.couldn_t_open_the_widget_settings))
     cancelWidget()
    }
   }
  } else finishWidget()
 }
 private fun finishWidget(){val id=pending;pending=-1
  val defaultGoogleMode=pendingDefaultGoogleMode
  pendingDefaultGoogleMode=null
  val importedId = pendingImportedWidgetId
  val importedMode = pendingImportedWidgetMode
  val storeDefault = pendingWidgetStoreDefault
  pendingWidgetStoreDefault = false
  pendingImportedWidgetId = null
  pendingImportedWidgetMode = null
  val provider=if(id>=0)manager.getAppWidgetInfo(id)else null
  if(provider==null){if(id>=0)widgetHost.deleteAppWidgetId(id);message(uiString(R.string.this_widget_is_no_longer_available));startNextSetupWidget();return}
  val (width,height)=appWidgetGridSize(this,provider,preferStoreDefault=storeDefault)
  if (importedId != null) {
   val index = items.indexOfFirst { it.id == importedId && it.kind == "import_widget" }
   val placeholder = items.getOrNull(index)
   if (placeholder != null && importedMode == activeHomeModeId && width <= placeholder.w && height <= placeholder.h) {
    val before=captureHomeEdit()
    items[index] = placeholder.copy(kind = "widget", key = "", widgetId = id, title = "", settingsJson = "")
    save()
    recordHomeEdit(before)
   } else {
    widgetHost.deleteAppWidgetId(id)
    message(uiString(R.string.import_widget_slot_unavailable))
   }
   return
  }
  val slot=if(defaultGoogleMode!=null){
   if(defaultGoogleMode==activeHomeModeId)homeGoogleSearchSlot(provider,id)else null
  }else vacantForLayout(HomeItem("widget$id","widget",widgetId=id,w=width,h=height),pendingPage)
  if(slot!=null){val before=captureHomeEdit();items.add(slot);save();recordHomeEdit(before)}else{widgetHost.deleteAppWidgetId(id);message(uiString(R.string.there_s_no_room_for_that_move_or_remove_something_first))};startNextSetupWidget()
 }
 private fun cancelWidget(startNext: Boolean = true){if(pending!=-1)runCatching{widgetHost.deleteAppWidgetId(pending)};pending=-1;pendingDefaultGoogleMode=null;pendingImportedWidgetId=null;pendingImportedWidgetMode=null;pendingWidgetStoreDefault=false;if(startNext)startNextSetupWidget()}
}

internal val homeGestureActions=listOf("search","drawer","settings","edit","none")
internal fun configuredDoubleTapAction(value: String?): String = when (value) {
 "lock" -> "none"
 in homeGestureActions -> value ?: "search"
 else -> "search"
}

