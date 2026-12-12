package com.kabirinvents.kabirlauncher

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.Checkbox as MaterialCheckbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip as MaterialFilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField as MaterialOutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SelectableChipElevation
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal class LauncherOpticalMaterial(val image: Bitmap?, val enabled: Boolean = true)

/** Shared wallpaper pixels for one app composition, not a screen or system-window capture. */
internal val LocalLauncherOptics = staticCompositionLocalOf<LauncherOpticalMaterial?> { null }
internal val LocalOnOpticalCard = staticCompositionLocalOf { false }
internal val LauncherGlassMaterial = SemanticsPropertyKey<Boolean>("LauncherGlassMaterial")
internal var SemanticsPropertyReceiver.launcherGlassMaterial by LauncherGlassMaterial

@Composable
internal fun launcherControlGlass(
    shape: Shape,
    enabled: Boolean = true,
    selected: Boolean = false,
    radius: Dp? = null,
    tintAlpha: Float = if (selected) .64f else .60f,
): SetupLensSurface? {
    if (!enabled) return null
    val material = LocalLauncherOptics.current?.takeIf { it.enabled } ?: return null
    val tint = Color.Black.copy(alpha = tintAlpha)
    val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (selected) .12f else .075f), Color.Transparent))
    val glass = material.image?.let { Modifier.wallpaperLensSurface(it, shape, tint, radius) }
        ?: Modifier.background(tint, shape)
    return SetupLensSurface(
        glass.background(sheen, shape),
        Color.White,
        Color.White.copy(alpha = if (selected) .38f else .19f),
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


/** Keep native IME, validation, labels, accessibility and focus. Only the field's surface changes. */
@Composable
internal fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    val glass = launcherControlGlass(shape, enabled && !isError && supportingText == null, radius = 12.dp)
    val hint = Color.White.copy(alpha = .76f)
    val glassColors = glass?.let {
        colors.copy(
            focusedTextColor = it.ink, unfocusedTextColor = it.ink,
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.White.copy(alpha = .78f), unfocusedIndicatorColor = it.edge,
            focusedLabelColor = it.ink, unfocusedLabelColor = hint,
            focusedPlaceholderColor = hint, unfocusedPlaceholderColor = hint,
            focusedLeadingIconColor = it.ink, unfocusedLeadingIconColor = hint,
            focusedTrailingIconColor = it.ink, unfocusedTrailingIconColor = hint,
            cursorColor = it.ink,
        )
    }
    MaterialOutlinedTextField(
        value = value, onValueChange = onValueChange,
        modifier = if (glass == null) modifier else modifier.then(glass.draw).semantics { launcherGlassMaterial = true },
        enabled = enabled, readOnly = readOnly, textStyle = textStyle,
        label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        prefix = prefix, suffix = suffix, supportingText = supportingText, isError = isError,
        visualTransformation = visualTransformation, keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines, minLines = minLines,
        interactionSource = interactionSource, shape = shape, colors = glassColors ?: colors,
    )
}

@Composable
internal fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val glass = launcherControlGlass(RoundedCornerShape(8.dp), enabled, selected = checked, radius = 8.dp)
    MaterialCheckbox(
        checked = checked, onCheckedChange = onCheckedChange,
        modifier = if (glass == null) modifier else modifier.then(glass.draw).semantics { launcherGlassMaterial = true },
        enabled = enabled,
        colors = if (glass == null) colors else CheckboxDefaults.colors(
            checkedColor = Color(0xFFB6E6E3),
            uncheckedColor = Color.White.copy(alpha = .82f),
            checkmarkColor = Color(0xFF102028),
        ),
        interactionSource = interactionSource,
    )
}

@Composable
internal fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val glass = launcherControlGlass(CircleShape, enabled, selected)
    MaterialRadioButton(
        selected = selected, onClick = onClick,
        modifier = if (glass == null) modifier else modifier.then(glass.draw).semantics { launcherGlassMaterial = true },
        enabled = enabled,
        colors = if (glass == null) colors else RadioButtonDefaults.colors(
            selectedColor = Color(0xFFB6E6E3),
            unselectedColor = Color.White.copy(alpha = .82f),
        ),
        interactionSource = interactionSource,
    )
}


/** For custom bars and glyph wells that don't use a Material Surface. */
@Composable
internal fun Modifier.opticalChrome(
    shape: Shape, fallback: Color, selected: Boolean = false,
    tintAlpha: Float = if (selected) .64f else .60f, radius: Dp? = null,
): Modifier {
    val glass = launcherControlGlass(shape, selected = selected, tintAlpha = tintAlpha, radius = radius)
    return if (glass == null) background(fallback, shape)
    else then(glass.draw).border(1.dp, glass.edge, shape)
}
