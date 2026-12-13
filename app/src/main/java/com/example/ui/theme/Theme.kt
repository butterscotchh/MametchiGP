package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// Exact palette ported from OpenGP's runtime/app/menu_theme.h
object OpenGpPalette {
    val Asphalt = Color(0xFF1D2331)
    val AsphaltDeep = Color(0xFF151A25)
    val Panel = Color(0xFF272F41)
    val PanelHover = Color(0xFF313A4F)
    val Line = Color(0xFF3A4459)
    val Marquee = Color(0xFFFFC629)
    val MarqueeHover = Color(0xFFFFD24F)
    val MarqueeDark = Color(0xFFE0A800)
    val InkOnMarquee = Color(0xFF1B1405)
    val Blue = Color(0xFF3B9BEF)
    val Red = Color(0xFFE5243B)
    val Green = Color(0xFF3FBF74)
    val Chalk = Color(0xFFF2F4F8)
    val Dim = Color(0xFF98A3B6)
    val Faint = Color(0xFF6B768A)
    val Handle = Color(0xFFDDE3EC)
}

val MPlusRoundedFontFamily = FontFamily(
    Font(R.font.mplus_rounded_regular, FontWeight.Normal),
    Font(R.font.mplus_rounded_regular, FontWeight.Medium),
    Font(R.font.mplus_rounded_extrabold, FontWeight.Bold),
    Font(R.font.mplus_rounded_extrabold, FontWeight.ExtraBold)
)

private val OpenGpDarkColorScheme = darkColorScheme(
    primary = OpenGpPalette.Marquee,
    onPrimary = OpenGpPalette.InkOnMarquee,
    primaryContainer = OpenGpPalette.MarqueeDark,
    onPrimaryContainer = OpenGpPalette.InkOnMarquee,
    secondary = OpenGpPalette.Blue,
    onSecondary = OpenGpPalette.AsphaltDeep,
    secondaryContainer = OpenGpPalette.PanelHover,
    onSecondaryContainer = OpenGpPalette.Chalk,
    tertiary = OpenGpPalette.Green,
    onTertiary = OpenGpPalette.AsphaltDeep,
    background = OpenGpPalette.AsphaltDeep,
    onBackground = OpenGpPalette.Chalk,
    surface = OpenGpPalette.Asphalt,
    onSurface = OpenGpPalette.Chalk,
    surfaceVariant = OpenGpPalette.Panel,
    onSurfaceVariant = OpenGpPalette.Dim,
    outline = OpenGpPalette.Line,
    outlineVariant = OpenGpPalette.Faint,
    error = OpenGpPalette.Red,
    onError = OpenGpPalette.Chalk
)

val OpenGpTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val OpenGpShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun OpenGpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OpenGpDarkColorScheme,
        typography = OpenGpTypography,
        shapes = OpenGpShapes,
        content = content
    )
}
