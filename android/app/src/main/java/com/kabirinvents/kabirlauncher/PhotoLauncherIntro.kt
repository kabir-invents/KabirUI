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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

private enum class IntroPhoto(val image: Int, val title: Int, val caption: Int) {
    HOME(R.drawable.intro_photo_home, R.string.intro_gallery_home, R.string.intro_gallery_home_copy),
    DRAWER(R.drawable.intro_photo_drawer, R.string.intro_gallery_drawer, R.string.intro_gallery_drawer_copy),
    SEARCH(R.drawable.intro_photo_search, R.string.intro_gallery_search, R.string.intro_gallery_search_copy)
}

@Composable
internal fun PhotoLauncherIntro(a: MainActivity, onStartSetup: () -> Unit) {
    var photoIndex by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(photoIndex > 0) { photoIndex-- }
    val photo = IntroPhoto.entries[photoIndex]
    val enter = remember(a.reducedMotion) { Animatable(if (a.reducedMotion) 1f else 0f) }
    LaunchedEffect(enter) {
        if (!a.reducedMotion) enter.animateTo(1f, tween(a.motionDuration(460)))
    }

    IntroPanel(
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
                text = uiString(if (photo == IntroPhoto.SEARCH) R.string.start_setup else R.string.intro_gallery_next),
                onClick = { if (photo == IntroPhoto.SEARCH) onStartSetup() else photoIndex++ },
                modifier = Modifier.fillMaxWidth()
            )
            if (photo != IntroPhoto.SEARCH) {
                TextButton(onClick = onStartSetup, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(uiString(R.string.start_setup))
                }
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
            val panel = Modifier.fillMaxSize().testTag("intro_photo_" + current.name.lowercase())
            if (current == IntroPhoto.DRAWER) {
                Box(panel, contentAlignment = Alignment.Center) {
                    AppDrawerIntroPreview(a, Modifier.widthIn(max = 305.dp).fillMaxWidth().heightIn(max = 420.dp).fillMaxHeight())
                }
            } else ScreenshotPanel(current, panel)
        }
    }
}

@Composable
private fun IntroPanel(
    title: String,
    caption: String,
    tag: String,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF102020), Color.Black, Color.Black))
        ).systemBarsPadding().testTag(tag),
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
                    IntroTitle(title)
                    IntroCopy(caption)
                }
                Box(
                    if (compact) Modifier.fillMaxWidth().height(230.dp)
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
        val screenshot = ImageBitmap.imageResource(photo.image)
        // Crop past the captured status icons, including their lower edge.
        val statusBarHeight = screenshot.height / 25
        val visibleSize = IntSize(screenshot.width, screenshot.height - statusBarHeight)
        val imageRatio = visibleSize.width.toFloat() / visibleSize.height
        val imageWidth = minOf(maxWidth, maxHeight * imageRatio, 260.dp)
        Image(
            painter = BitmapPainter(screenshot, srcOffset = IntOffset(0, statusBarHeight), srcSize = visibleSize),
            contentDescription = uiString(photo.title),
            modifier = Modifier.width(imageWidth).aspectRatio(imageRatio).clip(shape)
                .border(BorderStroke(1.dp, Color.White.copy(alpha = .32f)), shape),
            contentScale = ContentScale.Fit
        )
    }
}
