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
import androidx.compose.ui.platform.testTag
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

@Composable internal fun WeatherSymbol(code: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val s = size.minDimension
        val sunColor = Color(0xFFFBBF24)
        val cloudColor = color
        val rainColor = Color(0xFF60A5FA)
        val snowColor = Color(0xFFBAE6FD)

        fun drawSun(cx: Float, cy: Float, radius: Float, rays: Boolean) {
            drawCircle(sunColor.copy(alpha = 0.22f), radius * 1.45f, Offset(cx, cy))
            drawCircle(sunColor, radius, Offset(cx, cy))
            if (rays) {
                repeat(8) { n ->
                    val a = n * Math.PI / 4
                    val dir = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
                    drawLine(sunColor, Offset(cx, cy) + dir * radius * 1.32f, Offset(cx, cy) + dir * radius * 1.72f, (s * 0.08f).coerceAtLeast(1.5f), StrokeCap.Round)
                }
            }
        }

        fun drawCloud(topY: Float, scale: Float = 1f) {
            val cw = w * scale
            val ch = h * scale
            val ox = (w - cw) * 0.5f
            val oy = topY
            drawCircle(cloudColor, cw * 0.21f, Offset(ox + cw * 0.35f, oy + ch * 0.36f))
            drawCircle(cloudColor, cw * 0.26f, Offset(ox + cw * 0.58f, oy + ch * 0.28f))
            drawRoundRect(cloudColor, Offset(ox + cw * 0.14f, oy + ch * 0.32f), Size(cw * 0.74f, ch * 0.34f), CornerRadius(ch * 0.18f))
        }

        when {
            code == 0 -> drawSun(center.x, center.y, s * 0.24f, rays = true)
            code in 1..2 -> {
                drawSun(w * 0.68f, h * 0.30f, s * 0.17f, rays = true)
                drawCloud(h * 0.14f, scale = 0.92f)
            }
            code in 45..48 -> {
                drawCloud(h * 0.04f, scale = 0.88f)
                val sw = (s * 0.08f).coerceAtLeast(1.5f)
                drawLine(cloudColor.copy(alpha = 0.65f), Offset(w * 0.20f, h * 0.76f), Offset(w * 0.80f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(cloudColor.copy(alpha = 0.45f), Offset(w * 0.28f, h * 0.90f), Offset(w * 0.72f, h * 0.90f), sw, StrokeCap.Round)
            }
            code in 71..77 || code in 85..86 -> {
                drawCloud(h * 0.02f, scale = 0.88f)
                repeat(3) { n ->
                    drawCircle(snowColor, (s * 0.06f).coerceAtLeast(1.8f), Offset(w * (0.28f + n * 0.22f), h * (0.80f + (n % 2) * 0.09f)))
                }
            }
            code >= 95 -> {
                drawCloud(h * 0.02f, scale = 0.88f)
                val bolt = Path().apply {
                    moveTo(w * 0.52f, h * 0.62f)
                    lineTo(w * 0.40f, h * 0.80f)
                    lineTo(w * 0.50f, h * 0.80f)
                    lineTo(w * 0.44f, h * 0.98f)
                    lineTo(w * 0.62f, h * 0.75f)
                    lineTo(w * 0.51f, h * 0.75f)
                    close()
                }
                drawPath(bolt, sunColor)
            }
            code >= 51 -> {
                drawCloud(h * 0.02f, scale = 0.88f)
                val sw = (s * 0.075f).coerceAtLeast(1.5f)
                repeat(3) { n ->
                    drawLine(rainColor, Offset(w * (0.30f + n * 0.20f), h * 0.74f), Offset(w * (0.24f + n * 0.20f), h * 0.94f), sw, StrokeCap.Round)
                }
            }
            else -> drawCloud(h * 0.12f, scale = 0.96f)
        }
    }
}


internal enum class ClockPage(val title:String) { ROOT("Clock"), TIME("Time format"), DETAILS("Clock details"), WEATHER("Weather"), COLOR("Text color"), LAYOUT("Clock layout"), TYPEFACE("Clock typeface") }
@Composable internal fun ClockSettings(a:MainActivity,onBack:()->Unit,onContinue:(()->Unit)?=null,config:ClockConfig=a.clockConfig,onConfigChange:(ClockConfig)->Unit={a.updateClock(it)},source:String=a.weatherSource,place:WeatherPlace?=a.weatherPlace,onSelection:(String,WeatherPlace?)->Unit={mode,city->a.updateWeatherSelection(mode,city)},onCityPage:(()->Unit)?=null,weatherOverride:WeatherReading?=a.weather,staleOverride:Boolean=a.weatherError,widget:HomeItem?=null,backdrop:(@Composable BoxScope.()->Unit)?=null) {
 var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if(onContinue!=null)ClockPage.TIME else ClockPage.ROOT) }
 val pages=listOf(ClockPage.TIME,ClockPage.DETAILS,ClockPage.WEATHER,ClockPage.COLOR,ClockPage.LAYOUT,ClockPage.TYPEFACE)
 val c=config;var now by remember{mutableStateOf(Date())}
 val forecastPlace=if(source=="auto")a.deviceWeatherPlace?:place else place
 val previewItem=widget ?: a.items.firstOrNull { onContinue==null && it.kind=="clock" && it.page==0 }
 @Composable fun LiveFace(battery: Int){
  WidgetSpanPreview(previewItem?.w ?: 4, previewItem?.h ?: 2,a.columns,a.rows){
   ClockStyleFace(previewItem?.style ?: 0,now,battery,configOverride=c,weatherOverride=weatherOverride,placeOverride=forecastPlace,staleOverride=staleOverride,instanceScoped=true)
  }
 }
 LaunchedEffect(c.showSeconds) { while(true) { now=Date(); delay(clockRefreshDelay(c.showSeconds,System.currentTimeMillis())) } }
 fun back(){if(onContinue!=null){if(onCityPage!=null&&page==ClockPage.WEATHER){onBack();return};val i=pages.indexOf(page);if(i>0)page=pages[i-1]else onBack()}else if(page!=ClockPage.ROOT)page=ClockPage.ROOT else onBack()}
 FocusedTheme(a){FocusedPage(uiText(page.title),if(page==ClockPage.ROOT)uiText("Customize clock display and weather.")else "",onBack={back()},backdrop=backdrop,footer=if(onContinue==null)null else {{PremiumButton(if(page==pages.last())uiString(R.string.s_continue)else uiString(R.string.action_next),{if(onCityPage!=null&&page==ClockPage.WEATHER)onCityPage()else{val i=pages.indexOf(page);if(i==pages.lastIndex)onContinue()else page=pages[i+1]}})}}){
  if(onContinue!=null && page!=ClockPage.ROOT)CompactPreview{LiveFace(72)}
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=24.dp)) {
   if(onContinue==null && page!=ClockPage.ROOT) {
    WidgetSettingsPreview{LiveFace(72)}
    Spacer(Modifier.height(12.dp))
   }
   when(page){
    ClockPage.ROOT->{
     val colors = MaterialTheme.colorScheme
     val chrome = colors.onSurface
     val batteryPercent = remember(a) {
      a.getSystemService(android.os.BatteryManager::class.java)
       ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
       ?.takeIf { it in 0..100 } ?: -1
     }
     Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Surface(
       modifier = Modifier.fillMaxWidth().testTag("clock_controls_live_preview"),
       shape = RoundedCornerShape(24.dp),
       color = colors.surface,
       border = BorderStroke(1.dp, chrome.copy(alpha = if (a.highContrast) .32f else .13f))
      ) {
       Column(
        Modifier.fillMaxWidth().background(
         Brush.verticalGradient(listOf(chrome.copy(alpha = .09f), chrome.copy(alpha = .02f)))
        ).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
       ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
         SettingsNavGlyph(SettingsNavIcon.CLOCK, chrome.copy(alpha = .75f), Modifier.size(18.dp))
         Text(uiString(R.string.preview), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(126.dp), contentAlignment = Alignment.Center) {
         LiveFace(batteryPercent)
        }
       }
      }
      Column {
       NavigationCard(uiText(ClockPage.TIME.title),uiText("24-hour time, AM/PM, and seconds")) { page = ClockPage.TIME }
       NavigationCard(uiText(ClockPage.DETAILS.title),uiText("Date, city, and battery percentage")) { page = ClockPage.DETAILS }
       NavigationCard(uiText(ClockPage.WEATHER.title),uiText("Forecast location and temperature units")) { page = ClockPage.WEATHER }
      }
      Column {
       NavigationCard(uiText(ClockPage.COLOR.title),uiText("Clock tint and background opacity")) { page = ClockPage.COLOR }
       NavigationCard(uiText(ClockPage.LAYOUT.title),uiText("Alignment, scale, and spacing")) { page = ClockPage.LAYOUT }
       NavigationCard(uiText(ClockPage.TYPEFACE.title),uiText("Choose the font for the clock")) { page = ClockPage.TYPEFACE }
      }
     }
    }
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
