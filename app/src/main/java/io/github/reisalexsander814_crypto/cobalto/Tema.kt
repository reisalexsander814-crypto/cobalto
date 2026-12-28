package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

enum class Modo(val titulo: String) { SISTEMA("Igual ao Android"), CLARO("Claro"), ESCURO("Escuro") }

/** Cada cor tem uma versão para fundo escuro e outra para fundo claro, ambas legíveis. */
enum class Destaque(val titulo: String, val noEscuro: Color, val noClaro: Color) {
    COBALTO("Cobalto", Color(0xFF6FA5FF), Color(0xFF1C56C4)),
    JADE("Jade", Color(0xFF5FD3A8), Color(0xFF0A6B4B)),
    AMBAR("Âmbar", Color(0xFFF2B84B), Color(0xFF7D5200)),
    CORAL("Coral", Color(0xFFFF9B85), Color(0xFFA63A25)),
}

private fun escuro(c: Color) = darkColorScheme(
    primary = c,
    onPrimary = Color(0xFF0A0E14),
    secondaryContainer = c.copy(alpha = 0.26f).compositeOver(Color(0xFF141A23)),
    onSecondaryContainer = Color(0xFFEDF2FA),
    background = Color(0xFF0A0E14),
    onBackground = Color(0xFFE6EBF2),
    surface = Color(0xFF141A23),
    onSurface = Color(0xFFE6EBF2),
    surfaceVariant = Color(0xFF1C2430),
    onSurfaceVariant = Color(0xFFA3AFBF),
    surfaceContainer = Color(0xFF1C2430),
    surfaceContainerHigh = Color(0xFF1C2430),
    surfaceContainerHighest = Color(0xFF253040),
    outline = Color(0xFF5B697C),
    outlineVariant = Color(0xFF2B3645),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF410002),
)

private fun claro(c: Color) = lightColorScheme(
    primary = c,
    onPrimary = Color.White,
    secondaryContainer = c.copy(alpha = 0.18f).compositeOver(Color.White),
    onSecondaryContainer = Color(0xFF101820),
    background = Color(0xFFE4E9F0),
    onBackground = Color(0xFF121A24),
    surface = Color(0xFFFAFBFD),
    onSurface = Color(0xFF121A24),
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = Color(0xFF4A5666),
    surfaceContainer = Color(0xFFF3F5F9),
    surfaceContainerHigh = Color(0xFFF3F5F9),
    surfaceContainerHighest = Color(0xFFDFE4EC),
    outline = Color(0xFF75818F),
    outlineVariant = Color(0xFFCBD3DE),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

@Composable
fun CobaltoTheme(modo: Modo, destaque: Destaque, content: @Composable () -> Unit) {
    val noite = when (modo) {
        Modo.SISTEMA -> isSystemInDarkTheme()
        Modo.CLARO -> false
        Modo.ESCURO -> true
    }
    val cores = remember(noite, destaque) { if (noite) escuro(destaque.noEscuro) else claro(destaque.noClaro) }
    MaterialTheme(colorScheme = cores, content = content)
}
