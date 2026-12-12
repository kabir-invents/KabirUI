package com.kabirinvents.kabirlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

internal enum class LauncherDestination { HOME, DRAWER, SEARCH, SETTINGS, CHANGELOG, ICON_SETTINGS, CLOCK_SETTINGS, WIDGET_SETTINGS, WIDGETS, SETUP, WELCOME, WALLPAPERS, WALLPAPER_MARKET, KABIRUI_MARKET, FEATURE_APP }
internal val LocalPreviewIcons = staticCompositionLocalOf<IconConfig?> { null }
internal val LocalPreviewLabels = staticCompositionLocalOf<Boolean?> { null }
internal val LocalPreviewBadges = staticCompositionLocalOf<BadgeConfig?> { null }
internal val LocalPreviewClock = staticCompositionLocalOf<ClockConfig?> { null }
internal val LocalPreviewPack = staticCompositionLocalOf<String?> { null }
internal val LocalHomeEditing = staticCompositionLocalOf { false }

/** Quiet system ticks — skipped when motion is reduced or power is very low. */
internal fun performLauncherHaptic(
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    a: MainActivity?,
    type: androidx.compose.ui.hapticfeedback.HapticFeedbackType = androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
) {
    if (a?.reducedMotion == true || a?.visualQuality?.allowHaptics != true) return
    haptic.performHapticFeedback(type)
}

@Composable internal fun KabirLogo(modifier:Modifier=Modifier,contentDescription:String?=null) {
 Image(painter=painterResource(R.drawable.kabirui_submark),contentDescription=contentDescription,contentScale=androidx.compose.ui.layout.ContentScale.Fit,modifier=modifier)
}

@Composable internal fun SearchAppearancePreviews(selectedFrosted:Boolean,onSelect:(Boolean)->Unit) {
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
  listOf(true,false).forEach { frosted ->
   val selected=selectedFrosted==frosted
   Surface(Modifier.weight(1f).clickable { onSelect(frosted) },shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(if(selected)2.dp else 1.dp,if(selected)MaterialTheme.colorScheme.primary else Color.White.copy(alpha=.12f))) {
    Column(Modifier.padding(10.dp)) {
     Box(Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(15.dp)).background(KabirDesign.chromeSurface)) {
      Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
       Surface(shape=RoundedCornerShape(18.dp),color=if(frosted)Color(0xD8141414) else Color(0x95141414),border=BorderStroke(1.dp,Color.White.copy(alpha=.28f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) { Canvas(Modifier.size(13.dp)){drawCircle(Color.White.copy(alpha=.9f),radius=size.minDimension*.32f,style=androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),center=Offset(size.width*.4f,size.height*.4f));drawLine(Color.White.copy(alpha=.9f),Offset(size.width*.62f,size.height*.62f),Offset(size.width*.92f,size.height*.92f),1.5.dp.toPx())};Text(uiString(R.string.search_apps_2),fontSize=10.sp,color=Color.White.copy(alpha=.9f),maxLines=1) }
       }
       Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),color=if(frosted)Color(0xD8141414) else Color(0x66141414),border=if(frosted)BorderStroke(1.dp,Color.White.copy(alpha=.22f)) else null) {
        Row(Modifier.padding(horizontal=8.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
         Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(KabirDesign.chromeAccent.copy(alpha=.85f)),contentAlignment=Alignment.Center){Text(uiString(R.string.m),fontSize=11.sp,color=Color.Black,fontWeight=FontWeight.Bold)}
         Column {Text(uiString(R.string.messages),fontSize=10.sp,color=Color.White);Text(uiString(R.string.app),fontSize=8.sp,color=Color.White.copy(alpha=.7f))}
        }
       }
      }
     }
     Text(if(frosted)uiString(R.string.frosted_label) else uiString(R.string.clear),fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(top=10.dp))
     Text(if(frosted)uiString(R.string.blurred_background_description) else uiString(R.string.transparent_background_description),fontSize=11.sp,lineHeight=15.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=3.dp))
    }
   }
  }
 }
}

@Composable internal fun FocusedTheme(a:MainActivity, content:@Composable ()->Unit) {
 val base=rememberLauncherColors(a)
 val font=LocalKabirFont.current
 val type=remember(font){KabirDesign.typography.withKabirFont(font)}
 val contrast=a.highContrast
 MaterialTheme(
  colorScheme=base,
  typography=type,
  content=content
 )
}

