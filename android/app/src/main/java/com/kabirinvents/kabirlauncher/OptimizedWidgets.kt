package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

internal data class OptimizedWidgetTemplate(val kind:String,val title:String,val description:String,val group:String)
internal val optimizedWidgetTemplates=listOf(
    OptimizedWidgetTemplate("music","Music","Artwork and controls for your active player","Devices"),
    OptimizedWidgetTemplate("weather","Weather","Conditions and forecast for your chosen city","Devices"),
    OptimizedWidgetTemplate("battery","Phone battery","Live charge and charging status","Devices"),
    OptimizedWidgetTemplate("timer","Focus timer","A timer you can start from home","Everyday"),
    OptimizedWidgetTemplate("countdown","Countdown","One date to look forward to","Everyday"),
    OptimizedWidgetTemplate("quick_note","Quick note","Write or dictate a note","Everyday"),
    OptimizedWidgetTemplate("quick_apps","App shortcuts","Your dock and recent apps","Everyday"),
)

internal fun optimizedWidgetSize(kind:String,shape:String,columns:Int,rows:Int):Pair<Int,Int>{
    val desired=when(shape){"compact"->2 to 1;"square"->2 to 2;else->4 to 2}
    return desired.first.coerceIn(1,columns.coerceAtLeast(1)) to desired.second.coerceIn(1,rows.coerceAtLeast(1))
}

@Composable internal fun OptimizedWidgetsScreen(a:MainActivity,back:()->Unit,onConfigure:(String)->Unit={}){
    val prefs=remember{a.getSharedPreferences("optimized_widgets",0)}
    var selected by rememberSaveable{mutableStateOf(prefs.getString("template","battery").takeIf{v->optimizedWidgetTemplates.any{it.kind==v}}?:"battery")}
    var shape by rememberSaveable{mutableStateOf(prefs.getString("shape","wide").takeIf{it in setOf("compact","square","wide")}?:"wide")}
    var group by rememberSaveable{mutableStateOf("All")}
    var query by rememberSaveable{mutableStateOf("")}
    var addedId by rememberSaveable{mutableStateOf<String?>(null)}
    var addedPage by rememberSaveable{mutableIntStateOf(0)}
    val template=optimizedWidgetTemplates.firstOrNull { it.kind == selected } ?: optimizedWidgetTemplates.first { it.kind == "battery" }
    val compactHeight=LocalConfiguration.current.screenHeightDp<=420
    val size=optimizedWidgetSize(template.kind,shape,a.columns,a.rows)
    val visible=optimizedWidgetTemplates.filter{(group=="All"||it.group==group)&&(query.isBlank()||"${it.title} ${it.description}".contains(query,true))}
    val listState=rememberLazyListState()
    val scope=rememberCoroutineScope()
    fun pick(kind:String){selected=kind;addedId=null;prefs.edit().putString("template",kind).apply();scope.launch{listState.animateScrollToItem(0)}}
    FocusedTheme(a){FocusedPage("Kabir Optimized Widgets",onBack=back,footer={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            if(addedId!=null){
                Text(uiFormat(R.string.added_to_home_page, "page" to (addedPage + 1)),fontSize=13.sp,color=MaterialTheme.colorScheme.primary)
                PremiumButton(uiString(R.string.configure_widget),{addedId?.let(onConfigure)},modifier=Modifier.testTag("optimized_widget_configure"))
            }else PremiumButton(uiString(R.string.add_to_home),{
                a.addOptimizedWidget(template.kind,size.first,size.second)?.let{addedId=it.id;addedPage=it.page}
            },modifier=Modifier.testTag("optimized_widget_add"))
        }
    }){
        LazyColumn(Modifier.weight(1f).testTag("optimized_widgets_content"),state=listState,verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=20.dp)){
            item{
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        Text(uiText(template.title),fontSize=19.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                        Text("${size.first} × ${size.second}",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,softWrap=false,modifier=Modifier.padding(start=8.dp))
                    }
                    Text(uiString(R.string.widget_size),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(Modifier.testTag("optimized_widget_size_options"),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        items(listOf("compact" to "Compact","square" to "Square","wide" to "Wide")){(key,label)->
                            FilterChip(shape==key,{shape=key;addedId=null;prefs.edit().putString("shape",key).apply()},label={Text(uiText(label))},modifier=Modifier.testTag("optimized_shape_$key"))
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
                        val previewWidth=when{compactHeight&&shape=="square"->minOf(maxWidth,128.dp);compactHeight->minOf(maxWidth,256.dp);shape=="square"->minOf(maxWidth,190.dp);else->maxWidth}
                        val previewHeight=if(compactHeight){if(shape=="square")previewWidth else (previewWidth/2).coerceAtLeast(96.dp)}else(previewWidth.value*size.second/size.first).dp.coerceIn(100.dp,210.dp)
                        Box(Modifier.width(previewWidth).height(previewHeight).testTag("optimized_widget_preview")){
                            OptimizedWidgetPreview(a,template.kind)
                        }
                    }
                    Text(uiString(R.string.example_preview_2),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(selected=="music"&&!MusicPlaybackRepository.notificationAccessGranted(a)){
                        Text(uiString(R.string.allow_notification_access_to_see_and_control_your_music_you),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick={a.open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.testTag("optimized_music_access")){Text(uiString(R.string.set_up_music_access))}
                    }
                    OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth().testTag("optimized_widget_search"),singleLine=true,placeholder={Text(uiString(R.string.find_a_widget))},shape=RoundedCornerShape(16.dp))
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(listOf("All","Devices","Everyday")){label->FilterChip(group==label,{group=label},label={Text(uiText(label))})}}
                }
            }
            items(visible,key={it.kind}){option->
                Surface(shape=RoundedCornerShape(18.dp),color=if(selected==option.kind)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth().testTag("optimized_template_${option.kind}").selectable(selected==option.kind,onClick={pick(option.kind)},role=Role.RadioButton)){
                    Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){Text(uiText(option.title),fontSize=16.sp,fontWeight=FontWeight.Medium);Text(uiText(option.description),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))}
                        RadioButton(selected==option.kind,onClick=null)
                    }
                }
            }
            if(visible.isEmpty())item{Text(uiString(R.string.no_widgets_match_that_search),fontSize=14.sp)}
        }
    }}
}

@Composable internal fun OptimizedWidgetPreview(a:MainActivity,kind:String){
    when(kind){
        "music"->MusicWidget(a,preview=true)
        "timer"->TimerWidget(TimerWidgetSettings(),{}, {},interactive=false)
        "countdown"->CountdownWidget(CountdownWidgetSettings(),{},interactive=false)
        "quick_note"->QuickNoteWidget(QuickNoteWidgetSettings(),{}, {},{},interactive=false)
        "weather"->WeatherWidget(null,WeatherWidgetSettings(),reducedMotion=a.reducedMotion)
        "battery"->BatteryWidget(a.reducedMotion,preview=true)
        "quick_apps"->QuickAppsWidget(a)
    }
}
