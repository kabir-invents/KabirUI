package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class OptimizedWidgetsUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Before fun ready(){
        compose.runOnUiThread{val a=compose.activity;a.power=0;a.systemMotionDisabled=true;a.legalConsentAccepted=true;a.defaultLauncherGatePending=false;a.completeOnboarding();a.getSharedPreferences("optimized_widgets",0).edit().clear().apply()}
        compose.waitUntil(20000){compose.activity.apps.isNotEmpty()}
    }
    private fun show(content:@Composable ()->Unit){compose.runOnUiThread{compose.activity.setContent{FocusedTheme(compose.activity){content()}}};compose.waitForIdle()}
    private fun picture(name:String){val image=compose.onRoot().captureToImage().asAndroidBitmap();File(compose.activity.getExternalFilesDir(null),"optimized-$name.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
    @Test fun galleryAddsTheChosenSizeOnANewPageWhenHomeIsFull(){
        val a=compose.activity;val original=a.items.toList();var configured=""
        try{
            compose.runOnUiThread{a.items.clear();a.items.add(HomeItem("full-page","clock",w=a.columns,h=a.rows))}
            show{OptimizedWidgetsScreen(a,{},onConfigure={configured=it})}
            compose.onNodeWithTag("optimized_widget_preview").assertExists()
            compose.onNodeWithTag("optimized_widgets_content").performScrollToNode(hasTestTag("optimized_widget_preview"))
            compose.onNodeWithTag("optimized_widget_size_options").performScrollToNode(hasTestTag("optimized_shape_square"))
            compose.waitUntil(10_000) { compose.onNodeWithTag("optimized_shape_square").isDisplayed() }
            compose.onNodeWithTag("optimized_shape_square").assertIsDisplayed().performClick()
            compose.onNodeWithTag("optimized_widgets_content").performScrollToNode(hasText("2 × 2"))
            compose.onNodeWithText("2 × 2").assertIsDisplayed()
            compose.onNodeWithTag("optimized_widgets_content").performScrollToNode(hasTestTag("optimized_widget_preview"))
            compose.onNodeWithTag("optimized_widget_preview").assertIsDisplayed()
            picture("gallery-square")
            compose.onNodeWithTag("optimized_widget_add").performClick()
            val widget=a.items.first{it.id!="full-page"}
            Assert.assertEquals("battery",widget.kind);Assert.assertEquals("Square size must be retained",2,widget.w);Assert.assertEquals("Square height must be retained",2,widget.h);Assert.assertEquals("Next page must be used",1,widget.page)
            compose.onNodeWithTag("optimized_widget_configure").performClick();Assert.assertEquals(widget.id,configured)
        }finally{compose.runOnUiThread{a.items.clear();a.items.addAll(original);a.save()}}
    }
    @Test fun everyTemplateRendersAtCompactAndWideSizes(){
        val a=compose.activity
        optimizedWidgetTemplates.forEach{template->
            listOf(160 to 80,320 to 160).forEach{(w,h)->
                show{Box(Modifier.size(w.dp,h.dp)){OptimizedWidgetPreview(a,template.kind)}}
                compose.onRoot().assertExists()
                picture("${template.kind}-${w}x$h")
            }
        }
    }
    @Test fun shoppingWidgetChangesTheSavedList(){
        val a=compose.activity;val prefs=a.getSharedPreferences("kabir_pocket_apps_v1",0);val old=prefs.getString("shopping_list",null)
        try{
            val widget=HomeItem("shopping-test","shopping_list",w=4,h=2)
            compose.runOnUiThread{prefs.edit().putString("shopping_list","""[{"id":"milk","title":"Oat milk","checked":false}]""").apply()}
            show{Box(Modifier.size(320.dp,160.dp)){PocketCollectionWidget(a,widget.kind,item=widget,onOpen={})}}
            picture("shopping-live")
            compose.onNodeWithText("Oat milk").assertIsDisplayed()
            compose.onNodeWithTag("collection_item_check_milk").assertIsOff().assertHasClickAction().performClick()
            compose.waitUntil(2_000){org.json.JSONArray(prefs.getString("shopping_list","[]")).getJSONObject(0).getBoolean("checked")}
            compose.onNodeWithTag("collection_item_check_milk").assertIsOn()
        }finally{compose.runOnUiThread{prefs.edit().putString("shopping_list",old).apply()}}
    }
    @Test fun retiredWidgetsCannotBeAdded(){
        val a=compose.activity
        compose.runOnUiThread {
            val original = a.items.toList()
            val retired = KabirUiFeatureModules.retiredCollectionWidgetKinds + "battery_trio"
            retired.forEach { kind ->
                Assert.assertNull(a.addOptimizedWidget(kind, 4, 2))
                Assert.assertFalse(a.addBuiltInWidget(kind, 4, 2, 0))
            }
            Assert.assertEquals(original, a.items.toList())
        }
    }
}
