package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared launcher color tokens. App chrome uses an AMOLED black and neutral gray scale;
 * the original color tokens below remain available to user-selected widget artwork.
 */
internal object KabirDesign {
    // Neutral app chrome palette.
    val chromeBackground = Color.Black
    val chromeSurface = Color(0xFF0A0A0A)
    val chromeRaised = Color(0xFF151515)
    val chromeText = Color(0xFFF5F5F5)
    val chromeAccent = Color.White
    val chromeSecondary = Color(0xFFA3A3A3)
    val chromeOutline = Color(0xFF404040)
    val monochromeAccents = listOf(Color.White, Color(0xFFD4D4D4), Color(0xFFA3A3A3), Color(0xFF737373))

    // Retained widget colors preserve intentionally selected widget styles and artwork.
    val pine = Color(0xFF0A0F0D)
    val surface = Color(0xFF101614)
    val raised = Color(0xFF1A221F)
    val cream = Color(0xFFF5F5F5)
    val mint = Color(0xFFD5E8BE)
    val sky = Color(0xFFBCDFF2)
    val ink = cream
    val secondary = Color(0xFFA3A3A3)
    val outline = Color(0xFF6E7A73)
    val background = chromeBackground

    /** Shared 4px radius scale for compact, consistent app surfaces. */
    object Radii {
        val xs = 8.dp
        val sm = 12.dp
        val md = 16.dp
        val lg = 20.dp
        val xl = 24.dp
        val pill = 999.dp
        val sheet = 24.dp
        val dock = 28.dp
        val tile = 16.dp
        val field = 12.dp
        val tray = 20.dp
        val iconWell = 12.dp
    }

    fun shape(radius: Dp) = RoundedCornerShape(radius)

    /** Neutral frosted home chrome sitting on wallpaper. */
    val glassFill = Color(0xCC000000)
    val glassFillSoft = Color.White.copy(alpha = .10f)
    val glassStroke = BorderStroke(1.dp, Color.White.copy(alpha = .14f))
    val glassStrokeSoft = BorderStroke(1.dp, Color.White.copy(alpha = .10f))

    val glassSheen: Brush
        get() = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .04f), Color.Transparent)
        )

    fun colors(base: ColorScheme, highContrast: Boolean, dark: Boolean = true): ColorScheme {
        val bg = if (dark) chromeBackground else Color(0xFFF5F5F5)
        val paper = if (dark) chromeSurface else Color.White
        val elevated = if (dark) chromeRaised else Color(0xFFE7E7E7)
        val text = if (dark) chromeText else Color(0xFF141414)
        val helper = if (dark) chromeSecondary else Color(0xFF525252)
        // Launcher chrome stays monochrome even when Android wallpaper colors are enabled.
        val action = if (dark) chromeAccent else Color(0xFF171717)
        return base.copy(
            primary = action, onPrimary = if (action.luminance() > .179f) Color.Black else Color.White,
            primaryContainer = action.copy(alpha = if (dark) .18f else .10f).compositeOver(paper), onPrimaryContainer = text,
            secondary = action, onSecondary = if (action.luminance() > .179f) Color.Black else Color.White,
            secondaryContainer = elevated, onSecondaryContainer = text,
            tertiary = action, onTertiary = if (action.luminance() > .179f) Color.Black else Color.White,
            tertiaryContainer = elevated, onTertiaryContainer = text, surfaceTint = action,
            background = bg, surface = paper, surfaceVariant = elevated,
            surfaceDim = bg, surfaceBright = elevated, surfaceContainerLowest = bg,
            surfaceContainerLow = paper, surfaceContainer = paper, surfaceContainerHigh = elevated,
            surfaceContainerHighest = if (dark) Color(0xFF222222) else Color(0xFFD4D4D4),
            onSurface = text, onBackground = text, onSurfaceVariant = helper,
            outline = if (dark) { if (highContrast) Color(0xFFBDBDBD) else chromeOutline } else Color(0xFF737373),
            outlineVariant = if (dark) { if (highContrast) Color(0xFF737373) else Color(0xFF303030) } else Color(0xFFBDBDBD),
            inverseSurface = if (dark) Color(0xFFE7E7E7) else chromeRaised,
            inverseOnSurface = if (dark) Color(0xFF141414) else chromeText,
            inversePrimary = if (dark) Color(0xFFD4D4D4) else Color(0xFF404040),
            error = if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E),
            onError = if (dark) Color(0xFF690005) else Color.White,
            errorContainer = if (dark) Color(0xFF690005) else Color(0xFFFFDAD6),
            onErrorContainer = if (dark) Color(0xFFFFDAD6) else Color(0xFF410002)
        )
    }

    fun readableAccent(accent: Color, surface: Color, dark: Boolean): Color {
        val opaque = accent.copy(alpha = 1f)
        if (contrast(opaque, surface) >= 4.5f) return opaque
        val target = if (dark) Color.White else Color.Black
        return (1..100).asSequence().map { lerp(opaque, target, it / 100f) }.first { contrast(it, surface) >= 4.5f }
    }

    fun contrast(a: Color, b: Color): Float =
        (maxOf(a.luminance(), b.luminance()) + .05f) / (minOf(a.luminance(), b.luminance()) + .05f)

    val typography = Typography(
        displayLarge = TextStyle(fontSize = 52.sp, lineHeight = 58.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp),
        displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.8).sp),
        displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.6).sp),
        headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.6).sp),
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp),
        headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp),
        titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    )
}

