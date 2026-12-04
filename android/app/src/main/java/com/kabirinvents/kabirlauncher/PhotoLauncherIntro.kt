package com.kabirinvents.kabirlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private enum class IntroPhoto(val image: Int, val title: Int, val caption: Int) {
    HOME(R.drawable.intro_photo_home, R.string.intro_gallery_home, R.string.intro_gallery_home_copy),
    DRAWER(R.drawable.intro_photo_drawer, R.string.intro_gallery_drawer, R.string.intro_gallery_drawer_copy),
    SEARCH(R.drawable.intro_photo_search, R.string.intro_gallery_search, R.string.intro_gallery_search_copy)
}

private enum class GesturePractice { SWIPE_UP, DRAWER_OPEN, PULL_DOWN, SEARCH_OPEN }

@Composable
internal fun PhotoLauncherIntro(a: MainActivity, onStartSetup: () -> Unit) {
    var photoIndex by rememberSaveable { mutableIntStateOf(0) }
    var practicing by rememberSaveable { mutableStateOf(false) }
    BackHandler(!practicing && photoIndex > 0) { photoIndex-- }
    if (practicing) {
        GesturePracticeScreen(
            reducedMotion = a.reducedMotion,
            onBackToPhotos = { practicing = false },
            onStartSetup = onStartSetup
        )
        return
    }

    val photo = IntroPhoto.entries[photoIndex]
    val enter = remember(a.reducedMotion) { Animatable(if (a.reducedMotion) 1f else 0f) }
    LaunchedEffect(enter) {
        if (!a.reducedMotion) enter.animateTo(1f, tween(a.motionDuration(460)))
    }

    IntroPanel(
        label = uiString(R.string.intro_gallery_label),
        title = uiString(photo.title),
        caption = uiString(photo.caption),
        tag = "intro_photo_gallery",
        footer = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    uiFormat(R.string.intro_gallery_count, "page" to (photoIndex + 1), "total" to IntroPhoto.entries.size),
                    color = IntroSecondaryGrey,
                    modifier = Modifier.weight(1f)
                )
                if (photoIndex > 0) {
                    TextButton(onClick = { photoIndex-- }) { Text(uiString(R.string.intro_gallery_previous)) }
                }
            }
            PremiumButton(
                text = uiString(if (photo == IntroPhoto.SEARCH) R.string.intro_try_gestures else R.string.intro_gallery_next),
                onClick = { if (photo == IntroPhoto.SEARCH) practicing = true else photoIndex++ },
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = onStartSetup, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(uiString(R.string.start_setup))
            }
        }
    ) {
        AnimatedContent(
            targetState = photo,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                if (!a.reducedMotion) {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 22.dp.toPx()
                }
            },
            transitionSpec = {
                if (a.reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn(tween(a.motionDuration(300))) +
                        slideInHorizontally(tween(a.motionDuration(340))) { it / 7 * direction }) togetherWith
                        fadeOut(tween(a.motionDuration(180)))
                }
            },
            label = "intro gallery photo"
        ) { current ->
            ScreenshotPanel(current, Modifier.fillMaxSize().testTag("intro_photo_" + current.name.lowercase()))
        }
    }
}

