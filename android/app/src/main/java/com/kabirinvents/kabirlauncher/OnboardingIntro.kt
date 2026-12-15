package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.material3.Surface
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

/** A quiet first impression with a sequenced brand reveal. */
@Composable
internal fun WelcomeScreen(a: MainActivity, onBack: (() -> Unit)?, onNext: () -> Unit) {
    val title = uiString(R.string.intro_introducing)
    val reduced = a.reducedMotion
    val reveal = remember(reduced) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (!reduced) reveal.animateTo(1f, tween(a.motionDuration(1250), easing = LinearEasing))
    }
    fun phase(start: Float, duration: Float): Float = if (reduced) 1f else
        FastOutSlowInEasing.transform(((reveal.value - start) / duration).coerceIn(0f, 1f))
    Box(Modifier.fillMaxSize().background(Color(0xFF101114)).testTag("intro_fullscreen_welcome")) {
        Box(Modifier.matchParentSize().testTag("intro_solid_backdrop"))
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
            if (onBack != null) {
                val back = uiString(R.string.back)
                androidx.compose.material3.TextButton(onClick = onBack, modifier = Modifier.testTag("intro_welcome_back")) {
                    Chevron(back = true, color = Color.White)
                    Text(back, Modifier.padding(start = 10.dp), color = Color.White)
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp)
                        .clearAndSetSemantics { heading(); contentDescription = "$title KabirUI 6.5" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.graphicsLayer { alpha = phase(0f, .2f) }) {
                        KabirLogo(Modifier.size(36.dp))
                    }
                    Text(title, color = Color.White.copy(alpha = .75f), fontFamily = IntroGeistSans,
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            val p = phase(.6f, .4f); alpha = p; translationY = -(1f - p) * 24.dp.toPx()
                        })
                    Text("KabirUI 6.5", color = Color.White, fontFamily = IntroGeistSans,
                        fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer { alpha = phase(.2f, .4f) })
                }
            }
            PremiumButton(stringResource(R.string.action_next), onNext,
                modifier = Modifier.testTag("intro_welcome_next"))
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
