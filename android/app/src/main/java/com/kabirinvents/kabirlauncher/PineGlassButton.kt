package com.kabirinvents.kabirlauncher

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp

internal enum class PineGlassButtonVariant { Primary, Secondary, Icon }

@Composable
internal fun PineGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: PineGlassButtonVariant = PineGlassButtonVariant.Primary,
    shape: Shape = KabirDesign.shape(KabirDesign.Radii.md),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    minSize: Dp = 48.dp,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    content: @Composable RowScope.() -> Unit,
) {
    val activity = LocalActivity.current as? MainActivity
    val highContrast = activity?.highContrast == true
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressTarget = if (enabled && pressed) 1f else 0f
    val press = if (activity?.reducedMotion == true) {
        rememberUpdatedState(pressTarget)
    } else {
        animateFloatAsState(pressTarget, tween(100), label = "Pine Glass press")
    }
    val touchSize = if (activity?.largeTouchTargets == true) maxOf(minSize, 60.dp) else minSize
    val primary = variant == PineGlassButtonVariant.Primary
    val top = when {
        !enabled -> Color(0xFF252D28)
        primary -> Color(0xFF2D4D40)
        else -> Color(0xFF293D35)
    }
    val bottom = when {
        !enabled -> Color(0xFF191F1C)
        primary -> Color(0xFF182B24)
        else -> Color(0xFF151E1A)
    }
    val rim = when {
        !enabled -> Color(0xFF586960)
        focused -> Color.White
        highContrast -> Color(0xFFB4D7C6)
        primary -> Color(0xFF8ABCA8)
        else -> Color(0xFF709887)
    }
    val ink = if (enabled) Color(0xFFF4FFF8) else Color(0xFFA9B9AF)
    val prominentRim = enabled && (focused || highContrast)

    Row(
        modifier
            .widthIn(min = touchSize)
            .heightIn(min = touchSize)
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val topLight = Brush.radialGradient(
                    listOf(Color(0xFFB6FFE1).copy(alpha = if (primary) .18f else .14f), Color.Transparent),
                    center = Offset(w * .24f, -h * .12f),
                    radius = maxOf(w * .64f, h, 1f),
                )
                val caustic = Brush.radialGradient(
                    listOf(Color(0xFF75DAC0).copy(alpha = if (primary) .20f else .12f), Color.Transparent),
                    center = Offset(w * .85f, h * 1.21f),
                    radius = maxOf(w * .42f, h * .7f, 1f),
                )
                val crest = Path().apply {
                    moveTo(w * .05f, h * .43f)
                    cubicTo(w * .11f, h * .04f, w * .31f, h * .03f, w * .49f, h * .13f)
                    cubicTo(w * .63f, h * .22f, w * .81f, h * .10f, w * .94f, h * .33f)
                }
                val lowerArc = Path().apply {
                    moveTo(w * .24f, h * .86f)
                    cubicTo(w * .55f, h * .68f, w * .84f, h * 1.01f, w * .95f, h * .63f)
                }
                val crestLight = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    .22f to Color(0xFFD8FFEC).copy(alpha = if (primary) .65f else .43f),
                    .63f to Color(0xFFA9E7CD).copy(alpha = .24f),
                    1f to Color.Transparent,
                )
                val lowerLight = Brush.horizontalGradient(
                    .24f to Color.Transparent,
                    .76f to Color(0xFF8FE0C6).copy(alpha = .43f),
                    1f to Color.Transparent,
                )
                val fill = Brush.verticalGradient(listOf(top, bottom))
                onDrawBehind {
                    drawRect(fill)
                    if (enabled) {
                        drawRect(topLight)
                        drawRect(caustic)
                        drawPath(crest, crestLight, style = Stroke(1.25.dp.toPx()))
                        drawPath(lowerArc, lowerLight, style = Stroke(.85.dp.toPx()))
                        if (press.value > 0f) drawRect(Color(0xFFBCF7DF), alpha = press.value * .08f)
                    }
                }
            }
            .border(if (prominentRim) 2.dp else 1.dp, rim, shape)
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(textStyle, content = { content() })
        }
    }
}

@Composable
internal fun PineGlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) = PineGlassButton(onClick, modifier, enabled, PineGlassButtonVariant.Secondary, contentPadding = contentPadding, content = content)

@Composable
internal fun PineGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) = PineGlassButton(
    onClick, modifier, enabled, PineGlassButtonVariant.Icon,
    shape = androidx.compose.foundation.shape.CircleShape,
    contentPadding = PaddingValues(0.dp),
) { content() }
