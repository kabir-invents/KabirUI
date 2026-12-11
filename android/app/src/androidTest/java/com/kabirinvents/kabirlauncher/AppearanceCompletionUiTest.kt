package com.kabirinvents.kabirlauncher

import android.content.res.Configuration
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

/** Exercises the previously independent modal/editor surfaces in both appearances. */
@RunWith(AndroidJUnit4::class)
class AppearanceCompletionUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Before fun ready(){
        compose.runOnUiThread {
            val a=compose.activity
            a.power=0;a.systemMotionDisabled=true;a.legalConsentAccepted=true;a.defaultLauncherGatePending=false
            a.getSharedPreferences("launcher",0).edit().putString("legal_consent_revision",LEGAL_CONSENT_REVISION).putBoolean("default_launcher_pending",false).apply()
            KabirUiFeatureModules.ids.forEach(a::installKabirUiModule);a.completeOnboarding()
        }
        compose.waitUntil(20_000){compose.activity.apps.isNotEmpty()}
    }
    private var renderCount=0
    private fun show(dark:Boolean=false,scale:Float=1f,content:@Composable ()->Unit){
        val instance=++renderCount
        compose.runOnUiThread { compose.activity.setContent {
            val density=LocalDensity.current
            val config=Configuration(LocalConfiguration.current).apply {
                uiMode=(uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or if(dark)Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            CompositionLocalProvider(LocalConfiguration provides config,LocalDensity provides Density(density.density,scale)) {
                key(instance){FocusedTheme(compose.activity){ Surface(Modifier.fillMaxSize()){content()} }}
            }
        } };compose.waitForIdle()
    }
    private fun picture(name:String){
        compose.waitForIdle()
        val ui=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.waitUntil(12_000){
            ui.dismissPixelLauncherAnr()
            val active=ui.rootInActiveWindow
            active!=null && active.packageName?.toString()==compose.activity.packageName &&
                active.findAccessibilityNodeInfosByText("isn't responding").isEmpty()
        }
        val dialog=compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()
        if(dialog&&android.os.Build.VERSION.SDK_INT<28)return
        val image=if(dialog) checkNotNull(ui.takeScreenshot())
            else runCatching { compose.onRoot().captureToImage().asAndroidBitmap() }
                .getOrElse { ui.takeScreenshot() ?: throw it }
        File(compose.activity.getExternalFilesDir(null),"completion-$name.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun qaCaptureLiquidGlassControlTrial() {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33)
        val a = compose.activity
        val pixels = a.assets.open("wallpapers/aurora.webp").use {
            checkNotNull(android.graphics.BitmapFactory.decodeStream(
                it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            ))
        }.asImageBitmap()
        val ui = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        var clicks = 0
        listOf("current", "lens", "optics").forEach { state ->
            show(dark = true) {
                LiquidGlassControlTrial(pixels, useLens = state != "current", opticalGrid = state == "optics") {
                    clicks++
                }
            }
            val button = compose.onNodeWithText("Continue").assertIsDisplayed().assertHasClickAction()
            val slider = compose.onNodeWithTag("liquid_trial_slider").assertIsDisplayed()
            val before = clicks
            button.performClick()
            compose.runOnIdle {
                Assert.assertEquals(before + 1, clicks)
                Assert.assertTrue(a.window.decorView.isHardwareAccelerated)
            }
            compose.waitUntil(12_000) {
                ui.dismissPixelLauncherAnr()
                ui.rootInActiveWindow?.packageName?.toString() == a.packageName
            }
            val image = checkNotNull(ui.takeScreenshot())
            File(a.getExternalFilesDir(null), "liquid-glass-trial-$state.png").outputStream().use {
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
            slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) {
                Assert.assertTrue(it(.76f))
            }
            compose.waitForIdle()
            compose.onNodeWithText("76%").assertIsDisplayed()
        }
    }

    @Test fun qaCaptureAdaptiveLensInRealSetup() {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33)
        val a = compose.activity
        compose.runOnUiThread {
            a.intent.putExtra(EXTRA_ENABLE_SETUP_LENS_PREVIEW, true)
            a.highContrast = false
        }
        try {
            show(dark = true) { HomeSetup(a, showIntro = true) }
            val label = a.getString(R.string.language_continue)
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("setup_adaptive_glass_scene").fetchSemanticsNodes().isNotEmpty()
            }
            val continueButton = compose.onNodeWithText(label).assertIsDisplayed().assertHasClickAction()
            picture("setup-adaptive-lens")
            continueButton.performClick()
            compose.waitForIdle()

            var sliderValue by mutableFloatStateOf(.55f)
            show(dark = true) {
                SetupLensPreviewScope(a) {
                    Box(Modifier.fillMaxSize()) {
                        SetupAuroraBackdrop(a)
                        Column(Modifier.fillMaxSize().padding(26.dp),
                            verticalArrangement = Arrangement.Center) {
                            FocusSlider("Icon size", sliderValue, 0f..1f, onChange = { sliderValue = it })
                        }
                    }
                }
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("setup_adaptive_glass_scene").fetchSemanticsNodes().isNotEmpty()
            }
            val slider = compose.onNodeWithContentDescription("Icon size").assertIsDisplayed()
            picture("adaptive-lens-slider")
            slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) {
                Assert.assertTrue(it(.73f))
            }
            compose.waitForIdle()
            compose.onNodeWithText("Icon size: 73%").assertIsDisplayed()

            compose.runOnUiThread { a.highContrast = true }
            show(dark = true) { HomeSetup(a, showIntro = true) }
            compose.onNodeWithTag("setup_adaptive_glass_scene").assertDoesNotExist()
            compose.onNodeWithText(label).assertIsDisplayed().assertHasClickAction()
        } finally {
            compose.runOnUiThread {
                a.highContrast = false
                a.intent.removeExtra(EXTRA_ENABLE_SETUP_LENS_PREVIEW)
            }
        }
    }

    @Test fun qaCaptureSharedOpticalControls() {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33)
        val a=compose.activity
        val image=a.assets.open("wallpapers/aurora.webp").use {
            checkNotNull(android.graphics.BitmapFactory.decodeStream(
                it,null,android.graphics.BitmapFactory.Options().apply{inSampleSize=2}
            ))
        }
        val optical=LauncherOpticalMaterial(image)
        var enabled by mutableStateOf(false)
        var active by mutableStateOf(false)
        var slider by mutableFloatStateOf(.56f)
        var pressed by mutableStateOf(false)
        var query by mutableStateOf("")
        var checked by mutableStateOf(false)
        var radio by mutableStateOf(false)
        val glassSurface = SemanticsMatcher.expectValue(LauncherGlassMaterial, true)
        show(dark=true) {
            CompositionLocalProvider(LocalLauncherOptics provides optical) {
                FocusedPage("Liquid Glass","App controls on the Aurora wallpaper",onBack={},footer={
                    PremiumButton("Continue",{pressed=true})
                }) {
                    FocusToggle("Show dock",enabled,"Change the switch without changing its behavior",onChange={enabled=it})
                    SelectionCard("Rounded icons",active,{active=true})
                    FocusSlider("Icon size",slider,0f..1f,{slider=it})
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected=active,onClick={active=!active},label={Text("Categories")})
                        TextButton(onClick={pressed=true}) { Text("More options") }
                    }
                    OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth().testTag("optical_form"))
                    Row {
                        Checkbox(checked,{checked=it},Modifier.testTag("optical_checkbox"))
                        RadioButton(radio,{radio=true},Modifier.testTag("optical_radio"))
                    }
                }
            }
        }
        val toggle=compose.onNodeWithText("Show dock").assertIsOff()
        toggle.performClick().assertIsOn()
        compose.onNodeWithText("Rounded icons").performClick().assertIsSelected()
        compose.onNodeWithText("Categories").assertIsSelected()
        compose.onNodeWithContentDescription("Icon size").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) {
            Assert.assertTrue(it(.73f))
        }
        compose.onNodeWithText("Icon size: 73%").assertIsDisplayed()
        compose.onNodeWithText("Continue").performClick()
        compose.runOnIdle { Assert.assertTrue(pressed) }
        // Exercise the visible controls before focusing the text field opens the IME.
        // Otherwise the keyboard shrinks this short sheet enough to clip the checkbox row.
        compose.onNodeWithTag("optical_checkbox").assert(glassSurface).assertIsDisplayed()
            .performTouchInput { click() }.assertIsOn()
        compose.onNodeWithTag("optical_radio").assert(glassSurface).assertIsDisplayed()
            .performTouchInput { click() }.assertIsSelected()
        val form = compose.onNodeWithTag("optical_form").assert(glassSurface).assertIsDisplayed()
        picture("shared-glass-controls")
        form.performTextReplacement("Aurora")
        compose.runOnIdle { Assert.assertEquals("Aurora",query) }
        show(dark=true) {
            CompositionLocalProvider(LocalLauncherOptics provides optical) {
                SettingsScreen(a, {}, {}, {}, {}, initialPage=SettingsPage.ROOT)
            }
        }
        compose.onNodeWithTag("page_title").assertIsDisplayed()
        picture("shared-glass-settings")
        show(dark=true) {
            CompositionLocalProvider(LocalLauncherOptics provides optical) {
                WidgetsScreen(a,0,onBack={})
            }
        }
        compose.onNodeWithTag("widget_search").assert(glassSurface)
        compose.onAllNodes(glassSurface, useUnmergedTree = true).fetchSemanticsNodes().also { Assert.assertTrue(it.size >= 2) }
        picture("shared-glass-widget-picker")
    }

    @Test fun qaCaptureEverySettingsDestination() {
        val a = compose.activity
        for (page in SettingsPage.entries) {
            show(dark = true) { SettingsScreen(a, {}, {}, {}, {}, initialPage = page) }
            compose.onNodeWithTag("page_title").assertIsDisplayed()
            picture("page-index-${page.name.lowercase()}")
        }
    }

    @Test fun everySettingsDestinationInBothAppearancesAndLargeText(){
        val a=compose.activity
        listOf(false,true).forEach { dark -> listOf(1f,2f).forEach { scale ->
            SettingsPage.entries.forEach { page ->
                show(dark,scale){SettingsScreen(a,{},{},{},{},initialPage=page)}
                compose.onNodeWithTag("page_title").assertIsDisplayed()
                compose.onNodeWithContentDescription("Back").assertHasClickAction()
                picture("settings-${page.name.lowercase()}-$dark-$scale")
            }
        } }
    }
    @Test fun groupedSettingsAtPhoneWidth(){
        val a = compose.activity
        compose.runOnUiThread { resetSettingsNavigationState(a) }
        show(dark = true) { SettingsScreen(a, {}, {}, {}, {}) }
        val density = a.resources.displayMetrics.density
        val back = compose.onNodeWithContentDescription("Back").assertHasClickAction()
        Assert.assertTrue(back.fetchSemanticsNode().boundsInRoot.height >= 48f * density - 1f)
        val home = compose.onNodeWithText("Home screen").performScrollTo().assertHasClickAction()
        Assert.assertTrue(home.fetchSemanticsNode().boundsInRoot.height >= 48f * density - 1f)
        compose.onNodeWithTag("settings_home_hero").assertDoesNotExist()
        picture("grouped-settings-topics")
        compose.onNodeWithTag("settings_search_input").performTextReplacement("search")
        compose.onNodeWithText("Quick search").performScrollTo().assertIsDisplayed()
        picture("grouped-settings-results")
        val clearLabel = a.getString(R.string.settings_clear_search_cd)
        val clear = compose.onNodeWithContentDescription(clearLabel)
        clear.assertHasClickAction()
        Assert.assertTrue(clear.fetchSemanticsNode().boundsInRoot.height >= 48f * density - 1f)
        clear.performClick().assertDoesNotExist()
        compose.onNodeWithTag("settings_search_input").performTextReplacement("search")
        compose.onNodeWithText("Quick search").performClick()
        compose.onNodeWithText(a.getString(R.string.result_types)).performScrollTo().assertIsDisplayed()
        picture("grouped-settings-quick-search")
        compose.runOnIdle { a.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("settings_search_input").assertExists()
    }

    @Test fun settingsTopicsNavigateAndSearchKeepsResultsOnly(){
        val a = compose.activity
        compose.runOnUiThread { resetSettingsNavigationState(a) }
        show(dark = true, scale = 2f) { SettingsScreen(a, {}, {}, {}, {}) }
        compose.onNodeWithTag("settings_home_hero").assertDoesNotExist()
        compose.onNodeWithText("Home screen").performScrollTo().performClick()
        compose.onNodeWithTag("settings_home_layout_preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("settings_search_input").performScrollTo().performTextReplacement("app drawer")
        compose.onNodeWithTag("settings_home_hero").assertDoesNotExist()
        compose.onNodeWithText("App drawer").performScrollTo().performClick()
        val preview = compose.onNodeWithTag("settings_drawer_layout_preview")
        preview.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("List").performScrollTo().performClick()
        compose.onNode(hasTestTag("settings_drawer_layout_preview") and hasAnyDescendant(hasText("Layout: List")))
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun languageSearchKeepsItsLabelWhileTyping() {
        val a = compose.activity
        show(dark = true) { SettingsScreen(a, {}, {}, {}, {}, initialPage = SettingsPage.LANGUAGE) }
        val expected = a.getString(R.string.language_search_placeholder)
        val field = compose.onNodeWithTag("language_search")
        field.assertContentDescriptionEquals(expected)
        field.performTextReplacement("Spanish")
        field.assertContentDescriptionEquals(expected)
    }

    @Test fun pageIndicatorsNameTheirPagesAndSelectWithFullSizeTargets() {
        val a = compose.activity
        val activePage = mutableIntStateOf(0)
        show(dark = true) {
            KabirPageIndicators(4, activePage.intValue, KabirDesign.chromeAccent,
                onSelect = { activePage.intValue = it }, reducedMotion = true,
                modifier = Modifier.fillMaxWidth())
        }
        val first = compose.onNodeWithContentDescription(a.getString(R.string.page_indicator_position, 1, 4))
        val second = compose.onNodeWithContentDescription(a.getString(R.string.page_indicator_position, 2, 4))
        first.assertIsSelected().assertHasClickAction()
        second.assertIsNotSelected().assertHasClickAction()
        val bounds = second.fetchSemanticsNode().boundsInRoot
        val expected = 48f * a.resources.displayMetrics.density - 1f
        Assert.assertTrue(bounds.width >= expected && bounds.height >= expected)
        second.performClick().assertIsSelected()
        first.assertIsNotSelected()
    }

    @Test fun appMenuHasOnlyOneModalAndCustomizationIsAccessible(){
        val a=compose.activity
        listOf(false,true).forEach { dark ->
            val app=a.apps.first{!it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX)}
            show(dark,1f){AppManagePopup(a,app,Rect(20f,100f,80f,160f),null,{},{},{})}
            compose.onNodeWithText("App options").performClick()
            compose.onNodeWithText("Change icon or name").performClick()
            compose.onNodeWithText("Display name").assertExists()
            compose.onNodeWithText("Add to dock").assertDoesNotExist()
            picture("customize-$dark")
            compose.onNode(isToggleable()).assertHasClickAction()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Change icon or name").assertExists()
        }
    }
    @Test fun folderEditorsAndStylePickerInBothAppearances(){
        val a=compose.activity
        val folder=HomeItem("review-folder","folder",title="Everyday apps",children=a.apps.take(10).map{it.key})
        listOf(false,true).forEach { dark ->
            show(dark,2f){FolderEditor(a,folder,0,onClose={})}
            compose.onNodeWithText("Save").assertIsDisplayed();picture("folder-editor-$dark")
            show(dark,2f){FolderPanel(a,folder,{},{})}
            compose.onNodeWithText("Close").assertIsDisplayed();picture("folder-$dark")
            show(dark,2f){WidgetStylePicker(HomeItem("review-clock","clock"),{},{})}
            compose.onNodeWithText("Apply").assertIsDisplayed();picture("style-picker-$dark")
        }
    }
    @Test fun collectionEditorsKeepTheirPrimaryActionReachable(){
        val a=compose.activity
        val labels=mapOf("habit_tracker" to "Add a habit","shopping_list" to "Add an item","daily_checkin" to "Add a priority","countdown_board" to "Add a date","text_snippets" to "New snippet","quick_notes" to "New note","link_board" to "Save a link","app_stacks" to "New app group")
        labels.forEach{(kind,label)->
            a.getSharedPreferences("kabir_pocket_apps_v1",0).edit().putString(kind,"[]").apply()
            show(dark=true,scale=2f){PocketAppsScreen(a,kind,{})}
            compose.onNodeWithText(label).assertIsDisplayed()
            if(kind!="habit_tracker")compose.onNodeWithText("Nothing saved yet").assertExists()
            picture("collection-$kind")
        }
    }
    @Test fun widgetEditorsInBothAppearancesAtLargeText(){
        val a=compose.activity
        listOf(false,true).forEach { dark ->
            (optimizedWidgetTemplates.map{it.kind}.filter{it!="quick_apps"}+"clock").forEach { kind ->
                val widget=HomeItem("review-$kind",kind,w=4,h=2)
                show(dark,2f){BuiltInWidgetSettings(a,widget,{},{})}
                compose.onNodeWithTag("page_title").assertIsDisplayed()
                picture("widget-editor-$kind-$dark")
            }
            val widget=HomeItem("review-shopping","shopping_list",w=4,h=2)
            show(dark,2f){PocketWidgetEditorScreen(a,widget,{})}
            compose.onNodeWithTag("collection_widget_appearance").performClick()
            compose.onNode(isToggleable() and hasText("Show details")).assertHasClickAction()
            picture("widget-appearance-$dark")
        }
    }
    @Test fun clockAndIconSubpagesInBothAppearances(){
        val a=compose.activity
        listOf(false,true).forEach { dark ->
            show(dark,2f){ClockSettings(a,{})}
            compose.onNodeWithTag("clock_controls_live_preview").assertIsDisplayed()
            picture("clock-controls-$dark")
            ClockPage.entries.filter{it!=ClockPage.ROOT}.forEach { page ->
                show(dark,2f){ClockSettings(a,{})}
                compose.onNodeWithText(page.title).performScrollTo().performClick()
                compose.onNodeWithTag("page_title").assertIsDisplayed();picture("clock-${page.name}-$dark")
            }
            IconPage.entries.filter{it!=IconPage.ROOT}.forEach { page ->
                show(dark,2f){IconSettingsScreen(a,{})}
                compose.onNodeWithText(page.title).performScrollTo().performClick()
                compose.onNodeWithTag("page_title").assertIsDisplayed();picture("icons-${page.name}-$dark")
            }
        }
    }
    @Test fun drawerMenusAndLargeTextIndexInBothAppearances(){
        val a=compose.activity
        listOf(false,true).forEach { dark ->
            show(dark,2f){Drawer(a,true,{},{},{},{},{},{},{},kabirApps=KabirUiFeatureModules.drawerApps(a.installedKabirUiModules))}
            compose.onNodeWithTag("drawer_pages").assertIsDisplayed();picture("drawer-$dark")
            compose.onNodeWithContentDescription("App drawer actions").performClick()
            compose.onNodeWithText("Organize categories").performClick()
            compose.onNodeWithText("Create category").assertExists();picture("categories-$dark")
        }
    }
    @Test fun allPublicPagesAndEmptyStatesInBothAppearances(){
        val a=compose.activity
        listOf(false,true).forEach { dark ->
            show(dark){SettingsScreen(a,{},{},{},{},initialPage=SettingsPage.FEATURES)};picture("features-$dark")
            show(dark){OptimizedWidgetsScreen(a,{})};picture("widgets-$dark")
            show(dark){WallpaperHub(a,{})}
            compose.onNodeWithTag("wallpaper_hub_preview").assertIsDisplayed()
            picture("wallpaper-$dark")
            show(dark){WidgetsScreen(a,0,onBack={})};picture("picker-$dark")
            show(dark){ChangeLogScreen(a,{})}
            compose.onNodeWithTag("changelog_published_on").assertIsDisplayed()
            picture("changelog-$dark")
            listOf("battery", "drawer", "look").forEach { card ->
                compose.onNodeWithTag("changelog_highlight_$card").performScrollTo().assertIsDisplayed()
                picture("changelog-$card-$dark")
            }
            show(dark,2f){ChangeLogScreen(a,{})}
            compose.onNodeWithTag("changelog_highlight_battery").performScrollTo().assertIsDisplayed()
            picture("changelog-battery-large-$dark")
            show(dark){HomeSetup(a,showIntro=true)};picture("onboarding-$dark")
            show(dark,2f){HomeSetup(a,showIntro=true)};picture("onboarding-large-$dark")
            show(dark,2f){LegalConsentScreen(a,{})};picture("consent-$dark")
            show(dark,2f){DefaultLauncherGate(a)};picture("default-$dark")
            show(dark){UniversalSearch(a,{},{},{},onLaunchShortcut={},onSaveShortcut={},initialQuery="No matching app 123456",requestFocus=false)}
            compose.onNodeWithTag("search_input").assertIsDisplayed();picture("search-$dark")
        }
    }
}
