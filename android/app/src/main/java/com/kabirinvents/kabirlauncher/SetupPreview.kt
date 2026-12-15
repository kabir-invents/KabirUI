package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*
import java.util.Date

internal fun setupPreviewWeatherReading():WeatherReading{
 val base=System.currentTimeMillis()
 return WeatherReading(
  celsius=22.0,
  code=1,
  updated=base,
  humidity=54,
  cloudCover=28,
  windSpeedKph=11.0,
  timezone=java.util.TimeZone.getDefault().id,
  rainChancePercent=10,
  nextHours=listOf(
   WeatherHour(base+3_600_000L,23.0,0),
   WeatherHour(base+7_200_000L,24.0,1),
   WeatherHour(base+10_800_000L,22.0,2),
   WeatherHour(base+14_400_000L,20.0,1)
  )
 )
}

@Composable internal fun GuidedHomePreview(a:MainActivity,slots:List<String?>,wallpaper:Int,clock:Int?,battery:Int?,search:Boolean,quick:Boolean,placementStyle:Int,clockWidth:Int,clockHeight:Int,batteryWidth:Int,batteryHeight:Int,weather:Boolean=true,weatherWidth:Int=2,weatherHeight:Int=1,weatherPlace:WeatherPlace?=a.weatherPlace,weatherSource:String=a.weatherSource,large:Boolean=false,columns:Int=4,rows:Int=6,dockSlots:Int=4){
 val previewIcons=LocalPreviewIcons.current?:a.iconConfig
 val previewClock=LocalPreviewClock.current?:a.clockConfig
 val previewLabels=LocalPreviewLabels.current?:a.labels
 val resolvedWeatherPlace=if(weatherSource=="auto")a.deviceWeatherPlace?:weatherPlace else weatherPlace
 val previewHasWeather=weather
 val sampleWeather=remember{setupPreviewWeatherReading()}
 val cols=columns.coerceIn(3,6)
 val rws=rows.coerceIn(4,8)
 val dockCount=dockSlots.coerceIn(3,6)
 val docklessSetup=!a.onboarded && a.homeDockVisibilityOverride != true
 val workspace=remember(slots,clock,battery,previewHasWeather,search,quick,placementStyle,clockWidth,clockHeight,batteryWidth,batteryHeight,weatherWidth,weatherHeight,cols,rws,dockCount,docklessSetup,previewClock,weatherSource,resolvedWeatherPlace){
  HomeModePresets.buildWorkspace(
   slots=slots,
   columns=cols,
   rows=rws,
   dockSlots=dockCount,
   clockStyle=clock,
   batteryStyle=battery,
   searchBar=search,
   quickApps=quick,
   clockWidth=clockWidth,
   clockHeight=clockHeight,
   batteryWidth=batteryWidth,
   batteryHeight=batteryHeight,
   showWeather=previewHasWeather,
   weatherWidth=weatherWidth,
   weatherHeight=weatherHeight,
   clockConfig=previewClock,
   weatherSource=weatherSource,
   weatherPlace=resolvedWeatherPlace,
   placeAllAppsOnHome=docklessSetup
  )
 }
 val layout=workspace.items
 val dockKeys=workspace.dock
 val currentStyle = a.wallpaperStyle
 val metrics = a.resources.displayMetrics
 val width = if(large) metrics.widthPixels.coerceIn(1,1440) else 480
 val height = if(large) metrics.heightPixels.coerceIn(1,2560) else 800
 val image by key(wallpaper,currentStyle,a.wallpaperPhotoRevision,width,height){
  produceState<ImageBitmap?>(null){
   value=withContext(Dispatchers.IO){runCatching{
    when {
     wallpaper==-1 -> LauncherWallpapers.selectedPreview(a,currentStyle,width,height)
     wallpaper==PersonalWallpaper.STYLE -> LauncherWallpapers.bitmap(a,wallpaper,width,height)
     wallpaper==0 -> LauncherWallpapers.selectedPreview(a,0,width,height)
     else -> {
      if(RemoteWallpapers.entries.isEmpty())RemoteWallpapers.restoreCache(a)
      if(RemoteWallpapers.entries.none{it.id==wallpaper})RemoteWallpapers.loadCatalog(a)
      RemoteWallpapers.preview(a,wallpaper)
     }
    }?.asImageBitmap()
   }.getOrNull()}
  }
 }
 val now=remember{Date()}
 var expanded by remember{mutableStateOf(false)}
 val configuration=LocalConfiguration.current
 val portraitRatio=(configuration.screenWidthDp.toFloat()/configuration.screenHeightDp.coerceAtLeast(1)).coerceIn(.45f, .7f)
 val previewHeight=configuration.screenHeightDp.dp*.25f
 @Composable fun Preview(frame:Modifier){
 Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
 BoxWithConstraints(frame.then(if(large && wallpaper==-1 && currentStyle==-1) Modifier else Modifier.background(KabirDesign.chromeRaised)),contentAlignment=Alignment.Center){
  val fullWidth=configuration.screenWidthDp.dp;val previewScale=maxWidth/fullWidth;val fullHeight=maxHeight/previewScale
  Box(Modifier.requiredSize(fullWidth,fullHeight).graphicsLayer{scaleX=previewScale;scaleY=previewScale}){
   image?.let{Image(it,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)}
   Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.25f)))
   BoxWithConstraints(Modifier.fillMaxSize().then(if(large)Modifier.statusBarsPadding() else Modifier)){
   val cellWidth=(maxWidth-24.dp)/cols;val cellHeight=((maxHeight-if(large && docklessSetup)0.dp else 92.dp)/rws).coerceAtLeast(1.dp)
   layout.filter{it.page==0}.forEach{item->
    Box(Modifier.offset(12.dp+cellWidth*item.x,cellHeight*item.y).size(cellWidth*item.w,cellHeight*item.h).padding(4.dp),contentAlignment=Alignment.Center){
     when(item.kind){
      "clock"->ClockStyleFace(item.style,now,BATTERY_PREVIEW_PERCENT,configOverride=previewClock,
       weatherOverride=if(resolvedWeatherPlace!=null)a.weather?:sampleWeather else null,
       placeOverride=resolvedWeatherPlace,instanceScoped=true)
      "battery"->BatteryChoicePreview(item.style)
      "weather"->WeatherWidget(if(resolvedWeatherPlace!=null)a.weather?:sampleWeather else null,WeatherWidgetSettings(place=resolvedWeatherPlace,fahrenheit=previewClock.fahrenheit,source=weatherSource),reducedMotion=true)
      "app"->a.apps.find{it.key==item.key}?.let{app->Column(horizontalAlignment=Alignment.CenterHorizontally){AppIcon(app,a.round,Modifier.size(if(cols>=5) 48.dp else 56.dp));if(previewLabels && (a.appCustomizations[app.key]?.showLabel!=false))Text(a.appLabel(app),fontSize=(14*previewIcons.textScale).sp,lineHeight=(16*previewIcons.textScale).sp,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.fillMaxWidth().padding(top=4.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
      "search_bar"->Surface(Modifier.fillMaxWidth().padding(6.dp),shape=RoundedCornerShape(30.dp),color=Color.White.copy(alpha=.16f)){Text(uiString(R.string.search_apps_and_more),color=Color.White,modifier=Modifier.padding(14.dp))}
      "quick_apps"->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){dockKeys.filter{it.isNotBlank()}.take(dockCount).forEach{key->a.apps.find{it.key==key}?.let{AppIcon(it,a.round,Modifier.size(36.dp))}}}
     }
    }
   }
   if(!docklessSetup && dockKeys.any{it.isNotBlank()})Row(Modifier.testTag("setup_preview_dock").align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).height(70.dp).then(if(a.dockOutlineEnabled)Modifier.border(1.dp,Color.White.copy(alpha=.55f),RoundedCornerShape(22.dp))else Modifier),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
    dockKeys.take(dockCount).forEach{key->Box(Modifier.weight(1f),contentAlignment=Alignment.Center){a.apps.find{it.key==key}?.let{AppIcon(it,a.round,Modifier.size(if(cols>=5) 48.dp else 56.dp))}}}
   }
  }
 }
 }
 }
 }
 if(large){ Preview(Modifier.fillMaxSize());return }
 fun frame(height:Dp)=Modifier.height(height).aspectRatio(portraitRatio).clip(RoundedCornerShape(22.dp)).clickable{expanded=true}
 Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
  Preview(frame(previewHeight.coerceIn(120.dp,190.dp)))
  Row(Modifier.fillMaxWidth().padding(top=6.dp),verticalAlignment=Alignment.CenterVertically){Text(uiString(R.string.home_screen_preview),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f));TextButton(onClick={expanded=true},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text(uiString(R.string.see_larger),fontSize=12.sp)}}
 }
 if(expanded)Dialog(onDismissRequest={expanded=false},properties=DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
   Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(uiString(R.string.your_home),fontSize=20.sp);TextButton(onClick={expanded=false}){Text(uiString(R.string.done))}}
    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Preview(frame((configuration.screenHeightDp-140).coerceAtLeast(300).dp))}
   }
  }
 }
}

