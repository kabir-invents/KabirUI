package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay

internal enum class MusicLayout { NARROW, MINI, COMPACT, WIDE, PORTRAIT, HERO }
internal fun musicLayoutFor(widthDp:Float,heightDp:Float):MusicLayout {
    val width=widthDp.coerceAtLeast(0f);val height=heightDp.coerceAtLeast(0f);val ratio=if(height==0f)1f else width/height
    return when{width<100f&&ratio<.70f->MusicLayout.NARROW;ratio>2.05f||height<65f->MusicLayout.MINI;ratio>1.35f&&width>170f&&height<190f->MusicLayout.WIDE;ratio<.88f&&height>=145f->MusicLayout.PORTRAIT;width>=190f&&height>=170f->MusicLayout.HERO;else->MusicLayout.COMPACT}
}
internal fun musicLayoutForItem(item:HomeItem?,widthDp:Float,heightDp:Float):MusicLayout {
    if(item==null)return musicLayoutFor(widthDp,heightDp)
    return when {
        item.w==1&&item.h>=2 -> MusicLayout.NARROW
        item.w>=3&&item.h==2 -> MusicLayout.WIDE
        item.w==2&&item.h>=3 -> MusicLayout.PORTRAIT
        item.w>=3&&item.h>=3 -> MusicLayout.HERO
        item.w==2&&item.h==1 -> MusicLayout.MINI
        else -> musicLayoutFor(widthDp,heightDp)
    }
}

