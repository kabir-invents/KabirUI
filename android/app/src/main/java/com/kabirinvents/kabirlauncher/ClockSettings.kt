package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

internal val clockTextColors=listOf(Color.White,Color(0xFFFFE7C3),Color(0xFFD5F5CE),Color(0xFFBCE5FF),Color(0xFFE3CEFF),Color(0xFFFFCFE2),Color(0xFFFFD675)) + WidgetAccentPalette.colors
internal val clockTextColorNames=listOf("Style default / white","Cream","Mint","Blue","Lavender","Rose","Gold","Coral","Glacier","Citrus","Rose Ink","Terracotta","Cobalt","Mauve","Olive")
internal fun clockAlignment(index:Int)=when(index){0->Alignment.Start;2->Alignment.End;else->Alignment.CenterHorizontally}

@Composable internal fun BoxWithConstraintsScope.ReferenceClockBody(now:Date,battery:Int,config:ClockConfig,weather:WeatherReading?,place:WeatherPlace?,stale:Boolean) {
    val width=maxWidth;val height=maxHeight;val fs=LocalDensity.current.fontScale
    val hourPattern=if(config.time24){if(config.leadingZero)"HH" else "H"}else{if(config.leadingZero)"hh" else "h"}
    val timePattern=hourPattern+if(config.showSeconds) ":mm:ss" else ":mm"
    val time=SimpleDateFormat(timePattern,Locale.getDefault()).format(now)
    val displayTime=time + if(config.showAmPm && !config.time24) " ${SimpleDateFormat("a",Locale.getDefault()).format(now)}" else ""
    val align=when(config.alignment){0->TextAlign.Start;2->TextAlign.End;else->TextAlign.Center}
    val font=clockTypeface(config)
    val ink=clockTextColors[config.color]
    val compact=width<110.dp || height<55.dp
    val hasPrimaryDetails = !compact && (config.showDate || (config.showWeather && weather!=null))
    val info=if(!compact && height>85.dp) listOfNotNull(
        if(config.showWeather && config.showCondition)weather?.condition else null,
        if(config.showWeather && config.showLocation)place?.name else null,
        if(config.showBattery && battery>=0)uiFormat(R.string.battery_battery_percent,"battery" to battery) else null,
        if(config.showWeather && weather!=null && stale)uiString(R.string.cached) else null).joinToString(", ") else ""
    val hasSecondaryDetails = info.isNotBlank()
    val heightFactor = when {
        hasPrimaryDetails && hasSecondaryDetails -> 0.44f
        hasPrimaryDetails -> 0.54f
        else -> 0.72f
    }
    val baseSize=minOf(width.value/(displayTime.length*.62f),height.value*heightFactor)
    val maxSize=minOf(width.value/(displayTime.length*.50f).coerceAtLeast(2.5f),height.value*(heightFactor+0.18f))
    val sizeVal=((baseSize*config.scale.coerceIn(0.65f,1.35f)).coerceAtMost(maxSize)/fs).coerceAtLeast(8f)
    val size=sizeVal.sp
    val detailsVal=minOf((12f*config.detailScale.coerceIn(0.75f,1.35f)/fs).coerceIn(8f,19f),(width.value/14f/fs).coerceAtLeast(8f),(height.value*0.18f/fs).coerceAtLeast(8f))
    val details=detailsVal.sp
    val tightStyle = LocalTextStyle.current.copy(
        lineHeight = (sizeVal * 1.05f).sp,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
    )
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=clockAlignment(config.alignment)) {
        Text(displayTime,modifier=Modifier.fillMaxWidth(),fontSize=size,lineHeight=(sizeVal*1.05f).sp,style=tightStyle,fontFamily=font,fontWeight=FontWeight.Medium,color=ink,textAlign=align,maxLines=1,softWrap=false)
        if(!compact) {
            val date=SimpleDateFormat(when(config.dateFormat){1->"EEE, MMM d";2->"dd / MM / yyyy";else->"EEE, MMMM d"},Locale.getDefault()).format(now)
            val topSpace = config.spacing.coerceIn(0f, 16f)
            if(config.showDate || (config.showWeather && weather!=null)) {
                Row(Modifier.fillMaxWidth().padding(top=topSpace.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=when(config.alignment){0->Arrangement.Start;2->Arrangement.End;else->Arrangement.Center}) {
                    if(config.showDate) Text(date,fontSize=details,lineHeight=(detailsVal*1.15f).sp,fontFamily=font,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.widthIn(max=if(config.showWeather && weather!=null)width*.65f else width))
                    if(config.showWeather && weather!=null) {
                        if(config.showDate)Spacer(Modifier.width(7.dp))
                        WeatherSymbol(weather.code,ink,Modifier.size(detailsVal.dp))
                        Text(" ${weather.temperature(config.fahrenheit)}",fontSize=details,lineHeight=(detailsVal*1.15f).sp,fontFamily=font,color=ink,maxLines=1)
                    }
                }
            }
            if(hasSecondaryDetails) {
                Text(info,modifier=Modifier.fillMaxWidth().padding(top=(topSpace*.65f).dp),fontSize=(detailsVal*.82f).sp,lineHeight=(detailsVal*.98f).sp,color=ink.copy(alpha=.8f),fontFamily=font,textAlign=align,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable internal fun WeatherSymbol(code:Int,color:Color,modifier:Modifier) {
    Canvas(modifier) {
        if(code==0) {
            drawCircle(color,size.minDimension*.24f)
            repeat(8){n->val angle=n*Math.PI/4;val dir=Offset(kotlin.math.cos(angle).toFloat(),kotlin.math.sin(angle).toFloat());drawLine(color,center+dir*size.minDimension*.36f,center+dir*size.minDimension*.47f,1.dp.toPx(),StrokeCap.Round)}
        }else {
            drawCircle(color,size.minDimension*.23f,Offset(size.width*.36f,size.height*.46f))
            drawCircle(color,size.minDimension*.28f,Offset(size.width*.60f,size.height*.40f))
            drawRoundRect(color,Offset(size.width*.14f,size.height*.42f),Size(size.width*.76f,size.height*.33f),CornerRadius(size.height*.16f))
            if(code>=51)repeat(3){n->drawLine(color,Offset(size.width*(.25f+n*.24f),size.height*.82f),Offset(size.width*(.20f+n*.24f),size.height*.97f),1.dp.toPx(),StrokeCap.Round)}
        }
    }
}


internal enum class ClockPage(val title:String) { ROOT("Clock"), TIME("Time format"), DETAILS("Clock details"), WEATHER("Weather"), COLOR("Text color"), LAYOUT("Clock layout"), TYPEFACE("Clock typeface") }
@Composable internal fun ClockSettings(a:MainActivity,onBack:()->Unit,onContinue:(()->Unit)?=null,config:ClockConfig=a.clockConfig,onConfigChange:(ClockConfig)->Unit={a.updateClock(it)},source:String=a.weatherSource,place:WeatherPlace?=a.weatherPlace,onSelection:(String,WeatherPlace?)->Unit={mode,city->a.updateWeatherSelection(mode,city)},onCityPage:(()->Unit)?=null,weatherOverride:WeatherReading?=a.weather,staleOverride:Boolean=a.weatherError) {
 var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if(onContinue!=null)ClockPage.TIME else ClockPage.ROOT) }
 val pages=listOf(ClockPage.TIME,ClockPage.DETAILS,ClockPage.WEATHER,ClockPage.COLOR,ClockPage.LAYOUT,ClockPage.TYPEFACE)
 val c=config;var now by remember{mutableStateOf(Date())}
 val forecastPlace=if(source=="auto")a.deviceWeatherPlace?:place else place
 LaunchedEffect(c.showSeconds,page) { if(page!=ClockPage.ROOT)while(true) { now=Date(); delay(clockRefreshDelay(c.showSeconds,System.currentTimeMillis())) } }
 fun back(){if(onContinue!=null){if(onCityPage!=null&&page==ClockPage.WEATHER){onBack();return};val i=pages.indexOf(page);if(i>0)page=pages[i-1]else onBack()}else if(page!=ClockPage.ROOT)page=ClockPage.ROOT else onBack()}
 FocusedTheme(a){FocusedPage(uiText(page.title),if(page==ClockPage.ROOT)uiText("Customize clock display and weather.")else "",onBack={back()},footer=if(onContinue==null)null else {{PremiumButton(if(page==pages.last())uiString(R.string.s_continue)else uiString(R.string.action_next),{if(onCityPage!=null&&page==ClockPage.WEATHER)onCityPage()else{val i=pages.indexOf(page);if(i==pages.lastIndex)onContinue()else page=pages[i+1]}})}}){
  if(onContinue!=null && page!=ClockPage.ROOT)CompactPreview{ClockStyleFace(0,now,72,configOverride=c,weatherOverride=weatherOverride,placeOverride=forecastPlace,staleOverride=staleOverride,instanceScoped=true)}
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=24.dp)) {
   if(onContinue==null && page!=ClockPage.ROOT) {
    WidgetSettingsPreview{ClockStyleFace(0,now,72,configOverride=c,weatherOverride=weatherOverride,placeOverride=forecastPlace,staleOverride=staleOverride,instanceScoped=true)}
    Spacer(Modifier.height(12.dp))
   }
   when(page){
    ClockPage.ROOT->pages.forEach{destination->NavigationCard(uiText(destination.title),onClick={page=destination})}
    ClockPage.TIME->{
     FocusToggle(uiString(R.string.n_24_hour_time),c.time24,onChange={onConfigChange(c.copy(time24=it))})
     FocusToggle(uiString(R.string.leading_zero),c.leadingZero,onChange={onConfigChange(c.copy(leadingZero=it))})
     FocusToggle(uiString(R.string.show_am_pm),c.showAmPm,onChange={onConfigChange(c.copy(showAmPm=it))})
     FocusToggle(uiString(R.string.show_seconds),c.showSeconds,uiText("Updates every second.")){onConfigChange(c.copy(showSeconds=it))}
    }
    ClockPage.DETAILS->{
     FocusToggle(uiString(R.string.show_date),c.showDate,onChange={onConfigChange(c.copy(showDate=it))})
     FocusToggle(uiString(R.string.show_weather_condition),c.showCondition,onChange={onConfigChange(c.copy(showCondition=it))})
     FocusToggle(uiString(R.string.show_city_name),c.showLocation,onChange={onConfigChange(c.copy(showLocation=it))})
     FocusToggle(uiString(R.string.show_battery_percentage),c.showBattery,onChange={onConfigChange(c.copy(showBattery=it))})
     ClockChoice("Date format",listOf("Full","Short","Numeric"),c.dateFormat){onConfigChange(c.copy(dateFormat=it))}
    }
    ClockPage.WEATHER->{
     FocusToggle(uiString(R.string.show_weather),c.showWeather,onChange={onConfigChange(c.copy(showWeather=it))})
     ClockChoice("Temperature",listOf("°C","°F"),if(c.fahrenheit)1 else 0){onConfigChange(c.copy(fahrenheit=it==1))}
     if(onContinue==null)WeatherLocationEditor(a,source,place,onSelection)
    }
    ClockPage.COLOR->{
     clockTextColors.forEachIndexed{index,_->SelectionCard(uiText(clockTextColorNames[index]),c.color==index,{onConfigChange(c.copy(color=index))})}
     FocusSlider(uiText("Background opacity"),c.opacity,0f..1f,{onConfigChange(c.copy(opacity=it))})
     Text(uiString(R.string.adjusts_background_tint_and_transparency),fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))
    }
    ClockPage.LAYOUT->{
     ClockChoice("Alignment",listOf("Left","Center","Right"),c.alignment){onConfigChange(c.copy(alignment=it))}
     FocusSlider(uiText("Time size"),c.scale,.7f..1.3f,{onConfigChange(c.copy(scale=it))})
     FocusSlider(uiText("Detail size"),c.detailScale,.8f..1.3f,{onConfigChange(c.copy(detailScale=it))})
     Text(uiFormat(R.string.clock_line_spacing_value,"value" to c.spacing.toInt()),fontSize=14.sp,modifier=Modifier.padding(top=12.dp))
     LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.line_spacing)},value=c.spacing,onValueChange={onConfigChange(c.copy(spacing=it))},valueRange=2f..12f)
    }
    ClockPage.TYPEFACE->clockTypefaceNames.forEachIndexed{index,name->
     SelectionCard(uiText(name),c.typeface==index,{onConfigChange(c.copy(typeface=index))})
    }
   }
  }
 }}
}
@Composable private fun ClockChoice(title:String,choices:List<String>,selected:Int,choose:(Int)->Unit){
 Text(uiText(title),fontSize=14.sp,modifier=Modifier.padding(top=12.dp,bottom=10.dp))
 choices.forEachIndexed{index,label->SelectionCard(uiText(label),selected==index,{choose(index)})}
}
