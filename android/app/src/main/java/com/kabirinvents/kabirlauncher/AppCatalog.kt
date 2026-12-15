package com.kabirinvents.kabirlauncher

import android.content.*
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

import java.util.concurrent.ConcurrentHashMap

enum class AppCategory(val title: String) {
    COMMUNICATION("Contacts & Chat"),
    MEDIA("Media"),
    GAMES("Games"),
    UTILITIES("Utilities"),
    ALL("All Apps")
}

@Immutable data class DeviceApp(val key:String,val label:String,val category:Int=-1) {
    fun appCategory(): AppCategory {
        val c = category
        if (c == 0) return AppCategory.GAMES
        if (c in 1..3 || c == 5) return AppCategory.MEDIA
        if (c == 4) return AppCategory.COMMUNICATION
        if (c in 6..8) return AppCategory.UTILITIES
        if(label.equals("X",true)||key.startsWith("com.twitter.android/"))return AppCategory.COMMUNICATION
        val l = (label + " " + key).lowercase()
        return when {
            l.containsAny("game", "puzzle", "arcade", "chess") -> AppCategory.GAMES
            l.containsAny("chat", "message", "mail", "whatsapp", "telegram", "social", "phone", "contact", "call", "insta", "face", "tweet", "meet") -> AppCategory.COMMUNICATION
            l.containsAny("music", "video", "media", "player", "photo", "gallery", "camera", "tube", "spotify", "tv", "stream", "fm") -> AppCategory.MEDIA
            else -> AppCategory.UTILITIES
        }
    }
    private fun String.containsAny(vararg terms: String) = terms.any { this.contains(it) }
}

/** Process-wide catalog. Decode once on a worker; home resumes never reload icons. */
object AppCatalog {
    var apps by mutableStateOf<List<DeviceApp>>(emptyList()); private set
    var isLoading by mutableStateOf(true); private set
    var isError by mutableStateOf(false); private set
    private val worker=Executors.newSingleThreadExecutor()
    private val loading=AtomicBoolean(false)
    private var loaded=false
    private val reloadPending=AtomicBoolean(false)
    private fun cacheKey(key:String,pack:String,unmasked:Boolean)="$pack|$unmasked|$key|${if(pack.isNotBlank())java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).format(java.util.Date())else ""}"
    private val iconCache = object: android.util.LruCache<String, ImageBitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key:String,value:ImageBitmap)=value.width*value.height*4
    }

    fun getCachedIcon(key: String, pack: String = "", unmasked: Boolean = false): ImageBitmap? = iconCache.get(cacheKey(key,pack,unmasked))

    private val customIconCache = object : android.util.LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    fun getCachedCustomIcon(uri: String): ImageBitmap? = customIconCache.get(uri)

    fun loadCustomIcon(context:Context,uri:String):ImageBitmap? {
        getCachedCustomIcon(uri)?.let { return it }
        return try{
        val parsed=android.net.Uri.parse(uri)
        val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
        context.contentResolver.openInputStream(parsed)?.use{android.graphics.BitmapFactory.decodeStream(it,null,bounds)}
        val sample=if(bounds.outWidth>0 && bounds.outHeight>0){var value=1;while(bounds.outWidth/value>384 || bounds.outHeight/value>384)value*=2;value}else 1
        val bitmap=context.contentResolver.openInputStream(parsed)?.use{android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.ARGB_8888})}
        bitmap?.prepareToDraw()
        bitmap?.asImageBitmap()?.also { customIconCache.put(uri, it) }
        }catch(_:Exception){null}
    }

    
    fun loadIcon(context: Context, key: String, pack: String = "", unmasked: Boolean = false): ImageBitmap? {
        val cacheKey = cacheKey(key,pack,unmasked)
        iconCache.get(cacheKey)?.let { return it }
        return try {
            val cn = ComponentName.unflattenFromString(key) ?: return null
            val pm = context.packageManager
            val original = pm.getActivityIcon(cn)
            val drawable = IconPacks.drawable(context, pack, key, original) ?: original
            val bitmap = if(unmasked && android.os.Build.VERSION.SDK_INT >= 26 && drawable is android.graphics.drawable.AdaptiveIconDrawable) {
                Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888).also { image ->
                    val canvas = android.graphics.Canvas(image)
                    drawable.background?.let { it.setBounds(0,0,192,192);it.draw(canvas) }
                    drawable.foreground?.let { it.setBounds(-48,-48,240,240);it.draw(canvas) }
                }
            } else drawable.toBitmap(192,192,Bitmap.Config.ARGB_8888)
            bitmap.prepareToDraw()
            val icon = bitmap.asImageBitmap()
            iconCache.put(cacheKey, icon)
            icon
        } catch (e: Exception) { null }
    }

    fun load(context:Context,force:Boolean=false) {
        if(loaded && !force)return
        if(!loading.compareAndSet(false,true)){if(force)reloadPending.set(true);return}
        if(force){iconCache.evictAll();IconPacks.invalidate()}
        isLoading = true
        isError = false
        val app=context.applicationContext
        worker.execute {
            try {
                val deviceApps=queryLauncherApps(app)
                val result = deviceApps
                Handler(Looper.getMainLooper()).post {apps=result;loaded=true;isLoading=false;isError=false;loading.set(false);if(reloadPending.getAndSet(false))load(app,true)}
                // Warm both unmasked (round/squircle) and legacy icon variants on the catalog worker before the first drawer gesture.
                result.forEach {
                    loadIcon(app, it.key, unmasked = true)
                    loadIcon(app, it.key, unmasked = false)
                }
            } catch(_:Exception) {
                Handler(Looper.getMainLooper()).post { isError=true; isLoading=false; loading.set(false);if(reloadPending.getAndSet(false))load(app,true) }
            }
        }
    }
}

/** Read launcher activities directly from PackageManager. Call off the main thread. */
internal fun queryLauncherApps(context: Context): List<DeviceApp> {
    val app = context.applicationContext
    val pm = app.packageManager
    return pm.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        PackageManager.MATCH_ALL,
    ).asSequence()
        .filter { it.activityInfo.packageName != app.packageName }
        .map {
            DeviceApp(
                ComponentName(it.activityInfo.packageName, it.activityInfo.name).flattenToString(),
                it.loadLabel(pm).toString(),
                if (android.os.Build.VERSION.SDK_INT >= 26) it.activityInfo.applicationInfo.category else -1,
            )
        }
        .distinctBy { it.key }
        .sortedBy { it.label.lowercase() }
        .toList()
}
