package com.kabirinvents.kabirlauncher

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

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
 * Edge-to-edge Aurora hero with system insets applied only to content and controls.
 */
@Composable
internal fun WelcomeScreen(
    a: MainActivity,
    onBack: (() -> Unit)?,
    onNext: () -> Unit
) {
    val title = uiString(R.string.intro_introducing)
    val reduced = a.reducedMotion
    val reveal = remember(reduced) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (!reduced) reveal.animateTo(1f, tween(a.motionDuration(980), easing = LinearEasing))
    }
    val aurora by produceState<ImageBitmap?>(null, a) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                a.assets.open("wallpapers/aurora.webp").use { BitmapFactory.decodeStream(it, null, options) }
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF071518)).testTag("intro_fullscreen_welcome")) {
        aurora?.let { photo ->
            Image(
                photo, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().testTag("intro_aurora_backdrop").graphicsLayer {
                    val progress = if (reduced) 1f else reveal.value
                    scaleX = 1.06f - .06f * progress
                    scaleY = scaleX
                }
            )
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .17f), .45f to Color.Black.copy(alpha = .56f), 1f to Color.Black
        )))
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
            if (onBack != null) {
                val back = uiString(R.string.back)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PineGlassIconButton(onClick = onBack,
                        modifier = Modifier.testTag("intro_welcome_back").semantics { contentDescription = back }) {
                        Chevron(back = true, color = Color.White)
                    }
                    Text(back, Modifier.padding(start = 10.dp), color = Color.White)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val titleSize = (minOf(44f, maxWidth.value / 8f) / scale).sp
                val brandSize = (minOf(45f, maxWidth.value / 7.6f) / scale).sp
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        Modifier.clearAndSetSemantics { heading(); contentDescription = "$title KabirUI 6" },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (title == "Introducing") {
                            Row {
                                title.forEachIndexed { index, letter ->
                                    Text(letter.toString(), heroReveal(reveal, index, reduced), color = Color.White,
                                        fontFamily = IntroGeistSans, fontSize = titleSize, lineHeight = titleSize * 1.12f)
                                }
                            }
                        } else {
                            Text(title, heroReveal(reveal, 0, reduced), color = Color.White,
                                fontFamily = IntroGeistSans, fontSize = titleSize, textAlign = TextAlign.Center)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(heroReveal(reveal, 11, reduced)) { KabirLogo(Modifier.size(52.dp)) }
                            "abirUI 6".forEachIndexed { index, letter ->
                                Text(letter.toString(), heroReveal(reveal, index + 12, reduced),
                                    fontFamily = IntroGeistPixel, fontSize = brandSize,
                                    style = androidx.compose.ui.text.TextStyle(brush = Brush.verticalGradient(
                                        listOf(Color.White, Color(0xFFBACBD5), Color(0xFF8997A3))
                                    )))
                            }
                        }
                    }
                    IntroCopy(uiString(R.string.intro_hero_copy), heroReveal(reveal, 20, reduced))
                }
            }
            PremiumButton(stringResource(R.string.action_next), onNext,
                modifier = Modifier.testTag("intro_welcome_next"))
        }
    }
}

private fun heroReveal(reveal: Animatable<Float, *>, index: Int, reduced: Boolean) = Modifier.graphicsLayer {
    val phase = if (reduced) 1f else ((reveal.value - index * .029f) / .35f).coerceIn(0f, 1f)
    val progress = FastOutSlowInEasing.transform(phase)
    alpha = progress
    translationY = (1f - progress) * 24.dp.toPx()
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
