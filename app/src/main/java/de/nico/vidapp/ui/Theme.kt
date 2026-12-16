package de.nico.vidapp.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Accent = Color(0xFF8B7CFF)
val Accent2 = Color(0xFFFF6B9A)
val Bg = Color(0xFF0E0F13)

private val VidColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E2A55),
    onPrimaryContainer = Color(0xFFE3DEFF),
    secondary = Accent2,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF4A2433),
    onSecondaryContainer = Color(0xFFFFD9E2),
    background = Bg,
    onBackground = Color(0xFFECECF1),
    surface = Bg,
    onSurface = Color(0xFFECECF1),
    surfaceVariant = Color(0xFF20232C),
    onSurfaceVariant = Color(0xFFA9ABB8),
    surfaceContainerLowest = Bg,
    surfaceContainerLow = Color(0xFF13151A),
    surfaceContainer = Color(0xFF171920),
    surfaceContainerHigh = Color(0xFF20232C),
    surfaceContainerHighest = Color(0xFF2A2D37),
    outline = Color(0xFF3A3D48),
    outlineVariant = Color(0xFF2A2D37),
    error = Color(0xFFFF5C6C),
)

private val VidShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VidColors, typography = Typography(), shapes = VidShapes, content = content)
}
