package com.kabirinvents.kabirlauncher

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun MainActivity.hasUsageAccess():Boolean {
 val ops=getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
 return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),packageName)==AppOpsManager.MODE_ALLOWED
}

internal fun MainActivity.suggestApps(apps:List<DeviceApp>,count:Int=8):List<String> {
 val now=System.currentTimeMillis()
 val stats=if(hasUsageAccess())runCatching{
  (getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager)
   ?.queryAndAggregateUsageStats(now-7L*86400000,now)
   ?: emptyMap()
 }.getOrDefault(emptyMap()) else emptyMap()
 val available=apps.filter{it.key.substringBefore('/')!=packageName}.groupBy{it.key.substringBefore('/')}.values.map{it.first()}
 val phone=available.firstOrNull{SuggestedAppRoles.isPhone(it)}
 val messages=available.firstOrNull{SuggestedAppRoles.isMessages(it)}
 val essentials=listOfNotNull(phone?.key,messages?.key).distinct()
 val ranked=available.mapNotNull{app->
  val s=stats[app.key.substringBefore('/')]?:return@mapNotNull null
  if(s.totalTimeInForeground<=0)return@mapNotNull null
  val score=s.totalTimeInForeground.toDouble()*(1.0+0.3*(1.0-(now-s.lastTimeUsed).toDouble()/(7L*86400000)).coerceIn(0.0,1.0))
  app.key to score
 }.sortedByDescending{it.second}.map{it.first}
 return (essentials+ranked+recentApps+available.filter{app->listOf("camera","chrome","browser","gallery","music","mail").any{app.label.contains(it,true)}}.map{it.key}+available.map{it.key}).distinctBy{it.substringBefore('/')}.filter{key->available.any{it.key==key}}.take(maxOf(count.coerceIn(1,14),essentials.size).coerceAtMost(14))
}
internal object SuggestedAppRoles {
 fun isPhone(app:DeviceApp):Boolean{val pkg=app.key.substringBefore('/').lowercase();val label=app.label.lowercase();return pkg in setOf("com.google.android.dialer","com.samsung.android.dialer","com.android.dialer","com.android.phone")||label in setOf("phone","dialer","phone by google","samsung phone")||label.contains("dialer")}
 fun isMessages(app:DeviceApp):Boolean{val pkg=app.key.substringBefore('/').lowercase();val label=app.label.lowercase();return pkg in setOf("com.google.android.apps.messaging","com.samsung.android.messaging","com.android.messaging","com.android.mms")||label in setOf("messages","messaging","samsung messages","google messages")||label.contains("messaging")}
}
@Composable internal fun UsageSuggestions(
 a:MainActivity,apps:List<DeviceApp>,chosen:List<String>,onChoose:(List<String>)->Unit,onManual:()->Unit
){
 val configuration=LocalConfiguration.current
 val compactLandscape=configuration.screenWidthDp>=600 && configuration.screenHeightDp<600
 val access=remember(a.accessVersion){a.hasUsageAccess()}
 var waiting by rememberSaveable{mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var resultMessage by remember{mutableStateOf<String?>(null)}
 val scope=rememberCoroutineScope()
 fun suggest(){if(busy)return;busy=true;scope.launch{try{val result=withContext(Dispatchers.IO){a.suggestApps(apps,8)};onChoose(result);resultMessage=uiFormat(R.string.picked_apps_review_next,"count" to result.size)}catch(_:Throwable){resultMessage=uiString(R.string.auto_pick_apps_failed)}finally{busy=false}}}
 LaunchedEffect(access){if(access && waiting){waiting=false;suggest()}}
 val selectedApps=remember(apps,chosen){chosen.mapNotNull{key->apps.firstOrNull{it.key==key}}}
 val autoAction={if(access)suggest()else{waiting=true;a.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}}
 Column(
  Modifier.fillMaxSize().testTag("setup_app_suggestions").verticalScroll(rememberScrollState())
   .padding(vertical=if(compactLandscape)8.dp else 20.dp),
  verticalArrangement=Arrangement.spacedBy(if(compactLandscape)12.dp else 20.dp,Alignment.CenterVertically)
 ){
  Text(
   if(compactLandscape)uiString(R.string.auto_pick_recent_or_choose)
   else if(access)uiString(R.string.auto_pick_recent_activity)
   else uiString(R.string.auto_pick_recent_activity_or_choose),
   style=MaterialTheme.typography.bodyLarge,color=MaterialTheme.colorScheme.onSurfaceVariant
  )
  if(selectedApps.isNotEmpty()){
   Text(uiFormat(R.string.setup_selected_apps_count,"count" to selectedApps.size),style=MaterialTheme.typography.titleSmall)
   selectedApps.take(8).chunked(if(compactLandscape)8 else 4).forEach{row->
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     row.forEach{app->
      Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
       AppIcon(app,a.round,Modifier.size(36.dp))
       Text(a.appLabel(app),Modifier.padding(top=4.dp),style=MaterialTheme.typography.labelSmall,
        maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
      }
     }
     repeat((if(compactLandscape)8 else 4)-row.size){Spacer(Modifier.weight(1f))}
    }
   }
  }
  resultMessage?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
  val autoLabel=when{
   busy->uiString(if(compactLandscape)R.string.finding_apps else R.string.finding_your_apps)
   compactLandscape->uiString(R.string.auto_pick_apps)
   else->uiString(R.string.auto_pick_digital_wellbeing)
  }
  val manualLabel=uiString(R.string.choose_myself)
  if(compactLandscape){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    PremiumButton(autoLabel,autoAction,modifier=Modifier.weight(1f),enabled=!busy&&apps.isNotEmpty())
    PremiumButton(manualLabel,{waiting=false;onManual()},modifier=Modifier.weight(1f),enabled=!busy,secondary=true)
   }
  }else{
   Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
    PremiumButton(autoLabel,autoAction,enabled=!busy&&apps.isNotEmpty())
    PremiumButton(manualLabel,{waiting=false;onManual()},enabled=!busy,secondary=true)
   }
  }
 }
}


