package com.kabirinvents.kabirlauncher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.min

@androidx.compose.runtime.Immutable
internal data class MusicWidgetSettings(
    val playerPackage:String?=null,
    val showArtwork:Boolean=true,
    val showProgress:Boolean=true,
    val glassStrength:Float=.48f
) {
    fun toJson()=JSONObject().put("playerPackage",playerPackage).put("showArtwork",showArtwork)
        .put("showProgress",showProgress).put("glassStrength",glassStrength)
    companion object {
        fun fromJson(value:String):MusicWidgetSettings=runCatching{
            val json=JSONObject(value)
            MusicWidgetSettings(json.optString("playerPackage").takeIf{it.isNotBlank()},json.optBoolean("showArtwork",true),json.optBoolean("showProgress",true),json.optDouble("glassStrength",.48).toFloat().coerceIn(.15f,.85f))
        }.getOrDefault(MusicWidgetSettings())
    }
}

@androidx.compose.runtime.Immutable
internal data class MusicSessionSnapshot(
    val packageName:String,
    val title:String,
    val artist:String,
    val album:String,
    val artwork:ImageBitmap?,
    val durationMs:Long,
    val positionMs:Long,
    val playbackSpeed:Float,
    val playing:Boolean,
    val canSeek:Boolean,
    val canNext:Boolean,
    val canPrevious:Boolean,
    val artTintArgb:Int=0xFF80A998.toInt(),
    val sampledAtMs:Long=System.currentTimeMillis()
) {
    fun currentPosition(now:Long=System.currentTimeMillis()):Long {
        val estimated=if(playing)(positionMs+(now-sampledAtMs).coerceAtLeast(0)*playbackSpeed).toLong() else positionMs
        return estimated.coerceIn(0,durationMs.takeIf{it>0}?:Long.MAX_VALUE)
    }
}

/** Process-local media data and transport bridge. Media metadata and cover art are never persisted. */
internal object MusicPlaybackRepository {
    var sessions by mutableStateOf<List<MusicSessionSnapshot>>(emptyList())
        private set
    var accessVersion by mutableStateOf(0)
        private set
    private val controllers=linkedMapOf<String,MediaController>()
    private val callbacks=linkedMapOf<String,Pair<MediaController,MediaController.Callback>>()
    private val uiHandler=Handler(Looper.getMainLooper())
    private val artworkWorker=Executors.newSingleThreadExecutor()
    private val requestedFallbacks=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile private var preferredPackage:String?=null

    fun notificationAccessGranted(context:Context):Boolean=runCatching{
        if(android.os.Build.VERSION.SDK_INT>=27)
            context.getSystemService(android.app.NotificationManager::class.java)?.isNotificationListenerAccessGranted(ComponentName(context,LauncherNotificationService::class.java))==true
        else Settings.Secure.getString(context.contentResolver,"enabled_notification_listeners")?.split(':')?.any{it==ComponentName(context,LauncherNotificationService::class.java).flattenToString()}==true
    }.getOrDefault(false)

    fun accessChanged(){accessVersion++}

    @Synchronized fun replaceControllers(active:List<MediaController>,context:Context?=null) {
        val fresh=active.distinctBy{it.sessionToken}
        val activeTokens=fresh.map{it.sessionToken}.toSet()
        callbacks.toList().filter{it.second.first.sessionToken !in activeTokens}.forEach{(key,pair)->runCatching{pair.first.unregisterCallback(pair.second)};callbacks.remove(key)}
        controllers.clear();fresh.forEach{controller->controllers[controller.packageName]=controller
            val key=controller.sessionToken.hashCode().toString()
            if(key !in callbacks){val callback=object:MediaController.Callback(){override fun onPlaybackStateChanged(state:PlaybackState?){refreshController(controller)};override fun onMetadataChanged(metadata:MediaMetadata?){refreshController(controller)};override fun onSessionDestroyed(){forget(controller)}};callbacks[key]=controller to callback;runCatching{controller.registerCallback(callback,uiHandler)}}
        }
        sessions=fresh.mapNotNull(::snapshot)
        preferredPackage=sessions.firstOrNull{it.playing}?.packageName?:sessions.firstOrNull()?.packageName?:preferredPackage
        preferredPackage?.let{context?.getSharedPreferences("music_widget",Context.MODE_PRIVATE)?.edit()?.putString("last_player_package",it)?.apply()}
        val metadata=fresh.mapNotNull{controller->controller.metadata?.let{controller.packageName to it}}
        metadata.forEach{(pkg,meta)->decodeArtwork(pkg,meta)}
    }

    @Synchronized fun clear(){callbacks.values.forEach{(controller,callback)->runCatching{controller.unregisterCallback(callback)}};callbacks.clear();controllers.clear();sessions=emptyList()}

    @Synchronized private fun forget(controller:MediaController){controllers.remove(controller.packageName);val key=controller.sessionToken.hashCode().toString();callbacks.remove(key)?.let{runCatching{controller.unregisterCallback(it.second)}};replaceControllers(controllers.values.toList())}

    @Synchronized fun refreshController(controller:MediaController) {
        val current=controllers.values.toMutableList()
        if(current.none{it.sessionToken==controller.sessionToken})current.add(controller)
        replaceControllers(current)
    }