/** A single header, bounded content area, and an optional sticky action. */
@Composable internal fun FocusedPage(title:String, subtitle:String="", onBack:()->Unit, embedded:Boolean=false, footer:(@Composable ()->Unit)?=null, compactTitle:Boolean=false, subtitleAnnotated:AnnotatedString?=null, backdrop:(@Composable BoxScope.()->Unit)?=null, plainBack:Boolean=false, content:@Composable ColumnScope.()->Unit) {
 val configuration=LocalConfiguration.current
 val compactHeight=configuration.screenHeightDp<=420
 val compactHeader=compactHeight||compactTitle
 val inlineTitle=compactHeader&&!embedded
 val wideScreen=configuration.screenWidthDp>=600
 val frameModifier=if(wideScreen)Modifier.widthIn(max=840.dp)else Modifier
 if(!embedded)BackHandler(onBack=onBack)
 val optics = LocalLauncherOptics.current
 val pageBackground = MaterialTheme.colorScheme.background
 Surface(Modifier.fillMaxSize(),color=if (optics == null) pageBackground else Color.Transparent) {
  Box(Modifier.fillMaxSize()) {
   if (!embedded && backdrop == null) GlassPageBackdrop(pageBackground)
   backdrop?.invoke(this)
   // A screen with its own artwork should not bend a different, underlying image.
   CompositionLocalProvider(LocalLauncherOptics provides if (backdrop == null || optics == null) optics else LauncherOpticalMaterial(null)) {
   Column(Modifier.fillMaxSize().then(if(embedded)Modifier else Modifier.systemBarsPadding()).imePadding().padding(horizontal=if(compactHeight)14.dp else 18.dp)) {
   if(!embedded)Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
    Row(Modifier.then(frameModifier).fillMaxWidth().padding(top=if(compactHeader)2.dp else 6.dp,bottom=if(compactHeader)2.dp else 8.dp),verticalAlignment=Alignment.CenterVertically) {
     val backLabel = uiString(R.string.back)
     if (plainBack) {
      val backInk = MaterialTheme.colorScheme.onSurface
      IconButton(onClick=onBack,modifier=Modifier.size(48.dp).semantics{contentDescription=backLabel}) {
       Canvas(Modifier.size(24.dp)) {
        val direction = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) 1 else -1
        val tip = Offset(center.x - direction * 6.dp.toPx(), center.y)
        val tail = Offset(center.x + direction * 7.dp.toPx(), center.y)
        val ink = backInk
        drawLine(ink, tip, tail, 2.dp.toPx(), StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(direction * 5.dp.toPx(), -5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(direction * 5.dp.toPx(), 5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
       }
      }
     } else PineGlassIconButton(onClick=onBack,modifier=Modifier.semantics{contentDescription=backLabel}) {
      Chevron(true, color=LocalContentColor.current)
     }
     if (!plainBack || inlineTitle) Text(if(inlineTitle&&title.isNotBlank())uiText(title) else uiString(R.string.back),modifier=Modifier.then(if(inlineTitle)Modifier.testTag("page_title")else Modifier).padding(start=if(compactHeader)8.dp else 10.dp),fontSize=if(inlineTitle)18.sp else 14.sp,fontWeight=if(inlineTitle)FontWeight.SemiBold else FontWeight.Normal,letterSpacing=0.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
   }
    Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.TopCenter) {
    Column(Modifier.then(frameModifier).fillMaxWidth().fillMaxHeight()) {
     if(title.isNotBlank()&&!inlineTitle)Text(uiText(title),fontSize=if(compactHeight)20.sp else 24.sp,lineHeight=if(compactHeight)26.sp else 30.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.testTag("page_title").padding(top=if(compactHeight)2.dp else 4.dp))
     if(subtitleAnnotated!=null&&!compactHeader)Text(subtitleAnnotated,fontSize=14.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))
     else if(subtitle.isNotBlank()&&!compactHeader)Text(uiText(subtitle),fontSize=14.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))
     Spacer(Modifier.height(if(compactHeader)4.dp else 10.dp))
      Column(Modifier.weight(1f).fillMaxWidth(),content=content)
    }
   }
   if(footer!=null)Box(Modifier.fillMaxWidth().padding(top=if(compactHeight)4.dp else 8.dp,bottom=if(compactHeight)4.dp else 10.dp),contentAlignment=Alignment.Center) {
    Box(Modifier.then(frameModifier).fillMaxWidth()){footer()}
   }
  }
  }
  }
 }
}

@Composable internal fun PremiumButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,secondary:Boolean=false) {
 val large=(androidx.activity.compose.LocalActivity.current as? MainActivity)?.largeTouchTargets==true
 PineGlassButton(
  onClick=onClick,
  modifier=modifier.fillMaxWidth(),
  enabled=enabled,
  variant=if(secondary)PineGlassButtonVariant.Secondary else PineGlassButtonVariant.Primary,
  contentPadding=PaddingValues(horizontal=18.dp,vertical=if(large)17.dp else 15.dp),
  minSize=54.dp,
  textStyle=MaterialTheme.typography.labelLarge.copy(fontSize=16.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center),
 ){Text(uiText(text))}
}

@Composable internal fun Chevron(back:Boolean=false,color:Color=MaterialTheme.colorScheme.onSurfaceVariant) {
 Canvas(Modifier.size(18.dp)){val x=if(back)-1f else 1f;drawLine(color,Offset(center.x-x*3.dp.toPx(),center.y-5.dp.toPx()),Offset(center.x+x*2.dp.toPx(),center.y),2.dp.toPx(),StrokeCap.Round);drawLine(color,Offset(center.x+x*2.dp.toPx(),center.y),Offset(center.x-x*3.dp.toPx(),center.y+5.dp.toPx()),2.dp.toPx(),StrokeCap.Round)}
}

@Composable internal fun CheckmarkIcon(color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=14.dp) {
 Canvas(modifier.size(size)){
  val stroke=2.dp.toPx()
  drawLine(color,Offset(this.size.width*.15f,this.size.height*.52f),Offset(this.size.width*.42f,this.size.height*.80f),stroke,StrokeCap.Round)
  drawLine(color,Offset(this.size.width*.42f,this.size.height*.80f),Offset(this.size.width*.86f,this.size.height*.22f),stroke,StrokeCap.Round)
 }
}

@Composable internal fun CloseGlyph(color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=16.dp) {
 Canvas(modifier.size(size)){
  val stroke=2.dp.toPx()
  val inset=this.size.minDimension*.22f
  drawLine(color,Offset(inset,inset),Offset(this.size.width-inset,this.size.height-inset),stroke,StrokeCap.Round)
  drawLine(color,Offset(this.size.width-inset,inset),Offset(inset,this.size.height-inset),stroke,StrokeCap.Round)
 }
}