/** Soft frosted panel used on home chrome (dock, trays, search). Scales with the 1–1000 performance score. */
@Composable
internal fun KabirGlassSurface(
    modifier: Modifier = Modifier,
    radius: Dp = KabirDesign.Radii.lg,
    strong: Boolean = false,
    tint: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
    val q = activity?.visualQuality
    val fillFactor = q?.glassFillFactor ?: 1f
    val edgeFactor = q?.glassEdgeFactor ?: 1f
    val baseFill = if (strong) KabirDesign.glassFill else KabirDesign.glassFillSoft
    val fill = baseFill.copy(alpha = (baseFill.alpha * fillFactor).coerceIn(0.04f, 0.92f))
    val edgeAlpha = (0.10f * edgeFactor).coerceIn(0.04f, 0.28f)
    val border = BorderStroke(1.dp, Color.White.copy(alpha = edgeAlpha))
    Surface(
        modifier = modifier,
        shape = KabirDesign.shape(radius),
        color = if (tint.alpha > 0f) fill.compositeOver(tint.copy(alpha = (tint.alpha * edgeFactor).coerceIn(0f, .18f))) else fill,
        border = border,
        content = content
    )
}

/** Soft pill page dots used on home and inside folders. */
@Composable
internal fun KabirPageIndicators(
    count: Int,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    todayIndex: Int = -1,
    roundDots: Boolean = false,
) {
    if (count <= 0) return

    val density = LocalDensity.current
    
    // Dot sizing & spacing measurements
    val dotWidth = 7.dp
    val dotHeight = if (roundDots) dotWidth else 6.dp
    val selectedWidth = if (roundDots) dotWidth else 22.dp
    val todayWidth = 10.dp
    val spacing = 7.dp // 3.5.dp horizontal padding on each side of dot = 7.dp total gap between dots approx

    val dotWidthPx = with(density) { dotWidth.toPx() }
    val selectedWidthPx = with(density) { selectedWidth.toPx() }
    val todayWidthPx = with(density) { todayWidth.toPx() }
    val spacingPx = with(density) { spacing.toPx() }

    // Calculate resting offsets for each dot index (each dot in the Row has horizontal padding = spacingPx / 2)
    val offsets = remember(count, selected, dotWidthPx, selectedWidthPx, todayWidthPx, spacingPx, todayIndex) {
        val list = FloatArray(count)
        var currentOffset = spacingPx / 2f
        for (i in 0 until count) {
            list[i] = currentOffset
            val w = when {
                i == selected -> selectedWidthPx
                i == todayIndex -> todayWidthPx
                else -> dotWidthPx
            }
            currentOffset += w + spacingPx
        }
        list
    }

    val targetOffset = if (selected in offsets.indices) offsets[selected] else 0f
    val targetWidth = when {
        selected == todayIndex -> todayWidth
        else -> selectedWidth
    }

    val animatedOffset by animateFloatAsState(
        targetValue = targetOffset,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = 0.80f,
            stiffness = 460f
        ),
        label = "kabir_pill_offset"
    )

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = 0.80f,
            stiffness = 460f
        ),
        label = "kabir_pill_width"
    )

    Box(
        modifier = modifier
            .height(22.dp)
            .wrapContentWidth(unbounded = true)
    ) {
        Box(
            modifier = Modifier
                .height(22.dp)
                .fillMaxWidth()
        ) {
            // Background dots / inactive indicators
            Row(
                modifier = Modifier
                    .height(22.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(count) { i ->
                    val isSelected = i == selected
                    val isToday = i == todayIndex
                    val w = when {
                        isSelected -> selectedWidth
                        isToday -> todayWidth
                        else -> dotWidth
                    }
                    Box(
                        Modifier
                            .padding(horizontal = 3.5.dp, vertical = 4.dp)
                            .width(w)
                            .height(dotHeight)
                            .clip(KabirDesign.shape(KabirDesign.Radii.pill))
                            .background(
                                when {
                                    isSelected && isToday -> accent
                                    isSelected -> Color.Transparent // Sliding pill covers selected spot
                                    isToday -> accent.copy(alpha = .50f)
                                    else -> Color.White.copy(alpha = if (roundDots) .52f else .28f)
                                }
                            )
                            .clickable { onSelect(i) }
                    )
                }
            }

            // Sliding active white pill / indicator
            if (count > 0 && selected in 0 until count) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = with(density) { animatedOffset.toDp() })
                        .padding(vertical = 4.dp)
                        .width(animatedWidth)
                        .height(dotHeight)
                        .clip(KabirDesign.shape(KabirDesign.Radii.pill))
                        .background(
                            if (selected == todayIndex) accent else Color.White.copy(alpha = .92f)
                        )
                )
            }
        }
    }
}
