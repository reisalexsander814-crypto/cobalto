package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Cores = darkColorScheme(
    primary = Color(0xFF6FA5FF),
    onPrimary = Color(0xFF06142B),
    secondaryContainer = Color(0xFF1F3354),
    onSecondaryContainer = Color(0xFFDCE8FF),
    background = Color(0xFF0A0E14),
    onBackground = Color(0xFFE6EBF2),
    surface = Color(0xFF141A23),
    onSurface = Color(0xFFE6EBF2),
    surfaceVariant = Color(0xFF1C2430),
    onSurfaceVariant = Color(0xFFA3AFBF),
    surfaceContainer = Color(0xFF1C2430),
    surfaceContainerHigh = Color(0xFF1C2430),
    outline = Color(0xFF2B3645),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF410002),
)

@Composable
fun CobaltoTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Cores, content = content)
