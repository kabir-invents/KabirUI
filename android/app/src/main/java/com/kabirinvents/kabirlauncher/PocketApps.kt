package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class PocketEntry(val id:String,val title:String,val body:String="",val checked:Boolean=false,val target:Long=0L,val apps:List<String> = emptyList(),val pinned:Boolean=false,val lastDoneDay:String="",val streak:Int=0) {
    fun json()=JSONObject().put("id",id).put("title",title).put("body",body).put("checked",checked).put("target",target).put("apps",JSONArray(apps)).put("pinned",pinned).put("last_done_day",lastDoneDay).put("streak",streak)
    companion object { fun read(j:JSONObject)=PocketEntry(j.optString("id",UUID.randomUUID().toString()),j.optString("title").take(80),j.optString("body").take(2000),j.optBoolean("checked"),j.optLong("target"),(0 until j.optJSONArray("apps").let{it?.length()?:0}).mapNotNull{j.optJSONArray("apps")?.optString(it)?.takeIf(String::isNotBlank)},j.optBoolean("pinned"),j.optString("last_done_day"),j.optInt("streak").coerceAtLeast(0)) }
}

private object PocketStore {
    private const val PREF="kabir_pocket_apps_v1"
    fun read(a:MainActivity,id:String):List<PocketEntry> = runCatching {
        val raw=a.getSharedPreferences(PREF,0).getString(id,"[]") ?: "[]"; val arr=JSONArray(raw)
        (0 until arr.length()).map{PocketEntry.read(arr.getJSONObject(it))}.take(300)
    }.getOrDefault(emptyList())
    fun write(a:MainActivity,id:String,items:List<PocketEntry>) { a.getSharedPreferences(PREF,0).edit().putString(id,JSONArray().also{arr->items.take(300).forEach{arr.put(it.json())}}.toString()).apply() }
}

