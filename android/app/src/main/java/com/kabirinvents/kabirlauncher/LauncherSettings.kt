package com.kabirinvents.kabirlauncher
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class SettingsPage(val title:String) { ROOT("Settings"), LANGUAGE("Language"), STYLES("Saved looks"), MOTION("Motion"), HOME("Home screen"), TODAY("Google News"), BACKUP("Backup & transfer"), IMPORT("Backup & transfer"), APP_DRAWER("App drawer"), UNIVERSAL_FONT("Font"), ICONS("Icons"), SEARCH("Quick search"), SEARCH_TYPES("Result types"), RECENTS("Recent apps"), FILES("Files"), GESTURES("Gestures"), ACCESSIBILITY("Accessibility"), POWER_LEVEL("Performance"), LAUNCHER("Default home app"), ABOUT("About & support"), FEATURES("Features") }

@Composable
internal fun settingsPageTitle(page: SettingsPage): String = when (page) {
    SettingsPage.POWER_LEVEL -> stringResource(R.string.settings_performance)
    SettingsPage.SEARCH_TYPES -> stringResource(R.string.result_types)
    SettingsPage.ROOT -> stringResource(R.string.settings_title)
    SettingsPage.LANGUAGE -> stringResource(R.string.settings_language)
    SettingsPage.STYLES -> stringResource(R.string.settings_saved_looks)
    SettingsPage.MOTION -> stringResource(R.string.settings_animations)
    SettingsPage.HOME -> stringResource(R.string.settings_home_layout)
    SettingsPage.UNIVERSAL_FONT -> stringResource(R.string.settings_font)
    SettingsPage.FEATURES -> stringResource(R.string.settings_features)
    SettingsPage.LAUNCHER -> stringResource(R.string.settings_launcher)
    else -> uiText(page.title)
}

/** The same real font sample is shown in Universal Font settings and the Market preview. */
@Composable
internal fun UniversalFontSampleCard(fontIndex: Int, modifier: Modifier = Modifier) {
 val font = kabirFont(fontIndex)
 Surface(modifier,shape=KabirDesign.shape(KabirDesign.Radii.lg),color=MaterialTheme.colorScheme.surfaceVariant,border=BorderStroke(1.dp,MaterialTheme.colorScheme.onSurface.copy(alpha=.08f))){
  Column(Modifier.fillMaxWidth().padding(18.dp)){
   Text(uiString(R.string.kabirui_12_45),fontFamily=font,fontSize=20.sp)
   Text(uiString(R.string.app_labels_and_widgets_use_this_font),fontFamily=font,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))
   Row(Modifier.fillMaxWidth().padding(top=13.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Column { Text(uiString(R.string.weather),fontFamily=font,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(uiString(R.string.n_23_clear),fontFamily=font,fontSize=14.sp,fontWeight=FontWeight.Medium) }
    Column(horizontalAlignment=Alignment.End) { Text(uiString(R.string.today),fontFamily=font,fontSize=13.sp,letterSpacing=0.sp,color=MaterialTheme.colorScheme.primary);Text(uiString(R.string.design_review),fontFamily=font,fontSize=13.sp,fontWeight=FontWeight.Medium) }
   }
  }
 }
}

@Composable
internal fun UniversalFontMarketPreview(a: MainActivity) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp).testTag("market_universal_font_example"),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
   Text(uiString(R.string.universal_font),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
   Text(uiString(R.string.one_font_across_kabirui_screens_widgets_and_app_labels),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
   Text(kabirFontNames[a.universalFontIndex.coerceIn(0,kabirFontNames.lastIndex)],fontSize=13.sp,fontWeight=FontWeight.Medium,letterSpacing=0.sp,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=5.dp))
  }
  UniversalFontSampleCard(a.universalFontIndex,Modifier.fillMaxWidth())
 }
}

private enum class SettingsRootSection { HOME_SCREEN, APPS_SEARCH, WALLPAPER_STYLE, GESTURES, SYSTEM }

private data class RootSettingsEntry(
 val title: String,
 val subtitle: String,
 val keywords: String,
 val icon: SettingsNavIcon,
 val section: SettingsRootSection,
 val optionalFeatureId: String? = null,
 val advanced: Boolean = false,
 val onClick: () -> Unit
)

/** Every launcher setting stays listed in Settings — nothing Market-gated off the root list. */
internal fun rootSettingsEntryIsVisible(marketModuleId: String?, installedModules: Set<String>): Boolean = true

private object SettingsNavigationState {
 var lastPage: SettingsPage = SettingsPage.ROOT
 val scrollPositions = mutableMapOf<SettingsPage, Int>()

 fun load(context: android.content.Context) {
  try {
   val prefs = context.getSharedPreferences("kabir_launcher_settings_state", android.content.Context.MODE_PRIVATE)
   val name = prefs.getString("last_page", null)
   lastPage = if (name != null) SettingsPage.valueOf(name) else SettingsPage.ROOT
  } catch (_: Exception) {
   lastPage = SettingsPage.ROOT
  }
 }

 fun save(context: android.content.Context) {
  try {
   val prefs = context.getSharedPreferences("kabir_launcher_settings_state", android.content.Context.MODE_PRIVATE)
   prefs.edit().putString("last_page", lastPage.name).apply()
  } catch (_: Exception) {}
 }

 fun reset(context: android.content.Context) {
  lastPage = SettingsPage.ROOT
  scrollPositions.clear()
  try {
   context.getSharedPreferences("kabir_launcher_settings_state", android.content.Context.MODE_PRIVATE).edit().clear().commit()
  } catch (_: Exception) {}
 }
}