    private fun snapshot(controller:MediaController):MusicSessionSnapshot? {
        val metadata=controller.metadata?:return null
        val title=metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().ifBlank{metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty()}
        val artist=metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty().ifBlank{metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty()}
        val state=controller.playbackState
        val currentArtwork=sessions.firstOrNull{it.packageName==controller.packageName}?.artwork
        val currentTint=sessions.firstOrNull{it.packageName==controller.packageName}?.artTintArgb?:0xFF80A998.toInt()
        val actionMask=state?.actions?:0L
        return MusicSessionSnapshot(controller.packageName,title.ifBlank{"Unknown track"},artist,
            metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),currentArtwork,
            metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),state?.position?.coerceAtLeast(0)?:0,
            state?.playbackSpeed?:0f,state?.state==PlaybackState.STATE_PLAYING || state?.state==PlaybackState.STATE_BUFFERING,
            actionMask and PlaybackState.ACTION_SEEK_TO!=0L,actionMask and PlaybackState.ACTION_SKIP_TO_NEXT!=0L,
            actionMask and PlaybackState.ACTION_SKIP_TO_PREVIOUS!=0L,currentTint)
    }

    private fun decodeArtwork(packageName:String,metadata:MediaMetadata) {
        val source=runCatching{metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)?:metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?:metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)}.getOrNull()?:return
        artworkWorker.execute{
            val imageAndTint=bitmapToUiAsset(source)?:return@execute
            uiHandler.post{
                synchronized(this){
                    if(controllers[packageName]?.metadata===metadata){
                        sessions=sessions.map{if(it.packageName==packageName)it.copy(artwork=imageAndTint.first,artTintArgb=imageAndTint.second)else it}
                    }
                }
            }
        }
    }

    fun updateNotificationArtwork(active:Array<StatusBarNotification>,context:Context){
        val targets=sessions.filter{it.artwork==null}
        targets.forEach{target->
            val notification=active.filter{it.packageName==target.packageName}.maxByOrNull{it.postTime}?:return@forEach
            if(notification.notification.category!=android.app.Notification.CATEGORY_TRANSPORT)return@forEach
            val icon=runCatching{notification.notification.getLargeIcon()}.getOrNull()?:return@forEach
            val requestKey="${target.packageName}|${target.title}|${target.durationMs}"
            if(!requestedFallbacks.add(requestKey))return@forEach
            artworkWorker.execute{
                val asset=runCatching{icon.loadDrawable(context)?.toBitmap(512,512,Bitmap.Config.ARGB_8888)?.let(::bitmapToUiAsset)}.getOrNull()?:return@execute
                uiHandler.post{synchronized(this){sessions=sessions.map{if(it.packageName==target.packageName&&it.title==target.title&&it.artwork==null)it.copy(artwork=asset.first,artTintArgb=asset.second)else it}}}
            }
        }
    }

    private fun bitmapToUiAsset(source:Bitmap):Pair<ImageBitmap,Int>?=runCatching{
        val longest=maxOf(source.width,source.height)
        val factor=min(1f,512f/longest.coerceAtLeast(1))
        val scaled=if(factor<1f)Bitmap.createScaledBitmap(source,(source.width*factor).toInt().coerceAtLeast(1),(source.height*factor).toInt().coerceAtLeast(1),true)else source
        var red=0L;var green=0L;var blue=0L;var count=0L
        val strideX=(scaled.width/16).coerceAtLeast(1);val strideY=(scaled.height/16).coerceAtLeast(1)
        for(y in 0 until scaled.height step strideY)for(x in 0 until scaled.width step strideX){val pixel=scaled.getPixel(x,y);if(android.graphics.Color.alpha(pixel)>80){red+=android.graphics.Color.red(pixel);green+=android.graphics.Color.green(pixel);blue+=android.graphics.Color.blue(pixel);count++}}
        val tint=if(count>0)android.graphics.Color.rgb((red/count).toInt(),(green/count).toInt(),(blue/count).toInt())else 0xFF80A998.toInt()
        scaled.asImageBitmap() to tint
    }.getOrNull()

    fun select(settings:MusicWidgetSettings):MusicSessionSnapshot? {
        val available=sessions
        val pin=settings.playerPackage
        return if(pin!=null)available.firstOrNull{it.packageName==pin}
        else available.firstOrNull{it.playing}?:available.firstOrNull()
    }

    fun lastPlayerPackage(context:Context):String?=preferredPackage?:context.getSharedPreferences("music_widget",Context.MODE_PRIVATE).getString("last_player_package",null)

    fun playPause(packageName:String) { control(packageName){controller,state->if(state?.state==PlaybackState.STATE_PLAYING||state?.state==PlaybackState.STATE_BUFFERING)controller.transportControls.pause()else controller.transportControls.play()} }
    fun next(packageName:String) { control(packageName){controller,_->controller.transportControls.skipToNext()} }
    fun previous(packageName:String) { control(packageName){controller,_->controller.transportControls.skipToPrevious()} }
    fun seek(packageName:String,positionMs:Long) { control(packageName){controller,_->controller.transportControls.seekTo(positionMs.coerceAtLeast(0))} }
    private inline fun control(packageName:String,action:(MediaController,PlaybackState?)->Unit){val controller=synchronized(this){controllers[packageName]}?:return;runCatching{action(controller,controller.playbackState)};preferredPackage=packageName}
}

internal object MusicWidgetAppOpener {
    fun open(activity:MainActivity,settings:MusicWidgetSettings){
        val target=settings.playerPackage?:MusicPlaybackRepository.lastPlayerPackage(activity)
        val app=activity.apps.firstOrNull{it.key.substringBefore('/')==target}?:activity.apps.firstOrNull{isLikelyMusicApp(it)}
        if(app!=null)activity.launch(app) else activity.message(uiString(R.string.open_a_music_app_and_start_playback_to_use_this_widget))
    }
}

internal fun isLikelyMusicApp(app:DeviceApp):Boolean {
    val text=(app.label+" "+app.key).lowercase()
    return listOf("music","spotify","youtube","podcast","player","audio","soundcloud","deezer","tidal","amazon music","apple music").any{text.contains(it)}
}
