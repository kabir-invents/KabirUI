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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextOverflow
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

@Composable internal fun GuidedHomePreview(a:MainActivity,slots:List<String?>,wallpaper:Int,clock:Int?,battery:Int?,search:Boolean,quick:Boolean,placementStyle:Int,clockWidth:Int,clockHeight:Int,batteryWidth:Int,batteryHeight:Int,weather:Boolean=true,weatherWidth:Int=2,weatherHeight:Int=1,weatherPlace:WeatherPlace?=a.weatherPlace,weatherSource:String=a.weatherSource,large:Boolean=false,columns:Int=4,rows:Int=6,dockSlots:Int=4,selectedWidgets:List<String> = emptyList()){
 val previewIcons=LocalPreviewIcons.current?:a.iconConfig
 val previewClock=LocalPreviewClock.current?:a.clockConfig
 val previewLabels=LocalPreviewLabels.current?:a.labels
 val resolvedWeatherPlace=if(weatherSource=="auto")a.deviceWeatherPlace?:weatherPlace else weatherPlace
 val previewHasWeather=weather && resolvedWeatherPlace!=null
 val sampleWeather=remember{setupPreviewWeatherReading()}
 val cols=columns.coerceIn(3,6)
 val rws=rows.coerceIn(4,8)
 val dockCount=dockSlots.coerceIn(3,6)
 val docklessSetup=!a.onboarded && a.homeDockVisibilityOverride != true
 val googleHeight=remember(docklessSetup,selectedWidgets,cols,rws,a.accessVersion){
  if(docklessSetup) a.setupGoogleWidgetHeight(selectedWidgets,cols,rws) else null
 }
 val workspace=remember(slots,clock,battery,previewHasWeather,search,quick,placementStyle,clockWidth,clockHeight,batteryWidth,batteryHeight,weatherWidth,weatherHeight,cols,rws,dockCount,docklessSetup,googleHeight,previewClock,weatherSource,resolvedWeatherPlace){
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
   placeAllAppsOnHome=docklessSetup,
   defaultGoogleSearchHeight=googleHeight
  )
 }
 val layout=workspace.items
 val googleSlot=googleHeight?.let{GoogleSearchWidget.setupSlot(0,it,layout,cols,rws)}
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
   BoxWithConstraints(Modifier.fillMaxSize().then(if(large)Modifier.systemBarsPadding().padding(bottom=62.dp) else Modifier)){
   val cellWidth=(maxWidth-24.dp)/cols;val cellHeight=((maxHeight-if(large && docklessSetup)0.dp else 92.dp)/rws).coerceAtLeast(1.dp)
   layout.filter{it.page==0}.forEach{item->
    Box(Modifier.offset(12.dp+cellWidth*item.x,cellHeight*item.y).size(cellWidth*item.w,cellHeight*item.h),contentAlignment=Alignment.Center){
     when(item.kind){
      "clock"->ClockStyleFace(item.style,now,72)
      "battery"->BatteryChoicePreview(item.style)
      "weather"->WeatherWidget(a.weather?:sampleWeather,WeatherWidgetSettings(place=resolvedWeatherPlace?:WeatherPlace(uiString(R.string.weather_nearby_location),0.0,0.0),fahrenheit=previewClock.fahrenheit,source=weatherSource),reducedMotion=true)
      "app"->a.apps.find{it.key==item.key}?.let{app->Column(horizontalAlignment=Alignment.CenterHorizontally){AppIcon(app,a.round,Modifier.size(if(cols>=5) 48.dp else 56.dp));if(previewLabels && (a.appCustomizations[app.key]?.showLabel!=false))Text(a.appLabel(app),fontSize=(14*previewIcons.textScale).sp,lineHeight=(16*previewIcons.textScale).sp,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.fillMaxWidth().padding(top=4.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
      "search_bar"->Surface(Modifier.fillMaxWidth().padding(6.dp),shape=RoundedCornerShape(30.dp),color=Color.White.copy(alpha=.16f)){Text(uiString(R.string.search_apps_and_more),color=Color.White,modifier=Modifier.padding(14.dp))}
      "quick_apps"->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){dockKeys.filter{it.isNotBlank()}.take(dockCount).forEach{key->a.apps.find{it.key==key}?.let{AppIcon(it,a.round,Modifier.size(36.dp))}}}
     }
    }
   }
   googleSlot?.let{slot->
    Box(Modifier.offset(12.dp,cellHeight*slot.y).size(cellWidth*slot.w,cellHeight*slot.h).padding(horizontal=6.dp),contentAlignment=Alignment.Center){
     Surface(Modifier.fillMaxWidth().heightIn(max=42.dp),shape=RoundedCornerShape(50),color=Color.Black.copy(alpha=.45f)){
      Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
       SearchProviderMark(LauncherSearchEngine.GOOGLE)
       Text("Google",color=Color.White,fontSize=14.sp)
      }
     }
    }
   }
   if(!docklessSetup && dockKeys.any{it.isNotBlank()})Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).height(70.dp).background(Color.White.copy(alpha=.14f),RoundedCornerShape(28.dp)),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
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

@Composable internal fun SetupCelebration(a:MainActivity){
 val appCount=a.items.count{it.kind=="app"}
 val reveal=remember{Animatable(0f)}
 val opacity=remember{Animatable(1f)}
 val scope=rememberCoroutineScope()
 var finishing by remember{mutableStateOf(false)}
 fun finishCelebration(){
  if(finishing)return
  finishing=true
  scope.launch{
   opacity.animateTo(0f,if(a.reducedMotion)snap()else tween(a.motionDuration(320),easing=LinearEasing))
   a.setupCelebration=false
   val widgets=a.setupCelebrationWidgets
   val addGoogleSearch=a.setupCelebrationAddGoogleSearch
   a.setupCelebrationWidgets=emptyList()
   a.setupCelebrationAddGoogleSearch=false
   a.queueSetupWidgets(widgets,addGoogleSearch)
  }
 }
 BackHandler{ finishCelebration() }
 LaunchedEffect(Unit){
  reveal.animateTo(1f,if(a.reducedMotion)snap()else tween(a.motionDuration(550),easing=FastOutSlowInEasing))
 }
 Box(Modifier.fillMaxSize().graphicsLayer{alpha=opacity.value}.background(Color.Black).systemBarsPadding().padding(horizontal=26.dp),contentAlignment=Alignment.Center){
  DataPixelArc(power=a.power,reducedMotion=a.reducedMotion,modifier=Modifier.fillMaxSize(),dimBands=listOf(0.36f..0.66f))
  Column(Modifier.fillMaxWidth().graphicsLayer{
   alpha=reveal.value
   cameraDistance=18f*density
   rotationX=if(a.reducedMotion)0f else (1f-reveal.value)*14f
   scaleX=.82f+.18f*reveal.value
   scaleY=scaleX
  },horizontalAlignment=Alignment.CenterHorizontally){
   Surface(Modifier.size(88.dp),shape=CircleShape,color=Color.White){Box(contentAlignment=Alignment.Center){Text(uiString(R.string.str),fontSize=42.sp,color=Color.Black)}}
   Text(uiString(R.string.all_set),fontSize=30.sp,color=Color.White,modifier=Modifier.padding(top=24.dp))
   val addedAppsText = uiFormat(R.string.appcount_apps_added_to_your_home_screen,"appCount" to appCount).let { if (appCount == 1) it.replace("1 apps ", "1 app ") else it }
   Text(addedAppsText,fontSize=14.sp,color=Color.White.copy(alpha=.70f),modifier=Modifier.padding(top=10.dp))
   Row(Modifier.padding(top=22.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
    a.items.filter{it.kind=="app"}.take(5).forEach{item->a.apps.firstOrNull{it.key==item.key}?.let{app->AppIcon(app,a.round,Modifier.size(42.dp))}}
   }
   Spacer(Modifier.height(32.dp))
   PineGlassButton(
    onClick={finishCelebration()},
    modifier=Modifier.fillMaxWidth().testTag("all_set_continue"),
    shape=CircleShape,
    minSize=50.dp,
    contentPadding=PaddingValues(horizontal=18.dp,vertical=14.dp),
   ){
    Text(uiString(R.string.s_continue),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
   }

  }
 }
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
