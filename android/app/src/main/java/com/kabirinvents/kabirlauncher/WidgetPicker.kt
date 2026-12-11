package com.kabirinvents.kabirlauncher

import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*
import kotlin.math.ceil
import kotlin.math.floor
import java.util.Date

private data class StudioWidget(val info:AppWidgetProviderInfo,val title:String)
private data class StudioApp(val key:String,val name:String,val icon:ImageBitmap?,val widgets:List<StudioWidget>)

internal object GoogleSearchWidget {
 fun matches(packageName: String, className: String, label: String): Boolean {
  if (packageName != "com.google.android.googlequicksearchbox") return false
  val receiver = className.substringAfterLast('.').substringAfterLast('$')
  return receiver.equals("SearchWidgetProvider", true) ||
   receiver.equals("SearchBarWidgetProvider", true) ||
   label.trim().equals("Search", true) || label.trim().equals("Google Search", true)
 }

 // A new home may already have two app rows spaced around its Google widget.
 fun setupSlot(widgetId:Int,height:Int,items:List<HomeItem>,columns:Int,rows:Int):HomeItem? {
  if(columns<1 || height !in 1..rows || items.any{it.page==0 && it.kind=="search_bar"})return null
  val fullAppRows=items.filter{it.page==0 && it.kind=="app" && it.w==1 && it.h==1}
   .groupBy{it.y}.filterValues{row->row.map{it.x}.toSet().size==columns}.keys
  val between=(1 until rows-height).firstNotNullOfOrNull{y->
   if(y-1 !in fullAppRows || y+height !in fullAppRows) null
   else HomeItem("widget$widgetId","widget",y=y,w=columns,h=height,widgetId=widgetId)
    .takeIf{WorkspaceGrid.fits(it,items,columns,rows)}
  }
  return between?:bottomSlot(widgetId,height,items,columns,rows)
 }

 // Fallback when no full app rows flank a free slot. Never move existing items.
 fun bottomSlot(widgetId:Int,height:Int,items:List<HomeItem>,columns:Int,rows:Int):HomeItem? {
  if(columns<1 || height !in 1..rows || items.any{it.page==0 && it.kind=="search_bar"})return null
  return (rows-height downTo 0).firstNotNullOfOrNull{y->
   val widget=HomeItem("widget$widgetId","widget",x=0,y=y,w=columns,h=height,page=0,widgetId=widgetId)
   widget.takeIf{WorkspaceGrid.fits(it,items,columns,rows)}
  }
 }
}

internal object WidgetPickerFavorites {
 fun builtInKey(kind:String)="builtin:$kind"
 fun appWidgetKey(provider:String)="app:$provider"
 fun toggle(current:Set<String>,key:String):Set<String> = if(key in current)current-key else current+key
}

internal const val WIDGET_STORE_DEFAULT_SPAN = 2

internal fun preferredWidgetStoreSpan(minimum: Int, suggestedMaximum: Int, grid: Int, resizable: Boolean): Int {
 val minSpan = minimum.coerceIn(1, grid)
 if (!resizable) return minSpan
 return WIDGET_STORE_DEFAULT_SPAN.coerceIn(minSpan, suggestedMaximum.coerceIn(minSpan, grid))
}

internal fun appWidgetGridSize(
 a:MainActivity,
 info:AppWidgetProviderInfo,
 columns:Int=a.columns,
 rows:Int=a.rows,
 preferStoreDefault:Boolean=false
):Pair<Int,Int>{
 val metrics=a.resources.displayMetrics
 val density=metrics.density
 val cellW=((metrics.widthPixels/density-32)/columns).coerceAtLeast(36f)
 val cellH=((metrics.heightPixels/density-200)/rows).coerceAtLeast(36f)
 val width=ceil((info.minWidth/density+8)/cellW).toInt().coerceIn(1,columns)
 val height=ceil((info.minHeight/density+8)/cellH).toInt().coerceIn(1,rows)
 if (!preferStoreDefault) return width to height
 val canResizeX = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
 val canResizeY = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
 val maxWidth = if (android.os.Build.VERSION.SDK_INT >= 31 && info.maxResizeWidth > 0)
  floor((info.maxResizeWidth/density+8)/cellW).toInt() else columns
 val maxHeight = if (android.os.Build.VERSION.SDK_INT >= 31 && info.maxResizeHeight > 0)
  floor((info.maxResizeHeight/density+8)/cellH).toInt() else rows
 return preferredWidgetStoreSpan(width, maxWidth, columns, canResizeX) to
  preferredWidgetStoreSpan(height, maxHeight, rows, canResizeY)
}

