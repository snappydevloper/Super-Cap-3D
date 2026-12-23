package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GameColorScheme = darkColorScheme(
    primary = CapRed,
    onPrimary = Color.White,
    primaryContainer = CapRedDark,
    onPrimaryContainer = Color.White,
    secondary = CoinGold,
    onSecondary = DarkInk,
    secondaryContainer = CoinGoldDark,
    onSecondaryContainer = Color.White,
    tertiary = SkyBlue,
    onTertiary = Color.White,
    background = Color(0xFF0E1624),
    onBackground = Color.White,
    surface = HudGlass,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF23304A),
    onSurfaceVariant = Color(0xFFD5E1F5)
)

private val GameShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun SuperCapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GameColorScheme,
        typography = AppTypography,
        shapes = GameShapes,
        content = content
    )
}
