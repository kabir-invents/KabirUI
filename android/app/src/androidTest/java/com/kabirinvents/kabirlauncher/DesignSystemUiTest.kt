package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

/** Real screens share the same chrome at normal and accessibility text sizes. */
@RunWith(AndroidJUnit4::class)
class DesignSystemUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Before fun ready(){
        compose.runOnUiThread {
            val a=compose.activity
            a.power=0;a.systemMotionDisabled=true;a.legalConsentAccepted=true;a.defaultLauncherGatePending=false
            a.getSharedPreferences("launcher",0).edit().putString("legal_consent_revision",LEGAL_CONSENT_REVISION).putBoolean("default_launcher_pending",false).apply()
            KabirUiFeatureModules.ids.forEach(a::installKabirUiModule)
            a.completeOnboarding()
        }
        compose.waitUntil(20_000){compose.activity.apps.isNotEmpty()}
    }
    private fun show(scale:Float=1f, content:@Composable ()->Unit){
        compose.runOnUiThread { compose.activity.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                FocusedTheme(compose.activity){content()}
            }
        } }
        compose.waitForIdle()
    }
    private fun picture(name:String){
        val image=compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null),"design-$name.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
        }
    }
    @Test fun settingsPagesRenderWithSharedHeadersAtTwoTextSizes(){
        val a=compose.activity
        SettingsPage.entries.forEach { page ->
            listOf(1f,1.6f,2f).forEach { scale ->
                show(scale){SettingsScreen(a,{},{},{},{},initialPage=page)}
                compose.onNodeWithTag("page_title").assertIsDisplayed()
                compose.onNodeWithContentDescription("Back").assertHasClickAction()
                picture("settings-${page.name.lowercase()}-$scale")
            }
        }
    }
    @Test fun featuresAndWidgetToolsUseTheSamePageFrame(){
        val a=compose.activity
        listOf(1f,1.6f,2f).forEach { scale ->
            show(scale){SettingsScreen(a,{},{},{},{},initialPage=SettingsPage.FEATURES)}
            compose.onNodeWithTag("page_title").assertIsDisplayed();picture("features-$scale")
            show(scale){OptimizedWidgetsScreen(a,{})}
            compose.onNodeWithTag("optimized_widget_add").assertIsDisplayed();picture("widgets-$scale")
            show(scale){WallpaperHub(a,{})}
            compose.onNodeWithTag("page_title").assertIsDisplayed();picture("wallpapers-$scale")
        }
    }
    @Test fun sharedSwitchExposesItsCheckedStateAndBackWorks(){
        var value=false;var back=false
        show { FocusedPage("Controls",onBack={back=true}) {
            var checked by remember{mutableStateOf(false)}
            FocusToggle("Test switch",checked,"A readable helper label") {checked=it;value=it}
        } }
        compose.onNode(isToggleable()).assertIsOff().performClick().assertIsOn()
        Assert.assertTrue(value)
        compose.onNodeWithContentDescription("Back").performClick()
        Assert.assertTrue(back)
    }
}


