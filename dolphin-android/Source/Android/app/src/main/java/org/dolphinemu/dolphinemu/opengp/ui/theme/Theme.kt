package org.dolphinemu.dolphinemu.opengp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.dolphinemu.dolphinemu.R

// MametchiGP Cream (Main) & Deep Navy / Biru Tua (Secondary/Accent) palette
object OpenGpPalette {
    // Primary Cream Surfaces
    val Cream = Color(0xFFFAF4E6)
    val CreamCard = Color(0xFFFFFBF2)
    val CreamSoft = Color(0xFFF0E6D2)
    val CreamHover = Color(0xFFE7DBC2)
    val Line = Color(0xFFD8CCB4)

    // Secondary Brand: Biru Tua (Deep Navy)
    val Navy = Color(0xFF162B4D)
    val NavyHover = Color(0xFF213D6B)
    val NavyTint = Color(0xFFE4EAF4)
    val InkOnNavy = Color(0xFFFFFBF2)

    // Semantic & Gameplay Accents
    val Blue = Color(0xFF265A9E)
    val Red = Color(0xFFC8373B)
    val Green = Color(0xFF1F7A4C)
    val Gold = Color(0xFFC98A12)

    // Typography on Cream
    val Ink = Color(0xFF142238)
    val Dim = Color(0xFF536278)
    val Faint = Color(0xFF7D899B)
    val Handle = Color(0xFFFFFBF2)

    // Translucent HUD / In-Game Emulation Overlay tokens
    val HudDark = Color(0xFF121C2D)
    val HudPanel = Color(0xFF1C2940)
    val HudLine = Color(0xFF334766)
    val HudInk = Color(0xFFF9F4E8)
    val HudDim = Color(0xFFB5C2D6)
    val HudMarquee = Color(0xFFFFC83D)
}

val MPlusRoundedFontFamily = FontFamily(
    Font(R.font.mplus_rounded_regular, FontWeight.Normal),
    Font(R.font.mplus_rounded_regular, FontWeight.Medium),
    Font(R.font.mplus_rounded_extrabold, FontWeight.Bold),
    Font(R.font.mplus_rounded_extrabold, FontWeight.ExtraBold)
)

private val MametchiLightColorScheme = lightColorScheme(
    primary = OpenGpPalette.Navy,
    onPrimary = OpenGpPalette.InkOnNavy,
    primaryContainer = OpenGpPalette.NavyTint,
    onPrimaryContainer = OpenGpPalette.Navy,
    secondary = OpenGpPalette.Blue,
    onSecondary = OpenGpPalette.InkOnNavy,
    secondaryContainer = OpenGpPalette.CreamSoft,
    onSecondaryContainer = OpenGpPalette.Ink,
    tertiary = OpenGpPalette.Green,
    onTertiary = OpenGpPalette.InkOnNavy,
    background = OpenGpPalette.Cream,
    onBackground = OpenGpPalette.Ink,
    surface = OpenGpPalette.CreamCard,
    onSurface = OpenGpPalette.Ink,
    surfaceVariant = OpenGpPalette.CreamSoft,
    onSurfaceVariant = OpenGpPalette.Dim,
    outline = OpenGpPalette.Line,
    outlineVariant = OpenGpPalette.Faint,
    error = OpenGpPalette.Red,
    onError = OpenGpPalette.InkOnNavy
)

val OpenGpTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = MPlusRoundedFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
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
        colorScheme = MametchiLightColorScheme,
        typography = OpenGpTypography,
        shapes = OpenGpShapes,
        content = content
    )
}
