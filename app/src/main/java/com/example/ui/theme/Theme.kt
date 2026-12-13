package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LudoColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = TabletopMidnight,
    primaryContainer = GoldDark,
    onPrimaryContainer = GoldBright,
    secondary = LudoGreen,
    onSecondary = Color.White,
    secondaryContainer = LudoGreenDark,
    onSecondaryContainer = LudoGreenLight,
    tertiary = LudoBlue,
    onTertiary = Color.White,
    background = TabletopMidnight,
    onBackground = TextPrimary,
    surface = TabletopNavy,
    onSurface = TextPrimary,
    surfaceVariant = TabletopCard,
    onSurfaceVariant = TextSecondary,
    outline = TabletopStroke,
    error = LudoRed,
    onError = Color.White
)

private val LudoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LudoRoyaleTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LudoColorScheme,
        typography = LudoTypography,
        shapes = LudoShapes,
        content = content
    )
}
