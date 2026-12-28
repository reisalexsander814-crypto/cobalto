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

/** Uma cor de texto e ícone, uma de preenchimento e um brilho para o foco, legíveis em cada modo. */
enum class Destaque(val titulo: String, val noEscuro: Color, val noClaro: Color, val cheio: Color, val brilho: Color) {
    COBALTO("Cobalto", Color(0xFF6FA0FF), Color(0xFF1C56C4), Color(0xFF1F5FE6), Color(0xFF36CFFF)),
    JADE("Jade", Color(0xFF5FD3A8), Color(0xFF0A6B4B), Color(0xFF0B7452), Color(0xFF7FE9C4)),
    AMBAR("Âmbar", Color(0xFFF2B84B), Color(0xFF7D5200), Color(0xFF8A5A00), Color(0xFFFFD98A)),
    CORAL("Coral", Color(0xFFFF9B85), Color(0xFFA63A25), Color(0xFFB3402A), Color(0xFFFFC2B3)),
}

private fun escuro(d: Destaque) = darkColorScheme(
    primary = d.noEscuro,
    onPrimary = Color(0xFF090D14),
    primaryContainer = d.cheio,
    onPrimaryContainer = Color.White,
    secondaryContainer = d.cheio.copy(alpha = 0.38f).compositeOver(Color(0xFF1A2333)),
    onSecondaryContainer = Color(0xFFF2F5FA),
    tertiary = d.brilho,
    background = Color(0xFF090D14),
    onBackground = Color(0xFFF2F5FA),
    surface = Color(0xFF141B27),
    onSurface = Color(0xFFF2F5FA),
    surfaceVariant = Color(0xFF1B2433),
    onSurfaceVariant = Color(0xFFA3AEBF),
    surfaceContainer = Color(0xFF1B2433),
    surfaceContainerHigh = Color(0xFF1E2838),
    surfaceContainerHighest = Color(0xFF2A3547),
    outline = Color(0xFF8994A6),
    outlineVariant = Color(0xFF303C50),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF410002),
)

private fun claro(d: Destaque) = lightColorScheme(
    primary = d.noClaro,
    onPrimary = Color.White,
    primaryContainer = d.cheio,
    onPrimaryContainer = Color.White,
    secondaryContainer = d.cheio.copy(alpha = 0.18f).compositeOver(Color.White),
    onSecondaryContainer = Color(0xFF101820),
    tertiary = d.noClaro,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF121A24),
    surface = Color(0xFFF6F8FB),
    onSurface = Color(0xFF121A24),
    surfaceVariant = Color(0xFFE9EDF3),
    onSurfaceVariant = Color(0xFF4A5666),
    surfaceContainer = Color(0xFFF3F5F9),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFDDE3EB),
    outline = Color(0xFF75818F),
    outlineVariant = Color(0xFFC9D1DC),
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
    val cores = remember(noite, destaque) { if (noite) escuro(destaque) else claro(destaque) }
    MaterialTheme(colorScheme = cores, content = content)
}