internal fun mergeSuggestedFirstRunApps(
    selected: List<String>, suggested: List<String>, visibleKeys: Set<String>
): List<String> = firstRunAppKeys(selected + suggested, visibleKeys)

@Composable
internal fun FirstRunAutoPick(
    a: MainActivity, apps: List<DeviceApp>, selected: List<String>, onChoose: (List<String>) -> Unit
) {
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val currentApps by rememberUpdatedState(apps)
    val currentSelection by rememberUpdatedState(selected)
    val updateSelection by rememberUpdatedState(onChoose)
    fun pick() {
        if (busy || currentApps.isEmpty() || !a.hasUsageAccess()) return
        busy = true
        message = null
        val snapshot = currentApps
        scope.launch {
            try {
                val suggested = withContext(Dispatchers.IO) { a.suggestApps(snapshot, 8) }
                val combined = mergeSuggestedFirstRunApps(currentSelection, suggested, currentApps.mapTo(HashSet()) { it.key })
                updateSelection(combined)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = uiString(R.string.auto_pick_apps_failed)
            } finally {
                busy = false
            }
        }
    }
    val settingsRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (a.hasUsageAccess()) pick()
        else message = uiString(R.string.turn_on_usage_access_to_rank_apps_from_the_last_seven_days)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PremiumButton(
            uiString(if (busy) R.string.finding_your_apps else R.string.auto_pick_digital_wellbeing),
            {
                if (a.hasUsageAccess()) pick()
                else try {
                    settingsRequest.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                } catch (_: android.content.ActivityNotFoundException) {
                    message = uiString(R.string.auto_pick_apps_failed)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("setup_auto_digital_wellbeing"),
            enabled = !busy && apps.isNotEmpty() && selected.size < 14,
            secondary = true
        )
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
