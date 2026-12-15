package com.kabirinvents.kabirlauncher

import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

internal const val KABIR_DEFAULT_FONT_INDEX=4
internal val kabirFontNames=listOf("Google Sans","Sans serif","Serif","Monospace","Geist Sans","Geist Mono","System font","Inter","Plus Jakarta Sans","Space Grotesk","Geist Pixel")
private const val KABIR_BRAND_VERSION = "KabirUI 6"
private val KabirBrandPixelFont = FontFamily(Font(R.font.geist_pixel_square))

internal fun kabirBrandStyledText(text: String): AnnotatedString {
    var cursor = 0
    val result = buildAnnotatedString {
        var match = text.indexOf(KABIR_BRAND_VERSION, startIndex = cursor, ignoreCase = true)
        while (match >= 0) {
            append(text.substring(cursor, match))
            withStyle(SpanStyle(fontFamily = KabirBrandPixelFont, fontWeight = FontWeight.Normal)) {
                append(text.substring(match, match + KABIR_BRAND_VERSION.length))
            }
            cursor = match + KABIR_BRAND_VERSION.length
            match = text.indexOf(KABIR_BRAND_VERSION, startIndex = cursor, ignoreCase = true)
        }
        append(text.substring(cursor))
    }
    return result
}

internal fun kabirFont(index:Int):FontFamily=when(index.coerceIn(0,kabirFontNames.lastIndex)){
    0->FontFamily(Font(R.font.google_sans))
    1->FontFamily.SansSerif
    2->FontFamily.Serif
    3->FontFamily.Monospace
    4->FontFamily(Font(R.font.geist_sans_variable))
    5->FontFamily(Font(R.font.geist_mono_variable))
    6->FontFamily.Default
    7->FontFamily(Font(R.font.inter_variable))
    8->FontFamily(Font(R.font.plus_jakarta_sans_variable))
    9->FontFamily(Font(R.font.space_grotesk_variable))
    else->KabirBrandPixelFont
}
internal val LocalKabirFont=staticCompositionLocalOf{FontFamily(Font(R.font.geist_sans_variable))}

internal fun Typography.withKabirFont(font:FontFamily)=copy(
    displayLarge=displayLarge.copy(fontFamily=font),displayMedium=displayMedium.copy(fontFamily=font),displaySmall=displaySmall.copy(fontFamily=font),
    headlineLarge=headlineLarge.copy(fontFamily=font),headlineMedium=headlineMedium.copy(fontFamily=font),headlineSmall=headlineSmall.copy(fontFamily=font),
    titleLarge=titleLarge.copy(fontFamily=font),titleMedium=titleMedium.copy(fontFamily=font),titleSmall=titleSmall.copy(fontFamily=font),
    bodyLarge=bodyLarge.copy(fontFamily=font),bodyMedium=bodyMedium.copy(fontFamily=font),bodySmall=bodySmall.copy(fontFamily=font),
    labelLarge=labelLarge.copy(fontFamily=font),labelMedium=labelMedium.copy(fontFamily=font),labelSmall=labelSmall.copy(fontFamily=font)
)
