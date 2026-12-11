package com.kabirinvents.kabirlauncher

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

internal fun clockRefreshDelay(showSeconds: Boolean, nowMillis: Long): Long {
    val interval = if (showSeconds) 1_000L else 60_000L
    return interval - Math.floorMod(nowMillis, interval)
}

internal val weatherRefreshIntervals = listOf(5, 10, 30, 60)
internal fun normalizeWeatherRefresh(minutes: Int) = minutes.takeIf { it in weatherRefreshIntervals } ?: 10
internal fun normalizeWeatherSource(source: String) = if (source == "auto") "auto" else "manual"

internal fun clockTimeGroups(hours: String, minutes: String, seconds: String, showSeconds: Boolean): List<String> =
    if (showSeconds) listOf(hours, minutes, seconds) else listOf(hours, minutes)

internal fun clockDigitGroups(hours: String, minutes: String, seconds: String, showSeconds: Boolean): List<String> =
    clockTimeGroups(hours.padStart(2, ' '), minutes, seconds, showSeconds)

internal fun clockTimeDisplay(hours: String, minutes: String, seconds: String, showSeconds: Boolean, suffix: String = ""): String =
    hours + ":" + minutes + (if (showSeconds) ":$seconds" else "") + suffix

internal fun clockTextFitSizeSp(availableWidthDp: Float, timeText: String, fontScale: Float): Float =
    (availableWidthDp / (timeText.length.coerceAtLeast(1) * .62f) / fontScale.coerceAtLeast(.5f)).coerceAtLeast(8f)

@Immutable data class ClockConfig(
    val time24:Boolean=false,val leadingZero:Boolean=false,val showAmPm:Boolean=false,
    val showDate:Boolean=true,val showWeather:Boolean=true,val showCondition:Boolean=true,
    val showLocation:Boolean=false,val showBattery:Boolean=false,val fahrenheit:Boolean=false,
    val color:Int=0,val alignment:Int=1,val dateFormat:Int=0,
    val scale:Float=1f,val detailScale:Float=1f,val spacing:Float=2f,val opacity:Float=0f,
    val typeface:Int=0,val showSeconds:Boolean=false
) {
    fun toJson()=JSONObject().put("time24",time24).put("leadingZero",leadingZero).put("showAmPm",showAmPm)
        .put("showDate",showDate).put("showWeather",showWeather).put("showCondition",showCondition)
        .put("showLocation",showLocation).put("showBattery",showBattery).put("fahrenheit",fahrenheit)
        .put("color",color).put("alignment",alignment).put("dateFormat",dateFormat)
        .put("scale",scale).put("detailScale",detailScale).put("spacing",spacing).put("opacity",opacity)
        .put("typeface",typeface).put("showSeconds",showSeconds)
    companion object {
        fun fromJson(j:JSONObject)=ClockConfig(j.optBoolean("time24"),j.optBoolean("leadingZero"),j.optBoolean("showAmPm"),
            j.optBoolean("showDate",true),j.optBoolean("showWeather",true),j.optBoolean("showCondition",true),
            j.optBoolean("showLocation"),j.optBoolean("showBattery"),j.optBoolean("fahrenheit"),j.optInt("color").coerceIn(0,clockTextColors.lastIndex),
            j.optInt("alignment",1).coerceIn(0,2),j.optInt("dateFormat").coerceIn(0,2),
            j.optDouble("scale",1.0).toFloat().coerceIn(.7f,1.3f),j.optDouble("detailScale",1.0).toFloat().coerceIn(.8f,1.3f),
            j.optDouble("spacing",2.0).toFloat().coerceIn(2f,12f),j.optDouble("opacity",0.0).toFloat().coerceIn(0f,1f),
            j.optInt("typeface",0).coerceIn(0,clockTypefaceNames.lastIndex),j.optBoolean("showSeconds",false))
    }
}

