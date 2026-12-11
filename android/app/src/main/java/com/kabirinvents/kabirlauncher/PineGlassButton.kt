package com.kabirinvents.kabirlauncher

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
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
    val colors = MaterialTheme.colorScheme
    val touchSize = if (activity?.largeTouchTargets == true) maxOf(minSize, 60.dp) else minSize
    val primary = variant == PineGlassButtonVariant.Primary
    val fill = when {
        !enabled -> colors.surfaceVariant
        primary -> colors.primary
        else -> colors.surfaceContainerHigh
    }
    val ink = when {
        !enabled -> colors.onSurfaceVariant
        primary -> colors.onPrimary
        else -> colors.onSurface
    }
    // Use a flat fill and immediate press feedback, with no custom drawing or animation.
    val buttonFill = if (enabled && pressed) lerp(fill, ink, .14f) else fill
    val strongOutline = enabled && (focused || highContrast)
    val outline = when {
        strongOutline && primary -> ink
        strongOutline -> colors.onSurface
        enabled && !primary -> colors.outline
        else -> null
    }

    val lens = LocalSetupControlLens.current
    val optical = lens != null || LocalLauncherOptics.current?.image != null
    val glassShape = if (optical && enabled) RoundedCornerShape(28.dp) else shape
    val glass = if (enabled) lens?.surface(glassShape, pressed)
        ?: launcherControlGlass(glassShape, selected = pressed || primary) else null
    val visibleInk = glass?.ink ?: ink
    val visibleOutline = if (glass != null) {
        if (strongOutline) visibleInk else glass.edge
    } else outline
    Row(
        modifier
            .widthIn(min = touchSize)
            .heightIn(min = touchSize)
            .clip(glassShape)
            .then(glass?.draw ?: Modifier.background(buttonFill, glassShape))
            .then(if (visibleOutline != null) Modifier.border(if (strongOutline) 2.dp else 1.dp, visibleOutline, glassShape) else Modifier)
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
        CompositionLocalProvider(LocalContentColor provides visibleInk) {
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