@Composable
private fun AppWidgetGalleryAdd(title:String,sizeLabel:String,onAdd:()->Unit){
 PineGlassSecondaryButton(
  onClick=onAdd,
  modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
   .semantics{contentDescription=uiFormat(R.string.add_title_widget,"title" to title)}
 ){
  Text(uiString(R.string.widget_picker_add),modifier=Modifier.weight(1f),maxLines=1)
  Text(sizeLabel,style=MaterialTheme.typography.labelSmall,maxLines=1)
 }
}

@Composable internal fun WidgetsScreen(a:MainActivity,currentPage:Int,importWidgetId:String?=null,onBack:()->Unit){
 var tab by remember(importWidgetId){mutableIntStateOf(if(importWidgetId==null)0 else 1)}
 var query by remember{mutableStateOf("")}
 var loading by remember{mutableStateOf(true)}
 var failed by remember{mutableStateOf(false)}
 var apps by remember{mutableStateOf<List<StudioApp>>(emptyList())}
 var refresh by remember{mutableIntStateOf(0)}
 var favoritesOnly by remember{mutableStateOf(false)}
 var openStorePreview by remember(query, tab, favoritesOnly){mutableStateOf<String?>(null)}
 val retiredBatteryKey = WidgetPickerFavorites.builtInKey("battery_thin")
 val favoritePrefs=remember{a.getSharedPreferences("widget_studio",android.content.Context.MODE_PRIVATE)}
 var favorites by remember {
  val retiredKeys = KabirUiFeatureModules.retiredWidgetKinds.map(WidgetPickerFavorites::builtInKey).toSet()
  mutableStateOf(favoritePrefs.getStringSet("favorites", emptySet()).orEmpty() - retiredKeys - retiredBatteryKey)
 }
 fun toggleFavorite(key:String){favorites=WidgetPickerFavorites.toggle(favorites,key);favoritePrefs.edit().putStringSet("favorites",favorites).apply()}

 // Recently used widgets persistence
 val recentPrefs = remember { a.getSharedPreferences("widget_picker_recents", android.content.Context.MODE_PRIVATE) }
 var recentKeys by remember {
  mutableStateOf((recentPrefs.getStringSet("recent_keys", emptySet()).orEmpty() - retiredBatteryKey).toList())
 }
 fun recordWidgetUsage(key: String) {
  val updated = listOf(key) + (recentKeys - key)
  val limited = updated.take(15)
  recentKeys = limited
  recentPrefs.edit().putStringSet("recent_keys", limited.toSet()).apply()
 }

 // Scroll position persistence
 val scrollStatePrefs = remember { a.getSharedPreferences("widget_picker_scroll", android.content.Context.MODE_PRIVATE) }
 val browseState = rememberLazyListState(
  initialFirstVisibleItemIndex = scrollStatePrefs.getInt("scroll_index", 0),
  initialFirstVisibleItemScrollOffset = scrollStatePrefs.getInt("scroll_offset", 0)
 )
 val listState = if (query.isBlank()) browseState else key(query.trim()) { rememberLazyListState() }
 LaunchedEffect(browseState.firstVisibleItemIndex, browseState.firstVisibleItemScrollOffset) {
  scrollStatePrefs.edit()
   .putInt("scroll_index", browseState.firstVisibleItemIndex)
   .putInt("scroll_offset", browseState.firstVisibleItemScrollOffset)
   .apply()
 }

 var visibleBuiltInCount=0
 fun showBuiltIn(kind:String,terms:String,label:String):Boolean{
  val visible=(query.isBlank()||terms.contains(query.trim(),true)||label.contains(query.trim(),true))&&(!favoritesOnly||WidgetPickerFavorites.builtInKey(kind) in favorites)
  if(visible)visibleBuiltInCount++
  return visible
 }
 LaunchedEffect(refresh){
  loading=true;failed=false
  try{apps=withContext(Dispatchers.IO){a.providers().groupBy{it.provider.packageName}.map{(pkg,providers)->
   val pm=a.packageManager
   StudioApp(pkg,runCatching{pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg),runCatching{pm.getApplicationIcon(pkg).toBitmap(80,80).asImageBitmap()}.getOrNull(),providers.map{StudioWidget(it,it.loadLabel(pm))})
  }.sortedBy{it.name.lowercase()}}}catch(e:CancellationException){throw e}catch(_:Exception){failed=true}finally{loading=false}
 }
 val filtered=remember(apps,query,favoritesOnly,favorites){apps.mapNotNull{app->val widgets=app.widgets.filter{widget->(query.isBlank()||app.name.contains(query.trim(),true)||widget.title.contains(query.trim(),true))&&(!favoritesOnly||WidgetPickerFavorites.appWidgetKey(widget.info.provider.flattenToString()) in favorites)};app.takeIf{widgets.isNotEmpty()}?.copy(widgets=widgets)}}
 
 val googleSearch = remember(apps) {
  apps.firstOrNull { it.key == "com.google.android.googlequicksearchbox" }?.widgets?.firstOrNull {
   GoogleSearchWidget.matches(it.info.provider.packageName, it.info.provider.className, it.title)
  }
 }

 @Composable fun BuiltInPickerTile(widget: StoreWidget, recent: Boolean = false) {
  val selectionKey = if (recent) "recent:${widget.key}" else widget.key
  val favoriteKey = WidgetPickerFavorites.builtInKey(widget.key)
  val label = uiText(widget.title)
  val description = if (widget.kind == "battery") "${uiString(R.string.battery_2)} · $label" else label
  val tag = if (recent) "widget_recent_${widget.key}" else widget.tag
  WidgetStoreTile(
   name = label,
   title = description,
   tag = tag,
   open = openStorePreview == selectionKey,
   favorite = favoriteKey in favorites,
   onToggle = { openStorePreview = if (openStorePreview == selectionKey) null else selectionKey },
   onFavorite = { toggleFavorite(favoriteKey) },
   onAdd = {
    if (a.addBuiltInWidget(widget.kind, WIDGET_STORE_DEFAULT_SPAN, WIDGET_STORE_DEFAULT_SPAN, currentPage, widget.style)) {
     recordWidgetUsage(favoriteKey)
     onBack()
    }
   },
   battery = widget.kind == "battery",
   pine = widget.kind == "battery" && widget.style == 0,
  ) { WidgetStorePreviewFace(widget, a.changelogVersionName) }
 }

 FocusedTheme(a){
  BackHandler(onBack=onBack)
  BackHandler(enabled = openStorePreview != null) { openStorePreview = null }
  val sheetShape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp)
  val sheetColors=MaterialTheme.colorScheme
  val storeGlass=if (sheetColors.surface.luminance() < .40f) launcherControlGlass(sheetShape, radius=24.dp) else null
  BoxWithConstraints(Modifier.fillMaxSize()){
   val storeColumns = if (maxWidth >= 284.dp && LocalDensity.current.fontScale <= 1.35f) 2 else 1
   val appCardWidth = if (storeColumns == 2) minOf(156.dp, (minOf(maxWidth, 680.dp) - 44.dp) / 2) else minOf(216.dp, maxWidth - 32.dp)
   Box(
    Modifier
     .fillMaxSize()
     .background(Color.Black.copy(alpha=0.55f))
     .clickable(interactionSource=remember{MutableInteractionSource()},indication=null,onClick=onBack)
   )
   Surface(
    modifier=Modifier
     .align(Alignment.BottomCenter)
     .widthIn(max=680.dp)
     .fillMaxWidth()
     .fillMaxHeight(0.88f)
     .then(storeGlass?.draw ?: Modifier)
     .semantics { if (storeGlass != null) launcherGlassMaterial = true },
    shape=sheetShape,
    color=if (storeGlass != null) sheetColors.surface.copy(alpha=.84f) else sheetColors.surface,
    contentColor=storeGlass?.ink ?: sheetColors.onSurface,
    border=BorderStroke(1.dp,sheetColors.onSurface.copy(alpha=0.10f))
   ){
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal=16.dp)){
     Box(Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp),contentAlignment=Alignment.Center){
      Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha=0.22f)))
     }
     Row(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
      Text(
       uiText("Widgets"),
       fontSize=20.sp,
       lineHeight=26.sp,
       fontWeight=FontWeight.SemiBold,
       modifier=Modifier.weight(1f).testTag("page_title")
      )
      PineGlassIconButton(
       onClick=onBack,
       modifier=Modifier.semantics{contentDescription=uiString(R.string.close)},
      ){
       CloseGlyph(color=LocalContentColor.current,size=14.dp)
      }
     }
     OutlinedTextField(
      value=query,onValueChange={query=it},singleLine=true,
      keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
      placeholder={Text(uiString(R.string.search_apps_and_widgets))},
      leadingIcon={IconSearch(color=MaterialTheme.colorScheme.onSurfaceVariant)},
      trailingIcon={
       val target = if (a.largeTouchTargets) 60.dp else 48.dp
       Box(Modifier.size(target), contentAlignment=Alignment.Center) {
        if (query.isNotBlank()) IconButton(onClick={query=""}, modifier=Modifier.fillMaxSize()
         .semantics { contentDescription=uiString(R.string.clear_search) }) {
         CloseGlyph(color=MaterialTheme.colorScheme.onSurfaceVariant,size=16.dp)
        }
       }
      },
      shape=KabirDesign.shape(KabirDesign.Radii.field),
      modifier=Modifier.fillMaxWidth().padding(bottom=8.dp).testTag("widget_search")
     )
     // The sheet and search field supply the optics; scrolling tiles keep their own faces.
     CompositionLocalProvider(LocalLauncherOptics provides remember { LauncherOpticalMaterial(null) }) {
     if(importWidgetId==null) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      FilterChip(tab==0&&!favoritesOnly,onClick={tab=0;favoritesOnly=false},label={Text(uiString(R.string.built_in))},modifier=Modifier.weight(1f).testTag("widget_tab_built_in"))
      FilterChip(tab==1&&!favoritesOnly,onClick={tab=1;favoritesOnly=false},label={Text(uiString(R.string.apps))},modifier=Modifier.weight(1f).testTag("widget_tab_apps"))
      FilterChip(favoritesOnly,onClick={favoritesOnly=true},label={Text(uiFormat(R.string.widget_saved_count,"count" to favorites.size))},modifier=Modifier.weight(1f).testTag("widget_tab_saved"))
     }
     LazyColumn(state = listState, modifier=Modifier.weight(1f).testTag("widget_market_list"),verticalArrangement=Arrangement.spacedBy(16.dp),contentPadding=PaddingValues(top=12.dp,bottom=24.dp)){
      visibleBuiltInCount=0

      // Recently used section (only shown when not searching, not in favorites-only mode, and on built-in or apps tab)
      if (query.isBlank() && !favoritesOnly && recentKeys.isNotEmpty()) {
       item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
         Text("Recently Used", fontSize = 13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
         LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(recentKeys, key = { it }) { key ->
           if (key.startsWith("builtin:")) {
            val kind = key.removePrefix("builtin:")
            storeWidgets.firstOrNull { it.key == kind }?.let { widget ->
             Box(Modifier.width(136.dp)) { BuiltInPickerTile(widget, recent = true) }
            }
           } else if (key.startsWith("app:")) {
            val providerStr = key.removePrefix("app:")
            // Find matching widget in apps
            val widgetAndApp = apps.asSequence().flatMap { app -> app.widgets.map { it to app } }.firstOrNull { it.first.info.provider.flattenToString() == providerStr }
            if (widgetAndApp != null) {
             val (widget, app) = widgetAndApp
             val favoriteKey = WidgetPickerFavorites.appWidgetKey(widget.info.provider.flattenToString())
             val (spanW, spanH) = appWidgetGridSize(a, widget.info, preferStoreDefault = importWidgetId == null)
             val sizeLabel = "$spanW × $spanH"
             Surface(Modifier.width(appCardWidth), shape = KabirDesign.shape(KabirDesign.Radii.lg), color = MaterialTheme.colorScheme.surfaceVariant, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))) {
              Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
               AppWidgetPreview(a, widget.info, compact = true, square = true)
               Text(widget.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
               Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(app.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { toggleFavorite(favoriteKey) }, modifier = Modifier.size(40.dp).semantics { contentDescription = if (favoriteKey in favorites) "Unsave ${widget.title} widget" else "Save ${widget.title} widget" }) {
                 HeartGlyph(color = if (favoriteKey in favorites) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
                }
               }
               AppWidgetGalleryAdd(widget.title, sizeLabel) {
                if (a.addWidget(widget.info, currentPage, importWidgetId, fromWidgetStore = true)) {
                 recordWidgetUsage(favoriteKey)
                 onBack()
                }
               }
              }
             }
            }
           }
          }
         }
        }
       }
      }

      if(tab==1||favoritesOnly){
       if(favoritesOnly)item{Text(uiString(R.string.saved_app_widgets),fontSize=13.sp,letterSpacing=0.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurfaceVariant)}
       if(loading)item{LinearProgressIndicator(Modifier.fillMaxWidth());Text(uiString(R.string.loading_widgets),modifier=Modifier.padding(top=12.dp),fontSize=13.sp)}
       else if(failed)item{Text(uiString(R.string.couldnt_load_widgets));TextButton(onClick={refresh++}){Text(uiString(R.string.retry))}}
       else if(filtered.isEmpty()&&!favoritesOnly)item{Surface(shape=KabirDesign.shape(KabirDesign.Radii.md),color=MaterialTheme.colorScheme.surfaceVariant){Text(if(query.isBlank())uiString(R.string.no_app_widgets_found) else uiString(R.string.no_widgets_match_your_search),modifier=Modifier.fillMaxWidth().padding(16.dp),fontSize=14.sp)}}
       items(filtered,key={it.key}){app->
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
         Row(verticalAlignment=Alignment.CenterVertically){app.icon?.let{Image(it,contentDescription=null,modifier=Modifier.size(32.dp))};Column(Modifier.padding(start=12.dp)){Text(app.name,fontSize=16.sp,fontWeight=FontWeight.Medium);Text(uiFormat(R.string.app_widget_count,"count" to app.widgets.size),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
         LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
          items(app.widgets,key={"${it.info.provider.flattenToString()}|${it.info.profile.hashCode()}"}){widget->
           val favoriteKey=WidgetPickerFavorites.appWidgetKey(widget.info.provider.flattenToString())
           val (spanW,spanH)=appWidgetGridSize(a,widget.info,preferStoreDefault=importWidgetId==null)
           val sizeLabel="$spanW × $spanH"
           Surface(Modifier.width(appCardWidth),shape=KabirDesign.shape(KabirDesign.Radii.lg),color=MaterialTheme.colorScheme.surfaceVariant,border=BorderStroke(1.dp,MaterialTheme.colorScheme.onSurface.copy(alpha=.08f))){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
             AppWidgetPreview(a,widget.info,compact=true,square=true)
             Text(widget.title,fontSize=14.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
             Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
              Text(app.name,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
              IconButton(onClick={toggleFavorite(favoriteKey)},modifier=Modifier.size(40.dp).testTag("widget_favorite_${widget.info.provider.packageName}_${widget.info.provider.className}").semantics{contentDescription=if(favoriteKey in favorites)"Unsave ${widget.title} widget" else "Save ${widget.title} widget"}){
               HeartGlyph(color=if(favoriteKey in favorites)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,size=20.dp)
              }
             }
             AppWidgetGalleryAdd(widget.title,sizeLabel){if(a.addWidget(widget.info,currentPage,importWidgetId,fromWidgetStore=true)){recordWidgetUsage(favoriteKey);onBack()}}
            }
           }
          }
         }
        }
       }
      }
      if(tab==0||favoritesOnly){
       if(favoritesOnly)item{Text(uiString(R.string.saved_kabirui_widgets),fontSize=13.sp,letterSpacing=0.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        val visibleWidgets = storeWidgets.filter {
         val label = when (it.kind) {
          "battery" -> "${uiString(R.string.battery_2)} · ${uiText(it.title)}"
          "clock" -> uiString(R.string.clock_and_weather)
          "weather" -> uiString(R.string.weather)
          "changelog" -> uiString(R.string.settings_whats_new)
          else -> uiText(it.title)
         }
         showBuiltIn(it.key, it.searchTerms + " " + it.title, label)
        }
        items(visibleWidgets.chunked(storeColumns), key = { "builtin_row_${it.first().key}" }) { row ->
         Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          row.forEach { widget -> Box(Modifier.weight(1f)) { BuiltInPickerTile(widget) } }
          repeat(storeColumns - row.size) { Spacer(Modifier.weight(1f)) }
         }
        }
       // Provider discovery finishes asynchronously. Append its result below the stable built-in rows.
       if (tab == 0 && !favoritesOnly && importWidgetId == null && googleSearch != null &&
        (query.isBlank() || "Google Search".contains(query.trim(), ignoreCase = true))
       ) {
        visibleBuiltInCount++
        item("google_search_widget") {
         val info = googleSearch.info
         val title = uiString(R.string.google_search_home_widget)
         val (width, height) = appWidgetGridSize(a, info, preferStoreDefault = true)
         Surface(
          Modifier.width(appCardWidth).testTag("google_search_widget"),
          shape = KabirDesign.shape(KabirDesign.Radii.lg),
          color = MaterialTheme.colorScheme.surfaceVariant,
         ) {
          Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
           Text(title, style = MaterialTheme.typography.titleMedium)
           AppWidgetPreview(a, info, compact = true, square = true)
           AppWidgetGalleryAdd(title, "$width × $height") {
            if (a.addWidget(info, currentPage, fromWidgetStore = true)) {
             recordWidgetUsage(WidgetPickerFavorites.appWidgetKey(info.provider.flattenToString()))
             onBack()
            }
           }
          }
         }
        }
       }
       if(tab==0&&!favoritesOnly&&query.isNotBlank()&&visibleBuiltInCount==0)item{Surface(Modifier.fillMaxWidth().testTag("widget_empty_built_in_search"),shape=KabirDesign.shape(KabirDesign.Radii.md),color=MaterialTheme.colorScheme.surfaceVariant){Text(uiString(R.string.no_widgets_match_your_search),modifier=Modifier.padding(16.dp),fontSize=14.sp)}}
       if(favoritesOnly&&favorites.isEmpty())item{Surface(Modifier.fillMaxWidth().testTag("widget_empty_saved"),shape=KabirDesign.shape(KabirDesign.Radii.md),color=MaterialTheme.colorScheme.surfaceVariant){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(uiString(R.string.widget_favorites_empty_title),fontWeight=FontWeight.Medium);Text(uiString(R.string.widget_favorites_empty_message),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
       else if(favoritesOnly&&!loading&&!failed&&query.isNotBlank()&&visibleBuiltInCount==0&&filtered.isEmpty())item{Surface(Modifier.fillMaxWidth().testTag("widget_empty_saved_search"),shape=KabirDesign.shape(KabirDesign.Radii.md),color=MaterialTheme.colorScheme.surfaceVariant){Text(uiString(R.string.no_widgets_match_your_search),modifier=Modifier.padding(16.dp),fontSize=14.sp)}}
      }
     }
    }
    }
   }
  }
 }
}

