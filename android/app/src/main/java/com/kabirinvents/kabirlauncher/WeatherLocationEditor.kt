package com.kabirinvents.kabirlauncher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.math.round

@Composable internal fun WeatherLocationEditor(
 a:MainActivity,
 source:String=a.weatherSource,
 place:WeatherPlace?=a.weatherPlace,
 onSelection:(String,WeatherPlace?)->Unit={mode,city->a.updateWeatherSelection(mode,city)},
 refreshMinutes:Int=a.weatherRefreshMinutes,
 onRefresh:(Int)->Unit={a.updateWeatherRefresh(it)},
 cityOnly:Boolean=false
) {
 val scope=rememberCoroutineScope()
 val keyboard=LocalSoftwareKeyboardController.current
 var query by rememberSaveable{mutableStateOf("")}
 var cities by remember{mutableStateOf<List<WeatherPlace>>(emptyList())}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf<String?>(null)}
 var locating by remember{mutableStateOf(false)}
 var locationError by remember{mutableStateOf<Int?>(null)}
 var locationJob by remember{mutableStateOf<Job?>(null)}
 val selectPlace by rememberUpdatedState(onSelection)
 val manualPlace by rememberUpdatedState(place)
 fun locate(){
  if(locating)return
  locating=true
  locationError=null
  keyboard?.hide()
  locationJob=scope.launch{
   try{
    val nearby=DeviceWeatherLocation.resolve(a)
    if(nearby==null){
     if(hasWeatherLocationPermission(a)){
      selectPlace("auto",manualPlace)
      a.weatherRefreshRequest++
      cities=emptyList()
      query=""
      error=null
     }
     locationError=R.string.weather_device_location_unavailable
    }else{
     a.deviceWeatherPlace=nearby
     selectPlace("auto",manualPlace)
     a.weatherRefreshRequest++
     cities=emptyList()
     query=""
     error=null
    }
   }finally{locating=false}
  }
 }
 val requestLocation=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){grants->
  if(grants.values.any{it} || hasWeatherLocationPermission(a))locate()
  else locationError=R.string.weather_device_location_denied
 }
 DisposableEffect(a){
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)locationJob?.cancel()}
  a.lifecycle.addObserver(observer)
  onDispose{a.lifecycle.removeObserver(observer);locationJob?.cancel()}
 }
 fun runSearch(){
  val clean=query.trim()
  if(clean.length<2||busy||locating)return
  keyboard?.hide()
  scope.launch{busy=true;error=null;cities=emptyList();try{cities=withContext(Dispatchers.IO){WeatherService.search(clean)};if(cities.isEmpty())error="No cities found. Try including the country."}catch(e:CancellationException){throw e}catch(_:Exception){error="City search failed. Check your connection and try again."}finally{busy=false}}
 }
 Text(uiString(R.string.weather_location_heading),fontSize=15.sp,modifier=Modifier.padding(top=16.dp,bottom=6.dp))
 val auto=source=="auto"
 val displayPlace=if(auto)a.deviceWeatherPlace?:DeviceWeatherLocation.cached(a)?:place else place
 displayPlace?.let{Text(it.name,fontSize=14.sp,modifier=Modifier.padding(bottom=8.dp))}
 fun useLocation(){
   locationError=null
   if(hasWeatherLocationPermission(a))locate()
   else requestLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
 }
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
  FilterChip(auto,onClick={if(!auto){if(cityOnly)selectPlace("auto",place) else useLocation()}},enabled=!busy&&!locating,label={Text(uiString(R.string.weather_location_auto))})
  FilterChip(!auto,onClick={if(auto){selectPlace("manual",place);locationError=null}},enabled=!locating,label={Text(uiString(R.string.weather_location_manual))})
 }
 Text(uiString(R.string.weather_device_location_details),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp,bottom=8.dp))
 if(!cityOnly){
 if(auto||locating)PremiumButton(
  uiString(if(locating)R.string.weather_finding_device_location else R.string.weather_retry_location),
  {useLocation()},enabled=!locating,secondary=true
 )
 locationError?.let{Text(uiString(it),fontSize=13.sp,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(bottom=8.dp))}
 Text(uiString(R.string.weather_refresh_interval),fontSize=14.sp,modifier=Modifier.padding(top=8.dp))
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
  weatherRefreshIntervals.forEach{minutes->
   FilterChip(minutes==refreshMinutes,onClick={onRefresh(minutes)},label={
    Text(if(minutes==60)uiString(R.string.weather_refresh_hour) else uiString(R.string.weather_refresh_minutes,minutes))
   })
  }
 }
 }
 if(!auto){
 OutlinedTextField(
  value=query,
  onValueChange={query=it.take(100);error=null;locationError=null},
  singleLine=true,
  label={Text(uiString(R.string.enter_a_city))},
  keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
  keyboardActions=KeyboardActions(onSearch={runSearch()}),
  trailingIcon={if(query.isNotBlank())PineGlassIconButton(onClick={query="";error=null},modifier=Modifier.semantics{contentDescription=uiString(R.string.clear_city_search)}){CloseGlyph(color=MaterialTheme.colorScheme.onSurfaceVariant,size=13.dp)}},
  modifier=Modifier.fillMaxWidth().padding(vertical=8.dp)
 )
 PremiumButton(if(busy)"Searching…"else"Search cities",{runSearch()},enabled=query.trim().length>=2&&!busy&&!locating)
 if(!locating)cities.forEach{city->NavigationCard(city.name,city.detail){selectPlace("manual",city);cities=emptyList();query="";locationError=null}}
 error?.let{Text(uiText(it),fontSize=13.sp,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=12.dp))}
 }
 Text(uiString(R.string.weather_data_and_city_search_open_meteo),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(vertical=16.dp))
}

