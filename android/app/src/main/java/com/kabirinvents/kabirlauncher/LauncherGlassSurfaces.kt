package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as MaterialSurface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

/** Only neutral chrome changes material. Selected colors, warnings, and app/widget art stay intact. */
internal fun isNeutralChrome(red: Float, green: Float, blue: Float, alpha: Float): Boolean =
    alpha > 0f && maxOf(abs(red - green), abs(red - blue), abs(green - blue)) <= .085f &&
        (maxOf(red, green, blue) <= .48f || alpha <= .22f)

@Composable
private fun surfaceGlass(shape: Shape, color: Color): SetupLensSurface? {
    // Transparent surfaces often already have an explicit lens; square roots own their page scrim.
    if (shape == RectangleShape || !isNeutralChrome(color.red, color.green, color.blue, color.alpha)) return null
    return launcherControlGlass(shape)
}

@Composable
internal fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val glass = surfaceGlass(shape, color)
    MaterialSurface(
        modifier = modifier.then(glass?.draw ?: Modifier),
        shape = shape,
        color = if (glass == null) color else Color.Transparent,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border ?: glass?.let { BorderStroke(1.dp, it.edge) },
        content = content,
    )
}

@Composable
internal fun Surface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val glass = surfaceGlass(shape, color)
    MaterialSurface(
        onClick = onClick,
        modifier = modifier.then(glass?.draw ?: Modifier),
        enabled = enabled,
        shape = shape,
        color = if (glass == null) color else Color.Transparent,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border ?: glass?.let { BorderStroke(1.dp, it.edge) },
        interactionSource = interactionSource,
        content = content,
    )
}

/** Screen-sized chrome is a cheap scrim, not a full-screen distortion pass. */
@Composable
internal fun GlassPageBackdrop(fallback: Color, alpha: Float = .68f) {
    val colors = if (LocalLauncherOptics.current == null) listOf(fallback, fallback) else listOf(
        Color(0xFF151515).copy(alpha = alpha),
        Color.Black.copy(alpha = (alpha + .15f).coerceAtMost(1f)),
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
}

/** Separate Android dialog windows can show the real scene through neutral glass, not cached main-window pixels. */
@Composable
internal fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val glass = LocalLauncherOptics.current != null
    MaterialAlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = if (!glass) modifier else modifier
            .background(Brush.verticalGradient(listOf(Color(0xD82D2D2D), Color(0xEB161616))), shape)
            .border(1.dp, Color.White.copy(alpha = .18f), shape),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = if (glass) Color.Transparent else containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = if (glass) 0.dp else tonalElevation,
        properties = properties,
    )
}

@Composable
internal fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val glass = LocalLauncherOptics.current != null
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(16.dp),
        containerColor = if (glass) Color(0xED242424) else MaterialTheme.colorScheme.surfaceContainer,
        border = if (glass) BorderStroke(1.dp, Color.White.copy(alpha = .20f)) else null,
        content = content,
    )
}
