package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Locale
import kotlin.math.*

internal data class DeviceProfile(val brand:String,val model:String,val ramBytes:Long,val cores:Int,val width:Int,val height:Int,val refresh:Float,val lowRam:Boolean,val chip:String){
 val ramGiB get()=ramBytes/1073741824.0
 val ramLabel get()=String.format(Locale.getDefault(),"%.2f GiB",ramGiB)
 /** Recommended 1–1000 performance score for this hardware. */
 val recommendedPower:Int get() = recommendedScore()
 companion object{
  @Suppress("DEPRECATION") fun read(activity:Activity):DeviceProfile{
   val manager=activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
   val mem=ActivityManager.MemoryInfo().also{manager.getMemoryInfo(it)}
   val display=activity.windowManager.defaultDisplay
   val mode=display.mode
   return DeviceProfile(Build.MANUFACTURER.replaceFirstChar{it.titlecase()},Build.MODEL,mem.totalMem,Runtime.getRuntime().availableProcessors(),minOf(mode.physicalWidth,mode.physicalHeight),maxOf(mode.physicalWidth,mode.physicalHeight),display.supportedModes.maxOfOrNull{it.refreshRate}?:display.refreshRate,manager.isLowRamDevice,if(Build.VERSION.SDK_INT>=31)Build.SOC_MODEL.takeUnless{it.isBlank()||it=="unknown"}.orEmpty()else "")
  }
 }
}

@Composable internal fun PowerControl(a:MainActivity){
 PowerScoreSlider(
  score=a.power,
  onScoreChange={a.setPower(it,false)},
  onScoreChangeFinished={a.setPower(it)}
 )
}

@Composable
internal fun PowerScoreSlider(
 score:Int,
 onScoreChange:(Int)->Unit,
 onScoreChangeFinished:(Int)->Unit,
 modifier:Modifier=Modifier
){
 var activeScore by remember(score){mutableStateOf(PerformanceScore.coerce(score))}
 Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Text(uiString(R.string.tier_performance_score),fontSize=16.sp,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
  }
  Text(uiString(R.string.effects_description), style = MaterialTheme.typography.bodyMedium)
  LiquidGlassSlider(
   modifier=Modifier.semantics{contentDescription=uiString(R.string.tier_performance_score)},
   value=activeScore.toFloat(),
   onValueChange={raw->activeScore=raw.roundToInt().coerceIn(PerformanceScore.MIN,PerformanceScore.MAX);onScoreChange(activeScore)},
   valueRange=PerformanceScore.MIN.toFloat()..PerformanceScore.MAX.toFloat(),
   steps=0,
   onValueChangeFinished={onScoreChangeFinished(activeScore)}
  )
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
   Text(uiString(R.string.effects_less))
   Text(uiString(R.string.effects_more))
  }
 }
}

@Composable internal fun PerformanceControl(a:MainActivity){
 val profile=a.deviceProfile
 Column(verticalArrangement=Arrangement.spacedBy(16.dp)){
  PhoneSpecPreview(profile,a.power)
  PowerControl(a)
  HorizontalDivider()
  FocusToggle(
   title="Root boost",
   value=a.rootBoost,
   description="Requires root (su): pins KabirLauncher in RAM, grants usage access, and speeds up system transitions.",
   onChange={a.setRootBoost(it)}
  )
  HorizontalDivider()
  RootExtrasSection(a)
 }
}

/** Animate only on a visible, resumed surface. Canvas reads state without recomposing the page. */
@Composable internal fun PowerBackdrop(a:MainActivity,animate:Boolean,modifier:Modifier=Modifier){
 val owner=a
 var resumed by remember{mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
 DisposableEffect(owner){val observer=LifecycleEventObserver{_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
 val q=a.visualQuality
 val intensity=a.motionIntensity
 val active=animate && resumed && !a.reducedMotion && q.allowAmbient && intensity>0.05f
 val phase=remember{Animatable(0f)}
 LaunchedEffect(active){if(active)while(true){phase.animateTo(1f,tween(((1f-phase.value)*28000).toInt().coerceAtLeast(1),easing=LinearEasing));phase.snapTo(0f)}else phase.snapTo(0f)}
 val accent=MaterialTheme.colorScheme.primary
 Canvas(modifier.fillMaxSize()){
  if(!active && intensity<=0.05f)return@Canvas
  val p=phase.value*2*PI.toFloat()
  val dx=if(active)sin(p)*size.width*.08f*intensity else 0f
  val dy=if(active)cos(p)*size.height*.05f*intensity else 0f
  drawCircle(Brush.radialGradient(listOf(accent.copy(alpha=.03f+.07f*intensity),Color.Transparent),center=Offset(size.width*.85f+dx,size.height*.2f+dy),radius=size.width*.85f),size.width*.85f,Offset(size.width*.85f+dx,size.height*.2f+dy))
  // Keep the secondary wash neutral to match the monochrome launcher chrome.
  if(q.allowAmbientSecondary)drawCircle(Brush.radialGradient(listOf(KabirDesign.chromeAccent.copy(alpha=.025f*intensity),Color.Transparent),center=Offset(size.width*.1f-dx,size.height*.75f-dy),radius=size.width*.7f),size.width*.7f,Offset(size.width*.1f-dx,size.height*.75f-dy))
 }
}
