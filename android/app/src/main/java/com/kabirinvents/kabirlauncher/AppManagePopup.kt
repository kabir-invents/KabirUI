package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable internal fun AppManagePopup(
 a:MainActivity,
 app:DeviceApp,
 anchor:Rect,
 homeItemId:String?,
 onDismiss:()->Unit,
 onHome:()->Unit,
 onDock:()->Unit,
 onKabirOpen:(String)->Unit={},
 onKabirManage:(String)->Unit={}
){
 val kabirId=KabirUiFeatureModules.idForAppKey(app.key)?.takeIf{KabirUiFeatureModules.isVirtualAppKey(app.key)}
 val optionalFeature=kabirId?.let{KabirUiFeatureModules.isOptionalFeature(it)}==true
 val density=LocalDensity.current
 val gap=with(density){8.dp.roundToPx()}
 val margin=with(density){12.dp.roundToPx()}
 val position=remember(anchor,gap,margin){object:PopupPositionProvider{
  override fun calculatePosition(anchorBounds:IntRect,windowSize:IntSize,layoutDirection:LayoutDirection,popupContentSize:IntSize):IntOffset {
   val left=(anchor.center.x-popupContentSize.width/2).roundToInt().coerceIn(margin,(windowSize.width-popupContentSize.width-margin).coerceAtLeast(margin))
   val below=anchor.bottom.roundToInt()+gap
   val top=if(below+popupContentSize.height<=windowSize.height-margin)below else anchor.top.roundToInt()-gap-popupContentSize.height
   return IntOffset(left,top.coerceIn(margin,(windowSize.height-popupContentSize.height-margin).coerceAtLeast(margin)))
  }
 }}
 val reveal=remember{Animatable(0f)}
 val scope=rememberCoroutineScope()
 var closing by remember{mutableStateOf(false)}
 var customizing by remember{mutableStateOf(false)}
 var assigningCategory by remember{mutableStateOf(false)}
 var showingDetails by remember{mutableStateOf(false)}
 var confirmingUninstall by remember{mutableStateOf(false)}
 var moreActions by remember(app.key,homeItemId){mutableStateOf(false)}
 fun close(action:()->Unit={}){
  if(closing)return
  closing=true
  if(a.reducedMotion){onDismiss();action()}
  else scope.launch{reveal.animateTo(0f,tween(a.motionDuration(120)));onDismiss();action()}
 }
  LaunchedEffect(Unit){if(a.reducedMotion)reveal.snapTo(1f)else reveal.animateTo(1f,tween(a.motionDuration(160),easing=FastOutSlowInEasing))}
 if(!customizing && !assigningCategory && !showingDetails && !confirmingUninstall) Popup(popupPositionProvider=position,onDismissRequest={close()},properties=PopupProperties(focusable=true,dismissOnBackPress=true,dismissOnClickOutside=true)){
  Surface(Modifier.widthIn(max=(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp-24).coerceAtLeast(1).dp).width(248.dp).graphicsLayer{
   alpha=reveal.value;scaleX=.98f+.02f*reveal.value;scaleY=scaleX
   translationY=-4.dp.toPx()*(1f-reveal.value);transformOrigin=TransformOrigin(.5f,0f)
   },shape=KabirDesign.shape(KabirDesign.Radii.md),color=KabirDesign.chromeSurface,contentColor=MaterialTheme.colorScheme.onSurface,shadowElevation=8.dp,border=BorderStroke(1.dp,Color.White.copy(alpha=.10f))){
    Column(Modifier.heightIn(max=(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp-64).coerceAtLeast(48).dp).verticalScroll(rememberScrollState()).testTag("app_manage_popup_content").padding(vertical=6.dp)){
     Row(Modifier.fillMaxWidth().padding(start=12.dp,end=8.dp,top=8.dp,bottom=8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
      if(kabirId!=null)KabirFeatureLogo(kabirId,Modifier.size(34.dp)) else AppIcon(app,a.round,Modifier.size(34.dp))
      Text(a.appLabel(app),modifier=Modifier.weight(1f).padding(start=10.dp),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
      if(moreActions)TextButton(onClick={moreActions=false},contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp),modifier=Modifier.heightIn(min=36.dp)){Text(uiString(R.string.back),fontSize=12.sp)}
     }
     HorizontalDivider(color=Color.White.copy(alpha=.08f))
     if(moreActions){
       if(app.key in a.hiddenApps)AppManageAction(uiString(R.string.unhide_app),onClick={close{a.toggleHideApp(app.key)}})
       else AppManageAction(uiString(R.string.hide_app),onClick={close{a.toggleHideApp(app.key)}})
       if(app.key in a.lockedApps)AppManageAction(uiString(R.string.unlock_app),onClick={close{a.toggleLockApp(app.key)}})
       else AppManageAction(uiString(R.string.lock_app),onClick={close{a.toggleLockApp(app.key)}})
      AppManageAction(uiString(R.string.move_to_app_category),onClick={assigningCategory=true})
      AppManageAction(uiString(R.string.change_icon_or_name),onClick={customizing=true})
      AppManageAction(uiString(R.string.app_details),onClick={if(kabirId==null)close{a.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+app.key.substringBefore('/'))))}else showingDetails=true})
      if(kabirId!=null && kabirId in KabirUiFeatureModules.ids){
       HorizontalDivider(color=Color.White.copy(alpha=.08f),modifier=Modifier.padding(vertical=4.dp))
       AppManageAction(uiText(if(optionalFeature)"Turn off feature" else "Remove from drawer"),onClick={confirmingUninstall=true},modifier=Modifier.testTag("kabirui_uninstall_${kabirId}"))
      }
     }else{
      if(kabirId!=null)AppManageAction(uiString(R.string.open_app),onClick={close{onKabirOpen(kabirId)}},modifier=Modifier.testTag("kabirui_manage_open_${kabirId}"))
      AppManageAction(if (homeItemId != null) uiString(R.string.remove_home_shortcut) else uiText("Add to home"),onClick={close(onHome)})
      AppManageAction(uiText(if(app.key in a.dock)"Remove from dock" else "Add to dock"),onClick={close(onDock)})
      if(kabirId!=null && kabirId in KabirUiFeatureModules.ids)AppManageAction(uiString(R.string.manage_in_settings),onClick={close{onKabirManage(kabirId)}},modifier=Modifier.testTag("kabirui_manage_features_${kabirId}"))
      AppManageAction(uiString(R.string.app_options),onClick={moreActions=true},trailing="›")
     }
    }
  }
 }
 if(customizing)AppCustomizationDialog(a,app,onClose={customizing=false})
 if(showingDetails && kabirId!=null)AlertDialog(
  onDismissRequest={showingDetails=false},title={Text(a.appLabel(app))},
  text={Text(uiString(R.string.kabirui_shortcut_details))},
  confirmButton={PineGlassButton(onClick={showingDetails=false}){Text(uiString(R.string.done))}}
 )
 if(confirmingUninstall && kabirId!=null)AlertDialog(
  onDismissRequest={confirmingUninstall=false},title={Text(if(optionalFeature)uiFormat(R.string.turn_off_named_feature_question,"app" to a.appLabel(app)) else uiFormat(R.string.remove_named_app_from_drawer_question,"app" to a.appLabel(app)))},
  text={Text(if(optionalFeature)uiFormat(R.string.turning_off_feature_clears_data,"data" to KabirUiFeatureModules.dataSummary(kabirId)) else uiString(R.string.drawer_shortcut_removal_details))},
  confirmButton={PineGlassButton(onClick={confirmingUninstall=false;a.lifecycleScope.launch { try { a.uninstallKabirUiModule(kabirId);a.message(if(optionalFeature)uiFormat(R.string.named_feature_turned_off,"app" to app.label) else uiFormat(R.string.named_app_removed_from_drawer,"app" to app.label)) } catch (_:Exception) { a.message(uiFormat(R.string.couldnt_update_named_app,"app" to app.label)) } };close()}){Text(if(optionalFeature)uiString(R.string.turn_off) else uiString(R.string.remove))}},
  dismissButton={PineGlassSecondaryButton(onClick={confirmingUninstall=false}){Text(uiString(R.string.cancel))}}
 )
 if(assigningCategory)AlertDialog(
  onDismissRequest={assigningCategory=false},
  title={Text(uiFormat(R.string.move_named_app_title,"app" to a.appLabel(app)))},
  text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState())){
   AppDrawerStore.categories(a.drawerConfig).drop(1).forEach{category->
    TextButton(onClick={close{a.drawerConfigChanged{AppDrawerStore.assign(it,listOf(app.key),category.id)}}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(category.localizedTitle(),modifier=Modifier.fillMaxWidth())}
   }
   TextButton(onClick={close{a.drawerConfigChanged{AppDrawerStore.assign(it,listOf(app.key),null)}}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(uiString(R.string.automatic_category),modifier=Modifier.fillMaxWidth())}
  }},
  confirmButton={PineGlassButton(onClick={assigningCategory=false}){Text(uiString(R.string.cancel))}}
 )
}

