package com.kabirinvents.kabirlauncher

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

private val previewInk=Color(0xFFF5F5F5)
private val previewMuted=Color(0xFFA3A3A3)

@Composable private fun introPreviewMotionAllowed(a:MainActivity):Boolean{
 val manager=remember(a){a.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as android.view.accessibility.AccessibilityManager}
 var touchExploration by remember(manager){mutableStateOf(manager.isTouchExplorationEnabled)}
 DisposableEffect(manager){
  val listener=android.view.accessibility.AccessibilityManager.TouchExplorationStateChangeListener{touchExploration=it}
  manager.addTouchExplorationStateChangeListener(listener)
  onDispose{manager.removeTouchExplorationStateChangeListener(listener)}
 }
 return !a.reducedMotion && !touchExploration
}

@Composable internal fun IntroFeaturePage(label:String,title:String,copy:String,preview:@Composable ()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top=8.dp,bottom=16.dp)){
  IntroLabel(label)
  Text(title,fontSize=36.sp,lineHeight=40.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurface,letterSpacing=0.sp)
  IntroCopy(copy)
  preview()
 }
}

@Composable internal fun introPreviewReveal(a:MainActivity):Float{
 val reveal=remember{Animatable(if(a.reducedMotion)1f else 0f)}
 LaunchedEffect(a.reducedMotion){if(a.reducedMotion)reveal.snapTo(1f)else reveal.animateTo(1f,tween(a.motionDuration(600),easing=FastOutSlowInEasing))}
 return reveal.value
}

@Composable private fun PreviewFrame(modifier:Modifier=Modifier,colors:List<Color> = listOf(KabirDesign.chromeRaised,KabirDesign.chromeSurface),content:@Composable BoxScope.()->Unit){
 Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),color=Color.Transparent,border=BorderStroke(1.dp,Color.White.copy(alpha=.12f))){
  Box(Modifier.background(Brush.linearGradient(colors)).padding(20.dp),content=content)
 }
}

@Composable private fun PreviewApp(a:MainActivity,app:DeviceApp?,index:Int,modifier:Modifier=Modifier){
 val well=listOf(Color(0xFFD4D4D4),Color.White,Color(0xFFA3A3A3),Color(0xFFE7E7E7))[index%4]
 Column(modifier,horizontalAlignment=Alignment.CenterHorizontally){
  if(app!=null)AppIcon(app,a.round,Modifier.size(42.dp))else Surface(Modifier.size(42.dp),shape=RoundedCornerShape(KabirDesign.Radii.xs),color=well){
   Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
    Canvas(Modifier.size(18.dp)){
     val stroke=1.6.dp.toPx()
     val c=Color(0xFF141414)
     when(index%4){
      0->{ // phone
       drawRoundRect(c,Offset(size.width*.28f,size.height*.12f),Size(size.width*.44f,size.height*.76f),CornerRadius(stroke),style=Stroke(stroke))
       drawCircle(c,stroke*.6f,Offset(size.width*.5f,size.height*.78f))
      }
      1->{ // message
       drawRoundRect(c,Offset(size.width*.12f,size.height*.22f),Size(size.width*.76f,size.height*.46f),CornerRadius(stroke),style=Stroke(stroke))
       drawLine(c,Offset(size.width*.28f,size.height*.68f),Offset(size.width*.42f,size.height*.52f),stroke)
      }
      2->{ // music note
       drawCircle(c,size.minDimension*.16f,Offset(size.width*.32f,size.height*.68f),style=Stroke(stroke))
       drawLine(c,Offset(size.width*.46f,size.height*.68f),Offset(size.width*.46f,size.height*.22f),stroke)
       drawLine(c,Offset(size.width*.46f,size.height*.22f),Offset(size.width*.72f,size.height*.30f),stroke)
      }
      else->drawCircle(c,size.minDimension*.28f,style=Stroke(stroke))
     }
    }
   }
  }
  Text(app?.let{a.appLabel(it)}?:listOf("Phone","Messages","Music","Camera")[index%4],fontSize=11.sp,color=previewInk,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=8.dp))
 }
}

@Composable private fun IntroSearchGlyph(color:Color){
 Canvas(Modifier.size(18.dp)){
  val stroke=1.6.dp.toPx()
  drawCircle(color,size.minDimension*.32f,Offset(size.width*.4f,size.height*.4f),style=Stroke(stroke))
  drawLine(color,Offset(size.width*.62f,size.height*.62f),Offset(size.width*.92f,size.height*.92f),stroke)
 }
}

private data class IntroDefaultApp(val name: String, val glyph: String, val color: Color)

