package com.kabirinvents.kabirlauncher

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
@Composable internal fun UsageSuggestions(a:MainActivity,apps:List<DeviceApp>,onChoose:(List<String>)->Unit,onManual:()->Unit){
 val configuration=LocalConfiguration.current
 val compactLandscape=configuration.screenWidthDp>=600 && configuration.screenHeightDp<600
 val access=remember(a.accessVersion){a.hasUsageAccess()}
 var waiting by rememberSaveable{mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var resultMessage by remember{mutableStateOf<String?>(null)}
 val scope=rememberCoroutineScope()
 fun suggest(){if(busy)return;busy=true;scope.launch{try{val result=withContext(Dispatchers.IO){a.suggestApps(apps,8)};onChoose(result);resultMessage=uiFormat(R.string.picked_apps_review_next,"count" to result.size)}catch(_:Throwable){resultMessage=uiString(R.string.auto_pick_apps_failed)}finally{busy=false}}}
 LaunchedEffect(access){if(access && waiting){waiting=false;suggest()}}
 Card(Modifier.fillMaxWidth().padding(bottom=12.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(uiString(R.string.pick_your_most_used_apps),style=MaterialTheme.typography.titleMedium)
   Text(if(compactLandscape)uiString(R.string.auto_pick_recent_or_choose) else if(access)uiString(R.string.auto_pick_recent_activity) else uiString(R.string.auto_pick_recent_activity_or_choose),style=MaterialTheme.typography.bodySmall)
   resultMessage?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
   val autoAction={if(access)suggest()else{waiting=true;a.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}}
   if(compactLandscape){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     PremiumButton(if(busy)uiString(R.string.finding_apps)else uiString(R.string.auto_pick_apps),autoAction,modifier=Modifier.weight(1f),enabled=!busy&&apps.isNotEmpty())
     PremiumButton(uiString(R.string.choose_myself),{waiting=false;onManual()},modifier=Modifier.weight(1f),enabled=!busy,secondary=true)
    }
   }else{
    PremiumButton(if(busy)uiString(R.string.finding_your_apps)else uiString(R.string.auto_pick_digital_wellbeing),autoAction,enabled=!busy && apps.isNotEmpty())
    PremiumButton(uiString(R.string.choose_myself),{waiting=false;onManual()},enabled=!busy,secondary=true)
   }
  }
 }
}
