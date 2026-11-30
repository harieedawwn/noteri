package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Type scale (docs/DESIGN.md). [family] is Google Sans Flex once P01 bundles res/font/google_sans_flex.ttf
 * (variable font, weights via FontVariation); until then it falls back to the system sans.
 */
@Immutable
data class NoteriType(
    val largeTitle: TextStyle,
    val display: TextStyle,
    val title: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val number: TextStyle,
    val tab: TextStyle,
)

fun noteriType(family: FontFamily = FontFamily.SansSerif) = NoteriType(
    largeTitle = TextStyle(fontFamily = family, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.025).em),
    display = TextStyle(fontFamily = family, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    title = TextStyle(fontFamily = family, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.015).em),
    headline = TextStyle(fontFamily = family, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    body = TextStyle(fontFamily = family, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    label = TextStyle(fontFamily = family, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    caption = TextStyle(fontFamily = family, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    number = TextStyle(fontFamily = family, fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.03).em, fontFeatureSettings = "tnum"),
    tab = TextStyle(fontFamily = family, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
)

val LocalNoteriType = staticCompositionLocalOf { noteriType() }