private val introDefaultApps = listOf(
 IntroDefaultApp("Phone", "Ph", Color(0xFF171717)),
 IntroDefaultApp("Messages", "Ms", Color(0xFF141414)),
 IntroDefaultApp("Camera", "Cm", Color(0xFF1B1B1B)),
 IntroDefaultApp("Gallery", "Gl", Color(0xFF151515)),
 IntroDefaultApp("Clock", "Ck", Color(0xFF191919)),
 IntroDefaultApp("Calendar", "Ca", Color(0xFF141414)),
 IntroDefaultApp("Settings", "St", Color(0xFF1C1C1C)),
 IntroDefaultApp("Notes", "Nt", Color(0xFF161616)),
 IntroDefaultApp("Browser", "Br", Color(0xFF181818)),
 IntroDefaultApp("Music", "Mu", Color(0xFF141414)),
 IntroDefaultApp("Files", "Fl", Color(0xFF1A1A1A)),
 IntroDefaultApp("Calculator", "Cl", Color(0xFF151515)),
 IntroDefaultApp("Contacts", "Ct", Color(0xFF181818)),
 IntroDefaultApp("Weather", "Wt", Color(0xFF141414)),
 IntroDefaultApp("Maps", "Mp", Color(0xFF191919)),
 IntroDefaultApp("Mail", "Ml", Color(0xFF161616))
)

@Composable private fun IntroDefaultTile(app: IntroDefaultApp, iconSize: Dp, showLabel: Boolean = true, modifier: Modifier = Modifier) {
 val squircle = remember { continuousSquircleShape() }
 Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
  Box(
   Modifier.size(iconSize).clip(squircle).background(app.color).border(1.dp, Color.White.copy(alpha = 0.14f), squircle),
   contentAlignment = Alignment.Center
  ) {
   Text(app.glyph, fontSize = (iconSize.value * 0.34f).sp, color = KabirDesign.chromeText, fontWeight = FontWeight.SemiBold)
  }
  if (showLabel) {
   Text(app.name, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = previewInk.copy(alpha = 0.84f), modifier = Modifier.padding(top = 3.dp))
  }
 }
}

private val introAppQueries = listOf(
 listOf("phone", "dialer"),
 listOf("messages", "messaging", "sms"),
 listOf("camera"),
 listOf("gallery", "photos"),
 listOf("clock"),
 listOf("calendar"),
 listOf("settings"),
 listOf("chrome", "browser"),
 listOf("music", "yt music"),
 listOf("files"),
 listOf("calculator"),
 listOf("contacts")
)

private fun resolveDistinctIntroApps(a: MainActivity, count: Int): List<DeviceApp> {
 if (a.apps.isEmpty()) return emptyList()
 val picked = mutableListOf<DeviceApp>()
 val usedKeys = HashSet<String>()
 introAppQueries.forEach { queries ->
  val match = a.apps.firstOrNull { app ->
   if (app.key in usedKeys) return@firstOrNull false
   val lbl = a.appLabel(app).lowercase()
   val pkg = app.key.lowercase()
   queries.any { q -> lbl.contains(q) || pkg.contains(q) }
  }
  if (match != null) {
   picked.add(match)
   usedKeys.add(match.key)
  }
 }
 a.apps.forEach { app ->
  if (picked.size < count && app.key !in usedKeys) {
   picked.add(app)
   usedKeys.add(app.key)
  }
 }
 return picked.take(count)
}

private fun resolveIntroDeviceApp(a: MainActivity, index: Int): DeviceApp? {
 if (a.apps.isEmpty()) return null
 val queries = introAppQueries.getOrNull(index).orEmpty()
 val match = a.apps.firstOrNull { app ->
  val lbl = a.appLabel(app).lowercase()
  val pkg = app.key.lowercase()
  queries.any { q -> lbl.contains(q) || pkg.contains(q) }
 }
 return match ?: a.apps.getOrNull(index % a.apps.size)
}