/** Sample content stays in memory and never changes the user's notes, habits, or timers. */
@Composable internal fun PocketAppsMarketPreview(a:MainActivity,id:String,compact:Boolean=false){
    val accent=MaterialTheme.colorScheme.primary
    val today=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
    val examples=remember(id){when(id){
        "app_stacks"->listOf(PocketEntry("sample-stack","Study desk","",apps=a.apps.filterNot{it.key.startsWith("kabirui://")}.take(3).map{it.key}))
        "link_board"->listOf(PocketEntry("sample-link","Android guides","https://developer.android.com",pinned=true),PocketEntry("sample-map","Places to visit","https://maps.google.com"))
        "quick_notes"->listOf(PocketEntry("sample-note","Ideas for the weekend","Visit the bookshop\nTry a new coffee place",pinned=true),PocketEntry("sample-note-2","Remember this","A small thought, kept close."))
        "text_snippets"->listOf(PocketEntry("sample-reply","On my way","On my way — see you in ten minutes!"),PocketEntry("sample-thanks","Thank you","Thanks for your help. I appreciate it."))
        "shopping_list"->listOf(PocketEntry("sample-milk","Oat milk","1 carton",checked=true),PocketEntry("sample-bread","Sourdough","1 loaf"),PocketEntry("sample-apples","Apples","4 pieces"))
        "daily_checkin"->listOf(PocketEntry("sample-walk","Go for a walk","A little fresh air",checked=true),PocketEntry("sample-read","Read a chapter","Start with ten minutes"))
        "habit_tracker"->listOf(PocketEntry("sample-habit","Read every day",lastDoneDay=today,streak=5),PocketEntry("sample-water","Drink water",lastDoneDay=today,streak=3))
        "countdown_board"->listOf(PocketEntry("sample-date","Weekend away",target=System.currentTimeMillis()+12L*86_400_000),PocketEntry("sample-birthday","Birthday",target=System.currentTimeMillis()+30L*86_400_000))
        else->emptyList()
    }}
    val displayExamples=examples.map{it.copy(title=uiText(it.title),body=uiText(it.body))}
    Column(Modifier.fillMaxSize().padding(if(compact)6.dp else 18.dp),verticalArrangement=Arrangement.spacedBy(if(compact)5.dp else 12.dp)){
        Text(uiText(pocketTitle(id)),fontSize=if(compact)9.sp else 21.sp,fontWeight=FontWeight.SemiBold,maxLines=if(compact)2 else 3,overflow=TextOverflow.Ellipsis)
        if(!compact)Text(uiText(pocketSubtitle(id)),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        when(id){
            "optimized_widgets"->{
                if(!compact)Text(uiString(R.string.battery_collection),fontSize=10.sp,letterSpacing=1.sp,color=accent)
                Box(Modifier.fillMaxWidth().weight(1f)){BatteryTrioWidget(a,Modifier.fillMaxSize(),preview=true)}
                if(!compact){Text(uiString(R.string.phone_watch_earbuds),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(uiString(R.string.music_notes_timers_dates_weather_and_shortcuts),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            }
            "focus_sessions"->{
                Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(if(compact)8.dp else 22.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("25:00",fontSize=if(compact)24.sp else 52.sp,fontWeight=FontWeight.Light,color=accent)
                        Text(uiString(R.string.choose_a_session_length),fontSize=if(compact)6.sp else 13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(!compact){Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(15,25,45,60).forEach{FilterChip(it==25,onClick={},label={Text("${it}m")})}};PremiumButton(uiString(R.string.start_focus),{})}
                    }
                }
                if(!compact){Text(uiString(R.string.recent_rounds),fontSize=11.sp,letterSpacing=1.sp,color=accent);Text(uiString(R.string.morning_reading),fontSize=14.sp);Text(uiString(R.string.study_session),fontSize=14.sp)}
            }
            "habit_tracker"->if(!compact)HabitPanel(displayExamples,{},Modifier.weight(1f)) else displayExamples.take(2).forEach{MarketExampleRow("✓  ${it.title}",pocketStreakDays(it.streak))}
            else->{
                if(id=="daily_checkin")Text(uiString(R.string.n_1_of_2_done_today),fontSize=if(compact)8.sp else 20.sp,color=accent)
                if(id=="app_stacks")Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){examples.firstOrNull()?.apps?.forEach{key->a.apps.firstOrNull{it.key==key}?.let{AppIcon(it,a.round,Modifier.size(if(compact)20.dp else 48.dp))}}}
                displayExamples.take(if(compact)2 else 3).forEach{e->
                    if(compact)MarketExampleRow((if(e.checked)"✓  " else "")+e.title,when(id){"countdown_board"->pocketDaysToGo(countdownDays(e.target));"app_stacks"->uiFormat(R.string.pocket_app_stack_count,"count" to e.apps.size);else->e.body})
                    else PocketCard(e,id,{}, {}, {},onDelete={})
                }
                if(!compact){Spacer(Modifier.weight(1f));PremiumButton(uiText(when(id){"app_stacks"->"New app stack";"link_board"->"Save a link";"quick_notes"->"New note";"text_snippets"->"New snippet";"countdown_board"->"Add a date";"daily_checkin"->"Add a priority";else->"Add an item"}),{})}
            }
        }
        if(!compact)Text(uiString(R.string.example_content),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun MarketExampleRow(title:String,detail:String){
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(8.dp),color=MaterialTheme.colorScheme.surface){
        Column(Modifier.padding(6.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(title,fontSize=8.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(detail.isNotBlank())Text(detail,fontSize=6.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable internal fun PocketCollectionWidget(a:MainActivity,kind:String,item:HomeItem?=null,preview:Boolean=false,onOpen:()->Unit){
    val clipboard=LocalClipboardManager.current
    val prefs=remember{a.getSharedPreferences("kabir_pocket_apps_v1",0)}
    var stored by remember(kind,a.accessVersion){mutableStateOf(PocketStore.read(a,kind))}
    DisposableEffect(prefs,kind){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,key->if(key==kind)stored=PocketStore.read(a,kind)}
        if(!preview)prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{if(!preview)prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val appearance=PocketWidgetAppearance.decode(item?.settingsJson.orEmpty())
    val accent=pocketWidgetAccents[appearance.accent]
    val today=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
    val data=if(preview)listOf(PocketEntry("example-1",when(kind){"shopping_list"->"Oat milk";"habit_tracker"->"Read every day";"daily_checkin"->"Go for a walk";"link_board"->"Android guides";"text_snippets"->"On my way";"app_stacks"->"Study desk";"countdown_board"->"Weekend away";else->"A thought to keep"},when(kind){"text_snippets"->"On my way. See you soon!";"link_board"->"https://developer.android.com";else->"Keep it close to home"},target=System.currentTimeMillis()+12L*86_400_000,streak=5))else stored
    fun save(next:List<PocketEntry>){if(!preview){stored=next;PocketStore.write(a,kind,next);if(kind=="daily_checkin")a.getSharedPreferences("kabir_daily_checkin",0).edit().putString("day",today).apply()}}
    fun setChecked(entry:PocketEntry,on:Boolean){if(preview)return;save(stored.map{row->if(row.id!=entry.id)row else if(kind=="habit_tracker")row.copy(lastDoneDay=if(on)today else "",streak=if(on){val yesterday=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date(System.currentTimeMillis()-86_400_000L));if(row.lastDoneDay==yesterday)row.streak+1 else 1}else (row.streak-1).coerceAtLeast(0))else row.copy(checked=on)})}
    val visible=data.filter{appearance.showCompleted || !(if(kind=="habit_tracker")it.lastDoneDay==today else it.checked)}.sortedByDescending{it.pinned}.take(appearance.maxItems)
    if(kind=="focus_sessions"){
        val config=TimerWidgetSettings.fromJson(item?.settingsJson.orEmpty())
        TimerWidget(config,{next->if(item!=null&&!preview){a.updateProductivityWidgetSettings(item.id,kind,next.toJson().toString());if(config.running&&!next.running&&next.remainingSeconds==0L)save(listOf(PocketEntry(UUID.randomUUID().toString(),"Focus round · ${DateFormat.format("d MMM, HH:mm",Date())}"))+stored)}},onOpen,interactive=!preview)
        return
    }
    Surface(Modifier.fillMaxSize().testTag("collection_widget_$kind"),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=appearance.opacity),contentColor=MaterialTheme.colorScheme.onSurface,border=BorderStroke(1.dp,Color.White.copy(alpha=.08f))){
        BoxWithConstraints(Modifier.fillMaxSize()){
            val compact=maxHeight<115.dp
            Column(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=if(compact)0.dp else 6.dp)){
                if(compact){
                    if(visible.isEmpty()){
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=!preview,onClick=onOpen).testTag("collection_widget_edit_$kind"),verticalAlignment=Alignment.CenterVertically){
                            Text(if(appearance.title.isBlank())uiText(optimizedWidgetTemplates.firstOrNull{it.kind==kind}?.title?:pocketTitle(kind))else appearance.title,color=accent,fontSize=13.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                            if(!preview)Text(uiString(R.string.edit),fontSize=12.sp,color=accent)
                        }
                    }else{
                        val entry=visible.first();val checkable=kind in setOf("shopping_list","daily_checkin","habit_tracker");val checked=if(kind=="habit_tracker")entry.lastDoneDay==today else entry.checked
                        val rowModifier=Modifier.fillMaxWidth().heightIn(min=48.dp).then(when{
                            checkable&&!preview->Modifier.toggleable(value=checked,role=Role.Checkbox,onValueChange={setChecked(entry,it)}).testTag("collection_item_check_${entry.id}")
                            !preview->Modifier.clickable{when(kind){"text_snippets"->clipboard.setText(AnnotatedString(entry.body));"link_board"->{val link=entry.body.substringBefore('\n');a.openHttpUrl(link, from="home")};"app_stacks"->entry.apps.forEachIndexed{index,key->a.apps.firstOrNull{it.key==key}?.let{app->a.window.decorView.postDelayed({a.launch(app)},index*450L)}};else->onOpen()}}
                            else->Modifier
                        })
                        Row(rowModifier,verticalAlignment=Alignment.CenterVertically){
                            if(checkable)PocketCheckboxVisual(checked,accent)
                            Text(if(preview)uiText(entry.title)else entry.title,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=if(checked)MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,modifier=Modifier.weight(1f))
                        }
                    }
                }else{
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(if(appearance.title.isBlank())uiText(optimizedWidgetTemplates.firstOrNull{it.kind==kind}?.title?:pocketTitle(kind))else appearance.title,color=accent,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                    if(!preview)TextButton(onClick=onOpen,contentPadding=PaddingValues(horizontal=8.dp),modifier=Modifier.testTag("collection_widget_edit_$kind")){Text(uiString(R.string.edit),fontSize=13.sp)}
                }
                if(visible.isEmpty()&&data.isNotEmpty())Text(uiString(R.string.all_done_for_now),fontSize=13.sp,color=accent)
                else if(visible.isEmpty())Text(uiFormat(R.string.pocket_item_empty_prompt,"content" to when(kind){"shopping_list"->uiString(R.string.pocket_content_items);"habit_tracker"->uiString(R.string.habits);"link_board"->uiString(R.string.links);"app_stacks"->uiString(R.string.pocket_content_app_groups);else->uiString(R.string.pocket_content_generic)}),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
                else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                    items(visible,key={it.id}){entry->
                        val checkable=kind in setOf("shopping_list","daily_checkin","habit_tracker")
                        val checked=if(kind=="habit_tracker")entry.lastDoneDay==today else entry.checked
                        val rowModifier=Modifier.fillMaxWidth().heightIn(min=40.dp).then(when{
                            checkable&&!preview->Modifier.toggleable(value=checked,role=Role.Checkbox,onValueChange={setChecked(entry,it)}).testTag("collection_item_check_${entry.id}")
                            !preview->Modifier.clickable{
                            when(kind){
                                "text_snippets"->{clipboard.setText(AnnotatedString(entry.body))}
                                "link_board"->a.openHttpUrl(entry.body.substringBefore('\n'), from="home")
                                "app_stacks"->entry.apps.forEachIndexed{index,key->a.apps.firstOrNull{it.key==key}?.let{app->a.window.decorView.postDelayed({a.launch(app)},index*450L)}}
                                else->onOpen()
                            }
                            }
                            else->Modifier
                        })
                        Row(rowModifier,verticalAlignment=Alignment.CenterVertically){
                            if(checkable)PocketCheckboxVisual(checked,accent)
                            Column(Modifier.weight(1f)){
                                Text(if(preview)uiText(entry.title)else entry.title,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=if(checked)MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                                val body=if(preview)uiText(entry.body)else entry.body
                                val detail=when(kind){"countdown_board"->pocketDaysToGo(countdownDays(entry.target));"habit_tracker"->pocketStreakDays(entry.streak);"app_stacks"->uiFormat(R.string.pocket_app_stack_count,"count" to entry.apps.size);else->body}
                                if(appearance.showDetails&&detail.isNotBlank())Text(detail,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable private fun PocketCheckboxVisual(checked:Boolean,accent:Color){
    val shape=RoundedCornerShape(6.dp)
    Box(
        Modifier.padding(end=12.dp).size(24.dp)
            .background(if(checked)accent else Color.Transparent,shape)
            .border(1.5.dp,if(checked)accent else MaterialTheme.colorScheme.outline,shape),
        contentAlignment=Alignment.Center
    ){
        if(checked)Text("✓",fontSize=14.sp,fontWeight=FontWeight.Bold,color=Color.Black)
    }
}

private fun pocketTitle(id:String)=if(id=="optimized_widgets")"Kabir Optimized Widgets"else optimizedWidgetTemplates.firstOrNull{it.kind==id}?.title?:"Habits"

private fun pocketSubtitle(id:String)=when(id){
    "optimized_widgets"->"Make a home widget that fits how you use it.";"app_stacks"->"Save the apps you reach for together.";"link_board"->"Your useful places around the web.";"quick_notes"->"Small thoughts, kept close.";"text_snippets"->"Reusable text, ready when you need it.";"focus_sessions"->"A little space for focused work.";"countdown_board"->"Dates you want to keep in view.";"daily_checkin"->"Choose a few things for today.";"shopping_list"->"The things you want to bring home.";else->"Keep a small routine going, day by day."
}

@Composable internal fun PocketAppsScreen(a:MainActivity,id:String,back:()->Unit,widgetEditor:Boolean=false,onAppearance:()->Unit={}){
    if(id=="optimized_widgets") return OptimizedWidgetsScreen(a,back)
    var entries by remember(id){mutableStateOf(PocketStore.read(a,id))}
    fun save(next:List<PocketEntry>){entries=next;PocketStore.write(a,id,next)}
    var showAdd by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(id){if(id in setOf("focus_sessions","countdown_board"))while(true){now=System.currentTimeMillis();delay(if(id=="focus_sessions")1000 else 60_000)}}
    val clipboard= LocalClipboardManager.current
    val addLabel=when(id){"app_stacks"->"New app group";"link_board"->"Save a link";"quick_notes"->"New note";"text_snippets"->"New snippet";"shopping_list"->"Add an item";"countdown_board"->"Add a date";"daily_checkin"->"Add a priority";"habit_tracker"->"Add a habit";else->null}
    val footer:(@Composable ()->Unit)?=if(addLabel==null)null else {{PremiumButton(uiText(addLabel),{showAdd=true},modifier=Modifier.fillMaxWidth())}}
    FocusedTheme(a){FocusedPage(if(widgetEditor)"${uiText(pocketTitle(id))} ${uiText("widget")}" else uiText(pocketTitle(id)),if(widgetEditor)uiText("Manage the content on your home screen.") else uiText(pocketSubtitle(id)),onBack=back,footer=footer){
        if(widgetEditor)TextButton(onClick=onAppearance,modifier=Modifier.testTag("collection_widget_appearance")){Text(uiString(R.string.widget_appearance))}
        when(id){
            "focus_sessions"->FocusSessionsPanel(a,entries,::save,now)
            "countdown_board"->CountdownPanel(a,entries,::save,now,Modifier.weight(1f))
            "daily_checkin"->CheckinPanel(a,entries,::save,Modifier.weight(1f))
            "habit_tracker"->HabitPanel(entries,::save,Modifier.weight(1f))
            else->Unit
        }
        if(id !in setOf("focus_sessions","countdown_board","daily_checkin","habit_tracker")){
            if(entries.size>2)OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth().padding(top=8.dp),singleLine=true,shape=RoundedCornerShape(16.dp),placeholder={Text(uiFormat(R.string.pocket_search_named,"name" to uiText(pocketTitle(id)).lowercase()))})
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=10.dp)){
                if(entries.isEmpty())item{PocketEmptyState(id)}
                val visible=entries.filter{query.isBlank()||it.title.contains(query,true)||it.body.contains(query,true)}.sortedByDescending{it.pinned}
                items(visible,key={it.id}){entry->
                    PocketCard(entry, id, onClick={when(id){
                        "link_board"->a.openHttpUrl(entry.body.substringBefore('\n'), from="home")
                        "app_stacks"->{entry.apps.forEachIndexed{index,key->val app=a.apps.firstOrNull{it.key==key};if(app!=null){if(index==0)a.launch(app)else a.window.decorView.postDelayed({a.launch(app)},450L*index)}}}
                    }},onCopy={clipboard.setText(AnnotatedString(if(id=="quick_notes")"${entry.title}\n${entry.body}"else entry.body));a.message(uiString(R.string.copied))},onToggle={save(entries.map{if(it.id==entry.id)it.copy(checked=!it.checked)else it})},onPin={save(entries.map{if(it.id==entry.id)it.copy(pinned=!it.pinned)else it})},onDelete={save(entries.filterNot{it.id==entry.id})})
                }
            }
        }
        if(showAdd) PocketAddDialog(a,id,onDismiss={showAdd=false},onSave={entry->save(listOf(entry)+entries);showAdd=false})
    }}
}

@Composable private fun PocketEmptyState(id:String){
    val hint=when(id){"app_stacks"->"Group the apps you use for school, work, or a project.";"link_board"->"Save a website, map, or page you often revisit.";"quick_notes"->"Write it down now; search and pin it later.";"shopping_list"->"Add what you need and check it off in the shop.";"habit_tracker"->"Add a habit and check it off when you complete it.";"countdown_board"->"Keep an important date close and see how soon it arrives.";"daily_checkin"->"Add a few small priorities for today.";"text_snippets"->"Save reusable text, then copy it in one tap.";"focus_sessions"->"Completed widget sessions will appear here.";else->"Nothing saved here yet."}
    Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth().padding(top=6.dp,bottom=6.dp)) { Column(Modifier.padding(18.dp)){Text(uiString(R.string.nothing_saved_yet),fontWeight=FontWeight.SemiBold,fontSize=17.sp);Text(uiText(hint),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp,modifier=Modifier.padding(top=5.dp))} }
}

@Composable private fun PocketCard(e:PocketEntry,id:String,onClick:()->Unit,onCopy:()->Unit,onToggle:()->Unit,onPin:()->Unit={},onDelete:()->Unit){
    Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(horizontal=15.dp,vertical=13.dp)){
          Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            if(id in setOf("daily_checkin","shopping_list")) Checkbox(e.checked,onCheckedChange={onToggle()})
            Column(Modifier.weight(1f).clickable(enabled=id=="link_board"||id=="app_stacks"){onClick()}){
                Text(e.title,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis,color=if(e.checked)MaterialTheme.colorScheme.onSurfaceVariant else  MaterialTheme.colorScheme.onSurface)
                val detail=when(id){"link_board"->e.body;"app_stacks"->uiFormat(R.string.pocket_app_stack_detail,"count" to e.apps.size);"quick_notes","text_snippets","shopping_list"->e.body;"habit_tracker"->pocketStreakDays(e.streak);"countdown_board"->pocketCountdownDetail(countdownDays(e.target),DateFormat.format("EEE, d MMM",Date(e.target)).toString());else->e.body}
                if(detail.isNotBlank())Text(detail,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=3,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=4.dp))
            }
          }
          Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.End){
            if(id in setOf("quick_notes","text_snippets"))TextButton(onClick=onCopy){Text(uiString(R.string.copy))}
            if(id in setOf("quick_notes","text_snippets","link_board"))TextButton(onClick=onPin){Text(uiText(if(e.pinned)"Pinned"else"Pin"))}
            TextButton(onClick=onDelete){Text(uiString(R.string.remove))}
          }
        }
    }
}
private fun countdownDays(target:Long):Int {
    val now=System.currentTimeMillis()
    if(target<=now)return 0
    val remainingMillis=target-now
    val dayMillis=86_400_000L
    val days=remainingMillis/dayMillis+if(remainingMillis%dayMillis==0L)0L else 1L
    return days.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
private fun pocketDaysToGo(count:Int)=uiFormat(if(count==1)R.string.pocket_day_to_go_singular else R.string.pocket_days_to_go_plural,"count" to count)
private fun pocketDayStreak(count:Int)=uiFormat(if(count==1)R.string.pocket_day_streak_singular else R.string.pocket_day_streak_plural,"count" to count)
private fun pocketStreakDays(count:Int)=uiFormat(if(count==1)R.string.pocket_streak_days_singular else R.string.pocket_streak_days_plural,"streak" to count)
private fun pocketCountdownDetail(count:Int,date:String)=uiFormat(if(count==1)R.string.pocket_countdown_detail_singular else R.string.pocket_countdown_detail_plural,"count" to count,"date" to date)

@Composable private fun PocketAddDialog(a:MainActivity,id:String,onDismiss:()->Unit,onSave:(PocketEntry)->Unit){
    var title by remember{mutableStateOf("")};var body by remember{mutableStateOf("")};var link by remember{mutableStateOf("")};var chosen by remember{mutableStateOf(setOf<String>())};var error by remember{mutableStateOf("")}
    val apps=remember(a.apps){a.apps.filterNot{it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX)}.sortedBy{it.label.lowercase()}}
    AlertDialog(onDismissRequest=onDismiss,title={Text(uiText(when(id){"app_stacks"->"Create app stack";"link_board"->"Save a link";"quick_notes"->"New note";"text_snippets"->"New snippet";"daily_checkin"->"Add a priority";"shopping_list"->"Add an item";"habit_tracker"->"Add a habit";else->"Add date"}))},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState())){
            OutlinedTextField(title,{title=it.take(80)},label={Text(uiString(R.string.name))},singleLine=true)
            when(id){
                "link_board"->OutlinedTextField(link,{link=it.take(1000)},label={Text(uiString(R.string.web_address))},singleLine=true)
                "quick_notes","text_snippets"->OutlinedTextField(body,{body=it.take(2000)},label={Text(if(id=="quick_notes")uiString(R.string.write_your_note)else uiString(R.string.text_to_copy))},minLines=3,maxLines=7)
                "app_stacks"->{Text(uiString(R.string.choose_apps),fontSize=13.sp,fontWeight=FontWeight.SemiBold);Column(Modifier.heightIn(max=230.dp).verticalScroll(rememberScrollState())){apps.forEach{app->Row(Modifier.fillMaxWidth().clickable{chosen=if(app.key in chosen)chosen-app.key else chosen+app.key}.padding(vertical=2.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(app.key in chosen,{chosen=if(app.key in chosen)chosen-app.key else chosen+app.key});Text(app.label,maxLines=1,overflow=TextOverflow.Ellipsis)}}}}
                "daily_checkin"->OutlinedTextField(body,{body=it.take(240)},label={Text(uiString(R.string.small_first_step_optional))},singleLine=true)
                "shopping_list"->OutlinedTextField(body,{body=it.take(80)},label={Text(uiString(R.string.quantity_or_note_optional))},singleLine=true)
                "habit_tracker"->Text(uiString(R.string.you_can_check_this_habit_off_once_each_day),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                "countdown_board"->OutlinedTextField(body,{body=it.take(16)},label={Text(uiString(R.string.date_yyyy_mm_dd))},placeholder={Text("2026-12-31")},singleLine=true)
            }
            if(error.isNotBlank())Text(uiText(error),color=MaterialTheme.colorScheme.error,fontSize=13.sp)
        }
    },confirmButton={PineGlassButton(onClick={
        val cleanTitle=title.trim();if(cleanTitle.isBlank()){error=uiString(R.string.add_a_name_first);return@PineGlassButton}
        when(id){
            "link_board"->{val normalized=link.trim().let{if(it.startsWith("http://")||it.startsWith("https://"))it else "https://$it"};val uri=runCatching{Uri.parse(normalized)}.getOrNull();if((uri?.scheme!="https"&&uri?.scheme!="http")||uri?.host.isNullOrBlank()||normalized.any(Char::isWhitespace)){error=uiString(R.string.enter_a_valid_web_address);return@PineGlassButton};onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,normalized))}
            "quick_notes","text_snippets"->{if(body.isBlank()){error=uiString(R.string.add_some_text_first);return@PineGlassButton};onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,body.trim()))}
            "app_stacks"->{if(chosen.isEmpty()){error=uiString(R.string.choose_at_least_one_app);return@PineGlassButton};onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,apps=apps.map{it.key}.filter{it in chosen}))}
            "daily_checkin"->onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,body.trim()))
            "shopping_list"->onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,body.trim()))
            "habit_tracker"->onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle))
            "countdown_board"->{val millis=runCatching{SimpleDateFormat("yyyy-MM-dd",Locale.US).apply{isLenient=false}.parse(body.trim())?.time}.getOrNull();if(millis==null||millis<System.currentTimeMillis()){error=uiString(R.string.use_a_future_date_like_2026_12_31);return@PineGlassButton};onSave(PocketEntry(UUID.randomUUID().toString(),cleanTitle,target=millis))}
            else->return@PineGlassButton
        }
    }){Text(uiString(R.string.save))}},dismissButton={PineGlassSecondaryButton(onClick=onDismiss){Text(uiString(R.string.cancel))}})
}

