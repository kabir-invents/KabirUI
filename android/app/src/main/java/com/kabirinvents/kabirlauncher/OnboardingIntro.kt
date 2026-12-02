package com.kabirinvents.kabirlauncher

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun IntroTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        fontFamily = IntroGeistSans,
        fontSize = 31.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.03).em,
        color = Color.White,
        modifier = modifier
    )
}

@Composable
internal fun IntroCopy(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        fontFamily = IntroGeistSans,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        color = IntroSecondaryGrey,
        modifier = modifier.padding(top = 8.dp)
    )
}

@Composable
internal fun IntroLabel(text: String) {
    Text(
        text = text,
        fontFamily = IntroGeistSans,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = IntroSecondaryGrey,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun Morph3DStage(
    a: MainActivity,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val use3d = !a.reducedMotion && a.power >= 120
    val enter = remember(use3d) { Animatable(if (use3d) 0f else 1f) }
    LaunchedEffect(use3d) {
        if (use3d) {
            enter.snapTo(0f)
            enter.animateTo(1f, tween(durationMillis = a.motionDuration(580), easing = FastOutSlowInEasing))
        } else {
            enter.snapTo(1f)
        }
    }
    val p = enter.value
    Box(
        modifier = modifier.graphicsLayer {
            if (use3d) {
                cameraDistance = 16f * density
                rotationY = (1f - p) * 20f
                scaleX = 0.90f + 0.10f * p
                scaleY = 0.90f + 0.10f * p
                alpha = p
            }
        }
    ) {
        content()
    }
}

/**
 * Step 4: Hero ("Meet KabirUI 6")
 * Chrome K morphs in, Data Pixel Arc backdrop, per-letter hero title.
 */
@Composable
internal fun WelcomeScreen(
    a: MainActivity,
    logoModifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier
) {
    Box(Modifier.fillMaxSize()) {
        DataPixelArc(
            power = a.power,
            reducedMotion = a.reducedMotion,
            modifier = Modifier.fillMaxSize(),
            dimBands = listOf(0.0f..0.55f)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Box(modifier = titleModifier) {
                Text(
                    text = uiString(R.string.intro_introducing),
                    fontFamily = IntroGeistSans,
                    fontSize = 46.sp,
                    lineHeight = 50.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.03).em,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = stageModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = logoModifier) {
                    KabirLogo(Modifier.size(56.dp))
                }
                Text(
                    text = "abirUI ",
                    fontFamily = IntroGeistPixel,
                    fontSize = 42.sp,
                    color = Color.White,
                    letterSpacing = (-0.01).em
                )
                Text(
                    text = "6",
                    fontFamily = IntroGeistPixel,
                    fontSize = 44.sp,
                    style = androidx.compose.ui.text.TextStyle(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFF5F8FC), Color(0xFFC5CFD9), Color(0xFF8B96A5))
                        )
                    )
                )
            }
            Spacer(Modifier.height(18.dp))
            IntroCopy(uiString(R.string.intro_hero_copy))
        }
    }
}

/**
 * Step 5: Feature Home ("Your home, your rules.")
 * Real live home screen preview + faint monochrome Wave Arcs backdrop.
 */
@Composable
internal fun HomeFeatureScreen(
    a: MainActivity,
    titleModifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier
) {
    val previewSlots = remember(a.apps) {
        val keys = a.apps.take(8).map { it.key }
        List(8) { idx -> keys.getOrNull(idx) }
    }
    Box(Modifier.fillMaxSize()) {
        WaveArcs(
            power = a.power,
            reducedMotion = a.reducedMotion,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                IntroTitle(uiString(R.string.intro_home_title), modifier = titleModifier)
                IntroCopy(uiString(R.string.intro_home_copy))
            }
            Morph3DStage(a = a, modifier = stageModifier.weight(1f).fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0A0A0A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                        GuidedHomePreview(
                            a = a,
                            slots = previewSlots,
                            wallpaper = a.wallpaperStyle,
                            clock = 0,
                            battery = 0,
                            search = false,
                            quick = false,
                            placementStyle = 0,
                            clockWidth = 4,
                            clockHeight = 2,
                            batteryWidth = 2,
                            batteryHeight = 1,
                            weather = true,
                            weatherWidth = 2,
                            weatherHeight = 1,
                            large = true
                        )
                    }
                }
            }
        }
    }
}