@Composable internal fun AppDrawerIntroPreview(a:MainActivity, modifier: Modifier = Modifier.height(420.dp)){
 val drawerApps = remember(a.apps) { resolveDistinctIntroApps(a, 12) }
 PreviewFrame(modifier.clearAndSetSemantics{contentDescription=uiString(R.string.intro_drawer_preview_cd)},listOf(KabirDesign.chromeSurface,KabirDesign.chromeBackground)){
  Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.SpaceBetween){
   Surface(Modifier.fillMaxWidth(0.92f).align(Alignment.CenterHorizontally),shape=RoundedCornerShape(22.dp),color=KabirDesign.chromeRaised,border=BorderStroke(1.dp,Color.White.copy(alpha=0.14f))){
    Row(Modifier.padding(horizontal=12.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
     IntroSearchGlyph(previewMuted)
     Text(uiString(R.string.search),fontSize=12.sp,color=previewMuted,modifier=Modifier.padding(start=8.dp).weight(1f))
    }
   }
   Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.SpaceEvenly){
    repeat(3){rowIndex->
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
      repeat(4){colIndex->
       val idx=rowIndex*4+colIndex
       val realApp=drawerApps.getOrNull(idx)
       if(realApp!=null){
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
         AppIcon(realApp, a.round, Modifier.size(44.dp))
         Text(a.appLabel(realApp), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = previewInk.copy(alpha = 0.88f), modifier = Modifier.padding(top = 4.dp))
        }
       }else{
        IntroDefaultTile(introDefaultApps[idx], 44.dp, showLabel = true, modifier = Modifier.weight(1f))
       }
      }
     }
    }
   }
   Row(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally)){
    repeat(4){dot->
     Box(Modifier.size(if(dot==0)7.dp else 5.dp).clip(CircleShape).background(Color.White.copy(alpha=if(dot==0)0.92f else 0.30f)))
    }
   }
   Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally)){
    listOf("Communication","Media","Games","Utilities").forEachIndexed{idx,name->
     Text(name,fontSize=9.5.sp,fontWeight=if(idx==0)FontWeight.SemiBold else FontWeight.Normal,color=Color.White.copy(alpha=if(idx==0)0.92f else 0.36f))
    }
   }
  }
 }
}

 @Composable internal fun SearchIntroPreview(a:MainActivity, modifier: Modifier = Modifier.wrapContentHeight()){
  val scenarios=remember{
   listOf(
    Triple("Messages","Messages","Default app"),
    Triple("42 * 8","= 336","Calculator"),
    Triple("wifi","Wi-Fi","Device settings")
   )
  }
  val suggestedApps = remember(a.apps) { resolveDistinctIntroApps(a, 4) }
  val motionAllowed=introPreviewMotionAllowed(a)
  var step by remember{mutableIntStateOf(0)}
  val currentScenario=scenarios[step%scenarios.size]
  var typed by remember(step){mutableStateOf(if(motionAllowed)"" else currentScenario.first)}
  LaunchedEffect(step,motionAllowed){
   if(!motionAllowed){typed=currentScenario.first;return@LaunchedEffect}
   for(count in 1..currentScenario.first.length){typed=currentScenario.first.take(count);delay(75)}
   delay(2200)
   step=(step+1)%scenarios.size
  }
  val reveal=introPreviewReveal(a)
  PreviewFrame(modifier.clearAndSetSemantics{contentDescription=uiString(R.string.intro_search_preview_cd)},listOf(KabirDesign.chromeSurface,KabirDesign.chromeBackground)){
   Column(Modifier.fillMaxSize().graphicsLayer{alpha=reveal;translationY=(1f-reveal)*10.dp.toPx()},verticalArrangement=Arrangement.SpaceBetween){
    Surface(shape=RoundedCornerShape(20.dp),color=KabirDesign.chromeRaised,border=BorderStroke(1.dp,Color.White.copy(alpha=0.14f))){
     Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
      IntroSearchGlyph(previewInk)
      Text(typed.ifEmpty{uiString(R.string.search)},fontSize=15.sp,color=if(typed.isEmpty())previewMuted else previewInk,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(start=10.dp).weight(1f))
     }
    }
    AnimatedContent(step,transitionSpec={fadeIn(tween(220))+slideInVertically{it/5} togetherWith fadeOut(tween(140))},label="search_demo_results"){s->
     val item=scenarios[s%scenarios.size]
     Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
      Surface(shape=RoundedCornerShape(16.dp),color=KabirDesign.chromeRaised,border=BorderStroke(1.dp,Color.White.copy(alpha=0.12f))){
       Row(Modifier.fillMaxWidth().padding(11.dp),verticalAlignment=Alignment.CenterVertically){
        if(s==0){
         val msgApp=resolveIntroDeviceApp(a, 1)
         if(msgApp!=null)AppIcon(msgApp, a.round, Modifier.size(38.dp))
         else IntroDefaultTile(introDefaultApps[1], 38.dp, showLabel = false)
        }else{
         val iconApp=resolveIntroDeviceApp(a, if(s==1)10 else 6)
         if(iconApp!=null)AppIcon(iconApp, a.round, Modifier.size(38.dp))
         else Box(Modifier.size(38.dp).clip(continuousSquircleShape()).background(Color(0xFF1E1E1E)).border(1.dp,Color.White.copy(alpha=0.14f),continuousSquircleShape()),contentAlignment=Alignment.Center){
          Text(if(s==1)"=" else "St",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
         }
        }
        Column(Modifier.padding(start=10.dp).weight(1f)){
         Text(item.second,fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=previewInk,maxLines=1,overflow=TextOverflow.Ellipsis)
         Text(item.third,fontSize=11.sp,color=previewMuted,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Text(uiString(R.string.open),fontSize=11.sp,color=Color.White.copy(alpha=0.72f),fontWeight=FontWeight.Medium)
       }
      }
      Surface(shape=RoundedCornerShape(14.dp),color=KabirDesign.chromeRaised.copy(alpha=0.72f),border=BorderStroke(1.dp,Color.White.copy(alpha=0.08f))){
       Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        IntroSearchGlyph(previewMuted)
        Text(uiFormat(R.string.intro_search_google_for,"query" to item.first),fontSize=12.sp,color=previewInk.copy(alpha=0.82f),maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(start=10.dp))
       }
      }
     }
    }
    Surface(shape=RoundedCornerShape(16.dp),color=KabirDesign.chromeRaised.copy(alpha=0.65f),border=BorderStroke(1.dp,Color.White.copy(alpha=0.08f))){
     Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      repeat(4){idx->
       val realApp=suggestedApps.getOrNull(idx)
       if(realApp!=null){
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
         AppIcon(realApp, a.round, Modifier.size(38.dp))
         Text(a.appLabel(realApp),fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=previewInk.copy(alpha=0.84f),modifier=Modifier.padding(top=4.dp))
        }
       }else{
        IntroDefaultTile(introDefaultApps[idx], 38.dp, showLabel = true, modifier = Modifier.weight(1f))
       }
      }
     }
    }
   }
  }
 }