internal data class StoreWidget(
 val key: String, val kind: String, val style: Int, val title: String, val searchTerms: String,
) {
 val tag = if (kind == "battery") "widget_battery_preview_$style" else "widget_store_preview_$key"
}

internal val storeWidgets: List<StoreWidget> = WidgetStyleCatalog.pickerBatteryStyles.map { style ->
 val key = when (style) {
  WidgetStyleCatalog.CLASSIC_BATTERY_STYLE -> "battery_classic"
  WidgetStyleCatalog.SOLID_BATTERY_STYLE -> "battery_solid"
  else -> "battery"
 }
 StoreWidget(key, "battery", style, WidgetStyleCatalog.batteryNames[style], "battery power")
} + listOf(
 StoreWidget("clock", "clock", 0, "Clock and weather", "clock weather time"),
 StoreWidget("weather", "weather", 0, "Weather", "weather forecast temperature humidity wind rain sunrise sunset"),
 StoreWidget("changelog", "changelog", 0, "What’s new", "what's new changelog version release notes kabirui"),
)

@Composable internal fun WidgetStorePreviewFace(widget: StoreWidget, versionName: String) {
 val colors = MaterialTheme.colorScheme
 MaterialTheme(colorScheme = KabirDesign.colors(colors, false, dark = true)) {
  val place = remember { WeatherPlace("Singapore", 1.29, 103.85) }
  val reading = remember { setupPreviewWeatherReading() }
  when (widget.kind) {
   "battery" -> BatteryChoicePreview(widget.style)
   "clock" -> ClockStyleFace(widget.style, Date(1_792_000_000_000L), BATTERY_PREVIEW_PERCENT,
    configOverride = ClockConfig(), weatherOverride = reading, placeOverride = place, instanceScoped = true)
   "weather" -> WeatherWidget(reading, WeatherWidgetSettings(place = place), reducedMotion = true)
   "changelog" -> WhatsNewWidget(versionName, interactive = false)
  }
 }
}

