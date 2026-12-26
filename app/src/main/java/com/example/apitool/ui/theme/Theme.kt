package com.example.apitool.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Fluent 2 dark — neutral surfaces + brand blue, mapped onto Material 3 roles.
private val AppColorScheme = darkColorScheme(
    primary = Color(0xFF479EF5),
    onPrimary = Color(0xFF06131E),
    primaryContainer = Color(0xFF0C3B5E),
    onPrimaryContainer = Color(0xFFE5F3FF),
    secondary = Color(0xFF8AB4D8),
    onSecondary = Color(0xFF0A1B29),
    secondaryContainer = Color(0xFF233746),
    onSecondaryContainer = Color(0xFFD3E7F8),
    tertiary = Color(0xFF7BD3C8),
    onTertiary = Color(0xFF04201C),
    tertiaryContainer = Color(0xFF0C3A35),
    onTertiaryContainer = Color(0xFFD6FFF9),
    background = Color(0xFF1F1F1F),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1F1F1F),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2B2B2B),
    onSurfaceVariant = Color(0xFFC7C7C7),
    surfaceTint = Color(0xFF479EF5),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF1F1F1F),
    outline = Color(0xFF707070),
    outlineVariant = Color(0xFF3D3D3D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3D3D3D),
    surfaceDim = Color(0xFF141414),
    surfaceContainerLowest = Color(0xFF141414),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF242424),
    surfaceContainerHigh = Color(0xFF292929),
    surfaceContainerHighest = Color(0xFF333333),
    error = Color(0xFFF1707B),
    onError = Color(0xFF3B0508),
    errorContainer = Color(0xFF5E1018),
    onErrorContainer = Color(0xFFFFDAD6)
)

// Fluent 2 radii: 4dp controls, 8dp surfaces.
private val FluentShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

// Calm Segoe-like hierarchy (default sans on Android) with tighter tracking.
private val FluentTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp)
)

@Composable
fun ApiToolTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        shapes = FluentShapes,
        typography = FluentTypography,
        content = content
    )
}