internal fun resetSettingsNavigationState(context: android.content.Context) {
 SettingsNavigationState.reset(context)
}

@Composable internal fun SettingsScreen(
 a:MainActivity,
 back:()->Unit,
 onSetup:()->Unit,
 onIntro:()->Unit,
 onChangelog:()->Unit,
 onClockSettings:()->Unit={},
 onIconSettings:()->Unit={},
 onWallpapers:()->Unit={},
 onWallpaperMarket:()->Unit={},
 initialPage:SettingsPage=SettingsPage.ROOT
) {
 remember { SettingsNavigationState.load(a) }
 val effectiveInitialPage = if (initialPage == SettingsPage.ROOT) SettingsNavigationState.lastPage else initialPage
 var page by rememberSaveable(initialPage){mutableStateOf(effectiveInitialPage)}
 LaunchedEffect(page){
  SettingsNavigationState.lastPage = page
  SettingsNavigationState.save(a)
  if(page==SettingsPage.IMPORT)page=SettingsPage.BACKUP
 }
 var nativeStyle by rememberSaveable {mutableStateOf<String?>(null)}
 var openedFromFeatures by rememberSaveable { mutableStateOf(false) }

 var confirmGoogleNewsDisable by rememberSaveable{mutableStateOf(false)}
 var googleNewsDisabling by remember{mutableStateOf(false)}
 var pendingRootFeatureDisable by rememberSaveable{mutableStateOf<String?>(null)}
 var rootFeatureDisabling by remember{mutableStateOf(false)}
 var settingsQuery by rememberSaveable{mutableStateOf("")}
 var fontDraft by rememberSaveable{mutableIntStateOf(a.universalFontIndex)}
 val scope = rememberCoroutineScope()
 LaunchedEffect(page) { if (page == SettingsPage.UNIVERSAL_FONT) fontDraft = a.universalFontIndex }
 fun goBack() {
  if (openedFromFeatures) {
   openedFromFeatures = false
   page = SettingsPage.FEATURES
   return
  }
  if (page == initialPage && initialPage != SettingsPage.ROOT) {
   back()
   return
  }
  page = when (page) {
   SettingsPage.SEARCH_TYPES, SettingsPage.RECENTS, SettingsPage.FILES -> SettingsPage.SEARCH
   SettingsPage.IMPORT -> SettingsPage.BACKUP
   SettingsPage.ROOT -> { back(); SettingsPage.ROOT }
   else -> SettingsPage.ROOT
  }
 }
 if(nativeStyle!=null){val id=nativeStyle!!;KabirFeatureProfileStudio(a,id,back={nativeStyle=null},onFineTune={nativeStyle=null;page=KabirUiFeatureModules.settingsPageFor(id)?:SettingsPage.ROOT});return}
 if(page==SettingsPage.MOTION){MotionStudioScreen(a,back={if(initialPage==SettingsPage.MOTION)back()else page=SettingsPage.ROOT});return}
 if(page==SettingsPage.ICONS){IconSettingsScreen(a,onBack={if(initialPage==SettingsPage.ICONS)back()else page=SettingsPage.ROOT},draftPreview=true);return}
 FocusedTheme(a){val colors=MaterialTheme.colorScheme;val accents=KabirDesign.monochromeAccents;FocusedPage(settingsPageTitle(page),"",onBack={goBack()},plainBack=true){
   val scrollState = remember(page) {
    ScrollState(SettingsNavigationState.scrollPositions[page] ?: 0)
   }
   LaunchedEffect(scrollState.value) {
    SettingsNavigationState.scrollPositions[page] = scrollState.value
   }
   // Language uses its own LazyColumn — nesting it in verticalScroll blocks taps.
   val bodyModifier = if(page==SettingsPage.TODAY || page==SettingsPage.LANGUAGE) Modifier.fillMaxSize()
    else Modifier.fillMaxSize().verticalScroll(scrollState).testTag("settings_page_scroll")
   Column(bodyModifier.padding(bottom=24.dp)){
   when(page){
    SettingsPage.ROOT->{
     val languageTitle = stringResource(R.string.settings_language)
     val languageSubtitle = stringResource(R.string.settings_language_subtitle)
     val languageKeywords = stringResource(R.string.settings_language_keywords)
     val sectionHomeScreen = stringResource(R.string.settings_section_home)
     val sectionAppsSearch = stringResource(R.string.settings_section_apps_search)
     val sectionWallpaperStyle = stringResource(R.string.settings_section_wallpaper_style)
     val sectionGestures = stringResource(R.string.settings_section_use)
     val sectionSystem = stringResource(R.string.settings_section_system)
     val clearSearchCd = stringResource(R.string.settings_clear_search_cd)
     val searchPlaceholder = stringResource(R.string.settings_search_placeholder)
     OutlinedTextField(
      value = settingsQuery,
      onValueChange = { settingsQuery = it },
      placeholder = { Text(searchPlaceholder) },
      singleLine = true,
      leadingIcon = { IconSearch(color = colors.onSurfaceVariant) },
      trailingIcon = {
       if (settingsQuery.isNotBlank()) {
        PineGlassIconButton(onClick = { settingsQuery = "" },modifier=Modifier.semantics{contentDescription=clearSearchCd}) { CloseGlyph(color = colors.onSurfaceVariant, size = 13.dp) }
       }
      },
      shape = KabirDesign.shape(KabirDesign.Radii.field),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("settings_search_input")
     )
     var showMoreSettings by rememberSaveable { mutableStateOf(false) }
     val entries = listOf(
      // Home
      RootSettingsEntry(stringResource(R.string.settings_home_layout), stringResource(R.string.settings_home_layout_sub), "home grid columns rows free placement lock accent wallpaper material you edit bar labels dock", SettingsNavIcon.HOME, SettingsRootSection.HOME_SCREEN) { page = SettingsPage.HOME },
      RootSettingsEntry(stringResource(R.string.settings_clock_weather), stringResource(R.string.settings_clock_weather_sub), "clock weather temperature city format", SettingsNavIcon.CLOCK, SettingsRootSection.HOME_SCREEN) { onClockSettings() },
      RootSettingsEntry(stringResource(R.string.settings_app_drawer), stringResource(R.string.settings_app_drawer_sub), "drawer grid list hidden apps biometric most used", SettingsNavIcon.DRAWER, SettingsRootSection.APPS_SEARCH) { page = SettingsPage.APP_DRAWER },
      RootSettingsEntry(stringResource(R.string.settings_quick_search), stringResource(R.string.settings_quick_search_sub), "search contacts web google play store frosted recent files", SettingsNavIcon.SEARCH, SettingsRootSection.APPS_SEARCH) { page = SettingsPage.SEARCH },
      RootSettingsEntry(stringResource(R.string.settings_google_news), stringResource(R.string.settings_google_news_sub), "google news today headlines topics swipe optional feature", SettingsNavIcon.NEWS, SettingsRootSection.APPS_SEARCH, optionalFeatureId = "today_page", advanced = true) { page = SettingsPage.TODAY },
      RootSettingsEntry(stringResource(R.string.settings_wallpapers), stringResource(R.string.settings_wallpapers_sub), "wallpaper gallery scene photo personal favorites market downloads", SettingsNavIcon.WALLPAPER, SettingsRootSection.WALLPAPER_STYLE) { onWallpapers() },
      RootSettingsEntry(stringResource(R.string.settings_icons), stringResource(R.string.settings_icons_sub), "icons shape scale labels badges pack round squircle continuous", SettingsNavIcon.ICONS, SettingsRootSection.WALLPAPER_STYLE) { page = SettingsPage.ICONS },
      RootSettingsEntry(stringResource(R.string.settings_font), stringResource(R.string.settings_universal_font_sub), "font typeface text labels widgets universal optional feature", SettingsNavIcon.FONT, SettingsRootSection.WALLPAPER_STYLE, optionalFeatureId = "universal_font", advanced = true) { page = SettingsPage.UNIVERSAL_FONT },
      RootSettingsEntry(stringResource(R.string.settings_saved_looks), stringResource(R.string.settings_saved_looks_sub), "saved looks styles presets profiles layout drawer icon search gesture", SettingsNavIcon.PRESETS, SettingsRootSection.WALLPAPER_STYLE, advanced = true) { page = SettingsPage.STYLES },
      RootSettingsEntry(stringResource(R.string.settings_animations), stringResource(R.string.settings_animations_sub), "motion animations transitions reduced", SettingsNavIcon.MOTION, SettingsRootSection.WALLPAPER_STYLE, advanced = true) { page = SettingsPage.MOTION },
      RootSettingsEntry(stringResource(R.string.settings_gestures), stringResource(R.string.settings_gestures_sub), "gestures double tap swipe down up", SettingsNavIcon.GESTURES, SettingsRootSection.GESTURES) { page = SettingsPage.GESTURES },
      // System
      RootSettingsEntry(languageTitle, languageSubtitle, languageKeywords, SettingsNavIcon.LANGUAGE, SettingsRootSection.SYSTEM, advanced = true) { page = SettingsPage.LANGUAGE },
      RootSettingsEntry(stringResource(R.string.settings_accessibility), stringResource(R.string.settings_accessibility_sub), "accessibility scale high contrast larger buttons", SettingsNavIcon.ACCESSIBILITY, SettingsRootSection.SYSTEM, advanced = true) { page = SettingsPage.ACCESSIBILITY },
      RootSettingsEntry(stringResource(R.string.settings_launcher), stringResource(R.string.settings_launcher_sub), "launcher default home setup introduction replay", SettingsNavIcon.LAUNCHER, SettingsRootSection.SYSTEM) { page = SettingsPage.LAUNCHER },
      RootSettingsEntry(stringResource(R.string.settings_performance), stringResource(R.string.settings_performance_sub), "power battery motion refresh rate performance root boost", SettingsNavIcon.PERFORMANCE, SettingsRootSection.SYSTEM) { page = SettingsPage.POWER_LEVEL },
      RootSettingsEntry(stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_sub), "export import restore zip backup transfer", SettingsNavIcon.BACKUP, SettingsRootSection.SYSTEM, advanced = true) { page = SettingsPage.BACKUP },
      RootSettingsEntry(stringResource(R.string.settings_whats_new), stringResource(R.string.settings_whats_new_sub), "changelog release notes version whats new", SettingsNavIcon.WHATS_NEW, SettingsRootSection.SYSTEM, advanced = true) { onChangelog() },
      RootSettingsEntry(stringResource(R.string.kofi_support_title), stringResource(R.string.kofi_support_sub), "support ko-fi donate tip kabirinvents", SettingsNavIcon.ABOUT, SettingsRootSection.SYSTEM) { a.openKofi() },
      RootSettingsEntry(stringResource(R.string.settings_about), stringResource(R.string.settings_about_sub), "about support ko-fi instagram website", SettingsNavIcon.ABOUT, SettingsRootSection.SYSTEM) { page = SettingsPage.ABOUT },
     )
     val q = settingsQuery.trim()
     val filtered = if (q.isBlank()) entries.filter { !it.advanced || showMoreSettings } else entries.filter {
      it.title.contains(q, true) || it.subtitle.contains(q, true) || it.keywords.contains(q, true)
     }
     if(filtered.isEmpty()) {
      Text(stringResource(R.string.settings_no_results),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(top=20.dp))
      Text(stringResource(R.string.settings_no_results_hint),style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))
      TextButton(onClick={settingsQuery=""}){Text(stringResource(R.string.settings_clear_search))}
     }
     @Composable fun ResultRow(entry: RootSettingsEntry) {
       val optionalFeatureId = entry.optionalFeatureId
       if (optionalFeatureId == null) {
        SettingsHubRow(a, entry.title, entry.subtitle, entry.icon, entry.onClick)
       } else {
        OptionalFeatureSettingRow(
         title = entry.title,
         description = entry.subtitle,
         icon = entry.icon,
         value = a.isKabirUiModuleInstalled(optionalFeatureId),
         grouped = true,
         modifier = Modifier.testTag("settings_optional_feature_row_$optionalFeatureId"),
         switchModifier = Modifier.testTag("settings_optional_feature_toggle_$optionalFeatureId"),
         enabled = !rootFeatureDisabling,
         onOpen = entry.onClick
        ) { checked ->
         if (checked) {
          runCatching { a.installKabirUiModule(optionalFeatureId) }.onFailure {
           a.message(a.getString(R.string.settings_feature_change_error, entry.title))
          }
         } else {
          pendingRootFeatureDisable = optionalFeatureId
         }
        }
       }
     }
     if (q.isBlank()) {
      filtered.groupBy { it.section }.forEach { (section, items) ->
       val label = when (section) {
        SettingsRootSection.HOME_SCREEN -> sectionHomeScreen
        SettingsRootSection.APPS_SEARCH -> sectionAppsSearch
        SettingsRootSection.WALLPAPER_STYLE -> sectionWallpaperStyle
        SettingsRootSection.GESTURES -> sectionGestures
        SettingsRootSection.SYSTEM -> sectionSystem
       }
       SettingsTaskGroup(label) {
        items.forEachIndexed { index, entry ->
         if (index > 0) SettingsRowDivider()
         ResultRow(entry)
        }
       }
      }
     } else if (filtered.isNotEmpty()) {
      SettingsTaskGroup("") {
       filtered.forEachIndexed { index, entry ->
        if (index > 0) SettingsRowDivider()
        ResultRow(entry)
       }
      }
     }
     if (q.isBlank()) {
      PineGlassSecondaryButton(
       onClick = { showMoreSettings = !showMoreSettings },
       modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).heightIn(min = 48.dp)
      ) {
       Text(if (showMoreSettings) "Show fewer settings" else "More settings")
      }
     }
      val pendingId = pendingRootFeatureDisable
      val pendingEntry = pendingId?.let(KabirUiFeatureCatalog::definitionFor)
      if (pendingId != null && pendingEntry != null) {
       val title = uiText(pendingEntry.title)
       val impact = when (pendingId) {
        "today_page" -> stringResource(R.string.settings_feature_reset_news)
        "universal_font" -> stringResource(R.string.settings_feature_keep_font)
        else -> KabirUiFeatureModules.dataSummary(pendingId)
       }
       AlertDialog(
        onDismissRequest = { if (!rootFeatureDisabling) pendingRootFeatureDisable = null },
        title = { Text(stringResource(R.string.settings_feature_turn_off, title)) },
        text = { Text(impact) },
        confirmButton = {
         PineGlassButton(
          enabled = !rootFeatureDisabling,
          onClick = {
           pendingRootFeatureDisable = null
           rootFeatureDisabling = true
           scope.launch {
            try {
             a.uninstallKabirUiModule(pendingId)
            } catch (cancelled: CancellationException) {
             throw cancelled
            } catch (_: Exception) {
             a.message(a.getString(R.string.settings_feature_change_error, title))
            } finally {
             rootFeatureDisabling = false
            }
           }
          },
          modifier = Modifier.testTag("settings_optional_feature_disable_$pendingId")
         ) { Text(stringResource(R.string.turn_off)) }
        },
        dismissButton = {
         PineGlassSecondaryButton(
          enabled = !rootFeatureDisabling,
          onClick = { pendingRootFeatureDisable = null }
         ) { Text(stringResource(R.string.keep_enabled)) }
        }
       )
      }
    }
    SettingsPage.STYLES->{
     Text(stringResource(R.string.settings_presets_intro), fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
     listOf(
      Triple("layout_studio", R.string.settings_preset_home, SettingsNavIcon.LAYOUT),
      Triple("drawer_studio", R.string.settings_preset_drawer, SettingsNavIcon.DRAWER),
      Triple("icon_studio", R.string.settings_preset_icons, SettingsNavIcon.ICONS),
      Triple("search_studio", R.string.settings_preset_search, SettingsNavIcon.SEARCH),
      Triple("gesture_studio", R.string.settings_preset_gestures, SettingsNavIcon.GESTURES),
      Triple("accessibility_kit", R.string.settings_preset_accessibility, SettingsNavIcon.ACCESSIBILITY)
     ).forEach { (id, titleRes, icon) ->
      val sub = when (id) {
       "layout_studio" -> stringResource(R.string.settings_preset_home_sub)
       "drawer_studio" -> stringResource(R.string.settings_preset_drawer_sub)
       "icon_studio" -> stringResource(R.string.settings_preset_icons_sub)
       "search_studio" -> stringResource(R.string.settings_preset_search_sub)
       "gesture_studio" -> stringResource(R.string.settings_preset_gestures_sub)
       else -> stringResource(R.string.settings_preset_accessibility_sub)
      }
      NavigationCard(stringResource(titleRes), sub, icon = icon) { nativeStyle = id }
     }
     NavigationCard(stringResource(R.string.settings_preset_motion), stringResource(R.string.settings_preset_motion_sub), icon = SettingsNavIcon.MOTION) { page = SettingsPage.MOTION }
    }
    SettingsPage.HOME->{
                    NavigationCard(stringResource(R.string.settings_preset_home), stringResource(R.string.settings_preset_home_sub), icon = SettingsNavIcon.LAYOUT) { nativeStyle = "layout_studio" }
                    SettingToggle(uiString(R.string.wallpaper_colors), "Match colors to your wallpaper", a.dynamicTheme) { a.dynamicTheme = it; a.save() }
                    Text(uiString(R.string.accent_color), style = MaterialTheme.typography.bodyLarge)
                    Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        accents.forEachIndexed { i, c ->
                            Box(Modifier.size(44.dp).clip(CircleShape).background(c)
                                .border(if (a.palette == i) 3.dp else 0.dp, colors.onSurface, CircleShape)
                                .semantics { contentDescription = "${uiText("Accent color")} ${i + 1}" }
                                .clickable { a.palette = i; a.dynamicTheme = false; a.save() }, contentAlignment = Alignment.Center) {
                                if (a.palette == i) CheckmarkIcon(color = if (i == accents.lastIndex) Color.White else Color.Black, size = 18.dp)
                            }
                        }
                    }
                    SettingToggle(uiString(R.string.free_placement), "Place items anywhere without snapping to the grid.", a.freePlacementEnabled) { a.updateFreePlacement(it) }
                    if(a.freePlacementEnabled) {
                        Text(uiString(R.string.turn_off_free_placement_to_adjust_grid_columns_and_rows),fontSize=13.sp,lineHeight=18.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=2.dp,bottom=12.dp))
                    } else {
                        Text(uiString(R.string.columns), style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (4..6).forEach { c -> FilterChip(selected = a.columns == c, onClick = { a.grid(c, a.rows) }, label = { Text(c.toString()) }) }
                        }
                        Text(uiString(R.string.rows), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (4..7).forEach { r -> FilterChip(selected = a.rows == r, onClick = { a.grid(a.columns, r) }, label = { Text(r.toString()) }) }
                        }
                    }
                    SettingToggle(
                        stringResource(R.string.settings_show_home_dock),
                        stringResource(R.string.settings_show_home_dock_sub),
                        a.showHomeDock
                    ) { a.setHomeDockVisibility(it) }
                    SettingToggle(
                        stringResource(R.string.settings_dock_outline),
                        stringResource(R.string.settings_dock_outline_sub),
                        a.dockOutlineEnabled,
                    ) { a.setDockOutlineEnabled(it) }
                    SettingToggle(uiString(R.string.lock_layout), "Prevent accidental changes on your home screen", a.locked) { a.locked = it; a.save() }
                    SettingToggle(
                     stringResource(R.string.settings_edit_tray_labels),
                     stringResource(R.string.settings_edit_tray_labels_sub),
                     a.editTrayLabels
                    ) { a.editTrayLabels = it; a.save() }
                    SettingsLayoutPreview(a, drawer = false)
    }
    SettingsPage.IMPORT->{ }
    SettingsPage.FEATURES -> LauncherFeaturesSettings(a) { destination ->
     openedFromFeatures = true
     page = destination
    }
    SettingsPage.BACKUP->{
     Text(uiString(R.string.backup_launcher_data),fontSize=14.sp,lineHeight=21.sp,color=colors.onSurfaceVariant)
     Spacer(Modifier.height(16.dp))
     PremiumButton(uiString(R.string.create_backup),{a.chooseBackupDestination()},enabled=!a.backupBusy)
     Spacer(Modifier.height(10.dp))
     PremiumButton(uiString(R.string.restore_from_backup),{a.chooseBackupToRestore()},enabled=!a.backupBusy,secondary=true)
     if(a.backupBusy){
      Spacer(Modifier.height(16.dp))
      KabirLoadingOverlay(
       a=a,
       status=a.backupStatus?:uiString(R.string.working),
       modifier=Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp))
      )
     }else a.backupStatus?.let{Text(uiText(it),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=12.dp).semantics{liveRegion=LiveRegionMode.Polite})}
     Text(uiString(R.string.android_widgets_usage_access_and_hidden_app_lock_arent_inclu),fontSize=13.sp,lineHeight=18.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=16.dp))
     a.backupReview?.let{review->
      AlertDialog(
       onDismissRequest=a::dismissBackupReview,title={Text(uiString(R.string.restore_backup))},
       text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(stringResource(R.string.backup_replaces_current))
        Surface(shape=RoundedCornerShape(16.dp),color=colors.secondaryContainer){
         Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
          Text(stringResource(R.string.backup_in_file),fontWeight=FontWeight.SemiBold)
          Text(review.modes.joinToString { it.name },style=MaterialTheme.typography.titleSmall)
          Text(stringResource(R.string.backup_contents,review.schedules.size,review.modes.count{it.wallpaperAsset!=null},
           review.modes.sumOf{it.icons.size},review.sharedSettings.size),style=MaterialTheme.typography.bodySmall)
         }
        }
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
         Text(stringResource(R.string.backup_on_device),fontWeight=FontWeight.SemiBold)
         Text(stringResource(R.string.backup_manual_items,review.widgetPlacementsSkipped),style=MaterialTheme.typography.bodySmall)
        }
       }},
       confirmButton={PineGlassButton(onClick=a::restoreReviewedBackup){Text(uiString(R.string.restore_from_backup))}},
       dismissButton={PineGlassSecondaryButton(onClick=a::dismissBackupReview){Text(uiString(R.string.cancel))}}
      )
     }
    }
    SettingsPage.TODAY->{
     Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
      FocusToggle(
       title=uiString(R.string.settings_google_news),
       value=a.isKabirUiModuleInstalled("today_page"),
       description=uiString(R.string.settings_google_news_sub),
       modifier=Modifier.testTag("settings_feature_toggle_today_page"),
       enabled=!googleNewsDisabling
      ) { enabled ->
       if (enabled) {
        runCatching { a.installKabirUiModule("today_page") }.onFailure {
         a.message(a.getString(R.string.settings_feature_change_error, uiString(R.string.settings_google_news)))
        }
       } else {
        confirmGoogleNewsDisable = true
       }
      }
      Box(Modifier.weight(1f)) {
       GoogleNewsSetupContent(
        topic=a.todayNewsTopic,
        interestTopics=a.todayNewsInterests,
        onTopic={a.saveGoogleNewsTopic(it)},
        onInterestTopicsChange={a.saveGoogleNewsInterests(it)},
        enabled=a.isKabirUiModuleInstalled("today_page")
       )
      }
     }
     if(confirmGoogleNewsDisable)AlertDialog(
      onDismissRequest={if(!googleNewsDisabling)confirmGoogleNewsDisable=false},
      title={Text(stringResource(R.string.settings_feature_turn_off,uiString(R.string.settings_google_news)))},
      text={Text(stringResource(R.string.settings_feature_reset_news))},
      confirmButton={PineGlassButton(enabled=!googleNewsDisabling,onClick={
       confirmGoogleNewsDisable=false
       googleNewsDisabling=true
       scope.launch {
        try { a.uninstallKabirUiModule("today_page") }
        catch (cancelled:CancellationException) { throw cancelled }
        catch (_:Exception) { a.message(a.getString(R.string.settings_feature_change_error,uiString(R.string.settings_google_news))) }
        finally { googleNewsDisabling=false }
       }
      }){Text(stringResource(R.string.turn_off))}},
      dismissButton={PineGlassSecondaryButton(enabled=!googleNewsDisabling,onClick={confirmGoogleNewsDisable=false}){Text(stringResource(R.string.keep_enabled))}}
     )
    }
    SettingsPage.APP_DRAWER->{
     SettingsLayoutPreview(a, drawer = true)
     DrawerSettingsContent(a)
    }
    SettingsPage.UNIVERSAL_FONT->{
     Text(uiString(R.string.applies_to_kabirui_screens_built_in_widgets_and_app_labels),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(bottom=12.dp))
     kabirFontNames.forEachIndexed{index,name->SelectionCard(name,fontDraft==index,{fontDraft=index})}
     Text(kabirFontNames[fontDraft.coerceIn(0,kabirFontNames.lastIndex)],fontSize=13.sp,fontWeight=FontWeight.Medium,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=8.dp,bottom=8.dp))
     UniversalFontSampleCard(fontDraft,Modifier.fillMaxWidth())
     PremiumButton(uiString(R.string.apply),{a.setUniversalFont(fontDraft)},enabled=fontDraft!=a.universalFontIndex,modifier=Modifier.fillMaxWidth().padding(top=12.dp).testTag("settings_font_apply"))
    }
    SettingsPage.SEARCH->{
                    SettingToggle(uiString(R.string.app_suggestions), "Show suggested apps based on recent usage", a.smartSuggestions) { a.smartSuggestions = it; a.save() }
                    PremiumButton(if(a.hasUsageAccess())"Manage usage access"else"Enable usage access",{a.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))},secondary=true)
                    Spacer(Modifier.height(16.dp))

     SettingsSectionHeading(uiString(R.string.search_background))
     Text(uiString(R.string.choose_how_the_background_looks_when_search_is_open),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=4.dp,bottom=10.dp))
     SearchAppearancePreviews(a.searchFrosted){a.searchFrosted=it;a.save()}
     SettingToggle(uiString(R.string.liquid_glass_controls), uiString(R.string.liquid_glass_controls_summary), a.liquidGlassControls) {
      a.liquidGlassControls=it; a.save()
     }
     Spacer(Modifier.height(16.dp))

     SettingsTaskGroup("") {
      SettingsHubRow(a, uiString(R.string.result_types), "Choose what shows up in search", SettingsNavIcon.SEARCH) { page=SettingsPage.SEARCH_TYPES }
      SettingsRowDivider()
      SettingsHubRow(a, uiString(R.string.recent_apps), "Number of recent apps and display style", SettingsNavIcon.DRAWER) { page=SettingsPage.RECENTS }
      SettingsRowDivider()
      SettingsHubRow(a, uiString(R.string.files), "Folders included in file search", SettingsNavIcon.FOLDER) { page=SettingsPage.FILES }
     }
    }
    SettingsPage.SEARCH_TYPES->{
                    SettingToggle(uiString(R.string.apps), "Search installed and KabirUI apps", a.searchAppsEnabled) { a.searchAppsEnabled=it;a.save() }
                    SettingToggle(uiString(R.string.web_search), uiString(R.string.web_search_result_description), a.searchWebEnabled) { a.searchWebEnabled=it;a.save() }
                    if (a.searchWebEnabled) {
                        SettingsChoice(uiString(R.string.web_search_engine), LauncherSearchEngine.entries.map { it.id to it.label }, a.webSearchEngine.id) {
                            a.webSearchEngine = LauncherSearchEngine.fromId(it)
                            a.save()
                        }
                    }
                    SettingToggle(uiString(R.string.contacts), "Find contacts to call or message", a.searchContactsEnabled) { a.searchContactsEnabled=it;a.save() }
                    if (a.searchContactsEnabled) {
                        val hasPermission = remember(a.accessVersion) {
                            androidx.core.content.ContextCompat.checkSelfPermission(a, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        }
                        if (!hasPermission) PremiumButton(uiString(R.string.contact_access_action), {
                            a.requestContactsPermission.launch(android.Manifest.permission.READ_CONTACTS)
                        })
                    }
                    SettingToggle(uiString(R.string.device_settings), "Search Wi-Fi, Bluetooth, display, and system settings", a.searchSettingsEnabled) { a.searchSettingsEnabled=it;a.save() }
                    SettingToggle(uiString(R.string.files), "Search selected local folders", a.searchFilesEnabled) { a.searchFilesEnabled=it;a.save() }
                    SettingToggle(uiString(R.string.play_store), "Show a shortcut to search Google Play", a.searchPlayStoreEnabled) { a.searchPlayStoreEnabled=it;a.save() }
                    SettingsChoice("Web action placement",listOf("apps_first" to "After app results","web_first" to "Before other results"),if(a.webFirst)"web_first" else "apps_first") { a.webFirst=it=="web_first";a.save() }
                    Text(uiString(R.string.tip_type_wifi_call_alex_or_web_ramen_for_quick_actions),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))

    }
    SettingsPage.RECENTS->{
                    Text(uiString(R.string.apps_to_show), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { count ->
                            FilterChip(selected = a.recentAppCount == count, onClick = { a.recentAppCount = count; a.save() },
                                label = { Text(count.toString()) }, modifier = Modifier.weight(1f).testTag("recent_count_$count"))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilterChip(selected = !a.recentAppsAsIcons, onClick = { a.recentAppsAsIcons = false; a.save() },
                            label = { Text(uiString(R.string.app_names_and_icons)) }, modifier = Modifier.testTag("recent_style_full"))
                        FilterChip(selected = a.recentAppsAsIcons, onClick = { a.recentAppsAsIcons = true; a.save() },
                            label = { Text(uiString(R.string.icons)) }, modifier = Modifier.testTag("recent_style_icons"))
                    }

    }
    SettingsPage.FILES->{FileSearchSettings(a)}
    SettingsPage.GESTURES->{
                    SettingsChoice("Double tap empty space",listOf("search" to "Quick search","drawer" to "App drawer","settings" to "Settings","edit" to "Edit home","none" to "Off"),a.doubleTapAction){a.doubleTapAction=it;a.save()}
                    SettingsChoice("Swipe down on home",listOf("search" to "Quick search","drawer" to "App drawer"),a.swipeDownAction){a.swipeDownAction=it;a.save()}
                    SettingsChoice("Swipe up on home",listOf("drawer" to "App drawer","search" to "Quick search","none" to "Off"),a.swipeUpAction){a.swipeUpAction=it;a.save()}
                    Text(uiString(R.string.long_press_an_empty_area_on_the_home_screen_to_edit_it),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))

    }
    SettingsPage.ACCESSIBILITY->{
                    Text("${stringResource(R.string.launcher_text_size)} · ${java.text.NumberFormat.getPercentInstance(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).format(a.accessibilityTextScale.toDouble())}",style=MaterialTheme.typography.bodyLarge)
                    LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.launcher_text_size)},value=a.accessibilityTextScale,onValueChange={a.accessibilityTextScale=it},onValueChangeFinished={a.save()},valueRange=.85f..1.35f,steps=9)
                    SettingToggle(uiString(R.string.larger_touch_targets), "Increase button and row height", a.largeTouchTargets) { a.largeTouchTargets=it;a.save() }
                    SettingToggle(uiString(R.string.higher_contrast), "Stronger borders and text contrast", a.highContrast) { a.highContrast=it;a.save() }

    }
    SettingsPage.POWER_LEVEL->{PerformanceControl(a)}
    SettingsPage.LANGUAGE->{LanguageSettingsPage(a)}
    SettingsPage.LAUNCHER->{
     PremiumButton(uiString(R.string.set_default_launcher),{a.open(Intent(Settings.ACTION_HOME_SETTINGS))})
     Spacer(Modifier.height(12.dp))
     SettingsTaskGroup("") {
      SettingsHubRow(a, uiString(R.string.run_home_setup), "Choose apps and arrange your home screen", SettingsNavIcon.HOME, onSetup)
      SettingsRowDivider()
      SettingsHubRow(a, uiString(R.string.replay_intro), "View the welcome walkthrough again", SettingsNavIcon.LAUNCHER, onIntro)
     }
     Text(kabirBrandStyledText("KabirUI ${KabirUIChangelog.displayVersion(a.launcherVersionName)}"),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SettingsPage.ABOUT->{
     Column(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalAlignment=Alignment.Start,verticalArrangement=Arrangement.spacedBy(8.dp)) {
      Image(painter=androidx.compose.ui.res.painterResource(R.drawable.kabirui_primary_lockup),contentDescription="KabirUI",contentScale=androidx.compose.ui.layout.ContentScale.Fit,modifier=Modifier.height(44.dp).widthIn(min=120.dp))
      Text(kabirBrandStyledText("KabirUI ${KabirUIChangelog.displayVersion(a.launcherVersionName)}"),fontSize=13.sp,color=colors.onSurfaceVariant)
     }
     SupportPromoBanner(onClick={a.openKofi()})
     Spacer(Modifier.height(16.dp))
     LauncherFeedbackSection(a.launcherVersionName)
     Spacer(Modifier.height(14.dp))
     CrashReportSection(a)
     Text(uiString(R.string.links),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(top=18.dp,bottom=4.dp))
     Text(uiString(R.string.updates_and_more_from_kabir_invents),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(bottom=8.dp))
     NavigationCard(uiString(R.string.website),"kabirinvents.com"){a.open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://kabirinvents.com")))}
     NavigationCard("GitHub — KabirUI","github.com/kabir-invents/KabirUI"){a.open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/kabir-invents/KabirUI")))}
     NavigationCard("GitHub — KabirInvents","github.com/kabir-invents"){a.open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/kabir-invents")))}
     NavigationCard(uiString(R.string.instagram),"@kabir_invents"){a.open(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.instagram.com/kabir_invents/")))}
     Text(uiString(R.string.ko_fi_tips_are_optional_and_dont_unlock_extra_features),fontSize=13.sp,color=colors.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))
    }
    else->Unit
   }
  }
 }}
}
@Composable private fun CrashReportSection(a:MainActivity) {
 val colors=MaterialTheme.colorScheme
 var report by remember { mutableStateOf(CrashReporter.readLatest(a)) }
 var showDialog by remember { mutableStateOf(false) }
 val clipboard=androidx.compose.ui.platform.LocalClipboardManager.current
 Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),color=colors.surfaceVariant.copy(alpha=.42f),border=BorderStroke(1.dp,colors.outline.copy(alpha=.16f))) {
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
   Text("Crash reporter",style=MaterialTheme.typography.titleSmall)
   Text(
    if (report != null) "A local crash report is saved on this device." else "No crashes recorded. Any unexpected crash is saved here automatically.",
    fontSize=13.sp,
    color=colors.onSurfaceVariant
   )
   if (report != null) {
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
     PineGlassSecondaryButton(onClick={showDialog=true},modifier=Modifier.weight(1f).heightIn(min=44.dp)) { Text("View") }
     PineGlassSecondaryButton(onClick={
      clipboard.setText(androidx.compose.ui.text.AnnotatedString(report!!))
      a.message("Crash report copied")
     },modifier=Modifier.weight(1f).heightIn(min=44.dp)) { Text("Copy") }
     PineGlassSecondaryButton(onClick={
      val send=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT,"KabirUI Crash Report").putExtra(Intent.EXTRA_TEXT,report)
      a.open(Intent.createChooser(send,"Share crash report"))
     },modifier=Modifier.weight(1f).heightIn(min=44.dp)) { Text("Share") }
    }
    TextButton(onClick={CrashReporter.clear(a);report=null}) { Text("Clear report") }
   }
  }
 }
 if (showDialog && report != null) {
  AlertDialog(
   onDismissRequest={showDialog=false},
   title={Text("Latest crash report")},
   text={
    Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())) {
     Text(report!!,fontSize=11.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace)
    }
   },
   confirmButton={PineGlassButton(onClick={showDialog=false}){Text(uiString(R.string.done))}}
  )
 }
}
@Composable private fun SupportPromoBanner(onClick:()->Unit) {
 Surface(Modifier.fillMaxWidth().padding(vertical=10.dp).clickable(onClick=onClick).testTag("about_kofi_button"),shape=RoundedCornerShape(22.dp),color=Color(0xFF141414),border=BorderStroke(1.dp,Color.White.copy(alpha=.22f))) {
  Row(Modifier.padding(horizontal=18.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
   Surface(shape=RoundedCornerShape(14.dp),color=Color.White.copy(alpha=.12f),modifier=Modifier.size(44.dp)) { Box(contentAlignment=Alignment.Center){HeartGlyph(color=Color.White,size=20.dp)} }
   Column(Modifier.weight(1f)) { Text(stringResource(R.string.kofi_support_title),style=MaterialTheme.typography.titleSmall,color=Color.White);Text(stringResource(R.string.kofi_support_sub),fontSize=13.sp,color=Color.White.copy(alpha=.68f)) }
   Text(stringResource(R.string.settings_about_open),fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
  }
 }
}
@Composable internal fun FileSearchSettings(a:MainActivity){
 Text(uiString(R.string.only_folders_you_add_here_are_searched),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
 Spacer(Modifier.height(16.dp))
 PremiumButton(uiString(R.string.add_folder),{a.chooseFileFolder.launch(null)})
 a.fileRoots.toList().forEachIndexed{index,root->NavigationCard("${uiText("Folder")} ${index+1}",android.net.Uri.parse(root).lastPathSegment.orEmpty()) {a.removeFileFolder(root)}}
 Text(if(FileSearchIndex.loading)uiString(R.string.indexing)else uiFormat(R.string.files_indexed_count,"count" to FileSearchIndex.entries.size),fontSize=13.sp,modifier=Modifier.padding(vertical=16.dp))
 if(FileSearchIndex.limited)Text(uiString(R.string.up_to_10_000_files_indexed_per_folder),fontSize=13.sp)
 if(FileSearchIndex.failedRoots>0)Text(uiString(R.string.couldnt_read_a_folder_remove_and_add_it_again),fontSize=13.sp)
 PremiumButton(uiString(R.string.rescan_folders),{a.fileIndexVersion++},enabled=!FileSearchIndex.loading && a.fileRoots.isNotEmpty(),secondary=true)
}
