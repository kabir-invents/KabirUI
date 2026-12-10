package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.*


internal enum class IconPage(val title:String) { ROOT("Icons"), SHAPE("Icon shape"), SIZE("Icon size"), LABELS("App labels"), PACK("Icon pack"), BADGES("Notification badges") }
@Composable internal fun IconSettingsScreen(a:MainActivity,onBack:()->Unit,preview:(@Composable ()->Unit)?=null,onContinue:(()->Unit)?=null,config:IconConfig=a.iconConfig,badges:BadgeConfig=a.badgeConfig,pack:String=a.iconPack,labels:Boolean=a.labels,onConfig:(IconConfig)->Unit={a.updateIcons(it)},onBadges:(BadgeConfig)->Unit={a.updateBadges(it)},onPack:(String)->Unit={a.iconPack=it;a.save()},onLabels:(Boolean)->Unit={a.labels=it;a.save()},draftPreview:Boolean=false,backdrop:(@Composable BoxScope.()->Unit)?=null) {
 var page by rememberSaveable{mutableStateOf(if(onContinue!=null)IconPage.SHAPE else IconPage.ROOT)}
 val pages=listOf(IconPage.SHAPE,IconPage.SIZE,IconPage.LABELS,IconPage.PACK,IconPage.BADGES)
 var draftConfig by remember(config,draftPreview){mutableStateOf(config)}
 var draftBadges by remember(badges,draftPreview){mutableStateOf(badges)}
 var draftPack by remember(pack,draftPreview){mutableStateOf(pack)}
 var draftLabels by remember(labels,draftPreview){mutableStateOf(labels)}
 val shownConfig=if(draftPreview)draftConfig else config
 val shownBadges=if(draftPreview)draftBadges else badges
 val shownPack=if(draftPreview)draftPack else pack
 val shownLabels=if(draftPreview)draftLabels else labels
 val hasPendingChanges=draftConfig!=config||draftBadges!=badges||draftPack!=pack||draftLabels!=labels
 val applyDraft={
  if(draftConfig!=config)onConfig(draftConfig)
  if(draftBadges!=badges)onBadges(draftBadges)
  if(draftPack!=pack)onPack(draftPack)
  if(draftLabels!=labels)onLabels(draftLabels)
 }
 val pageFooter:(@Composable ()->Unit)?=when {
  draftPreview -> {{PremiumButton(uiString(R.string.apply),applyDraft,enabled=hasPendingChanges,modifier=Modifier.fillMaxWidth().testTag("settings_icons_apply"))}}
  onContinue!=null -> {{PremiumButton(if(page==pages.last())"Continue"else"Next",{val i=pages.indexOf(page);if(i==pages.lastIndex)onContinue()else page=pages[i+1]})}}
  else -> null
 }
 var packs by remember{mutableStateOf<List<InstalledIconPack>>(emptyList())}
 var loading by remember{mutableStateOf(true)}
 var failed by remember{mutableStateOf(false)}
 LaunchedEffect(a.accessVersion){loading=true;try{packs=withContext(Dispatchers.IO){IconPacks.installed(a)};failed=false}catch(e:CancellationException){throw e}catch(_:Exception){failed=true}finally{loading=false}}
 val granted=remember(a.accessVersion){NotificationManagerCompat.getEnabledListenerPackages(a).contains(a.packageName)}
 fun back(){if(onContinue!=null){val i=pages.indexOf(page);if(i>0)page=pages[i-1]else onBack()}else if(page!=IconPage.ROOT)page=IconPage.ROOT else onBack()}
 FocusedTheme(a){FocusedPage(page.title,if(page==IconPage.ROOT)"Customize icon shape, size, labels, and badges."else "",onBack={back()},backdrop=backdrop,footer=pageFooter){
  if(page!=IconPage.ROOT||draftPreview){
   CompositionLocalProvider(LocalPreviewIcons provides shownConfig,LocalPreviewPack provides shownPack,LocalPreviewLabels provides shownLabels,LocalPreviewBadges provides shownBadges){
    if(preview!=null)preview()else CompactPreview{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){a.apps.take(4).forEach{AppIcon(it,a.round,Modifier.size(48.dp))}}}
   }
  }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=24.dp)){
   when(page){
    IconPage.ROOT->pages.forEach{target->NavigationCard(target.title,onClick={page=target})}
    IconPage.SHAPE->listOf("System","Circle","Squircle","Teardrop","Rounded","Continuous").forEachIndexed{i,label->SelectionCard(label,shownConfig.shape==i,{if(draftPreview)draftConfig=shownConfig.copy(shape=i)else onConfig(shownConfig.copy(shape=i))},if(i==5)"Modern soft corners, like One UI icons." else "")}
    IconPage.SIZE->FocusSlider("Icon size",shownConfig.scale,.8f..1.3f,{if(draftPreview)draftConfig=shownConfig.copy(scale=it)else onConfig(shownConfig.copy(scale=it))})
    IconPage.LABELS->{
     FocusToggle(uiString(R.string.show_app_labels),shownLabels,onChange={if(draftPreview)draftLabels=it else onLabels(it)})
     FocusSlider("Label size",shownConfig.textScale,.8f..1.4f,{if(draftPreview)draftConfig=shownConfig.copy(textScale=it)else onConfig(shownConfig.copy(textScale=it))})
     Text(uiString(R.string.hold_an_app_and_tap_customize_to_rename_its_label),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconPage.PACK->{
     SelectionCard(uiString(R.string.system_icons),shownPack.isBlank(),{if(draftPreview)draftPack=""else onPack("")})
     if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
     if(!loading && packs.isEmpty())Text(if(failed)uiString(R.string.icon_packs_load_failed)else uiString(R.string.icon_packs_none_installed),fontSize=13.sp)
     packs.forEach{item->SelectionCard(item.label,shownPack==item.packageName,{if(draftPreview)draftPack=item.packageName else onPack(item.packageName)})}
     Text(uiString(R.string.supports_adw_and_nova_icon_packs_unmatched_apps_keep_their_d),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=12.dp))
    }
    IconPage.BADGES->{
     FocusToggle(uiString(R.string.show_notification_badges),shownBadges.enabled,onChange={if(draftPreview)draftBadges=shownBadges.copy(enabled=it)else onBadges(shownBadges.copy(enabled=it))})
     if(shownBadges.enabled){
      Surface(
       Modifier.fillMaxWidth().padding(bottom=8.dp),
       shape=RoundedCornerShape(16.dp),
       color=KabirDesign.chromeSurface,
       border=BorderStroke(1.dp,Color.White.copy(alpha=if(granted).24f else .12f))
      ){
       Text(
        if(granted)uiString(R.string.notification_access_approved)else uiString(R.string.notification_access_enable_prompt),
        modifier=Modifier.padding(horizontal=14.dp,vertical=13.dp),
        fontSize=14.sp,
        fontWeight=FontWeight.Medium,
        color=if(granted)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface
       )
      }
      PremiumButton(if(granted)uiString(R.string.notification_access_manage)else uiString(R.string.notification_access_enable),{a.open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},secondary=true)
      Text(uiString(R.string.counts_show_active_notifications),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(vertical=12.dp))
      SelectionCard(uiString(R.string.dot),!shownBadges.counts,{if(draftPreview)draftBadges=shownBadges.copy(counts=false)else onBadges(shownBadges.copy(counts=false))})
      SelectionCard(uiString(R.string.count),shownBadges.counts,{if(draftPreview)draftBadges=shownBadges.copy(counts=true)else onBadges(shownBadges.copy(counts=true))})
      SettingsChoice("Color",listOf("0" to "Theme","1" to "Red","2" to "Mint","3" to "Blue","4" to "White"),shownBadges.color.toString()){if(draftPreview)draftBadges=shownBadges.copy(color=it.toInt())else onBadges(shownBadges.copy(color=it.toInt()))}
      SettingsChoice("Corner",listOf("0" to "Top right","1" to "Top left"),shownBadges.position.toString()){if(draftPreview)draftBadges=shownBadges.copy(position=it.toInt())else onBadges(shownBadges.copy(position=it.toInt()))}
      FocusSlider("Badge size",shownBadges.size,.7f..1.3f,{if(draftPreview)draftBadges=shownBadges.copy(size=it)else onBadges(shownBadges.copy(size=it))})
     }
    }
   }
  }
 }}
}