@Composable internal fun MusicWidget(a:MainActivity,item:HomeItem?=null,preview:Boolean=false,settingsOverride:MusicWidgetSettings?=null,modifier:Modifier=Modifier) {
    val settings=settingsOverride?:item?.let(a::musicWidgetSettings)?:MusicWidgetSettings()
    MusicPlaybackRepository.accessVersion
    val access=MusicPlaybackRepository.notificationAccessGranted(a)
    val selected=MusicPlaybackRepository.select(settings)
    val demo=remember{MusicSessionSnapshot("preview","Take it","Moon Empire","",null,218000,68000,1f,true,true,true,true)}
    val session=selected?:if(preview)demo else null
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(session?.packageName,session?.sampledAtMs,preview){if(!preview&&session?.playing==true)while(true){now=System.currentTimeMillis();delay(1000)}}
    BoxWithConstraints(modifier=modifier.fillMaxSize()){
        val width=maxWidth;val height=maxHeight
        val layout=musicLayoutForItem(item,width.value,height.value)
        val shape=RoundedCornerShape(if(width<95.dp)22.dp else 26.dp)
        val accent=session?.artTintArgb?.let(::Color)?:Color(0xFF7897C8)
        val font=LocalKabirFont.current
        val progress=if(session!=null&&session.durationMs>0)(session.currentPosition(now).toFloat()/session.durationMs).coerceIn(0f,1f)else 0f
        val isPreview=preview
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xFF0A0A0A).copy(alpha=.56f)).border(1.dp,Color.White.copy(alpha=.14f),shape)){
            when {
                !access && !preview -> MusicPermissionCard(a,font,layout)
                session==null -> MusicIdleCard(a,settings,font,layout)
                else -> MusicSessionFace(a,session,settings,layout,progress,font,preview,now)
            }
            if(preview)Text(uiString(R.string.example_preview),fontFamily=font,fontSize=8.sp,letterSpacing=1.sp,color=Color.White.copy(alpha=.64f),modifier=Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

@Composable private fun MusicPermissionCard(a:MainActivity,font:androidx.compose.ui.text.font.FontFamily,layout:MusicLayout){
    Column(Modifier.fillMaxSize().clickable(role=Role.Button){a.open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}.padding(10.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Text(uiString(R.string.connect_your_music),fontFamily=font,fontWeight=FontWeight.SemiBold,fontSize=if(layout==MusicLayout.MINI)12.sp else 15.sp,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
        if(layout!=MusicLayout.MINI)Text(uiString(R.string.enable_notification_access_to_show_and_control_playback),fontFamily=font,fontSize=10.sp,lineHeight=13.sp,color=Color.White.copy(alpha=.8f),modifier=Modifier.padding(top=5.dp),maxLines=3,overflow=TextOverflow.Ellipsis)
        Text(uiString(R.string.set_up),fontFamily=font,fontWeight=FontWeight.Medium,fontSize=10.sp,color=Color.White,modifier=Modifier.padding(top=7.dp).background(Color.White.copy(alpha=.18f),RoundedCornerShape(99.dp)).padding(horizontal=12.dp,vertical=6.dp))
    }
}

@Composable private fun MusicIdleCard(a:MainActivity,settings:MusicWidgetSettings,font:androidx.compose.ui.text.font.FontFamily,layout:MusicLayout){
    val appName=settings.playerPackage?.let{pkg->a.apps.firstOrNull{it.key.substringBefore('/')==pkg}?.label}?:"music app"
    Column(Modifier.fillMaxSize().clickable(role=Role.Button){MusicWidgetAppOpener.open(a,settings)}.padding(12.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        MusicControlIcon("play",Color.White,Modifier.size(32.dp).background(Color.White.copy(alpha=.18f),RoundedCornerShape(50)))
        Text(uiString(R.string.start_listening),fontFamily=font,fontWeight=FontWeight.SemiBold,fontSize=if(layout==MusicLayout.MINI)11.sp else 14.sp,color=Color.White,modifier=Modifier.padding(top=6.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
        if(layout!=MusicLayout.MINI)Text(uiString(R.string.tap_to_open_appname),fontFamily=font,fontSize=10.sp,color=Color.White.copy(alpha=.72f),modifier=Modifier.padding(top=3.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

@Composable private fun MusicSessionFace(a:MainActivity,session:MusicSessionSnapshot,settings:MusicWidgetSettings,layout:MusicLayout,progress:Float,font:androidx.compose.ui.text.font.FontFamily,preview:Boolean,now:Long){
    val art=session.artwork
    val position=session.currentPosition(now)
    val meta: @Composable (Modifier)->Unit={modifier->Column(modifier){
        Text(session.title,fontFamily=font,fontSize=if(layout==MusicLayout.MINI||layout==MusicLayout.NARROW)10.sp else 14.sp,fontWeight=FontWeight.SemiBold,color=Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
        if(layout!=MusicLayout.MINI&&layout!=MusicLayout.NARROW)Text(session.artist.ifBlank{session.album},fontFamily=font,fontSize=11.sp,color=Color.White.copy(alpha=.82f),maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=2.dp))
    }}
    val controls: @Composable (Boolean)->Unit={vertical->
        if(vertical)Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
            MusicControl("previous",session.canPrevious||preview,preview,Modifier.size(28.dp)){MusicPlaybackRepository.previous(session.packageName)}
            MusicControl(if(session.playing)"pause" else "play",true,preview,Modifier.size(42.dp).background(Color.White.copy(alpha=.22f),RoundedCornerShape(50))){MusicPlaybackRepository.playPause(session.packageName)}
            MusicControl("next",session.canNext||preview,preview,Modifier.size(28.dp)){MusicPlaybackRepository.next(session.packageName)}
        }else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            MusicControl("previous",session.canPrevious||preview,preview,Modifier.size(28.dp)){MusicPlaybackRepository.previous(session.packageName)}
            MusicControl(if(session.playing)"pause" else "play",true,preview,Modifier.size(42.dp).background(Color.White.copy(alpha=.22f),RoundedCornerShape(50))){MusicPlaybackRepository.playPause(session.packageName)}
            MusicControl("next",session.canNext||preview,preview,Modifier.size(28.dp)){MusicPlaybackRepository.next(session.packageName)}
        }
    }
    val progressBar: @Composable (Modifier)->Unit={modifier->if(settings.showProgress&&session.durationMs>0){
        MusicProgress(progress,modifier,enabled=!preview&&session.canSeek){fraction->MusicPlaybackRepository.seek(session.packageName,(fraction*session.durationMs).toLong())}
    }}
    when(layout){
        MusicLayout.MINI->Column(Modifier.fillMaxSize().padding(horizontal=10.dp,vertical=6.dp),verticalArrangement=Arrangement.Center){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){MusicControl("previous",session.canPrevious||preview,preview,Modifier.size(25.dp)){MusicPlaybackRepository.previous(session.packageName)};MusicControl(if(session.playing)"pause" else "play",true,preview,Modifier.size(38.dp).background(Color.White.copy(alpha=.22f),RoundedCornerShape(50))){MusicPlaybackRepository.playPause(session.packageName)};MusicControl("next",session.canNext||preview,preview,Modifier.size(25.dp)){MusicPlaybackRepository.next(session.packageName)}}
            progressBar(Modifier.fillMaxWidth().padding(top=5.dp).height(3.dp))
        }
        MusicLayout.NARROW->Column(Modifier.fillMaxSize().padding(vertical=8.dp,horizontal=5.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween){
            if(settings.showArtwork&&art!=null)Image(art,contentDescription=uiString(R.string.album_art),modifier=Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(15.dp)),contentScale=ContentScale.Crop)else Spacer(Modifier.weight(1f))
            controls(true)
            progressBar(Modifier.fillMaxWidth().padding(horizontal=8.dp).height(3.dp))
        }
        MusicLayout.WIDE->Row(Modifier.fillMaxSize().padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(settings.showArtwork){if(art!=null)Image(art,contentDescription=uiString(R.string.album_art),modifier=Modifier.size(64.dp).clip(RoundedCornerShape(15.dp)),contentScale=ContentScale.Crop)else Box(Modifier.size(64.dp).background(Color.White.copy(alpha=.09f),RoundedCornerShape(15.dp)))}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.Center){meta(Modifier.fillMaxWidth());Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){MusicControl("previous",session.canPrevious||preview,preview,Modifier.size(24.dp)){MusicPlaybackRepository.previous(session.packageName)};MusicControl(if(session.playing)"pause" else "play",true,preview,Modifier.size(35.dp).background(Color.White.copy(alpha=.20f),RoundedCornerShape(50))){MusicPlaybackRepository.playPause(session.packageName)};MusicControl("next",session.canNext||preview,preview,Modifier.size(24.dp)){MusicPlaybackRepository.next(session.packageName)}};progressBar(Modifier.fillMaxWidth().padding(top=3.dp).height(3.dp))}
        }
        MusicLayout.PORTRAIT->Column(Modifier.fillMaxSize().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
            if(settings.showArtwork&&art!=null)Image(art,contentDescription=uiString(R.string.album_art),modifier=Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)),contentScale=ContentScale.Crop)else Box(Modifier.fillMaxWidth().weight(1f).background(Color.White.copy(alpha=.06f),RoundedCornerShape(18.dp)))
            meta(Modifier.fillMaxWidth());controls(false);progressBar(Modifier.fillMaxWidth().height(4.dp))
        }
        MusicLayout.COMPACT->Column(Modifier.fillMaxSize().padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly){
            if(settings.showArtwork&&art!=null)Image(art,contentDescription=uiString(R.string.album_art),modifier=Modifier.sizeIn(maxWidth=92.dp,maxHeight=76.dp).weight(1f,false).clip(RoundedCornerShape(16.dp)),contentScale=ContentScale.Crop)
            meta(Modifier.fillMaxWidth());controls(false);progressBar(Modifier.fillMaxWidth().height(4.dp))
        }
        MusicLayout.HERO->Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            if(settings.showArtwork&&art!=null)Image(art,contentDescription=uiString(R.string.album_art),modifier=Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(19.dp)),contentScale=ContentScale.Crop)else Box(Modifier.fillMaxWidth().weight(1f).background(Color.White.copy(alpha=.07f),RoundedCornerShape(19.dp)))
                meta(Modifier.fillMaxWidth());Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(if(session.playing)uiString(R.string.music_playing)else uiString(R.string.settings_schedule_paused).uppercase(),fontFamily=font,fontSize=9.sp,letterSpacing=1.sp,color=Color.White.copy(alpha=.62f));controls(false)}
            progressBar(Modifier.fillMaxWidth().height(4.dp))
        }
    }
}

@Composable private fun MusicControl(action:String,enabled:Boolean,preview:Boolean,modifier:Modifier=Modifier,onClick:()->Unit){
    val label=when(action){"previous"->"Previous track";"next"->"Next track";"pause"->"Pause";else->"Play"}
    Box(modifier.semantics{contentDescription=uiText(label);role=Role.Button}.clickable(enabled=enabled&&!preview,onClick=onClick),contentAlignment=Alignment.Center){MusicControlIcon(action,if(enabled)Color.White else Color.White.copy(alpha=.45f),Modifier.fillMaxSize().padding(if(action=="play"||action=="pause")11.dp else 7.dp))}
}

@Composable private fun MusicControlIcon(action:String,color:Color,modifier:Modifier=Modifier){
    androidx.compose.foundation.Canvas(modifier){
        val w=size.width;val h=size.height;val stroke=(size.minDimension*.09f).coerceAtLeast(1.4.dp.toPx())
        when(action){
            "play"->{val p=Path().apply{moveTo(w*.28f,h*.12f);lineTo(w*.82f,h*.5f);lineTo(w*.28f,h*.88f);close()};drawPath(p,color)}
            "pause"->{drawRoundRect(color,Offset(w*.25f,h*.16f),androidx.compose.ui.geometry.Size(w*.16f,h*.68f),androidx.compose.ui.geometry.CornerRadius(stroke));drawRoundRect(color,Offset(w*.59f,h*.16f),androidx.compose.ui.geometry.Size(w*.16f,h*.68f),androidx.compose.ui.geometry.CornerRadius(stroke))}
            "previous","next"->{
                val previous=action=="previous";val barX=if(previous)w*.20f else w*.80f
                drawLine(color,Offset(barX,h*.18f),Offset(barX,h*.82f),stroke,androidx.compose.ui.graphics.StrokeCap.Round)
                val path=Path().apply{if(previous){moveTo(w*.25f,h*.5f);lineTo(w*.73f,h*.18f);lineTo(w*.73f,h*.82f)}else{moveTo(w*.75f,h*.5f);lineTo(w*.27f,h*.18f);lineTo(w*.27f,h*.82f)};close()}
                drawPath(path,color)
            }
        }
    }
}

@Composable private fun MusicProgress(value:Float,modifier:Modifier,enabled:Boolean,onSeek:(Float)->Unit){
    var dragValue by remember{mutableFloatStateOf(value)}
    var dragging by remember{mutableStateOf(false)}
    androidx.compose.foundation.Canvas(modifier.semantics{contentDescription=uiString(R.string.playback_progress);progressBarRangeInfo=androidx.compose.ui.semantics.ProgressBarRangeInfo(value,0f..1f);setProgress{target->if(enabled){onSeek(target.coerceIn(0f,1f));true}else false}}.then(if(enabled)Modifier.pointerInput(enabled){detectHorizontalDragGestures(onDragStart={position->dragging=true;dragValue=(position.x/size.width).coerceIn(0f,1f)},onHorizontalDrag={change,_->dragValue=(change.position.x/size.width).coerceIn(0f,1f);change.consume()},onDragEnd={onSeek(dragValue);dragging=false},onDragCancel={dragging=false})}else Modifier)){
        val y=size.height/2;val radius=size.height/2
        drawRoundRect(Color.White.copy(alpha=.30f),Offset(0f,y-radius),androidx.compose.ui.geometry.Size(size.width,size.height),androidx.compose.ui.geometry.CornerRadius(radius))
        val end=size.width*(if(dragging)dragValue else value).coerceIn(0f,1f)
        if(end>0f)drawRoundRect(Color.White.copy(alpha=.94f),Offset(0f,y-radius),androidx.compose.ui.geometry.Size(end,size.height),androidx.compose.ui.geometry.CornerRadius(radius))
        if(enabled)drawCircle(Color.White, radius=size.height*1.25f, center=Offset(end.coerceIn(0f,size.width),y))
    }
}