@Composable internal fun FocusSessionHistory(a:MainActivity){
    val rounds=remember(a.accessVersion){PocketStore.read(a,"focus_sessions")}
    Text(uiString(R.string.recent_rounds_2),fontSize=16.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=20.dp,bottom=8.dp))
    if(rounds.isEmpty())Text(uiString(R.string.completed_widget_sessions_will_appear_here),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    else rounds.take(8).forEach{Text("✓  ${it.title}",fontSize=14.sp,modifier=Modifier.padding(vertical=6.dp))}
}

@Composable private fun FocusSessionsPanel(a:MainActivity,entries:List<PocketEntry>,save:(List<PocketEntry>)->Unit,now:Long){
    val prefs=remember{a.getSharedPreferences("kabir_focus_sessions",0)}
    var minutes by remember{mutableIntStateOf(prefs.getInt("minutes",25))};var running by remember{mutableStateOf(prefs.getBoolean("running",false))};var end by remember{mutableLongStateOf(prefs.getLong("end",0L))};var left by remember{mutableLongStateOf(prefs.getLong("left",minutes*60L))}
    fun persist(){prefs.edit().putInt("minutes",minutes).putBoolean("running",running).putLong("end",end).putLong("left",left).apply()}
    val seconds=if(running)((end-now).coerceAtLeast(0L)+999L)/1000L else left
    LaunchedEffect(seconds,running){if(running&&seconds==0L){running=false;left=0;persist();save(listOf(PocketEntry(UUID.randomUUID().toString(),"Focus round · ${DateFormat.format("d MMM, HH:mm",Date(now))}"))+entries)}}
    Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth().padding(top=8.dp,bottom=12.dp)){
        Column(Modifier.padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally){Text("${seconds/60}:${(seconds%60).toString().padStart(2,'0')}",fontSize=52.sp,fontWeight=FontWeight.Light);Text(if(running)uiString(R.string.stay_with_one_thing)else uiString(R.string.choose_a_session_length),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(top=14.dp,bottom=14.dp)){listOf(15,25,45,60).forEach{m->FilterChip(minutes==m&&!running,onClick={if(!running){minutes=m;left=m*60L;persist()}},label={Text("${m}m")})}}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){PremiumButton(if(running)uiString(R.string.pause)else uiString(R.string.start_focus),{if(running){left=seconds;running=false;end=0}else{if(left<=0L||left>minutes*60L)left=minutes*60L;end=System.currentTimeMillis()+left*1000L;running=true};persist()});if(running||left<minutes*60L)PremiumButton(uiString(R.string.reset),{running=false;end=0;left=minutes*60L;persist()},secondary=true)}
        }
    }
    Text(uiString(R.string.recent_rounds_2),fontSize=11.sp,letterSpacing=0.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=8.dp,bottom=4.dp))
    if(entries.isEmpty())Text(uiString(R.string.completed_sessions_will_show_up_here),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(8.dp)) else entries.take(8).forEach{Text("✓   ${it.title}",fontSize=14.sp,modifier=Modifier.padding(vertical=6.dp))}
}

