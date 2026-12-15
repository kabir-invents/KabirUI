package com.kabirinvents.kabirlauncher

import android.app.Notification
import android.app.WallpaperManager
import android.content.ComponentName
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.media.session.MediaSessionManager
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.shape.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject

@Immutable data class IconConfig(val scale:Float=1.08f,val textScale:Float=1.05f,val shape:Int=DEFAULT_SHAPE) {
 fun toJson()=JSONObject().put("scale",scale).put("textScale",textScale).put("shape",shape)
 companion object {
  // Saved numeric shape IDs are stable. Only configurations without a shape use this default.
  const val DEFAULT_SHAPE = 2
  fun fromJson(j:JSONObject)=IconConfig(j.optDouble("scale",1.08).toFloat().coerceIn(.8f,1.3f),j.optDouble("textScale",1.05).toFloat().coerceIn(.8f,1.4f),j.optInt("shape",DEFAULT_SHAPE).coerceIn(0,5))
 }
}
@Immutable data class BadgeConfig(val enabled:Boolean=true,val counts:Boolean=false,val color:Int=0,val size:Float=1f,val position:Int=0) {
 fun toJson()=JSONObject().put("enabled",enabled).put("counts",counts).put("color",color).put("size",size).put("position",position)
 companion object{fun fromJson(j:JSONObject)=BadgeConfig(j.optBoolean("enabled",true),j.optBoolean("counts"),j.optInt("color").coerceIn(0,4),j.optDouble("size",1.0).toFloat().coerceIn(.7f,1.3f),j.optInt("position").coerceIn(0,1))}
}
internal object NotificationBadges {
 var counts by mutableStateOf<Map<String,Int>>(emptyMap());private set
 fun update(notifications:Array<StatusBarNotification>){
  counts=notifications.filter{!it.isOngoing && (it.notification.flags and Notification.FLAG_GROUP_SUMMARY)==0}
   .groupingBy{it.packageName}.eachCount()
 }
 fun clear(){counts=emptyMap()}
}
class LauncherNotificationService:NotificationListenerService(){
 private var sessionManager:MediaSessionManager?=null
 private val sessionListener=MediaSessionManager.OnActiveSessionsChangedListener{controllers->MusicPlaybackRepository.replaceControllers(controllers.orEmpty(),applicationContext)}
 override fun onListenerConnected(){refresh();runCatching{sessionManager=getSystemService(MediaSessionManager::class.java);sessionManager?.addOnActiveSessionsChangedListener(sessionListener,ComponentName(this,LauncherNotificationService::class.java));refreshSessions()}}
 override fun onNotificationPosted(sbn:StatusBarNotification?){refresh();refreshSessions()}
 override fun onNotificationRemoved(sbn:StatusBarNotification?){refresh();refreshSessions()}
 override fun onListenerDisconnected(){runCatching{sessionManager?.removeOnActiveSessionsChangedListener(sessionListener)};sessionManager=null;MusicPlaybackRepository.clear();MusicPlaybackRepository.accessChanged();NotificationBadges.clear()}
 override fun onDestroy(){runCatching{sessionManager?.removeOnActiveSessionsChangedListener(sessionListener)};MusicPlaybackRepository.clear();NotificationBadges.clear();super.onDestroy()}
 private fun refresh(){runCatching{val active=activeNotifications?:emptyArray();NotificationBadges.update(active);MusicPlaybackRepository.updateNotificationArtwork(active,applicationContext)}}
 private fun refreshSessions(){runCatching{MusicPlaybackRepository.replaceControllers(sessionManager?.getActiveSessions(ComponentName(this,LauncherNotificationService::class.java)).orEmpty(),applicationContext)}}
}
internal fun launcherIconShape(shape:Int):Shape=when(shape){
 1->CircleShape
 IconConfig.DEFAULT_SHAPE->RoundedCornerShape(34) // Squircle
 3->GenericShape{size,_->
  val w=size.width;val h=size.height
  moveTo(w*.5f,0f);cubicTo(w*.86f,0f,w,h*.15f,w,h*.5f);lineTo(w,h)
  lineTo(w*.5f,h);cubicTo(w*.15f,h,0f,h*.86f,0f,h*.5f);cubicTo(0f,h*.15f,w*.15f,0f,w*.5f,0f);close()
 }
 4->RoundedCornerShape(22)
 5->continuousSquircleShape() // Optional continuous corners
 else->RectangleShape
}

/** iOS/One UI–style continuous corner mask (smoother than a plain rounded rect). */
internal fun continuousSquircleShape():Shape=GenericShape{size,_->
 val w=size.width;val h=size.height
 val r=minOf(w,h)*.46f
 val k=r*.55f
 moveTo(r,0f)
 lineTo(w-r,0f)
 cubicTo(w-k,0f,w,k,w,r)
 lineTo(w,h-r)
 cubicTo(w,h-k,w-k,h,w-r,h)
 lineTo(r,h)
 cubicTo(k,h,0f,h-k,0f,h-r)
 lineTo(0f,r)
 cubicTo(0f,k,k,0f,r,0f)
 close()
}
@Composable internal fun rememberLauncherColors(a:MainActivity):ColorScheme{
 val context=LocalContext.current
 // Launcher chrome follows the requested AMOLED palette regardless of system theme.
 val dark=true
 var wallpaperVersion by remember{mutableIntStateOf(0)}
 DisposableEffect(context,a.dynamicTheme){
  if(a.dynamicTheme && Build.VERSION.SDK_INT>=27){
   val manager=WallpaperManager.getInstance(context)
   val listener=WallpaperManager.OnColorsChangedListener{_,_->wallpaperVersion++}
   manager.addOnColorsChangedListener(listener,Handler(Looper.getMainLooper()))
   onDispose{manager.removeOnColorsChangedListener(listener)}
  }else onDispose{}
 }
 val manual=KabirDesign.monochromeAccents[a.palette.coerceIn(0,KabirDesign.monochromeAccents.lastIndex)]
 val base=remember(a.dynamicTheme,a.palette,wallpaperVersion,dark){
  if(a.dynamicTheme && Build.VERSION.SDK_INT>=31)if(dark)dynamicDarkColorScheme(context)else dynamicLightColorScheme(context)
  else if(a.dynamicTheme && Build.VERSION.SDK_INT>=27){
   val primary=runCatching{WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()?.let{Color(it)}}.getOrNull()?:manual
   darkColorScheme(primary=primary,onPrimary=if(primary.luminance()>.45f)Color.Black else Color.White,surface=KabirDesign.chromeSurface,background=KabirDesign.chromeBackground)
  }else darkColorScheme(primary=manual,onPrimary=if(manual.luminance()>.45f)Color.Black else Color.White,surface=KabirDesign.chromeSurface,background=KabirDesign.chromeBackground)
 }
 return KabirDesign.colors(base,a.highContrast,dark=true)
}
