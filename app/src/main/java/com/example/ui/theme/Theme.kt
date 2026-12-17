package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FinPulseLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = ForestMid,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD2EBE3),
    onTertiaryContainer = ForestDeep,
    error = CoralDanger,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
    background = CanvasLight,
    onBackground = InkPrimaryLight,
    surface = SurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFE5EEE9)
)

private val FinPulseDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = ForestDeep,
    primaryContainer = Color(0xFF0E4735),
    onPrimaryContainer = MintGlow,
    secondary = GoldBright,
    onSecondary = Color(0xFF3E2200),
    secondaryContainer = Color(0xFF4A3106),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = MintGlow,
    onTertiary = ForestDeep,
    tertiaryContainer = Color(0xFF153B34),
    onTertiaryContainer = MintGlow,
    error = CoralBright,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFECACA),
    background = CanvasDark,
    onBackground = InkPrimaryDark,
    surface = SurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF1C3531)
)

val FinPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FinPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FinPulseDarkColorScheme else FinPulseLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = FinPulseShapes,
        content = content
    )
}