@Composable private fun CountdownPanel(a:MainActivity,entries:List<PocketEntry>,save:(List<PocketEntry>)->Unit,now:Long,modifier:Modifier=Modifier){
    if(entries.isEmpty())PocketEmptyState("countdown_board") else Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        entries.sortedBy{it.target}.forEach{e->PocketCard(e,"countdown_board",{}, {}, {}, onDelete={save(entries.filterNot{it.id==e.id})})}
    }
}
@Composable private fun CheckinPanel(a:MainActivity,entries:List<PocketEntry>,save:(List<PocketEntry>)->Unit,modifier:Modifier=Modifier){
    val today=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
    val prefs=remember{a.getSharedPreferences("kabir_daily_checkin",0)};var day by remember{mutableStateOf(prefs.getString("day","")?:"")};var streak by remember{mutableIntStateOf(prefs.getInt("streak",0))}
    if(day!=today){val yesterday=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date(System.currentTimeMillis()-86_400_000L));streak=if(day==yesterday)streak else 0;day=today;prefs.edit().putString("day",today).putInt("streak",streak).apply();save(entries.map{it.copy(checked=false)})}
    val done=entries.count{it.checked};val finished=prefs.getString("finished_day","")==today
    if(entries.isEmpty())PocketEmptyState("daily_checkin") else Column(modifier) {
      Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(uiFormat(R.string.pocket_checklist_done_count,"done" to done,"total" to entries.size),fontSize=20.sp,fontWeight=FontWeight.SemiBold);Text(uiFormat(if(streak==1)R.string.pocket_checkin_streak_singular else R.string.pocket_checkin_streak_plural,"streak" to streak),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)};if(done==entries.size&&!finished){TextButton(onClick={streak++;prefs.edit().putInt("streak",streak).putString("finished_day",today).apply();save(entries)}){Text(uiString(R.string.finish_today))}}else if(finished){Text(uiString(R.string.done_for_today),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
      LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=8.dp)){items(entries,key={it.id}){e->PocketCard(e,"daily_checkin",{}, {}, {save(entries.map{if(it.id==e.id)it.copy(checked=!it.checked)else it})},onDelete={save(entries.filterNot{it.id==e.id})})}}
    }
}