/**
 * Step 6: Feature Drawer ("Every app, one swipe away.")
 * Real app drawer preview (clipped 4th row fixed) + Wave Arcs backdrop.
 */
@Composable
internal fun PhilosophyScreen(
    a: MainActivity,
    titleModifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier
) {
    Box(Modifier.fillMaxSize()) {
        WaveArcs(
            power = a.power,
            reducedMotion = a.reducedMotion,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                IntroTitle(uiString(R.string.intro_v6_drawer_title), modifier = titleModifier)
                IntroCopy(uiString(R.string.intro_v6_drawer_copy))
            }
            Morph3DStage(a = a, modifier = stageModifier.weight(1f).fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
                AppDrawerIntroPreview(a, Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * Step 7: Feature Search ("Pull down, find anything.")
 * Quick Search preview + Wave Arcs backdrop.
 */
@Composable
internal fun SearchIntroScreen(
    a: MainActivity,
    titleModifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier
) {
    Box(Modifier.fillMaxSize()) {
        WaveArcs(
            power = a.power,
            reducedMotion = a.reducedMotion,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                IntroTitle(uiString(R.string.intro_v6_search_title), modifier = titleModifier)
                IntroCopy(uiString(R.string.intro_v6_search_copy))
            }
            Morph3DStage(a = a, modifier = stageModifier.weight(1f).fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
                SearchIntroPreview(a, Modifier.fillMaxSize())
            }
        }
    }
}

private data class ShowcaseApps(
    val home: List<DeviceApp>,
    val dock: List<DeviceApp>,
    val drawer: List<DeviceApp>,
    val suggested: List<DeviceApp>
)

@Composable
private fun rememberShowcaseApps(a: MainActivity): ShowcaseApps {
    return remember(a.apps, a.hiddenApps.toList()) {
        val visible = a.apps.filter { it.key !in a.hiddenApps }
        if (visible.isEmpty()) {
            ShowcaseApps(emptyList(), emptyList(), emptyList(), emptyList())
        } else {
            val used = mutableSetOf<String>()
            fun pickMatching(vararg needles: String): DeviceApp? {
                return visible.firstOrNull { app ->
                    if (app.key in used) return@firstOrNull false
                    val pkg = app.key.substringBefore('/').lowercase()
                    val lbl = a.appLabel(app).lowercase()
                    needles.any { n -> pkg.contains(n) || lbl.contains(n) }
                }?.also { used += it.key }
            }
            fun nextUnused(): DeviceApp? =
                visible.firstOrNull { it.key !in used }?.also { used += it.key }

            val dock = buildList {
                pickMatching("dialer", "phone", "contacts")?.let(::add)
                pickMatching("messaging", "mms", "messages", "whatsapp")?.let(::add)
                pickMatching("chrome", "browser", "sbrowser")?.let(::add)
                pickMatching("camera")?.let(::add)
                pickMatching("settings")?.let(::add)
                while (size < 5) {
                    val extra = nextUnused() ?: break
                    add(extra)
                }
            }.ifEmpty { visible.take(5) }

            val home = buildList {
                pickMatching("calendar")?.let(::add)
                pickMatching("gmail", "mail", "email")?.let(::add)
                pickMatching("maps", "navigation")?.let(::add)
                pickMatching("music", "spotify", "youtubemusic", "audio")?.let(::add)
                pickMatching("notes", "keep", "samsung.android.app.notes")?.let(::add)
                pickMatching("gallery", "photos")?.let(::add)
                pickMatching("vending", "play", "store")?.let(::add)
                pickMatching("clock", "youtube", "weather")?.let(::add)
                while (size < 8) {
                    val extra = nextUnused() ?: break
                    add(extra)
                }
            }.ifEmpty { visible.take(8) }

            val drawer = (home + dock + visible.filter { it.key !in used })
                .distinctBy { it.key }
                .take(16)
            val suggested = (home + dock + visible)
                .distinctBy { it.key }
                .take(8)
            ShowcaseApps(
                home = home,
                dock = dock,
                drawer = drawer,
                suggested = suggested
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun LiveLauncherOsPreview(
    a: MainActivity,
    titleModifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
    onStartSetup: (() -> Unit)? = null
) {
    // Step-by-step guided tour:
    // 0 = Live Widgets (top), 1 = Real 56dp Apps & 88dp Dock (bottom), 2 = App Drawer (swipe up), 3 = Quick Search (pull down)
    var guidedStep by rememberSaveable { mutableIntStateOf(0) }
    var interactiveTip by remember { mutableStateOf<String?>(null) }
    var selectedSearchChip by rememberSaveable { mutableStateOf<String?>(null) }
    val showcase = rememberShowcaseApps(a)

    val auroraBackdrop by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                a.assets.open("wallpapers/aurora.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull() ?: runCatching { LauncherWallpapers.bitmap(a, 9, 1080, 1920).asImageBitmap() }.getOrNull()
        }
    }

    val previewMode = when (guidedStep) {
        2 -> 1 // Drawer
        3 -> 2 // Search
        else -> 0 // Home
    }

    val stepTitle = when (guidedStep) {
        0 -> "Live widgets"
        1 -> "Apps & 5-app dock"
        2 -> uiString(R.string.intro_preview_tab_drawer)
        else -> uiString(R.string.intro_preview_tab_search)
    }
    val stepHint = when (guidedStep) {
        0 -> "Clock, Weather, and Battery stay readable right up top."
        1 -> "Your 4×6 app grid sits above the frosted dock. Tap icons to test."
        2 -> "Swipe up anywhere on Home to browse all installed apps."
        else -> "Pull down anywhere to jump to apps, contacts, and settings."
    }

    val pulse = if (!a.reducedMotion) {
        rememberInfiniteTransition(label = "preview_guidance_pulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        ).value
    } else 0.7f

    val gestureSlide = if (!a.reducedMotion) {
        rememberInfiniteTransition(label = "preview_gesture_slide").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gesture_offset"
        ).value
    } else 0.5f

    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(previewMode) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onVerticalDrag = { _, dragAmount -> dragAccumulated += dragAmount },
                    onDragEnd = {
                        if (dragAccumulated < -48f) {
                            interactiveTip = null
                            guidedStep = if (previewMode == 2) 0 else 2
                        } else if (dragAccumulated > 48f) {
                            interactiveTip = null
                            guidedStep = if (previewMode == 1) 0 else 3
                        }
                    }
                )
            }
    ) {
        val bg = auroraBackdrop
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF0A1D20), Color(0xFF091216), Color(0xFF050505))))
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = when (previewMode) {
                    0 -> 0.16f
                    1 -> 0.76f
                    else -> 0.82f
                }))
        )

        // Fullscreen real launcher stage — never squeezed below a top header
        Box(
            modifier = stageModifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            AnimatedContent(
                targetState = previewMode,
                transitionSpec = {
                    if (a.reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(240)) + slideInVertically { if (targetState == 1) it / 6 else -it / 6 }) togetherWith fadeOut(tween(160))
                },
                label = "live_os_preview_mode"
            ) { mode ->
                when (mode) {
                    0 -> LiveEverydayHomeCanvas(
                        a = a,
                        showcase = showcase,
                        highlightWidgets = guidedStep == 0,
                        highlightDockAndGrid = guidedStep == 1,
                        pulse = pulse,
                        onAppTap = { app ->
                            interactiveTip = "Opens ${a.appLabel(app)}"
                        },
                        onWidgetTap = { widgetLabel ->
                            interactiveTip = widgetLabel
                        },
                        onDockTap = {
                            if (guidedStep == 1) interactiveTip = "Tap an app or swipe up for the App Drawer"
                        }
                    )
                    1 -> LiveEverydayDrawerCanvas(
                        a = a,
                        drawerApps = showcase.drawer,
                        onAppTap = { app -> interactiveTip = "Opens ${a.appLabel(app)}" },
                        onSearchBarTap = {
                            interactiveTip = null
                            guidedStep = 3
                        }
                    )
                    else -> LiveEverydaySearchCanvas(
                        a = a,
                        suggestedApps = showcase.suggested,
                        drawerApps = showcase.drawer,
                        selectedChip = selectedSearchChip,
                        onSelectChip = { chip ->
                            selectedSearchChip = if (selectedSearchChip == chip) null else chip
                        },
                        onAppTap = { app -> interactiveTip = "Launches ${a.appLabel(app)}" }
                    )
                }
            }

            if (guidedStep == 2) {
                GestureIndicatorPill(
                    label = "Swipe up from anywhere",
                    arrowUp = true,
                    slideProgress = gestureSlide,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                )
            } else if (guidedStep == 3) {
                GestureIndicatorPill(
                    label = "Pull down to search",
                    arrowUp = false,
                    slideProgress = gestureSlide,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                )
            }

            // Compact floating step-by-step teaching card positioned in open space
            val cardAlignment = if (guidedStep == 0 || guidedStep == 1) Alignment.TopCenter else Alignment.BottomCenter
            val cardPadding = when (guidedStep) {
                0 -> Modifier.padding(horizontal = 16.dp).padding(top = 244.dp)
                1 -> Modifier.padding(horizontal = 16.dp).padding(top = 14.dp)
                2 -> Modifier.padding(horizontal = 16.dp).padding(bottom = 78.dp)
                else -> Modifier.padding(horizontal = 16.dp).padding(bottom = 78.dp)
            }

            Surface(
                modifier = titleModifier
                    .align(cardAlignment)
                    .fillMaxWidth()
                    .then(cardPadding),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0E0E0E).copy(alpha = 0.96f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "${guidedStep + 1} OF 4 · ${stepTitle.uppercase()}",
                        fontFamily = IntroGeistSans,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.06.em,
                        color = Color.White.copy(alpha = 0.66f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = interactiveTip ?: stepHint,
                        fontFamily = IntroGeistSans,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(4) { idx ->
                                val selected = idx == guidedStep
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (selected) 20.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (selected) 1f else 0.30f))
                                        .clickable {
                                            interactiveTip = null
                                            guidedStep = idx
                                        }
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (guidedStep > 0) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            interactiveTip = null
                                            guidedStep = (guidedStep - 1).coerceAtLeast(0)
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF1A1A1A),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                ) {
                                    Text(
                                        text = uiString(R.string.back),
                                        fontFamily = IntroGeistSans,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (guidedStep < 3) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            interactiveTip = null
                                            guidedStep = (guidedStep + 1).coerceAtMost(3)
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White
                                ) {
                                    Text(
                                        text = uiString(R.string.action_next),
                                        fontFamily = IntroGeistSans,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            } else if (onStartSetup != null) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = onStartSetup)
                                        .testTag("setup_start_from_preview"),
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White
                                ) {
                                    Text(
                                        text = uiString(R.string.start_setup),
                                        fontFamily = IntroGeistSans,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEverydayHomeCanvas(
    a: MainActivity,
    showcase: ShowcaseApps,
    highlightWidgets: Boolean,
    highlightDockAndGrid: Boolean,
    pulse: Float,
    onAppTap: (DeviceApp) -> Unit,
    onWidgetTap: (String) -> Unit,
    onDockTap: () -> Unit
) {
    val widgetHighlightBorder = if (highlightWidgets) {
        Color.White.copy(alpha = 0.28f + 0.38f * pulse)
    } else {
        Color.Transparent
    }
    val dockHighlightBorder = if (highlightDockAndGrid) {
        Color.White.copy(alpha = 0.32f + 0.40f * pulse)
    } else {
        null
    }
    val mockWeatherReading = remember { setupPreviewWeatherReading() }
    val mockWeatherSettings = remember {
        WeatherWidgetSettings(place = WeatherPlace("Cupertino", 37.323, -122.032))
    }
    val mockClockConfig = remember {
        ClockConfig(showSeconds = false, showWeather = false, showDate = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Real 4x6 top widgets area (Clock 4x2 + Weather 2x1 + Battery 2x1)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .then(
                        if (highlightWidgets) {
                            Modifier.border(1.2.dp, widgetHighlightBorder, RoundedCornerShape(24.dp))
                        } else Modifier
                    )
                    .clickable { onWidgetTap("Clock widget · opens Alarms") }
            ) {
                WidgetFrame(glass = true, glassAlpha = 0.44f) {
                    Clock(style = 0, config = mockClockConfig)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (highlightWidgets) {
                                Modifier.border(1.2.dp, widgetHighlightBorder, RoundedCornerShape(24.dp))
                            } else Modifier
                        )
                        .clickable { onWidgetTap("Weather · 22° Cupertino") }
                ) {
                    WeatherWidget(
                        reading = mockWeatherReading,
                        settings = mockWeatherSettings,
                        reducedMotion = a.reducedMotion,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (highlightWidgets) {
                                Modifier.border(1.2.dp, widgetHighlightBorder, RoundedCornerShape(24.dp))
                            } else Modifier
                        )
                        .clickable { onWidgetTap("Battery · 86% healthy") }
                ) {
                    PineGlassBatteryFace(
                        battery = 86,
                        charging = false,
                        level = { 0.86f },
                        fillColor = { batteryWidgetColor(0, 86, false) },
                        reducedMotion = a.reducedMotion
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Real 4-column home app icon grid (56.dp real logos) anchored in rows 5–6 above the dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (highlightDockAndGrid) {
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.2.dp, Color.White.copy(alpha = 0.26f + 0.30f * pulse), RoundedCornerShape(24.dp))
                            .padding(vertical = 8.dp)
                    } else Modifier
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            showcase.home.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { app ->
                        RealAppShowcaseTile(
                            a = a,
                            app = app,
                            iconSize = 56.dp,
                            showLabel = true,
                            onClick = { onAppTap(app) }
                        )
                    }
                    repeat((4 - row.size).coerceAtLeast(0)) {
                        Spacer(Modifier.width(72.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Real page indicator + actual Launcher 88.dp dock with 5 real 56.dp icons
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            KabirPageIndicators(
                count = 2,
                selected = 0,
                accent = Color.White,
                onSelect = {},
                reducedMotion = a.reducedMotion
            )
            Surface(
                modifier = Modifier
                    .wrapContentWidth()
                    .widthIn(min = 140.dp)
                    .height(88.dp)
                    .clickable(onClick = onDockTap),
                shape = KabirDesign.shape(KabirDesign.Radii.dock),
                color = KabirDesign.glassFillSoft,
                border = dockHighlightBorder?.let { BorderStroke(1.2.dp, it) } ?: KabirDesign.glassStrokeSoft
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    showcase.dock.forEach { app ->
                        RealAppShowcaseTile(
                            a = a,
                            app = app,
                            iconSize = 56.dp,
                            showLabel = false,
                            onClick = { onAppTap(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEverydayDrawerCanvas(
    a: MainActivity,
    drawerApps: List<DeviceApp>,
    onAppTap: (DeviceApp) -> Unit,
    onSearchBarTap: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 48.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            drawerApps.take(12).chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { app ->
                        RealAppShowcaseTile(
                            a = a,
                            app = app,
                            iconSize = 56.dp,
                            showLabel = true,
                            onClick = { onAppTap(app) }
                        )
                    }
                    repeat((4 - row.size).coerceAtLeast(0)) {
                        Spacer(Modifier.width(72.dp))
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KabirPageIndicators(
                count = 3,
                selected = 0,
                accent = Color.White,
                onSelect = {},
                reducedMotion = a.reducedMotion
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .clickable(onClick = onSearchBarTap),
                    shape = RoundedCornerShape(23.dp),
                    color = KabirDesign.chromeRaised.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconSearch(color = Color.White.copy(alpha = 0.78f))
                        Text(
                            text = uiString(R.string.search),
                            fontFamily = IntroGeistSans,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        MoreVertGlyph(color = Color.White.copy(alpha = 0.85f), size = 18.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEverydaySearchCanvas(
    a: MainActivity,
    suggestedApps: List<DeviceApp>,
    drawerApps: List<DeviceApp>,
    selectedChip: String?,
    onSelectChip: (String) -> Unit,
    onAppTap: (DeviceApp) -> Unit
) {
    val chips = remember { listOf("Settings", "Messages", "Display", "Clock") }
    val matchingApps = remember(selectedChip, drawerApps) {
        val needle = selectedChip?.trim()?.lowercase().orEmpty()
        if (needle.isEmpty()) emptyList()
        else drawerApps.filter { a.appLabel(it).lowercase().contains(needle) || it.key.substringBefore('/').lowercase().contains(needle) }.take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 48.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Recent searches section matching real UniversalSearch
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Recent searches",
                    fontFamily = IntroGeistSans,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { item ->
                        val active = selectedChip == item
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) Color.White else KabirDesign.chromeSurface.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = if (active) 0.9f else 0.12f)),
                            modifier = Modifier.clickable { onSelectChip(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconSearch(
                                    color = if (active) Color.Black else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = item,
                                    fontFamily = IntroGeistSans,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) Color.Black else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (selectedChip != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = KabirDesign.chromeSurface,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (matchingApps.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                matchingApps.forEach { app ->
                                    RealAppShowcaseTile(
                                        a = a,
                                        app = app,
                                        iconSize = 56.dp,
                                        showLabel = true,
                                        onClick = { onAppTap(app) }
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconSearch(color = KabirDesign.chromeAccent)
                            Column {
                                Text(
                                    text = "$selectedChip settings",
                                    fontFamily = IntroGeistSans,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Device settings shortcut",
                                    fontFamily = IntroGeistSans,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }

            // Real "Suggested apps" card from UniversalSearch
            if (suggestedApps.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = KabirDesign.chromeSurface,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Suggested apps",
                            fontFamily = IntroGeistSans,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        suggestedApps.chunked(4).forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                rowApps.forEach { app ->
                                    RealAppShowcaseTile(
                                        a = a,
                                        app = app,
                                        iconSize = 56.dp,
                                        showLabel = true,
                                        onClick = { onAppTap(app) }
                                    )
                                }
                                repeat((4 - rowApps.size).coerceAtLeast(0)) {
                                    Spacer(Modifier.width(72.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real UniversalSearch bottom search pill
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(54.dp),
            shape = RoundedCornerShape(27.dp),
            color = KabirDesign.chromeRaised.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconSearch(color = Color.White.copy(alpha = 0.85f))
                Text(
                    text = selectedChip ?: uiString(R.string.search),
                    fontFamily = IntroGeistSans,
                    fontSize = 15.sp,
                    color = if (selectedChip != null) Color.White else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                CloseGlyph(color = Color.White.copy(alpha = 0.85f), size = 14.dp)
            }
        }
    }
}

@Composable
private fun RealAppShowcaseTile(
    a: MainActivity,
    app: DeviceApp,
    iconSize: Dp = 56.dp,
    showLabel: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .then(if (showLabel) Modifier.width(72.dp) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppIcon(app, a.round, Modifier.size(iconSize))
        if (showLabel) {
            Text(
                text = a.appLabel(app),
                fontFamily = IntroGeistSans,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GestureIndicatorPill(
    label: String,
    arrowUp: Boolean?,
    slideProgress: Float,
    modifier: Modifier = Modifier
) {
    val yOffset = when (arrowUp) {
        true -> (8f * (1f - slideProgress) - 4f).dp
        false -> (8f * slideProgress - 4f).dp
        null -> 0.dp
    }
    Surface(
        modifier = modifier.offset(y = yOffset),
        shape = RoundedCornerShape(999.dp),
        color = Color.White,
        contentColor = Color.Black,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (arrowUp != null) {
                ArrowGlyph(up = arrowUp, color = Color.Black, size = 13.dp)
            } else {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.Black))
            }
            Text(text = label, fontFamily = IntroGeistSans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
        }
    }
}