@Composable internal fun SetupCelebration(a:MainActivity,onReplayComplete:(()->Unit)?=null){
 val addedKeys=(a.dock.filter{it.isNotBlank()}+a.items.filter{it.kind=="app"}.map{it.key}).distinct()
 val appCount=addedKeys.size
 val reveal=remember(a.reducedMotion){Animatable(if(a.reducedMotion)1f else 0f)}
 val opacity=remember{Animatable(1f)}
 val scope=rememberCoroutineScope()
 var finishing by remember{mutableStateOf(false)}
 fun finishCelebration(){
  if(finishing)return
  finishing=true
  scope.launch{
   opacity.animateTo(0f,if(a.reducedMotion)snap()else tween(a.motionDuration(220),easing=LinearEasing))
   if(onReplayComplete!=null){
    onReplayComplete()
    return@launch
   }
   a.setupCelebration=false
   val widgets=a.setupCelebrationWidgets
   a.setupCelebrationWidgets=emptyList()
   a.queueSetupWidgets(widgets)
  }
 }
 BackHandler{finishCelebration()}
 LaunchedEffect(reveal){if(!a.reducedMotion)reveal.animateTo(1f,tween(a.motionDuration(380),easing=FastOutSlowInEasing))}
 val ink=Color(0xFFF5F5F5)
 val secondary=Color(0xFFB3B6BA)
 BoxWithConstraints(
  Modifier.fillMaxSize().graphicsLayer{alpha=opacity.value}.background(Color(0xFF101112))
   .safeDrawingPadding().testTag("setup_all_set"),
  contentAlignment=Alignment.Center
 ){
  val compact=maxHeight<480.dp
  Column(
   Modifier.widthIn(max=456.dp).fillMaxSize().padding(horizontal=24.dp,vertical=if(compact)12.dp else 20.dp),
   horizontalAlignment=Alignment.CenterHorizontally
  ){
   Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
    Column(
     Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=12.dp)
      .graphicsLayer{alpha=reveal.value;translationY=(1f-reveal.value)*12.dp.toPx()},
     horizontalAlignment=Alignment.CenterHorizontally
    ){
     Box(
      Modifier.size(if(compact)52.dp else 64.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF30463D)),
      contentAlignment=Alignment.Center
     ){SetupCompletionMark(a, ink)}
     Spacer(Modifier.height(if(compact)16.dp else 24.dp))
     Text(uiString(R.string.all_set),fontSize=36.sp,lineHeight=43.sp,fontWeight=FontWeight.Bold,color=ink,
      modifier=Modifier.semantics{heading()},textAlign=TextAlign.Center)
     if(onReplayComplete==null && appCount>0){
      val addedAppsText=uiFormat(R.string.appcount_apps_added_to_your_home_screen,"appCount" to appCount)
       .let{if(appCount==1)it.replace("1 apps ","1 app ")else it}
      Text(addedAppsText,fontSize=15.sp,lineHeight=22.sp,color=secondary,
       modifier=Modifier.padding(top=8.dp),textAlign=TextAlign.Center)
      val visibleApps=addedKeys.mapNotNull{key->a.apps.firstOrNull{it.key==key}}.take(4)
      if(visibleApps.isNotEmpty()){
       Row(Modifier.padding(top=if(compact)16.dp else 24.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        visibleApps.forEach{app->AppIcon(app,a.round,Modifier.size(38.dp))}
       }
      }
     }
    }
   }
   Surface(
    onClick={finishCelebration()},
    enabled=!finishing,
    modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("all_set_continue"),
    shape=RoundedCornerShape(18.dp),
    color=ink,
    contentColor=Color(0xFF101112)
   ){
    Box(Modifier.padding(horizontal=16.dp,vertical=12.dp),contentAlignment=Alignment.Center){
     Text(uiString(R.string.s_continue),fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
    }
   }
  }
 }
}