@Composable internal fun MoreVertGlyph(color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=20.dp) {
 Canvas(modifier.size(size)){
  val r=1.8.dp.toPx()
  drawCircle(color,r,Offset(center.x,this.size.height*.24f))
  drawCircle(color,r,Offset(center.x,this.size.height*.50f))
  drawCircle(color,r,Offset(center.x,this.size.height*.76f))
 }
}

@Composable internal fun EditGlyph(color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=16.dp) {
 Canvas(modifier.size(size)){
  val stroke=1.8.dp.toPx()
  drawLine(color,Offset(this.size.width*.22f,this.size.height*.78f),Offset(this.size.width*.76f,this.size.height*.24f),stroke,StrokeCap.Round)
  drawLine(color,Offset(this.size.width*.16f,this.size.height*.84f),Offset(this.size.width*.32f,this.size.height*.80f),stroke,StrokeCap.Round)
 }
}

@Composable internal fun ArrowGlyph(up:Boolean,color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=16.dp) {
 Canvas(modifier.size(size)){
  val stroke=1.9.dp.toPx()
  val tipY=if(up)this.size.height*.22f else this.size.height*.78f
  val baseY=if(up)this.size.height*.78f else this.size.height*.22f
  val wingY=if(up)this.size.height*.44f else this.size.height*.56f
  drawLine(color,Offset(center.x,baseY),Offset(center.x,tipY),stroke,StrokeCap.Round)
  drawLine(color,Offset(this.size.width*.28f,wingY),Offset(center.x,tipY),stroke,StrokeCap.Round)
  drawLine(color,Offset(this.size.width*.72f,wingY),Offset(center.x,tipY),stroke,StrokeCap.Round)
 }
}

@Composable internal fun HeartGlyph(color:Color=Color.White,modifier:Modifier=Modifier,size:Dp=18.dp) {
 Canvas(modifier.size(size)){
  val w=this.size.width;val h=this.size.height
  val path=Path().apply{
   moveTo(w*.5f,h*.84f)
   cubicTo(w*.12f,h*.60f,w*.08f,h*.26f,w*.30f,h*.20f)
   cubicTo(w*.42f,h*.17f,w*.50f,h*.28f,w*.50f,h*.34f)
   cubicTo(w*.50f,h*.28f,w*.58f,h*.17f,w*.70f,h*.20f)
   cubicTo(w*.92f,h*.26f,w*.88f,h*.60f,w*.5f,h*.84f)
   close()
  }
  drawPath(path,color)
 }
}

internal enum class SettingsNavIcon {
 HOME, CLOCK, ICONS, MOTION, PRESETS, DRAWER, SEARCH, GESTURES, ACCESSIBILITY,
 LANGUAGE, BACKUP, PERFORMANCE, WHATS_NEW, LAUNCHER, ABOUT, LAYOUT, FOLDER,
 NEWS, FONT, MODES, WALLPAPER, MARKET
}