@Composable private fun HabitPanel(entries:List<PocketEntry>,save:(List<PocketEntry>)->Unit,modifier:Modifier=Modifier){
    val fmt=remember{SimpleDateFormat("yyyy-MM-dd",Locale.US)}
    val today=fmt.format(Date());val yesterday=fmt.format(Date(System.currentTimeMillis()-86_400_000L))
    val done=entries.count{it.lastDoneDay==today}
    if(entries.isEmpty())PocketEmptyState("habit_tracker") else Column(modifier){
     Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){Column{Text(uiFormat(R.string.pocket_daily_done_count,"done" to done,"total" to entries.size),fontSize=20.sp,fontWeight=FontWeight.SemiBold);Text(uiString(R.string.a_streak_grows_when_you_check_in_on_consecutive_days),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
     LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=8.dp)){
        items(entries,key={it.id}){e->val checked=e.lastDoneDay==today;val streak=if(e.lastDoneDay==today||e.lastDoneDay==yesterday)e.streak else 0
            Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){
                Row(Modifier.fillMaxWidth().clickable(enabled=!checked){val nextStreak=if(e.lastDoneDay==yesterday)e.streak+1 else 1;save(entries.map{if(it.id==e.id)it.copy(lastDoneDay=today,streak=nextStreak)else it})}.padding(start=8.dp,end=16.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(checked,{if(!checked){val nextStreak=if(e.lastDoneDay==yesterday)e.streak+1 else 1;save(entries.map{if(it.id==e.id)it.copy(lastDoneDay=today,streak=nextStreak)else it})}});Column(Modifier.weight(1f)){Text(e.title,fontSize=16.sp,fontWeight=FontWeight.SemiBold);Text(uiFormat(if(streak==1)R.string.pocket_streak_days_singular else R.string.pocket_streak_days_plural,"streak" to streak),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)};TextButton(onClick={save(entries.filterNot{it.id==e.id})}){Text(uiString(R.string.remove))}}
            }
        }
     }
    }
}

