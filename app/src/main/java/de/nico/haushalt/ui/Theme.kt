package de.nico.haushalt.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Mint = Color(0xFF3DDC97)
val Sky = Color(0xFF4FA8FF)
val Coral = Color(0xFFFF6B6B)
val Amber = Color(0xFFFFC75F)
val Bg = Color(0xFF0D1013)

private val Colors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF00281A),
    primaryContainer = Color(0xFF0F3B2B),
    onPrimaryContainer = Color(0xFFB9F5D8),
    secondary = Sky,
    onSecondary = Color(0xFF001D36),
    background = Bg,
    onBackground = Color(0xFFE9ECEF),
    surface = Bg,
    onSurface = Color(0xFFE9ECEF),
    surfaceVariant = Color(0xFF1E2329),
    onSurfaceVariant = Color(0xFF9AA3AD),
    surfaceContainerLowest = Bg,
    surfaceContainerLow = Color(0xFF12161A),
    surfaceContainer = Color(0xFF161B20),
    surfaceContainerHigh = Color(0xFF1E2329),
    surfaceContainerHighest = Color(0xFF272D34),
    outline = Color(0xFF353C44),
    outlineVariant = Color(0xFF272D34),
    error = Coral,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HaushaltTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Typography(), shapes = AppShapes, content = content)
}