@Composable private fun AppManageAction(label:String,onClick:()->Unit,modifier:Modifier=Modifier,trailing:String?=null){
  Row(
  modifier.fillMaxWidth().heightIn(min=42.dp).clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=onClick).padding(horizontal=14.dp,vertical=8.dp),
  verticalAlignment=androidx.compose.ui.Alignment.CenterVertically
 ){
   Text(uiText(label),modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurface.copy(alpha=.92f))
   if(trailing!=null)Chevron()
 }
}

@Composable private fun AppCustomizationDialog(a:MainActivity,app:DeviceApp,onClose:()->Unit){
 val saved=a.appCustomizations[app.key]?:AppCustomization()
 var name by remember(app.key){mutableStateOf(saved.label)}
 var showLabel by remember(app.key){mutableStateOf(saved.showLabel)}
 var shape by remember(app.key){mutableIntStateOf(saved.shape)}
 var scale by remember(app.key){mutableFloatStateOf(saved.scale)}
 AlertDialog(onDismissRequest=onClose,title={Text(uiFormat(R.string.customize_named_app_title,"app" to a.appLabel(app)))},text={
  Column(Modifier.heightIn(max=500.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   OutlinedTextField(name,onValueChange={name=it.take(32)},label={Text(uiString(R.string.display_name))},singleLine=true,modifier=Modifier.fillMaxWidth())
   FocusToggle(uiString(R.string.show_app_label),showLabel,"Shown on your home screen and in the app drawer"){showLabel=it}
   Text(uiString(R.string.icon_shape),style=MaterialTheme.typography.labelLarge)
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf(-1 to "Inherit",0 to "System",1 to "Circle",2 to "Squircle",3 to "Teardrop",4 to "Rounded",5 to "Continuous").forEach{(value,label)->FilterChip(selected=shape==value,onClick={shape=value},label={Text(uiText(label),maxLines=1)})}
   }
   Text(uiFormat(R.string.icon_size_percent_label,"percent" to (scale*100).toInt()),style=MaterialTheme.typography.labelLarge)
   LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.icon_size)},value=scale,onValueChange={scale=it},valueRange=.75f..1.25f)
   Text(if(saved.iconUri.isBlank())uiString(R.string.default_icon_label) else uiString(R.string.custom_photo_label),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurface.copy(alpha=.7f))
   PineGlassSecondaryButton(onClick={a.pickAppIcon(app.key)},modifier=Modifier.fillMaxWidth()){Text(uiString(R.string.choose_custom_icon))}
   TextButton(onClick={
    a.resetAppCustomization(app.key);name="";showLabel=true;shape=-1;scale=1f
   },modifier=Modifier.fillMaxWidth()){Text(uiString(R.string.reset_this_app))}
  }
 },confirmButton={PineGlassButton(onClick={
  val current=a.appCustomizations[app.key]?:AppCustomization()
  a.updateAppCustomization(app.key,current.copy(label=name.trim(),showLabel=showLabel,shape=shape,scale=scale));onClose()
 }){Text(uiString(R.string.save))}},dismissButton={PineGlassSecondaryButton(onClick=onClose){Text(uiString(R.string.cancel))}})
}

