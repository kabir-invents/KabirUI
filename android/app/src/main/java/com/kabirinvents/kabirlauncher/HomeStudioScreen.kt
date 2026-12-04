package com.kabirinvents.kabirlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun HomeStudioScreen(a: MainActivity, onBack: () -> Unit, onDone: () -> Unit) {
    val prefs = remember(a) { a.getSharedPreferences("home_studio_draft", 0) }
    val modeId = a.activeHomeModeId
    val recovered = remember(modeId) { HomeStudioDraft.decode(prefs.getString(modeId, null)) }
    var sessionDraft by rememberSaveable(modeId) { mutableStateOf(recovered?.encode()) }
    val draft = remember(sessionDraft) { HomeStudioDraft.decode(sessionDraft) }
    var composing by remember(modeId) { mutableStateOf(false) }
    var editing by rememberSaveable(modeId) { mutableStateOf(false) }
    var configuring by rememberSaveable(modeId) { mutableStateOf(recovered == null) }
    var catalog by rememberSaveable(modeId) { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var confirmingApply by rememberSaveable(modeId) { mutableStateOf(false) }
    var appliedPage by rememberSaveable(modeId) { mutableStateOf<Int?>(null) }
    var prompt by rememberSaveable(modeId) { mutableStateOf("") }
    var query by rememberSaveable(modeId) { mutableStateOf("") }
    var appKeys by rememberSaveable(modeId) {
        mutableStateOf(ArrayList(recovered?.items?.filter { it.kind == "app" }?.map { it.key }.orEmpty()))
    }
    var widgets by rememberSaveable(modeId) {
        mutableStateOf(ArrayList(recovered?.items?.map { it.kind }?.filter { kind -> HomeDraftWidget.entries.any { it.kind == kind } }.orEmpty()))
    }
    var wallpaperChoice by rememberSaveable(modeId) { mutableIntStateOf(recovered?.wallpaper ?: -1) }
    var wallpaperResolution by rememberSaveable(modeId) { mutableIntStateOf(a.wallpaperResolution) }
    var target by rememberSaveable(modeId) { mutableStateOf<String?>(null) }
    var edit by rememberSaveable(modeId) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val progress = remember { Animatable(1f) }
    val motion = !a.reducedMotion
    val density = LocalDensity.current
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    var measuredPanel by remember { mutableIntStateOf(0) }
    val panelInset by animateDpAsState(
        if (measuredPanel == 0) 145.dp else with(density) { measuredPanel.toDp() } + 12.dp,
        if (motion) tween(320) else snap(), label = "Studio panel inset",
    )
    val arranging by remember { derivedStateOf { progress.value < .5f } }
    val installed = a.apps.filterNot { it.key.startsWith(KabirUiFeatureModules.KEY_PREFIX) }

    fun rememberDraft(next: HomeStudioDraft): Boolean {
        val encoded = next.encode()
        val saved = prefs.edit()
        if (!saved.putString(modeId, encoded).commit()) {
            saved.putString(modeId, sessionDraft).apply()
            error = "Couldn’t save your draft. Please try again."
            return false
        }
        sessionDraft = encoded
        return true
    }
    fun done() {
        appliedPage?.let { a.studioPageRequest = it }
        onDone()
    }
    fun back() {
        if (applying || composing) return
        when {
            catalog -> catalog = false
            appliedPage != null -> done()
            configuring && draft != null -> configuring = false
            else -> onBack()
        }
    }
    BackHandler { back() }

    if (catalog) {
        WallpaperMarketContent(
            a = a, selected = wallpaperChoice, onSelect = { wallpaperChoice = it },
            onApply = { id, _ -> wallpaperChoice = id; catalog = false },
            onBack = { catalog = false }, resolution = wallpaperResolution,
            onResolution = { wallpaperResolution = it },
            footer = { PineGlassButton(onClick = { catalog = false }, modifier = Modifier.fillMaxWidth()) { Text("Use in preview") } },
        )
        return
    }

    val renderedDraft = draft
    val wallpaper = rememberFinishWallpaper(a, renderedDraft?.wallpaper ?: wallpaperChoice)
    LaunchedEffect(composing, wallpaper.settled, motion) {
        if (composing && wallpaper.settled) {
            if (motion) progress.animateTo(1f, tween(a.motionDuration(950))) else progress.snapTo(1f)
            composing = false
        }
    }

    if (configuring || renderedDraft == null) {
        FocusedTheme(a) {
            FocusedPage(
                title = "Home Studio", subtitle = "Local mock · choose what goes into your draft.", onBack = ::back,
                footer = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        PineGlassButton(
                            onClick = {
                                val next = generateStudioDraft(
                                    modeId, a.columns, a.rows, wallpaperChoice,
                                    appKeys.filter { key -> installed.any { it.key == key } },
                                    HomeDraftWidget.entries.filter { it.kind in widgets }.toSet(), prompt,
                                )
                                if (next == null) error = "These items won’t fit on one page. Choose fewer apps or widgets."
                                else scope.launch {
                                    keyboard?.hide()
                                    error = null
                                    progress.snapTo(if (motion) 0f else 1f)
                                    if (!rememberDraft(next)) return@launch
                                    configuring = false
                                    editing = false
                                    confirmingApply = false
                                    target = null
                                    composing = true
                                }
                            },
                            enabled = !composing && (appKeys.isNotEmpty() || widgets.isNotEmpty()),
                            modifier = Modifier.fillMaxWidth().testTag("studio_generate"),
                        ) { Text("Generate mock layout") }
                    }
                },
            ) {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(prompt, { prompt = it.take(500) }, Modifier.fillMaxWidth().testTag("studio_prompt"),
                            label = { Text("Describe your home") }, supportingText = { Text("Try “apps near the bottom”.") }, maxLines = 3)
                    }
                    item {
                        Text("Wallpaper", style = MaterialTheme.typography.titleMedium)
                        SelectionCard("Current wallpaper", wallpaperChoice == -1, { wallpaperChoice = -1 })
                        NavigationCard("Choose from catalog", if (wallpaperChoice == -1) "Preview only" else LauncherWallpapers.name(wallpaperChoice)) { catalog = true }
                    }
                    item { Text("Widgets", style = MaterialTheme.typography.titleMedium) }
                    items(HomeDraftWidget.entries, key = { it.kind }) { widget ->
                        StudioSelection(widget.label, widget.kind in widgets, true, Modifier.testTag("studio_widget_${widget.kind}")) {
                            widgets = ArrayList(if (widget.kind in widgets) widgets - widget.kind else widgets + widget.kind)
                        }
                    }
                    item {
                        Text("Installed apps · ${appKeys.size}/8", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(query, { query = it.take(80) }, Modifier.fillMaxWidth().testTag("studio_app_search"),
                            label = { Text("Find installed apps") }, singleLine = true)
                        val selectedApps = appKeys.mapNotNull { key -> installed.firstOrNull { it.key == key } }
                        if (selectedApps.isNotEmpty()) Row(Modifier.fillMaxWidth().height(45.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            selectedApps.forEach { app ->
                                key(app.key) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        var shown by remember { mutableStateOf(!motion) }
                                        LaunchedEffect(Unit) { shown = true }
                                        androidx.compose.animation.AnimatedVisibility(shown, enter = if (motion) scaleIn(initialScale = .7f) + fadeIn()
                                            else androidx.compose.animation.EnterTransition.None) {
                                            AppIcon(app, a.round, Modifier.size(32.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(installed.filter { a.appLabel(it).contains(query, ignoreCase = true) }, key = { it.key }) { app ->
                        val selected = app.key in appKeys
                        StudioSelection(a.appLabel(app), selected, selected || appKeys.size < 8, Modifier.testTag("studio_app_${app.key}")) {
                            appKeys = ArrayList(if (selected) appKeys - app.key else appKeys + app.key)
                        }
                    }
                }
            }
        }
        return
    }

    FocusedTheme(a) {
        Box(Modifier.fillMaxSize().background(Color(0xFF070D0A))) {
            FinishHomePreview(
                a, renderedDraft.items, a.dock, renderedDraft.columns, renderedDraft.rows, wallpaper,
                modifier = Modifier.systemBarsPadding(),
                progress = { progress.value }, bottomOverlay = panelInset, immersive = !editing && !composing,
                selectedId = target, onItem = if (editing && !applying) ({ target = it.id; error = null }) else null,
            )
            Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)) {
                PineGlassSecondaryButton(onClick = ::back, enabled = !applying && !composing) { Text("Back") }
                Text("Local mock · Home Studio", Modifier.padding(top = 6.dp), color = Color.White,
                    style = MaterialTheme.typography.labelMedium)
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                    .widthIn(max = 620.dp).fillMaxWidth().padding(12.dp).onSizeChanged { measuredPanel = it.height },
                shape = RoundedCornerShape(24.dp), color = Color(0xF412211A), contentColor = Color.White,
            ) {
                Column(Modifier.heightIn(max = screenHeight * .57f).verticalScroll(rememberScrollState()).padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val title = when {
                        composing && !wallpaper.settled -> "Preparing wallpaper"
                        composing && arranging -> "Wallpaper ready · arranging apps"
                        composing -> "Apps placed · placing widgets"
                        editing -> "Make changes"
                        confirmingApply && appliedPage == null -> "Apply this layout?"
                        else -> "Your home is ready"
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("studio_stage"))
                    error?.let { Text(it, color = Color(0xFFFFB4AB)) }
                    if (composing) LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth())
                    if (!composing) {
                        AnimatedVisibility(
                            visible = editing,
                            enter = if (motion) slideInVertically { it / 2 } else androidx.compose.animation.EnterTransition.None,
                            exit = if (motion) slideOutVertically { it / 2 } else androidx.compose.animation.ExitTransition.None,
                        ) {
                            val selected = renderedDraft.items.firstOrNull { it.id == target }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(selected?.let { item ->
                                    installed.firstOrNull { it.key == item.key }?.let(a::appLabel)
                                        ?: HomeDraftWidget.entries.firstOrNull { it.kind == item.kind }?.label
                                } ?: "Tap an app or widget to scope the edit.")
                                OutlinedTextField(edit, { edit = it.take(100) }, Modifier.fillMaxWidth().testTag("studio_scoped_prompt"),
                                    label = { Text("Type move or remove") }, singleLine = true)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PineGlassButton(onClick = {
                                        val next = target?.let { renderedDraft.editItem(it, edit) }
                                        if (next == null) error = "Choose an item and enter move or remove. At least one item must remain."
                                        else if (rememberDraft(next)) { keyboard?.hide(); edit = ""; error = null; target = null }
                                    }, enabled = selected != null && edit.isNotBlank(), modifier = Modifier.weight(1f).testTag("studio_send_edit")) { Text("Edit item") }
                                    PineGlassSecondaryButton(onClick = {
                                        val previous = renderedDraft.previous
                                        if (previous != null && rememberDraft(renderedDraft.copy(items = previous, previous = null))) {
                                            target = null
                                            error = null
                                        }
                                    }, enabled = renderedDraft.previous != null, modifier = Modifier.weight(1f).testTag("studio_undo")) { Text("Undo") }
                                }
                            }
                        }
                        if (editing) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PineGlassSecondaryButton(onClick = { configuring = true; error = null }, modifier = Modifier.weight(1f)) { Text("Selections") }
                                PineGlassButton(onClick = { editing = false; target = null; error = null }, modifier = Modifier.weight(1f)) { Text("Review") }
                            }
                        } else if (appliedPage == null) {
                            if (wallpaper.settled && wallpaper.image == null) {
                                Text("Wallpaper image unavailable in this preview.", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(if (renderedDraft.wallpaper == -1) "Apply adds a page and keeps your current dock and wallpaper."
                                else "Catalog wallpaper is preview only. Apply adds a page with your current wallpaper.",
                                style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PineGlassSecondaryButton(onClick = { confirmingApply = false; editing = true; error = null }, modifier = Modifier.weight(1f).testTag("studio_make_changes")) { Text("Make changes") }
                                if (!confirmingApply) {
                                    PineGlassButton(onClick = { confirmingApply = true }, modifier = Modifier.weight(1f).testTag("studio_review_continue")) {
                                        Text("Continue")
                                    }
                                } else PineGlassButton(onClick = {
                                    applying = true
                                    error = null
                                    scope.launch {
                                        // Allow the overlay to draw before the synchronous workspace commit.
                                        withFrameNanos { }
                                        withFrameNanos { }
                                        val page = runCatching { a.applyHomeStudioDraft(renderedDraft) }.getOrNull()
                                        applying = false
                                        if (page == null) error = "Couldn’t add the page. Check the grid, page limit, installed apps, and Home lock. Your draft is saved."
                                        else {
                                            appliedPage = page
                                            prefs.edit().remove(modeId).apply()
                                        }
                                    }
                                }, modifier = Modifier.weight(1f).testTag("studio_apply")) { Text("Apply") }
                            }
                        } else {
                            Text("Saved as page ${appliedPage!! + 1}.")
                            PineGlassButton(onClick = ::done, modifier = Modifier.fillMaxWidth().testTag("studio_continue")) { Text("Continue") }
                        }
                    }
                }
            }
            if (applying) ApplyingHomeOverlay()
        }
    }
}

@Composable
private fun StudioSelection(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, toggle: () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
        selected, enabled = enabled, role = Role.Checkbox, onValueChange = { toggle() },
    ).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .5f))
        Checkbox(selected, onCheckedChange = null, enabled = enabled)
    }
}
