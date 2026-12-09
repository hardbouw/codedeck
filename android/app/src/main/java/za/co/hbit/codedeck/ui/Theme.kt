package za.co.hbit.codedeck.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD4FF),
    onPrimary = Color(0xFF00344B),
    primaryContainer = Color(0xFF0D4A68),
    onPrimaryContainer = Color(0xFFC6E8FF),
    secondaryContainer = Color(0xFF23495E),
    onSecondaryContainer = Color(0xFFD3EAF8),
    background = Color(0xFF0F1316),
    onBackground = Color(0xFFE1E3E6),
    surface = Color(0xFF0F1316),
    onSurface = Color(0xFFE1E3E6),
    surfaceVariant = Color(0xFF3F484F),
    onSurfaceVariant = Color(0xFFBEC8D0),
    surfaceContainerLowest = Color(0xFF0A0E11),
    surfaceContainerLow = Color(0xFF161B20),
    surfaceContainer = Color(0xFF1A2026),
    surfaceContainerHigh = Color(0xFF232A31),
    surfaceContainerHighest = Color(0xFF2D353D),
    outline = Color(0xFF889299),
    outlineVariant = Color(0xFF353E46),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00658B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4E7FF),
    onPrimaryContainer = Color(0xFF001E2D),
    secondaryContainer = Color(0xFFCFE6F6),
    onSecondaryContainer = Color(0xFF0A1E2A),
    background = Color(0xFFF6FAFD),
    onBackground = Color(0xFF181C1F),
    surface = Color(0xFFF6FAFD),
    onSurface = Color(0xFF181C1F),
    surfaceVariant = Color(0xFFDCE3E9),
    onSurfaceVariant = Color(0xFF40484D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F8),
    surfaceContainer = Color(0xFFEBEEF2),
    surfaceContainerHigh = Color(0xFFE5E9EC),
    surfaceContainerHighest = Color(0xFFDFE3E7),
    outline = Color(0xFF70787E),
    outlineVariant = Color(0xFFC0C7CD),
)

@Composable
fun CodeDeckTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