/** A one-time setup reward: a small filled tile and a check that draws into place. */
@Composable private fun SetupCompletionMark(a: MainActivity, ink: Color) {
 val reduced=a.reducedMotion
 var cueHandled by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
 val draw=remember(reduced){Animatable(if(reduced)1f else 0f)}
 val haptic=LocalHapticFeedback.current
 LaunchedEffect(draw){
  if(!reduced) delay(a.motionDuration(125).toLong())
  if(!cueHandled) {
   cueHandled = true
   a.actionSounds.play(ActionCue.ALL_SET)
  }
  if(!reduced) {
   draw.animateTo(1f,tween(a.motionDuration(320),easing=FastOutSlowInEasing))
   performLauncherHaptic(haptic,a,HapticFeedbackType.TextHandleMove)
  }
 }
 Canvas(Modifier.size(30.dp).testTag("setup_completion_check")){
  drawCompletionCheck(ink, draw.value, 3.dp.toPx())
 }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCompletionCheck(ink:Color, t:Float, stroke:Float) {
  val start=Offset(size.width*.18f,size.height*.52f)
  val middle=Offset(size.width*.43f,size.height*.74f)
  val end=Offset(size.width*.83f,size.height*.28f)
  fun between(from:Offset,to:Offset,f:Float)=from+(to-from)*f.coerceIn(0f,1f)
  if(t>0f)drawLine(ink,start,between(start,middle,t/.40f),stroke,StrokeCap.Round)
  if(t>.40f)drawLine(ink,middle,between(middle,end,(t-.40f)/.60f),stroke,StrokeCap.Round)
}

@Composable internal fun DefaultLauncherGate(a:MainActivity){
 BackHandler{}
 Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(horizontal=26.dp),contentAlignment=Alignment.Center){
  DataPixelArc(power=a.power,reducedMotion=a.reducedMotion,modifier=Modifier.fillMaxSize(),dimBands=listOf(0.34f..0.66f))
  Column(Modifier.verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
   Image(painter=androidx.compose.ui.res.painterResource(R.drawable.kabirui_secondary_lockup),contentDescription="KabirUI",contentScale=androidx.compose.ui.layout.ContentScale.Fit,modifier=Modifier.width(112.dp).padding(vertical=8.dp))
   Text(uiString(R.string.set_kabirui_as_default),fontSize=26.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurface,textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.padding(top=24.dp))
   Text(uiString(R.string.select_kabirui_in_your_phones_default_home_app_settings),fontSize=14.sp,lineHeight=21.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.padding(top=12.dp,bottom=24.dp))
   Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceVariant,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text(uiString(R.string.in_android_settings),fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurface);Text(uiString(R.string.pick_kabirui_and_tap_always_if_prompted),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))}}
   a.defaultLauncherMessage?.let{Text(uiText(it),fontSize=12.sp,color=MaterialTheme.colorScheme.error,textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.padding(top=14.dp))}
   Spacer(Modifier.height(22.dp))
   PremiumButton(uiString(R.string.open_default_app_settings),{a.openDefaultHomeSettings()})
   Spacer(Modifier.height(8.dp))
   PremiumButton(uiString(R.string.do_later),a::dismissDefaultLauncherPrompt,secondary=true)
  }
 }
}