@Composable
private fun GesturePracticeScreen(
    reducedMotion: Boolean,
    onBackToPhotos: () -> Unit,
    onStartSetup: () -> Unit
) {
    var step by rememberSaveable { mutableStateOf(GesturePractice.SWIPE_UP) }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler {
        when (step) {
            GesturePractice.SWIPE_UP -> onBackToPhotos()
            GesturePractice.DRAWER_OPEN -> step = GesturePractice.SWIPE_UP
            GesturePractice.PULL_DOWN -> step = GesturePractice.DRAWER_OPEN
            GesturePractice.SEARCH_OPEN -> { query = ""; step = GesturePractice.PULL_DOWN }
        }
    }
    val title = when (step) {
        GesturePractice.SWIPE_UP -> R.string.intro_demo_swipe_up
        GesturePractice.DRAWER_OPEN -> R.string.intro_demo_drawer_open
        GesturePractice.PULL_DOWN -> R.string.intro_demo_pull_down
        GesturePractice.SEARCH_OPEN -> R.string.intro_demo_search_open
    }
    val caption = when (step) {
        GesturePractice.SWIPE_UP -> R.string.intro_demo_swipe_up_copy
        GesturePractice.DRAWER_OPEN -> R.string.intro_demo_drawer_open_copy
        GesturePractice.PULL_DOWN -> R.string.intro_demo_pull_down_copy
        GesturePractice.SEARCH_OPEN -> R.string.intro_demo_search_open_copy
    }
    IntroPanel(
        label = uiString(R.string.intro_demo_label),
        title = uiString(title),
        caption = uiString(caption),
        tag = "intro_gesture_demo",
        keyboard = step == GesturePractice.SEARCH_OPEN,
        footer = {
            val action = when (step) {
                GesturePractice.SWIPE_UP -> R.string.intro_demo_open_drawer
                GesturePractice.DRAWER_OPEN -> R.string.intro_demo_back_home
                GesturePractice.PULL_DOWN -> R.string.intro_demo_open_search
                GesturePractice.SEARCH_OPEN -> R.string.start_setup
            }
            PremiumButton(uiString(action), {
                when (step) {
                    GesturePractice.SWIPE_UP -> step = GesturePractice.DRAWER_OPEN
                    GesturePractice.DRAWER_OPEN -> step = GesturePractice.PULL_DOWN
                    GesturePractice.PULL_DOWN -> step = GesturePractice.SEARCH_OPEN
                    GesturePractice.SEARCH_OPEN -> onStartSetup()
                }
            }, modifier = Modifier.fillMaxWidth())
            TextButton(
                onClick = if (step == GesturePractice.SEARCH_OPEN) onBackToPhotos else onStartSetup,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(uiString(if (step == GesturePractice.SEARCH_OPEN) R.string.intro_demo_back_photos else R.string.start_setup))
            }
        }
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            modifier = Modifier.fillMaxSize(),
            label = "intro practice step"
        ) { current ->
            when (current) {
                GesturePractice.DRAWER_OPEN -> ScreenshotPanel(IntroPhoto.DRAWER, Modifier.fillMaxSize())
                GesturePractice.SEARCH_OPEN -> SampleSearch(query, onChange = { query = it })
                else -> ScreenshotPanel(
                    IntroPhoto.HOME,
                    Modifier.fillMaxSize().testTag("intro_practice_home").pointerInput(current) {
                        val threshold = 42.dp.toPx()
                        var distance = 0f
                        detectVerticalDragGestures(
                            onDragStart = { distance = 0f },
                            onVerticalDrag = { _, delta -> distance += delta },
                            onDragEnd = {
                                // The sandbox doesn't launch apps or touch the user's layout.
                                if (step == current) {
                                    if (current == GesturePractice.SWIPE_UP && distance < -threshold) step = GesturePractice.DRAWER_OPEN
                                    if (current == GesturePractice.PULL_DOWN && distance > threshold) step = GesturePractice.SEARCH_OPEN
                                }
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun SampleSearch(query: String, onChange: (String) -> Unit) {
    val examples = listOf("Calendar", "Camera", "Clock", "Maps", "Photos")
    val results = examples.filter { it.contains(query.trim(), ignoreCase = true) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onChange,
            label = { Text(uiString(R.string.intro_demo_search_field)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("intro_sample_query")
        )
        for (name in results) {
            Box(
                Modifier.fillMaxWidth().background(Color(0xFF15171A), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(name, color = Color.White, modifier = Modifier.testTag("intro_result_" + name))
            }
        }
        if (results.isEmpty()) {
            Text(uiString(R.string.intro_demo_no_matches), color = IntroSecondaryGrey)
        }
    }
}

@Composable
private fun IntroPanel(
    label: String,
    title: String,
    caption: String,
    tag: String,
    keyboard: Boolean = false,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable () -> Unit
) {
    val insets = if (keyboard) Modifier.imePadding() else Modifier
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF102020), Color.Black, Color.Black))
        ).systemBarsPadding().then(insets).testTag(tag),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxSize()) {
            // Keep the frame readable on short screens without hiding the exit.
            val compact = maxHeight < 510.dp
            Column(
                Modifier.fillMaxSize().then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    IntroLabel(label)
                    IntroTitle(title)
                    IntroCopy(caption)
                }
                Box(
                    if (compact) Modifier.fillMaxWidth().height(if (keyboard) 210.dp else 230.dp)
                    else Modifier.fillMaxWidth().weight(1f)
                ) { content() }
                Column(Modifier.fillMaxWidth(), content = footer)
            }
        }
    }
}

@Composable
private fun ScreenshotPanel(photo: IntroPhoto, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(23.dp)
        val imageWidth = minOf(maxWidth, maxHeight * (1080f / 2304f), 260.dp)
        Image(
            painter = painterResource(photo.image),
            contentDescription = uiString(photo.title),
            modifier = Modifier.width(imageWidth).aspectRatio(1080f / 2304f).clip(shape)
                .border(BorderStroke(1.dp, Color.White.copy(alpha = .32f)), shape),
            contentScale = ContentScale.Fit
        )
    }
}
