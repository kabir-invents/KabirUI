package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.FilterChip as MaterialFilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SelectableChipElevation
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal class LauncherOpticalMaterial(val image: Bitmap?)

/** Shared wallpaper pixels for one app composition, not a screen or system-window capture. */
internal val LocalLauncherOptics = staticCompositionLocalOf<LauncherOpticalMaterial?> { null }
internal val LocalOnOpticalCard = staticCompositionLocalOf { false }

@Composable
internal fun launcherControlGlass(
    shape: Shape,
    enabled: Boolean = true,
    selected: Boolean = false,
    radius: Dp? = null,
): SetupLensSurface? {
    if (!enabled) return null
    val image = LocalLauncherOptics.current?.image ?: return null
    if (!hasWallpaperLens(image)) return null
    val tint = if (selected) Color(0xFF263B45).copy(alpha = .63f) else Color(0xFF121C24).copy(alpha = .63f)
    return SetupLensSurface(
        Modifier.wallpaperLensSurface(image, shape, tint, radius),
        Color.White,
        Color.White.copy(alpha = if (selected) .54f else .28f),
    )
}

/** Default app controls keep their Material touch targets, semantics and callbacks. */
@Composable
internal fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val glass = launcherControlGlass(shape, enabled)
    MaterialTextButton(
        onClick = onClick,
        modifier = if (glass == null) modifier else modifier.then(glass.draw),
        enabled = enabled,
        shape = shape,
        colors = if (glass == null) colors else colors.copy(
            containerColor = Color.Transparent,
            contentColor = if (colors.contentColor.luminance() < .42f) glass.ink else colors.contentColor,
        ),
        elevation = elevation,
        border = border ?: glass?.let { BorderStroke(1.dp, it.edge) },
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
internal fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val glass = launcherControlGlass(CircleShape, enabled)
    MaterialIconButton(
        onClick = onClick,
        modifier = if (glass == null) modifier else modifier.then(glass.draw),
        enabled = enabled,
        colors = if (glass == null) colors else colors.copy(containerColor = Color.Transparent, contentColor = glass.ink),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
internal fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val onOpticalCard = LocalOnOpticalCard.current
    val glass = if (onOpticalCard) null else launcherControlGlass(CircleShape, enabled, selected = checked)
    val active = glass != null || (onOpticalCard && enabled)
    MaterialSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = if (glass == null) modifier else modifier.then(glass.draw),
        thumbContent = thumbContent,
        enabled = enabled,
        colors = if (!active) colors else colors.copy(
            checkedTrackColor = Color(0xFF9EDBD7).copy(alpha = .48f),
            uncheckedTrackColor = Color(0xFF141C24).copy(alpha = .20f),
            checkedThumbColor = Color(0xFFF1FEFB),
            uncheckedThumbColor = Color(0xFFCCD6DF),
            checkedBorderColor = Color(0xFFC2EEEB).copy(alpha = .80f),
            uncheckedBorderColor = Color.White.copy(alpha = .38f),
        ),
        interactionSource = interactionSource,
    )
}

@Composable
internal fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = FilterChipDefaults.shape,
    colors: SelectableChipColors = FilterChipDefaults.filterChipColors(),
    elevation: SelectableChipElevation? = FilterChipDefaults.filterChipElevation(),
    border: BorderStroke? = FilterChipDefaults.filterChipBorder(enabled, selected),
    interactionSource: MutableInteractionSource? = null,
) {
    val glass = launcherControlGlass(shape, enabled, selected, radius = 8.dp)
    MaterialFilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = if (glass == null) modifier else modifier.then(glass.draw),
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors = if (glass == null) colors else colors.copy(
            containerColor = Color.Transparent, selectedContainerColor = Color.Transparent,
            labelColor = glass.ink, selectedLabelColor = glass.ink,
        ),
        elevation = elevation,
        border = if (glass == null) border else BorderStroke(if (selected) 1.5.dp else 1.dp, glass.edge),
        interactionSource = interactionSource,
    )
}