@Composable internal fun WidgetManagePopup(a:MainActivity,widget:HomeItem,anchor:Rect,onDismiss:()->Unit,onSettings:()->Unit,onResize:()->Unit,onRemove:()->Unit){
 val density=LocalDensity.current
 val gap=with(density){8.dp.roundToPx()}
 val margin=with(density){12.dp.roundToPx()}
 val position=remember(anchor,gap,margin){object:PopupPositionProvider{
  override fun calculatePosition(anchorBounds:IntRect,windowSize:IntSize,layoutDirection:LayoutDirection,popupContentSize:IntSize):IntOffset {
   val left=(anchor.center.x-popupContentSize.width/2).roundToInt().coerceIn(margin,(windowSize.width-popupContentSize.width-margin).coerceAtLeast(margin))
   val below=anchor.bottom.roundToInt()+gap
   val top=if(below+popupContentSize.height<=windowSize.height-margin)below else anchor.top.roundToInt()-gap-popupContentSize.height
   return IntOffset(left,top.coerceIn(margin,(windowSize.height-popupContentSize.height-margin).coerceAtLeast(margin)))
  }
 }}
 val reveal=remember{Animatable(0f)}
 val scope=rememberCoroutineScope()
 var closing by remember{mutableStateOf(false)}
  fun close(action:()->Unit={}){
   if(closing)return
   closing=true
   if(a.reducedMotion){onDismiss();action()}
   else scope.launch{reveal.animateTo(0f,tween(a.motionDuration(120)));onDismiss();action()}
  }
  LaunchedEffect(Unit){if(a.reducedMotion)reveal.snapTo(1f)else reveal.animateTo(1f,tween(a.motionDuration(160),easing=FastOutSlowInEasing))}
 val widgetName=when(widget.kind){
  "clock"->uiString(R.string.clock)
  "battery"->uiString(R.string.battery_3)
  "weather"->uiString(R.string.weather_2)
  QUICK_CARD_KIND->uiString(R.string.quick_card_title)
  else->optimizedWidgetTemplates.firstOrNull{it.kind==widget.kind}?.title?.let{uiText(it).lowercase()}?:uiString(R.string.app).lowercase()
 }
 Popup(popupPositionProvider=position,onDismissRequest={close()},properties=PopupProperties(focusable=true,dismissOnBackPress=true,dismissOnClickOutside=true)){
   Surface(Modifier.widthIn(max=(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp-24).coerceAtLeast(1).dp).width(248.dp).graphicsLayer{
    alpha=reveal.value;scaleX=.98f+.02f*reveal.value;scaleY=scaleX
    translationY=-4.dp.toPx()*(1f-reveal.value);transformOrigin=TransformOrigin(.5f,0f)
   },shape=KabirDesign.shape(KabirDesign.Radii.md),color=KabirDesign.chromeSurface,contentColor=MaterialTheme.colorScheme.onSurface,shadowElevation=8.dp,border=BorderStroke(1.dp,Color.White.copy(alpha=.10f))){
    Column(Modifier.heightIn(max=(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp-64).coerceAtLeast(48).dp).verticalScroll(rememberScrollState()).padding(vertical=6.dp)){
     Text(uiFormat(R.string.manage_named_widget_title,"name" to widgetName),modifier=Modifier.padding(horizontal=14.dp,vertical=8.dp),style=MaterialTheme.typography.titleSmall)
     HorizontalDivider(color=Color.White.copy(alpha=.08f))
     if(widget.kind in listOf("clock","battery","weather"))AppManageAction(uiString(R.string.widget_options),onClick={close(onSettings)})
     else if(widget.kind=="widget")AppManageAction(uiString(R.string.app_widget_options),onClick={close(onSettings)})
     AppManageAction(uiString(R.string.move_or_resize),onClick={close(onResize)})
     AppManageAction(uiString(R.string.remove_widget),onClick={close(onRemove)})
   }
  }
 }
}