private fun Context.hasPermission(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

internal fun hasWeatherLocationPermission(context: Context) = context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ||
    context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)

internal object DeviceWeatherLocation {
    private const val CACHE_KEY = "device_weather_place_cache"
    private const val FAST_FIX_MAX_AGE_MS = 10 * 60 * 1000L
    private const val FALLBACK_FIX_MAX_AGE_MS = 6 * 60 * 60 * 1000L
    private val mutex = Mutex()
    private var recentPlace: WeatherPlace? = null
    private var recentTime = -30_000L

    fun cached(context: Context): WeatherPlace? =
        recentPlace ?: loadCached(context)?.also { recentPlace = it }

    private fun loadCached(context: Context): WeatherPlace? = runCatching {
        val raw = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(CACHE_KEY, null) ?: return@runCatching null
        WeatherPlace.fromJson(JSONObject(raw))
    }.getOrNull()

    private fun saveCached(context: Context, place: WeatherPlace) {
        runCatching {
            context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putString(CACHE_KEY, place.toJson().toString())
                .apply()
        }
    }

    suspend fun resolve(context: Context, maxAgeMillis: Long = 15_000L): WeatherPlace? = mutex.withLock {
        if (!hasWeatherLocationPermission(context)) return@withLock null
        val cachedPlace = recentPlace ?: loadCached(context)?.also { recentPlace = it }
        if (cachedPlace != null && recentTime >= 0L && SystemClock.elapsedRealtime() - recentTime < maxAgeMillis) {
            return@withLock cachedPlace
        }
        val location = withTimeoutOrNull(22_000L) {
            currentWeatherLocation(context, FAST_FIX_MAX_AGE_MS, FALLBACK_FIX_MAX_AGE_MS)
        } ?: return@withLock cachedPlace
        val latitude = round(location.latitude * 20.0) / 20.0
        val longitude = round(location.longitude * 20.0) / 20.0
        val label = cachedPlace?.takeIf {
            it.latitude == latitude && it.longitude == longitude && it.name != context.getString(R.string.weather_nearby_location)
        }?.name
            ?: nearestCity(context, latitude, longitude)
            ?: context.getString(R.string.weather_nearby_location)
        WeatherPlace(label, latitude, longitude).also {
            recentPlace = it
            recentTime = SystemClock.elapsedRealtime()
            saveCached(context, it)
        }
    }
}

private suspend fun currentWeatherLocation(
    context: Context,
    fastFixMaxAgeMs: Long,
    fallbackFixMaxAgeMs: Long
): Location? = coroutineScope {
    val manager = context.getSystemService(LocationManager::class.java) ?: return@coroutineScope null
    if (!LocationManagerCompat.isLocationEnabled(manager)) return@coroutineScope null
    val precise = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val providers = manager.getProviders(true).filter {
        it == "fused" || it == LocationManager.NETWORK_PROVIDER || (precise && it == LocationManager.GPS_PROVIDER)
    }
    val lastKnownProviders = buildList {
        addAll(providers)
        if (LocationManager.PASSIVE_PROVIDER !in this) add(LocationManager.PASSIVE_PROVIDER)
    }
    val recent = lastKnownProviders.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.elapsedRealtimeNanos }
    val lastFixAge = recent?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000L }
    if (lastFixAge != null && lastFixAge in 0..fastFixMaxAgeMs) return@coroutineScope recent
    if (providers.isEmpty()) {
        return@coroutineScope recent?.takeIf { lastFixAge != null && lastFixAge in 0..fallbackFixMaxAgeMs }
    }
    val results = kotlinx.coroutines.channels.Channel<Location?>(providers.size)
    val requests = providers.map { provider ->
        launch {
            val location = withTimeoutOrNull(20_000L) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                try {
                    LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) {
                        continuation.resume(it)
                    }
                } catch (_: SecurityException) {
                    continuation.resume(null)
                } catch (_: IllegalArgumentException) {
                    continuation.resume(null)
                }
            }
            }
            results.send(location)
        }
    }
    try {
        repeat(providers.size) { results.receive()?.let { return@coroutineScope it } }
        recent?.takeIf { lastFixAge != null && lastFixAge in 0..fallbackFixMaxAgeMs }
    } finally {
        requests.forEach { it.cancel() }
        results.cancel()
    }
}

@Suppress("DEPRECATION")
private suspend fun nearestCity(context: Context, latitude: Double, longitude: Double): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context)
    return try {
        val addresses = withTimeoutOrNull(4_000L) {
            if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine<List<android.location.Address>> { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) = continuation.resume(addresses)
                        override fun onError(errorMessage: String?) = continuation.resume(emptyList())
                    })
                }
            } else {
                runInterruptible(Dispatchers.IO) { geocoder.getFromLocation(latitude, longitude, 1).orEmpty() }
            }
        }
        addresses?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
