package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens

/** Test-only preview: no dependency or change to controls in the shipping APK. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiquidGlassControlTrial(
    wallpaper: ImageBitmap,
    useLens: Boolean,
    opticalGrid: Boolean = false,
    onContinue: () -> Unit = {},
) {
    val backdrop = rememberLayerBackdrop()
    val white = Color.White
    val buttonShape = RoundedCornerShape(28.dp)
    var value by remember { mutableFloatStateOf(.58f) }
    Box(Modifier.fillMaxSize().background(Color(0xFF101924))) {
        Box(Modifier.fillMaxSize().then(if (useLens) Modifier.layerBackdrop(backdrop) else Modifier)) {
            Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = .68f), Color.Black.copy(alpha = .12f), Color.Black.copy(alpha = .72f))
            )))
            if (opticalGrid) Canvas(Modifier.fillMaxSize()) {
                val stride = 15.dp.toPx()
                for (i in -24..38) {
                    val x = i * stride
                    drawLine(
                        Color(0xFFCDEFF9).copy(alpha = if (i % 4 == 0) .65f else .32f),
                        start = Offset(x, 0f),
                        end = Offset(x + size.width * .52f, size.height),
                        strokeWidth = if (i % 4 == 0) 1.3.dp.toPx() else .8.dp.toPx(),
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Spacer(Modifier.fillMaxHeight(.19f))
            Text("KabirUI", color = white.copy(alpha = .82f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Make it yours", color = white, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Choose how your home screen feels.", color = white.copy(alpha = .88f), fontSize = 15.sp)
            Spacer(Modifier.height(30.dp))
            if (useLens) {
                val interactions = remember { MutableInteractionSource() }
                val pressed by interactions.collectIsPressedAsState()
                Box(
                    Modifier.fillMaxWidth().height(56.dp).testTag("liquid_trial_continue").clip(buttonShape)
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { buttonShape },
                            effects = { lens(14.dp.toPx(), 24.dp.toPx(), depthEffect = true, chromaticAberration = true) },
                            onDrawSurface = { drawRect(Color.Black.copy(alpha = if (pressed) .34f else .23f)) },
                        )
                        .border(1.dp, white.copy(alpha = .28f), buttonShape)
                        .clickable(
                            interactionSource = interactions, indication = null, role = Role.Button, onClick = onContinue,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Continue", color = white, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                PremiumButton("Continue", onContinue)
            }
            Spacer(Modifier.height(40.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Icon size", color = white, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("${(value * 100).toInt()}%", color = white.copy(alpha = .88f), fontSize = 14.sp)
            }
            val sliderModifier = Modifier.fillMaxWidth().testTag("liquid_trial_slider").semantics { contentDescription = "Icon size" }
            if (useLens) {
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    modifier = sliderModifier,
                    thumb = {
                        LiquidGlassTrialThumb(backdrop)
                    },
                    track = {
                        Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = .46f)).border(1.dp, white.copy(alpha = .33f), CircleShape)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(value).clip(CircleShape)
                                .background(Color(0xFFCDE9F1).copy(alpha = .76f)))
                        }
                    },
                )
            } else {
                LiquidGlassSlider(value = value, onValueChange = { value = it }, modifier = sliderModifier)
            }
        }
    }
}

@Composable
private fun LiquidGlassTrialThumb(backdrop: LayerBackdrop) {
    Box(
        Modifier.size(43.dp, 28.dp).clip(CircleShape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = { lens(10.dp.toPx(), 15.dp.toPx(), depthEffect = true, chromaticAberration = true) },
                onDrawSurface = { drawRect(Color.White.copy(alpha = .17f)) },
            )
            .border(1.dp, Color.White.copy(alpha = .62f), CircleShape),
    )
}