internal val clockTypefaceNames = listOf("Follow KabirUI", "Sans serif", "Serif", "Monospace", "Cursive", "Geist Sans", "Geist Mono", "Inter", "Plus Jakarta Sans", "Space Grotesk", "Geist Pixel")

private val ClockGeistSans = FontFamily(Font(R.font.geist_sans_variable))
private val ClockGeistMono = FontFamily(Font(R.font.geist_mono_variable))
private val ClockInter = FontFamily(Font(R.font.inter_variable))
private val ClockPlusJakartaSans = FontFamily(Font(R.font.plus_jakarta_sans_variable))
private val ClockSpaceGrotesk = FontFamily(Font(R.font.space_grotesk_variable))
private val ClockGeistPixel = FontFamily(Font(R.font.geist_pixel_square))

@Composable internal fun clockTypeface(config: ClockConfig): FontFamily = when (config.typeface.coerceIn(0, clockTypefaceNames.lastIndex)) {
    1 -> FontFamily.SansSerif
    2 -> FontFamily.Serif
    3 -> FontFamily.Monospace
    4 -> FontFamily.Cursive
    5 -> ClockGeistSans
    6 -> ClockGeistMono
    7 -> ClockInter
    8 -> ClockPlusJakartaSans
    9 -> ClockSpaceGrotesk
    10 -> ClockGeistPixel
    else -> LocalKabirFont.current
}
@Immutable data class WeatherWidgetSettings(
    val place:WeatherPlace?=null,val fahrenheit:Boolean=false,
    val showHourlyForecast:Boolean=true,val showMetrics:Boolean=true,val source:String="manual"
) {
    fun toJson()=JSONObject().put("fahrenheit",fahrenheit).put("place",place?.toJson())
        .put("showHourlyForecast",showHourlyForecast).put("showMetrics",showMetrics).put("source",source)
    companion object {
        fun fromJson(value:String,fallback:WeatherWidgetSettings):WeatherWidgetSettings=runCatching {
            val json=JSONObject(value)
            WeatherWidgetSettings(
                json.optJSONObject("place")?.let(WeatherPlace::fromJson),json.optBoolean("fahrenheit",fallback.fahrenheit),
                json.optBoolean("showHourlyForecast",fallback.showHourlyForecast),json.optBoolean("showMetrics",fallback.showMetrics),
                normalizeWeatherSource(json.optString("source","manual"))
            )
        }.getOrDefault(fallback)
    }
}
@Immutable data class ClockWidgetSettings(val config:ClockConfig=ClockConfig(),val source:String="manual",val place:WeatherPlace?=null) {
    fun toJson()=JSONObject().put("config",config.toJson()).put("source",source).put("place",place?.toJson())
    companion object {
        fun fromJson(value:String,fallback:ClockWidgetSettings):ClockWidgetSettings=runCatching {
            val json=JSONObject(value)
            ClockWidgetSettings(ClockConfig.fromJson(json.optJSONObject("config")?:fallback.config.toJson()),normalizeWeatherSource(json.optString("source","manual")),
                json.optJSONObject("place")?.let(WeatherPlace::fromJson))
        }.getOrDefault(fallback)
    }
}
@Immutable data class WeatherPlace(val name:String,val latitude:Double,val longitude:Double,val detail:String="") {
    fun toJson()=JSONObject().put("name",name).put("latitude",latitude).put("longitude",longitude).put("detail",detail)
    companion object { fun fromJson(j:JSONObject)=WeatherPlace(j.getString("name"),j.getDouble("latitude"),j.getDouble("longitude"),j.optString("detail")) }
}
@Immutable data class WeatherHour(val timeMillis:Long,val celsius:Double,val code:Int)
@Immutable data class WeatherReading(
    val celsius:Double,val code:Int,val updated:Long,
    val humidity:Int=0,val cloudCover:Int=0,val precipitationMm:Double=0.0,
    val windSpeedKph:Double=0.0,val windDirection:Int=0,val windGustKph:Double=0.0,
    val sunriseMillis:Long=0L,val sunsetMillis:Long=0L,val timezone:String="",val rainSoon:Boolean=false,val rainChancePercent:Int?=null,
    val nextHours:List<WeatherHour> = emptyList()
) {
    fun temperature(fahrenheit:Boolean)="${(if(fahrenheit)celsius*9/5+32 else celsius).roundToInt()}°${if(fahrenheit)"F" else "C"}"
    fun localTime(millis:Long):String?=if(millis<=0L)null else java.text.SimpleDateFormat("h:mm a",java.util.Locale.getDefault()).apply{timeZone=java.util.TimeZone.getTimeZone(timezone.ifBlank{"UTC"})}.format(java.util.Date(millis))
    fun localHour(millis:Long):String?=if(millis<=0L)null else java.text.SimpleDateFormat("ha",java.util.Locale.getDefault()).apply{timeZone=java.util.TimeZone.getTimeZone(timezone.ifBlank{"UTC"})}.format(java.util.Date(millis)).lowercase(java.util.Locale.getDefault())
    val windDirectionLabel:String get()=listOf("N","NE","E","SE","S","SW","W","NW")[(kotlin.math.round(windDirection/45.0).toInt())%8]
    val condition:String get()=when(code){0->"Clear sky";1,2->"Partly cloudy";3->"Cloudy";45,48->"Fog";in 51..57->"Drizzle";in 61..67, in 80..82->"Rain";in 71..77,85,86->"Snow";in 95..99->"Thunderstorms";else->"Weather"}
}
internal object WeatherService {
    private fun json(address:String):JSONObject {
        val connection=URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout=7000;connection.readTimeout=7000
        return try {check(connection.responseCode==200);connection.inputStream.bufferedReader().use{JSONObject(it.readText())}}
        finally{connection.disconnect()}
    }
    fun search(query:String):List<WeatherPlace> {
        val array=json("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(query,"UTF-8")}&count=5&language=en&format=json").optJSONArray("results")?:return emptyList()
        return (0 until array.length()).map{index->val j=array.getJSONObject(index);WeatherPlace(j.getString("name"),j.getDouble("latitude"),j.getDouble("longitude"),listOf(j.optString("admin1"),j.optString("country")).filter{it.isNotBlank()}.distinct().joinToString(", "))}
    }
    fun cached(context:Context,place:WeatherPlace):WeatherReading? {
        val prefs=context.getSharedPreferences("weather_cache",Context.MODE_PRIVATE)
        val key="${place.latitude},${place.longitude}"
        return runCatching{JSONObject(prefs.getString(key,null)?:return@runCatching null).let{json->
            val forecast=json.optJSONArray("nextHours")
            val hours=if(forecast==null)emptyList() else (0 until forecast.length()).mapNotNull{index->runCatching{forecast.getJSONObject(index).let{WeatherHour(it.getLong("time"),it.getDouble("temperature"),it.getInt("code"))}}.getOrNull()}
            WeatherReading(json.getDouble("temperature"),json.getInt("code"),json.getLong("updated"),json.optInt("humidity"),json.optInt("cloudCover"),json.optDouble("precipitation"),json.optDouble("windSpeed"),json.optInt("windDirection"),json.optDouble("windGust"),json.optLong("sunrise"),json.optLong("sunset"),json.optString("timezone"),json.optBoolean("rainSoon"),json.optInt("rainChancePercent",-1).takeIf{chance->chance in 0..100},hours)
        }}.getOrNull()
    }
    fun current(context:Context,place:WeatherPlace,refreshAfterMs:Long=15*60*1000L):WeatherReading? {
        val prefs=context.getSharedPreferences("weather_cache",Context.MODE_PRIVATE)
        val key="${place.latitude},${place.longitude}"
        val cached=cached(context,place)
        if(cached!=null && System.currentTimeMillis()-cached.updated<refreshAfterMs)return cached
        return try {
            val response=json("https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}&current=temperature_2m,weather_code,relative_humidity_2m,cloud_cover,precipitation,wind_speed_10m,wind_direction_10m,wind_gusts_10m&hourly=temperature_2m,weather_code,precipitation,precipitation_probability&forecast_days=2&daily=sunrise,sunset&timezone=auto")
            val j=response.getJSONObject("current");val daily=response.optJSONObject("daily")
            fun epoch(field:String):Long=runCatching{val value=daily?.optJSONArray(field)?.optString(0)?:return@runCatching 0L;val format=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm",java.util.Locale.US).apply{timeZone=java.util.TimeZone.getTimeZone(response.optString("timezone","UTC"))};format.parse(value)?.time?:0L}.getOrDefault(0L)
            val now=System.currentTimeMillis()
            val hourly=response.optJSONObject("hourly");val times=hourly?.optJSONArray("time");val amounts=hourly?.optJSONArray("precipitation");val probabilities=hourly?.optJSONArray("precipitation_probability")
            val hourlyTemps=hourly?.optJSONArray("temperature_2m");val hourlyCodes=hourly?.optJSONArray("weather_code")
            val nextHourIndex=runCatching{
                val format=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm",java.util.Locale.US).apply{timeZone=java.util.TimeZone.getTimeZone(response.optString("timezone","UTC"))}
                (0 until (times?.length()?:0)).firstOrNull{(format.parse(times!!.getString(it))?.time?:0L)>=now}
            }.getOrNull()
            val rainChance=nextHourIndex?.let{probabilities?.optInt(it,-1)?.takeIf{chance->chance in 0..100}}
            val rainSoon=runCatching{
                val first=nextHourIndex?:return@runCatching false
                (first until minOf(first+2,times?.length()?:0)).any{(amounts?.optDouble(it)?:0.0)>=.2||(probabilities?.optInt(it)?:0)>=55}
            }.getOrDefault(false)
            val forecastFormat=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm",java.util.Locale.US).apply{timeZone=java.util.TimeZone.getTimeZone(response.optString("timezone","UTC"))}
            val nextHours=nextHourIndex?.let{first->(first until minOf(first+8,times?.length()?:0)).mapNotNull{index->runCatching{
                val at=forecastFormat.parse(times!!.getString(index))?.time?:return@runCatching null
                val temp=hourlyTemps?.optDouble(index,Double.NaN)?:Double.NaN
                if(!temp.isFinite())null else WeatherHour(at,temp,hourlyCodes?.optInt(index)?:0)
            }.getOrNull()}}?:emptyList()
            val result=WeatherReading(j.getDouble("temperature_2m"),j.getInt("weather_code"),now,j.optInt("relative_humidity_2m"),j.optInt("cloud_cover"),j.optDouble("precipitation"),j.optDouble("wind_speed_10m"),j.optInt("wind_direction_10m"),j.optDouble("wind_gusts_10m"),epoch("sunrise"),epoch("sunset"),response.optString("timezone"),rainSoon,rainChance,nextHours)
            val hoursJson=org.json.JSONArray().apply{result.nextHours.forEach{put(JSONObject().put("time",it.timeMillis).put("temperature",it.celsius).put("code",it.code))}}
            prefs.edit().putString(key,JSONObject().put("temperature",result.celsius).put("code",result.code).put("updated",result.updated).put("humidity",result.humidity).put("cloudCover",result.cloudCover).put("precipitation",result.precipitationMm).put("windSpeed",result.windSpeedKph).put("windDirection",result.windDirection).put("windGust",result.windGustKph).put("sunrise",result.sunriseMillis).put("sunset",result.sunsetMillis).put("timezone",result.timezone).put("rainSoon",result.rainSoon).put("rainChancePercent",result.rainChancePercent?:-1).put("nextHours",hoursJson).toString()).apply()
            result
        }catch(_:Exception){cached}
    }
}
