package com.kabirinvents.kabirlauncher

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Drawn behind the actual input: no pointer or focus handling and no backdrop blur. */
internal fun Modifier.pineGlassSearchField(radius: Dp, focused: Boolean, highContrast: Boolean): Modifier =
    drawWithCache {
        val corner = CornerRadius(radius.toPx())
        val rimWidth = if (highContrast) 2.dp.toPx() else 1.dp.toPx()
        val inset = rimWidth / 2f
        val panel = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color(if (focused) 0xFF314F42 else 0xFF253C33),
                .42f to Color(0xFF182820),
                1f to Color(0xFF101915),
            )
        )
        val rim = Brush.verticalGradient(
            colors = when {
                highContrast -> listOf(Color(0xFFE3FFF2), Color(0xFF9DBDAC))
                focused -> listOf(Color(0xFFBFEFD8), Color(0xFF6C9F88))
                else -> listOf(Color(0xFF84AD9A), Color(0xFF4D6A5C))
            }
        )
        val reflectedLight = Brush.radialGradient(
            colors = listOf(Color(0x305BE3A5), Color.Transparent),
            center = Offset(size.width * .27f, 0f),
            radius = (size.width * .73f).coerceAtLeast(1f),
        )
        onDrawBehind {
            drawRoundRect(panel, cornerRadius = corner)
            drawRoundRect(reflectedLight, cornerRadius = corner)
            if (size.width > rimWidth && size.height > rimWidth) {
                drawRoundRect(
                    rim,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - rimWidth, size.height - rimWidth),
                    cornerRadius = CornerRadius((corner.x - inset).coerceAtLeast(0f)),
                    style = Stroke(rimWidth),
                )
            }
        }
    }