/** Actions stay inside the selected face, without shifting the surrounding tiles. */
@Composable private fun WidgetStoreTile(
 name: String, title: String, tag: String, open: Boolean, favorite: Boolean,
 onToggle: () -> Unit, onFavorite: () -> Unit, onAdd: () -> Unit,
 battery: Boolean, pine: Boolean, content: @Composable () -> Unit,
) {
 val previewDescription = uiFormat(R.string.widget_preview_accessibility, "label" to title)
 val shape = RoundedCornerShape(if (pine) 26.dp else 22.dp)
 Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
  Box(
   Modifier.widthIn(max = 136.dp).fillMaxWidth().aspectRatio(1f).clipToBounds().testTag(tag)
    .clickable(role = Role.Button, onClick = onToggle)
    .semantics { contentDescription = if (battery) "$previewDescription, $BATTERY_PREVIEW_PERCENT%" else previewDescription },
   contentAlignment = Alignment.Center
  ) {
   Box(Modifier.matchParentSize().clearAndSetSemantics {}) { content() }
   if (open) {
    Column(
     Modifier.matchParentSize().padding(if (pine) 3.dp else 0.dp).clip(shape)
      .background(Color(0xF51A1A1D)).border(1.dp, Color.White.copy(alpha = .16f), shape)
      .padding(horizontal = 4.dp).testTag("${tag}_overlay"),
     verticalArrangement = Arrangement.Center,
     horizontalAlignment = Alignment.CenterHorizontally
    ) {
     Text(name, color = Color.White, fontWeight = FontWeight.SemiBold,
      fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
     Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
       onClick = onFavorite,
       modifier = Modifier.size(48.dp).semantics {
        contentDescription = uiFormat(if (favorite) R.string.unsave_title_widget else R.string.save_title_widget, "title" to title)
       }
      ) { HeartGlyph(color = if (favorite) Color.White else Color(0xFF9A9AA2), size = 15.dp) }
      TextButton(
       onClick = onAdd,
       modifier = Modifier.height(48.dp).testTag("${tag}_add")
        .semantics { contentDescription = uiFormat(R.string.add_title_widget, "title" to title) },
       colors = ButtonDefaults.textButtonColors(containerColor = Color.White, contentColor = Color.Black),
       contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
      ) { Text(uiString(R.string.widget_picker_add), fontSize = 12.sp, maxLines = 1) }
     }
    }
   }
  }
 }
}