@Composable internal fun HomeModesIntroPreview(a:MainActivity){
 val names=listOf("Everyday","Study","Chill")
 val captions=listOf("Daily apps and widgets","Fewer apps for focus","Media and entertainment")
 val backgrounds=listOf(listOf(Color(0xFF303030),Color(0xFF121212)),listOf(Color(0xFF383838),Color(0xFF161616)),listOf(Color(0xFF272727),Color(0xFF0A0A0A)))
 val modeApps=listOf(
  listOf(introDefaultApps[0],introDefaultApps[1],introDefaultApps[2],introDefaultApps[6]),
  listOf(introDefaultApps[4],introDefaultApps[5],introDefaultApps[7],introDefaultApps[11]),
  listOf(introDefaultApps[3],introDefaultApps[8],introDefaultApps[9],introDefaultApps[13])
 )
 var selected by remember{mutableIntStateOf(0)}
 var autoPreview by remember{mutableStateOf(true)}
 val motionAllowed=introPreviewMotionAllowed(a)
 LaunchedEffect(motionAllowed,autoPreview,selected){if(motionAllowed && autoPreview){delay(4600);selected=(selected+1)%names.size}}
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
  Text(uiString(R.string.preview_modes),fontSize=12.sp,color=previewMuted,modifier=Modifier.weight(1f))
  if(motionAllowed)TextButton(onClick={autoPreview=!autoPreview}){Text(uiText(if(autoPreview)"Pause"else"Play"),fontSize=12.sp)}
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  names.forEachIndexed{index,name->FilterChip(selected=selected==index,onClick={autoPreview=false;selected=index},label={Text(uiText(name),fontSize=12.sp)},modifier=Modifier.semantics{contentDescription=uiFormat(R.string.preview_name_home, "name" to uiText(name))})}
 }
 AnimatedContent(selected,transitionSpec={fadeIn(tween(a.motionDuration(280))) togetherWith fadeOut(tween(a.motionDuration(160)))},label="home_modes_preview") { mode->
  PreviewFrame(Modifier.padding(top=12.dp).height(284.dp).clearAndSetSemantics{contentDescription=uiFormat(R.string.preview_name_home,"name" to uiText(names[mode]))+". "+uiText(captions[mode])},backgrounds[mode]){
   Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.SpaceBetween){
    Column{Text(uiText(names[mode]),fontSize=24.sp,fontWeight=FontWeight.Medium,color=previewInk);Text(uiText(captions[mode]),fontSize=12.sp,color=previewMuted,modifier=Modifier.padding(top=6.dp))}
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=Color.White.copy(alpha=.07f)){
     Column(Modifier.padding(16.dp)){Text(uiText(if(mode==1)"Focus mode"else if(mode==2)"Evening mode"else"Daily mode"),fontSize=17.sp,color=previewInk);Text("10:24",fontSize=36.sp,fontWeight=FontWeight.Light,color=previewInk,modifier=Modifier.padding(top=4.dp))}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
     modeApps[mode].forEach{app->IntroDefaultTile(app,42.dp,showLabel=true,modifier=Modifier.weight(1f))}
    }
   }
  }
 }
 Text(uiString(R.string.create_your_own_modes_in_settings),fontSize=12.sp,color=previewMuted,modifier=Modifier.padding(top=14.dp))
}
