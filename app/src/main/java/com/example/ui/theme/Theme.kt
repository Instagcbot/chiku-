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

private val DarkColorScheme = darkColorScheme(
    primary = LuminousGold,
    onPrimary = MidnightInk,
    primaryContainer = Color(0xFF422006),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = ElectricCobalt,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = SoftCobalt,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = EmeraldContainer,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF334155),
    error = Color(0xFFF87171),
    onError = MidnightInk,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = CrimsonContainer
)

private val LightColorScheme = lightColorScheme(
    primary = MidnightInk,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = ElectricCobalt,
    onSecondary = Color.White,
    secondaryContainer = SoftCobalt,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFF065F46),
    background = AlabasterBg,
    onBackground = MidnightInk,
    surface = CrispSurface,
    onSurface = MidnightInk,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = MutedInk,
    outline = SlateBorder,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF991B1B)
)

val RankPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RankPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RankPulseShapes,
        content = content
    )
}