@Composable internal fun SettingsNavGlyph(kind: SettingsNavIcon, color: Color, modifier: Modifier = Modifier) {
 Canvas(modifier.size(20.dp)) {
  val stroke = 1.7.dp.toPx()
  val c = center
  when (kind) {
   SettingsNavIcon.HOME -> {
    val path = Path().apply {
     moveTo(size.width * .18f, size.height * .48f)
     lineTo(size.width * .5f, size.height * .18f)
     lineTo(size.width * .82f, size.height * .48f)
     lineTo(size.width * .82f, size.height * .82f)
     lineTo(size.width * .18f, size.height * .82f)
     close()
    }
    drawPath(path, color, style = Stroke(stroke, join = StrokeJoin.Round))
   }
   SettingsNavIcon.CLOCK -> {
    drawCircle(color, size.minDimension * .38f, style = Stroke(stroke))
    drawLine(color, c, Offset(c.x, size.height * .32f), stroke, StrokeCap.Round)
    drawLine(color, c, Offset(size.width * .68f, c.y), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.ICONS -> {
    val r = CornerRadius(3.dp.toPx())
    drawRoundRect(color, Offset(size.width * .14f, size.height * .14f), Size(size.width * .3f, size.height * .3f), r, style = Stroke(stroke))
    drawRoundRect(color, Offset(size.width * .56f, size.height * .14f), Size(size.width * .3f, size.height * .3f), r, style = Stroke(stroke))
    drawRoundRect(color, Offset(size.width * .14f, size.height * .56f), Size(size.width * .3f, size.height * .3f), r, style = Stroke(stroke))
    drawRoundRect(color, Offset(size.width * .56f, size.height * .56f), Size(size.width * .3f, size.height * .3f), r, style = Stroke(stroke))
   }
   SettingsNavIcon.MOTION -> {
    val path = Path().apply {
     moveTo(size.width * .18f, size.height * .7f)
     quadraticBezierTo(size.width * .36f, size.height * .2f, size.width * .52f, size.height * .55f)
     quadraticBezierTo(size.width * .66f, size.height * .82f, size.width * .84f, size.height * .3f)
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
   }
   SettingsNavIcon.PRESETS -> {
    drawRoundRect(color, Offset(size.width * .22f, size.height * .18f), Size(size.width * .56f, size.height * .64f), CornerRadius(4.dp.toPx()), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .34f, size.height * .38f), Offset(size.width * .66f, size.height * .38f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .34f, size.height * .52f), Offset(size.width * .58f, size.height * .52f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.DRAWER -> {
    repeat(3) { i ->
     val y = size.height * (.28f + i * .22f)
     drawLine(color, Offset(size.width * .22f, y), Offset(size.width * .78f, y), stroke, StrokeCap.Round)
    }
   }
   SettingsNavIcon.SEARCH -> {
    drawCircle(color, size.minDimension * .28f, Offset(size.width * .42f, size.height * .42f), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .6f, size.height * .6f), Offset(size.width * .8f, size.height * .8f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.GESTURES -> {
    drawCircle(color, 2.2.dp.toPx(), Offset(size.width * .32f, size.height * .55f))
    val path = Path().apply {
     moveTo(size.width * .32f, size.height * .55f)
     quadraticBezierTo(size.width * .52f, size.height * .18f, size.width * .78f, size.height * .42f)
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
   }
   SettingsNavIcon.ACCESSIBILITY -> {
    drawCircle(color, size.minDimension * .12f, Offset(c.x, size.height * .22f))
    drawLine(color, Offset(c.x, size.height * .34f), Offset(c.x, size.height * .62f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .28f, size.height * .42f), Offset(size.width * .72f, size.height * .42f), stroke, StrokeCap.Round)
    drawLine(color, Offset(c.x, size.height * .62f), Offset(size.width * .32f, size.height * .82f), stroke, StrokeCap.Round)
    drawLine(color, Offset(c.x, size.height * .62f), Offset(size.width * .68f, size.height * .82f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.LANGUAGE -> {
    drawCircle(color, size.minDimension * .38f, style = Stroke(stroke))
    drawOval(color, Offset(size.width * .28f, size.height * .18f), Size(size.width * .44f, size.height * .64f), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .18f, c.y), Offset(size.width * .82f, c.y), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.BACKUP -> {
    drawRoundRect(color, Offset(size.width * .26f, size.height * .22f), Size(size.width * .48f, size.height * .56f), CornerRadius(3.dp.toPx()), style = Stroke(stroke))
    drawLine(color, Offset(c.x, size.height * .34f), Offset(c.x, size.height * .62f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .38f, size.height * .48f), Offset(c.x, size.height * .62f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .62f, size.height * .48f), Offset(c.x, size.height * .62f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.PERFORMANCE -> {
     drawArc(
      color = color,
      startAngle = 205f,
      sweepAngle = 130f,
      useCenter = false,
      topLeft = Offset(size.width * .16f, size.height * .14f),
      size = Size(size.width * .68f, size.height * .68f),
      style = Stroke(stroke, cap = StrokeCap.Round)
     )
     drawLine(color, Offset(size.width * .2f, size.height * .76f), Offset(size.width * .8f, size.height * .76f), stroke, StrokeCap.Round)
     drawLine(color, Offset(c.x, size.height * .68f), Offset(size.width * .67f, size.height * .42f), stroke, StrokeCap.Round)
     drawCircle(color, 1.4.dp.toPx(), Offset(c.x, size.height * .68f))
   }
   SettingsNavIcon.WHATS_NEW -> {
     drawArc(
      color = color,
      startAngle = 42f,
      sweepAngle = 286f,
      useCenter = false,
      topLeft = Offset(size.width * .18f, size.height * .18f),
      size = Size(size.width * .64f, size.height * .64f),
      style = Stroke(stroke, cap = StrokeCap.Round)
     )
     val arrow = Path().apply {
      moveTo(size.width * .68f, size.height * .18f)
      lineTo(size.width * .84f, size.height * .2f)
      lineTo(size.width * .82f, size.height * .36f)
     }
     drawPath(arrow, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
   }
   SettingsNavIcon.LAUNCHER -> {
    drawRoundRect(color, Offset(size.width * .28f, size.height * .14f), Size(size.width * .44f, size.height * .72f), CornerRadius(5.dp.toPx()), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .38f, size.height * .74f), Offset(size.width * .62f, size.height * .74f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.ABOUT -> {
    drawCircle(color, size.minDimension * .38f, style = Stroke(stroke))
    drawCircle(color, 1.6.dp.toPx(), Offset(c.x, size.height * .32f))
    drawLine(color, Offset(c.x, size.height * .46f), Offset(c.x, size.height * .72f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.LAYOUT -> {
    drawRoundRect(color, Offset(size.width * .16f, size.height * .2f), Size(size.width * .68f, size.height * .6f), CornerRadius(3.dp.toPx()), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .5f, size.height * .2f), Offset(size.width * .5f, size.height * .8f), stroke)
    drawLine(color, Offset(size.width * .16f, size.height * .5f), Offset(size.width * .84f, size.height * .5f), stroke)
   }
   SettingsNavIcon.FOLDER -> {
    val path = Path().apply {
     moveTo(size.width * .18f, size.height * .34f)
     lineTo(size.width * .18f, size.height * .28f)
     lineTo(size.width * .4f, size.height * .28f)
     lineTo(size.width * .48f, size.height * .36f)
     lineTo(size.width * .82f, size.height * .36f)
     lineTo(size.width * .82f, size.height * .78f)
     lineTo(size.width * .18f, size.height * .78f)
     close()
    }
    drawPath(path, color, style = Stroke(stroke, join = StrokeJoin.Round))
   }
   SettingsNavIcon.NEWS -> {
    drawRoundRect(color, Offset(size.width * .16f, size.height * .2f), Size(size.width * .68f, size.height * .6f), CornerRadius(3.dp.toPx()), style = Stroke(stroke))
    drawRoundRect(color, Offset(size.width * .24f, size.height * .29f), Size(size.width * .52f, size.height * .09f), CornerRadius(1.dp.toPx()))
    drawRoundRect(color.copy(alpha = .8f), Offset(size.width * .24f, size.height * .45f), Size(size.width * .2f, size.height * .22f), CornerRadius(1.5.dp.toPx()))
    drawLine(color, Offset(size.width * .5f, size.height * .49f), Offset(size.width * .74f, size.height * .49f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .5f, size.height * .63f), Offset(size.width * .7f, size.height * .63f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.FONT -> {
    drawLine(color, Offset(size.width * .28f, size.height * .72f), Offset(size.width * .5f, size.height * .22f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .5f, size.height * .22f), Offset(size.width * .72f, size.height * .72f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .36f, size.height * .56f), Offset(size.width * .64f, size.height * .56f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.MODES -> {
     val panel = CornerRadius(3.dp.toPx())
     drawRoundRect(color, Offset(size.width * .12f, size.height * .22f), Size(size.width * .34f, size.height * .56f), panel, style = Stroke(stroke))
     drawRoundRect(color, Offset(size.width * .54f, size.height * .22f), Size(size.width * .34f, size.height * .56f), panel, style = Stroke(stroke))
     drawLine(color, Offset(size.width * .2f, size.height * .42f), Offset(size.width * .38f, size.height * .42f), stroke, StrokeCap.Round)
     drawLine(color, Offset(size.width * .62f, size.height * .42f), Offset(size.width * .8f, size.height * .42f), stroke, StrokeCap.Round)
   }
   SettingsNavIcon.WALLPAPER -> {
    drawRoundRect(color, Offset(size.width * .16f, size.height * .2f), Size(size.width * .68f, size.height * .6f), CornerRadius(4.dp.toPx()), style = Stroke(stroke))
    drawCircle(color, 2.2.dp.toPx(), Offset(size.width * .66f, size.height * .36f))
    val hill = Path().apply {
     moveTo(size.width * .2f, size.height * .7f)
     lineTo(size.width * .4f, size.height * .48f)
     lineTo(size.width * .55f, size.height * .58f)
     lineTo(size.width * .78f, size.height * .4f)
     lineTo(size.width * .78f, size.height * .7f)
     close()
    }
    drawPath(hill, color.copy(alpha = .85f))
   }
   SettingsNavIcon.MARKET -> {
    drawRoundRect(color, Offset(size.width * .22f, size.height * .28f), Size(size.width * .56f, size.height * .48f), CornerRadius(3.dp.toPx()), style = Stroke(stroke))
    drawLine(color, Offset(size.width * .3f, size.height * .28f), Offset(size.width * .38f, size.height * .18f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .7f, size.height * .28f), Offset(size.width * .62f, size.height * .18f), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width * .38f, size.height * .18f), Offset(size.width * .62f, size.height * .18f), stroke, StrokeCap.Round)
   }
  }
 }
}

@Composable internal fun NavigationCard(
 title: String,
 description: String = "",
 onClick: () -> Unit,
) {
 NavigationCard(title = title, description = description, icon = null, onClick = onClick)
}

@Composable internal fun NavigationCard(
 title: String,
 description: String = "",
 icon: SettingsNavIcon?,
 onClick: () -> Unit,
) {
 val a = androidx.activity.compose.LocalActivity.current as? MainActivity
 val contrast = a?.highContrast == true
 val large = a?.largeTouchTargets == true
 val colors = MaterialTheme.colorScheme
 val interactionSource = remember { MutableInteractionSource() }
 val pressed by interactionSource.collectIsPressedAsState()
 val shape = KabirDesign.shape(KabirDesign.Radii.md)
 val glass = launcherControlGlass(shape, selected = pressed, radius = KabirDesign.Radii.md)
 val ink = glass?.ink ?: colors.onSurface
 Surface(
  Modifier.fillMaxWidth().padding(bottom = 6.dp).defaultMinSize(minHeight = if (large) 64.dp else 52.dp)
   .clip(shape).then(glass?.draw ?: Modifier)
   .clickable(
    interactionSource = interactionSource,
    indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.12f)),
    role = Role.Button,
    onClick = onClick
   ),
  shape = shape,
  contentColor = ink,
  color = if (glass != null) Color.Transparent else if (pressed && a?.reducedMotion != true) Color.White.copy(alpha = 0.08f) else colors.surfaceVariant,
  border = BorderStroke(if (contrast) 1.5.dp else 1.dp, glass?.edge ?: colors.onSurface.copy(alpha = if (contrast) .24f else .06f))
 ) {
  Row(
   Modifier.padding(horizontal = if (large) 18.dp else 14.dp, vertical = if (large) 14.dp else 11.dp),
   verticalAlignment = Alignment.CenterVertically
  ) {
   if (icon != null) {
    Box(
     Modifier.size(if (large) 40.dp else 36.dp)
      .clip(KabirDesign.shape(KabirDesign.Radii.iconWell))
      .opticalChrome(KabirDesign.shape(KabirDesign.Radii.iconWell), ink.copy(alpha = if (contrast) .12f else .06f)),
     contentAlignment = Alignment.Center
    ) {
     SettingsNavGlyph(icon, ink.copy(alpha = .88f))
    }
    Spacer(Modifier.width(12.dp))
   }
   Column(Modifier.weight(1f)) {
    Text(uiText(title), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    if (description.isNotBlank()) {
     Text(
      uiText(description),
      fontSize = 12.sp,
      lineHeight = 16.sp,
      color = glass?.ink?.copy(alpha = .8f) ?: colors.onSurfaceVariant,
      modifier = Modifier.padding(top = 2.dp),
      maxLines = 2
     )
    }
   }
   Spacer(Modifier.width(8.dp))
   Chevron(color = glass?.ink?.copy(alpha = .8f) ?: colors.onSurfaceVariant)
  }
 }
}

@Composable internal fun SelectionCard(title:String,selected:Boolean,onClick:()->Unit,description:String="",enabled:Boolean=true) {
 val colors=MaterialTheme.colorScheme
 val a=androidx.activity.compose.LocalActivity.current as? MainActivity
 val contrast=a?.highContrast==true
 val large=a?.largeTouchTargets==true
 val shape=KabirDesign.shape(KabirDesign.Radii.md)
 val glass=launcherControlGlass(shape, enabled, selected, radius=KabirDesign.Radii.md)
  Surface(Modifier.fillMaxWidth().padding(bottom=6.dp).defaultMinSize(minHeight=if(large)60.dp else 50.dp).clip(shape).then(glass?.draw ?: Modifier).clickable(enabled=enabled,role=Role.RadioButton,onClick=onClick).semantics{this.selected=selected;if(!enabled)disabled()},shape=shape,contentColor=glass?.ink ?: if(enabled)colors.onSurface else colors.onSurfaceVariant,color=if(glass!=null)Color.Transparent else if(selected&&enabled)colors.primary.copy(alpha=if(contrast).24f else .16f)else colors.surfaceVariant,border=BorderStroke(if(contrast||glass!=null&&selected)1.5.dp else 1.dp,glass?.edge ?: if(selected&&enabled)colors.primary.copy(alpha=if(contrast).9f else .7f)else MaterialTheme.colorScheme.onSurface.copy(alpha=if(contrast).22f else .06f))) {
   Row(Modifier.padding(horizontal=if(large)16.dp else 14.dp,vertical=if(large)14.dp else 11.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(uiText(title),fontSize=16.sp);if(description.isNotBlank())Text(uiText(description),fontSize=12.sp,lineHeight=17.sp,color=glass?.ink?.copy(alpha=.8f) ?: colors.onSurfaceVariant,modifier=Modifier.padding(top=3.dp))};Box(Modifier.size(22.dp).background(if(selected&&enabled)colors.primary else Color.Transparent,CircleShape).border(1.dp,if(selected&&enabled)colors.primary else colors.onSurfaceVariant,CircleShape),contentAlignment=Alignment.Center){if(selected&&enabled)CheckmarkIcon(colors.onPrimary,size=12.dp)}}
 }
}

@Composable internal fun FocusToggle(
 title: String,
 value: Boolean,
 description: String = "",
 modifier: Modifier = Modifier,
 enabled: Boolean = true,
 onChange: (Boolean) -> Unit
) {
 val a=androidx.activity.compose.LocalActivity.current as? MainActivity
 val contrast=a?.highContrast==true
 val large=a?.largeTouchTargets==true
 val shape=KabirDesign.shape(KabirDesign.Radii.md)
 val glass=launcherControlGlass(shape,enabled,value,radius=KabirDesign.Radii.md)
 Surface(modifier.fillMaxWidth().padding(bottom=6.dp).defaultMinSize(minHeight=if(large)68.dp else 56.dp)
   .clip(shape).then(glass?.draw ?: Modifier).toggleable(value=value,enabled=enabled,role=Role.Switch,onValueChange=onChange),
   shape=shape,contentColor=glass?.ink ?: MaterialTheme.colorScheme.onSurface,
   color=if(glass!=null)Color.Transparent else MaterialTheme.colorScheme.surfaceVariant,
   border=glass?.let{BorderStroke(1.dp,it.edge)} ?: if(contrast)BorderStroke(1.2.dp,MaterialTheme.colorScheme.onSurface.copy(alpha=.22f))else null) {
  Row(Modifier.padding(horizontal=if(large)16.dp else 14.dp,vertical=if(large)14.dp else 11.dp),verticalAlignment=Alignment.CenterVertically) {
   Column(Modifier.weight(1f)) {
    Text(uiText(title),fontSize=16.sp)
    if(description.isNotBlank())Text(uiText(description),fontSize=12.sp,lineHeight=17.sp,
     color=glass?.ink?.copy(alpha=.8f) ?: MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=3.dp))
   }
   Spacer(Modifier.width(10.dp))
   CompositionLocalProvider(LocalOnOpticalCard provides (glass!=null)) {
    Switch(checked=value,onCheckedChange=null,enabled=enabled)
   }
  }
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun LiquidGlassSlider(
 value:Float,
 onValueChange:(Float)->Unit,
 modifier:Modifier=Modifier,
 enabled:Boolean=true,
 valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
 steps:Int=0,
 onValueChangeFinished:(()->Unit)?=null
) {
 val a=androidx.activity.compose.LocalActivity.current as? MainActivity
 val fraction=if(valueRange.endInclusive>valueRange.start)((value-valueRange.start)/(valueRange.endInclusive-valueRange.start)).coerceIn(0f,1f)else 0f
 Slider(
  value=value.coerceIn(valueRange),
  onValueChange=onValueChange,
  modifier=modifier,
  enabled=enabled,
  valueRange=valueRange,
  steps=steps,
  onValueChangeFinished=onValueChangeFinished,
  thumb={
   val glass=if(enabled) LocalSetupControlLens.current?.surface(CircleShape,pressed=false,isThumb=true)
     ?: launcherControlGlass(CircleShape) else null
   val thumbPaint=glass?.draw ?: Modifier.liquidGlass(a)
     .background(Brush.verticalGradient(listOf(Color.White,Color(0xFFBDBDBD))))
   Box(
    Modifier
     .size(if(glass==null)24.dp else 36.dp,24.dp)
     .clip(CircleShape)
     .then(thumbPaint)
     .border(1.dp,glass?.edge ?: Color.White.copy(alpha=0.85f),CircleShape)
   )
  },
  track={
   val glass=launcherControlGlass(CircleShape,enabled)
   val trackPaint=glass?.draw ?: Modifier.liquidGlass(a).background(Color(0xFF141414))
   Box(
    Modifier
     .fillMaxWidth()
     .height(10.dp)
     .clip(CircleShape)
     .then(trackPaint)
     .border(1.dp,glass?.edge ?: Color.White.copy(alpha=0.18f),CircleShape)
   ) {
    Box(
     Modifier
      .fillMaxHeight()
      .fillMaxWidth(fraction)
      .clip(CircleShape)
      .background(Brush.horizontalGradient(listOf(Color(0xFF9E9E9E),Color.White,Color(0xFFD8D8D8))))
    )
   }
  }
 )
}

@Composable internal fun FocusSlider(title:String,value:Float,range:ClosedFloatingPointRange<Float>,onChange:(Float)->Unit,onFinished:()->Unit={}) {
 Text("${uiText(title)}: ${(value*100).toInt()}%",fontSize=14.sp,modifier=Modifier.padding(top=12.dp))
 LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiText(title)},value=value.coerceIn(range),onValueChange=onChange,onValueChangeFinished=onFinished,valueRange=range)
}

@Composable internal fun CompactPreview(content:@Composable BoxScope.()->Unit) {
 val height=(LocalConfiguration.current.screenHeightDp*.25f).dp.coerceIn(128.dp,184.dp)
 Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(22.dp)).background(KabirDesign.chromeSurface).padding(12.dp),contentAlignment=Alignment.Center) {
  CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides KabirDesign.ink) {
   content()
  }
 }
 Spacer(Modifier.height(14.dp))
}

internal enum class EditActionIcon { LOCK, UNLOCK, OPTIONS, SETTINGS, EDIT, REMOVE, NEXT_PAGE, ADD_FOLDER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditAction(label: String, icon: EditActionIcon, onClick: () -> Unit) {
    val shape = KabirDesign.shape(KabirDesign.Radii.iconWell)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        PineGlassButton(
            onClick = onClick,
            modifier = Modifier.semantics { contentDescription = label },
            variant = PineGlassButtonVariant.Icon,
            shape = shape,
            contentPadding = PaddingValues(0.dp),
        ) { EditActionGlyph(icon) }
    }
}

@Composable
private fun EditActionGlyph(icon: EditActionIcon) {
    val color = LocalContentColor.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    when (icon) {
        EditActionIcon.OPTIONS -> MoreVertGlyph(color, size = 20.dp)
        EditActionIcon.SETTINGS -> HomeEditIconSettings(color)
        EditActionIcon.EDIT -> EditGlyph(color, size = 20.dp)
        EditActionIcon.REMOVE -> CloseGlyph(color, size = 20.dp)
        else -> Canvas(Modifier.size(20.dp)) {
            val stroke = 1.8.dp.toPx()
            val outline = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(color, point(x1, y1), point(x2, y2), stroke, StrokeCap.Round)

            when (icon) {
                EditActionIcon.LOCK, EditActionIcon.UNLOCK -> {
                    val shackle = Path().apply {
                        moveTo(size.width * .32f, size.height * .52f)
                        lineTo(size.width * .32f, size.height * .34f)
                        cubicTo(size.width * .32f, size.height * .13f, size.width * .68f, size.height * .13f,
                            size.width * .68f, size.height * .34f)
                        if (icon == EditActionIcon.LOCK) lineTo(size.width * .68f, size.height * .52f)
                    }
                    drawPath(shackle, color, style = outline)
                    drawRoundRect(color, point(.18f, .52f), Size(size.width * .64f, size.height * .36f),
                        CornerRadius(2.dp.toPx()), style = outline)
                    drawCircle(color, radius = stroke * .55f, center = point(.5f, .70f))
                }
                EditActionIcon.NEXT_PAGE -> {
                    val start = if (rtl) .82f else .18f
                    val end = 1f - start
                    val neck = if (rtl) .40f else .60f
                    line(start, .5f, end, .5f)
                    line(neck, .28f, end, .5f)
                    line(end, .5f, neck, .72f)
                }
                EditActionIcon.ADD_FOLDER -> {
                    val folder = Path().apply {
                        moveTo(size.width * .12f, size.height * .82f)
                        lineTo(size.width * .12f, size.height * .24f)
                        lineTo(size.width * .4f, size.height * .24f)
                        lineTo(size.width * .5f, size.height * .36f)
                        lineTo(size.width * .88f, size.height * .36f)
                        lineTo(size.width * .88f, size.height * .82f)
                        close()
                    }
                    drawPath(folder, color, style = outline)
                    line(.39f, .59f, .61f, .59f)
                    line(.5f, .48f, .5f, .7f)
                }
                else -> Unit
            }
        }
    }
}

/** One edit grammar: tray owns Done + tools (no separate top Done chrome). */
@Composable internal fun HomeEditTray(
 wallpaper:()->Unit,
 widgets:()->Unit,
 apps:()->Unit,
 layout:()->Unit,
 settings:()->Unit,
 done:()->Unit,
 showLabels:Boolean=true,
 modifier:Modifier=Modifier
){
 KabirGlassSurface(
  modifier.fillMaxWidth().testTag("home_edit_tray"),
  radius = KabirDesign.Radii.tray,
  strong = true,
  tint = MaterialTheme.colorScheme.primary.copy(alpha = .10f)
 ) {
  Row(
   Modifier.fillMaxWidth().padding(horizontal=0.dp,vertical=if(showLabels)12.dp else 10.dp),
   horizontalArrangement=Arrangement.SpaceEvenly,
   verticalAlignment=Alignment.CenterVertically
  ){
   HomeEditTrayAction(uiString(R.string.settings_wallpapers),onClick=wallpaper,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconWallpaper() }
   HomeEditTrayAction(uiString(R.string.widgets),onClick=widgets,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconWidgets() }
   HomeEditTrayAction(uiString(R.string.apps),onClick=apps,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconApps() }
   HomeEditTrayAction(uiString(R.string.layout),onClick=layout,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconGrid() }
   HomeEditTrayAction(uiString(R.string.settings),onClick=settings,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconSettings() }
   HomeEditTrayAction(uiString(R.string.done),onClick=done,primary=true,showLabel=showLabels,modifier=Modifier.weight(1f)){ HomeEditIconDone(LocalContentColor.current) }
  }
 }
}

@Composable private fun HomeEditTrayAction(label:String,onClick:()->Unit,primary:Boolean=false,showLabel:Boolean=true,modifier:Modifier=Modifier,icon:@Composable ()->Unit){
 val tag = if (label == uiString(R.string.done)) Modifier.testTag("edit_home_done") else Modifier
 PineGlassButton(
  onClick=onClick,
  modifier=modifier.then(tag).semantics{contentDescription=label},
  variant=if(primary)PineGlassButtonVariant.Primary else PineGlassButtonVariant.Icon,
  contentPadding=PaddingValues(horizontal=2.dp,vertical=6.dp),
 ){
  Column(horizontalAlignment=Alignment.CenterHorizontally){
   icon()
   if(showLabel){
    Text(label,fontSize=9.sp,fontWeight=FontWeight.Medium,modifier=Modifier.fillMaxWidth().padding(top=6.dp),maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
   }
  }
 }
}

@Composable private fun HomeEditIconDone(color:Color=MaterialTheme.colorScheme.onPrimary){
 Canvas(Modifier.size(20.dp)){
  val stroke=2.2.dp.toPx()
  drawLine(color,Offset(size.width*.18f,size.height*.52f),Offset(size.width*.42f,size.height*.76f),stroke,StrokeCap.Round)
  drawLine(color,Offset(size.width*.42f,size.height*.76f),Offset(size.width*.82f,size.height*.28f),stroke,StrokeCap.Round)
 }
}

@Composable private fun HomeEditIconGrid(color:Color=Color.White){
 Canvas(Modifier.size(22.dp)){
  val stroke=1.8.dp.toPx();val gap=3.dp.toPx();val cell=(size.minDimension-gap*2)/3f
  for(row in 0..2)for(column in 0..2)drawRoundRect(color,Offset(column*(cell+gap),row*(cell+gap)),Size(cell,cell),CornerRadius(3.dp.toPx()),style=Stroke(stroke))
 }
}

@Composable private fun HomeEditIconWallpaper(color:Color=Color.White){
 Canvas(Modifier.size(22.dp)){
  val stroke=1.8.dp.toPx()
  drawRoundRect(color,topLeft=Offset(size.width*.14f,size.height*.20f),size=Size(size.width*.72f,size.height*.60f),cornerRadius=CornerRadius(5.dp.toPx()),style=Stroke(stroke))
  val mountain=Path().apply{
   moveTo(size.width*.20f,size.height*.68f)
   lineTo(size.width*.38f,size.height*.42f)
   lineTo(size.width*.52f,size.height*.56f)
   lineTo(size.width*.68f,size.height*.36f)
   lineTo(size.width*.80f,size.height*.68f)
   close()
  }
  drawPath(mountain,color.copy(alpha=.9f))
  drawCircle(color,radius=2.4.dp.toPx(),center=Offset(size.width*.68f,size.height*.34f))
 }
}

@Composable private fun HomeEditIconWidgets(color:Color=Color.White){
 Canvas(Modifier.size(22.dp)){
  val stroke=1.8.dp.toPx()
  val gap=3.dp.toPx()
  val cell=(size.minDimension-gap)/2f
  drawRoundRect(color,Offset(size.width*.14f,size.height*.14f),Size(cell,cell),CornerRadius(4.dp.toPx()),style=Stroke(stroke))
  drawRoundRect(color,Offset(size.width*.14f+cell+gap,size.height*.14f),Size(cell,cell),CornerRadius(4.dp.toPx()),style=Stroke(stroke))
  drawRoundRect(color,Offset(size.width*.14f,size.height*.14f+cell+gap),Size(cell*2+gap,cell),CornerRadius(4.dp.toPx()),style=Stroke(stroke))
 }
}

@Composable private fun HomeEditIconApps(color:Color=Color.White){
 Canvas(Modifier.size(22.dp)){
  val r=2.2.dp.toPx()
  val g=5.dp.toPx()
  val start=(size.minDimension-(r*2*3+g*2))/2f
  for(row in 0..2) for(col in 0..2){
   drawCircle(color,r,Offset(start+col*(r*2+g)+r,start+row*(r*2+g)+r))
  }
 }
}

@Composable private fun HomeEditIconSettings(color:Color=Color.White){
 Canvas(Modifier.size(22.dp)){
  val center=Offset(size.width/2f,size.height/2f)
  val radius=size.minDimension*.28f
  val stroke=1.8.dp.toPx()
  drawCircle(color,radius,center,style=Stroke(stroke))
  drawCircle(color,radius*.36f,center,style=Stroke(stroke))
  repeat(8){ index->
   val angle=index*Math.PI/4
   val direction=Offset(kotlin.math.cos(angle).toFloat(),kotlin.math.sin(angle).toFloat())
   drawLine(color,center+direction*radius,center+direction*(size.minDimension*.44f),stroke,StrokeCap.Round)
  }
 }
}
