package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

internal data class PocketWidgetAppearance(val title:String="",val showDetails:Boolean=true,val showCompleted:Boolean=true,val maxItems:Int=6,val opacity:Float=.9f,val accent:Int=0){
    fun toJson()=JSONObject().put("title",title).put("showDetails",showDetails).put("showCompleted",showCompleted).put("maxItems",maxItems).put("opacity",opacity).put("accent",accent).toString()
    companion object{
        fun decode(raw:String):PocketWidgetAppearance=runCatching{val j=JSONObject(raw);PocketWidgetAppearance(j.optString("title").take(40),j.optBoolean("showDetails",true),j.optBoolean("showCompleted",true),j.optInt("maxItems",6).coerceIn(1,12),j.optDouble("opacity",.9).toFloat().takeIf{it.isFinite()}?.coerceIn(.25f,1f)?:.9f,j.optInt("accent",0).coerceIn(0,3))}.getOrDefault(PocketWidgetAppearance())
    }
}

internal val pocketWidgetAccents=listOf(Color.White,Color(0xFFADCDF0),Color(0xFFD3B9EE),Color(0xFFF0CB94))

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun PocketWidgetEditorScreen(a:MainActivity,widget:HomeItem,onBack:()->Unit){
    var appearance by rememberSaveable(widget.id){mutableStateOf(false)}
    if(!appearance){PocketAppsScreen(a,widget.kind,onBack,widgetEditor=true,onAppearance={appearance=true});return}
    var config by remember(widget.id,widget.settingsJson){mutableStateOf(PocketWidgetAppearance.decode(widget.settingsJson))}
    var opacity by remember(config.opacity){mutableFloatStateOf(config.opacity)}
    var limit by remember(config.maxItems){mutableFloatStateOf(config.maxItems.toFloat())}
    fun update(next:PocketWidgetAppearance){config=next;a.updateProductivityWidgetSettings(widget.id,widget.kind,next.toJson())}
    FocusedTheme(a){FocusedPage("Widget appearance","Changes apply to this widget only.",onBack={appearance=false}){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            WidgetSettingsPreview(height = 192.dp){PocketCollectionWidget(a,widget.kind,item=widget.copy(settingsJson=config.toJson()),preview=true,onOpen={})}
            OutlinedTextField(config.title,{update(config.copy(title=it.take(40)))},singleLine=true,label={Text(uiString(R.string.widget_title))},placeholder={Text(uiString(R.string.use_the_default_name))},modifier=Modifier.fillMaxWidth().testTag("collection_widget_title"))
            Text(uiString(R.string.accent),fontSize=14.sp)
            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("White","Blue","Lilac","Gold").forEachIndexed{index,name->FilterChip(config.accent==index,{update(config.copy(accent=index))},label={Text(uiText(name))}) }}
            FocusToggle(uiString(R.string.show_details),config.showDetails){update(config.copy(showDetails=it))}
            if(widget.kind in setOf("habit_tracker","shopping_list","daily_checkin"))FocusToggle(uiString(R.string.show_completed_items),config.showCompleted){update(config.copy(showCompleted=it))}
            Text(uiFormat(R.string.pocket_up_to_item_count,"count" to limit.toInt()),fontSize=14.sp)
            LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.visible_items)},value=limit,onValueChange={limit=it},valueRange=1f..12f,steps=10,onValueChangeFinished={update(config.copy(maxItems=limit.toInt()))})
            Text(uiFormat(R.string.pocket_background_opacity_percent,"percent" to (opacity*100).toInt()),fontSize=14.sp)
            LiquidGlassSlider(modifier=Modifier.semantics{contentDescription=uiString(R.string.background_opacity)},value=opacity,onValueChange={opacity=it},valueRange=.25f..1f,onValueChangeFinished={update(config.copy(opacity=opacity))})
            PremiumButton(uiString(R.string.reset_appearance),{update(PocketWidgetAppearance())},secondary=true)
        }
    }}
}
