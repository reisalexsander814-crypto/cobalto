package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Typography
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

enum class Modo(val titulo: String) { SISTEMA("Igual ao Android"), CLARO("Claro"), ESCURO("Escuro") }

/** [noEscuro] e [noClaro] são para texto e ícone, [cheio] para preencher, [sobre] para o que vai em cima dele, e [brilho] é a segunda cor. */
enum class Destaque(val titulo: String, val noEscuro: Color, val noClaro: Color, val cheio: Color, val brilho: Color, val sobre: Color = Color.White) {
    CORELINE("Coreline", Color(0xFF16C8E8), Color(0xFF08697C), Color(0xFF16C8E8), Color(0xFFA897FF), Color(0xFF05181E)),
    COBALTO("Cobalto", Color(0xFF6FA0FF), Color(0xFF1C56C4), Color(0xFF1F5FE6), Color(0xFF36CFFF)),
    JADE("Jade", Color(0xFF5FD3A8), Color(0xFF0A6B4B), Color(0xFF0B7452), Color(0xFF7FE9C4)),
    AMBAR("Âmbar", Color(0xFFF2B84B), Color(0xFF7D5200), Color(0xFF8A5A00), Color(0xFFFFD98A)),
    CORAL("Coral", Color(0xFFFF9B85), Color(0xFFA63A25), Color(0xFFB3402A), Color(0xFFFFC2B3)),
}

/** Superfícies CORELINE: Obsidian no fundo, Graphite nas janelas, Steel no que está em destaque e Titanium nos textos de apoio. */
private fun escuro(d: Destaque) = darkColorScheme(
    primary = d.noEscuro,
    onPrimary = Color(0xFF090D14),
    primaryContainer = d.cheio,
    onPrimaryContainer = d.sobre,
    secondaryContainer = d.cheio.copy(alpha = 0.24f).compositeOver(Color(0xFF171F2B)),
    onSecondaryContainer = Color(0xFFF2F6FA),
    tertiary = d.brilho,
    background = Color(0xFF090D14),
    onBackground = Color(0xFFF2F6FA),
    surface = Color(0xFF111822),
    onSurface = Color(0xFFF2F6FA),
    surfaceVariant = Color(0xFF171F2B),
    onSurfaceVariant = Color(0xFFA9B7C6),
    surfaceContainer = Color(0xFF171F2B),
    surfaceContainerHigh = Color(0xFF1C2634),
    surfaceContainerHighest = Color(0xFF263342),
    outline = Color(0xFF7F92A6),
    outlineVariant = Color(0xFF2F3E50),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF410002),
)

/** Cores de estado: iguais em qualquer destaque, para verde ser sempre "deu certo" e âmbar sempre "atenção". */
val ColorScheme.sucesso: Color get() = if (background.luminance() < 0.5f) Color(0xFF4ADE9A) else Color(0xFF0A6B4B)
val ColorScheme.atencao: Color get() = if (background.luminance() < 0.5f) Color(0xFFF5B84B) else Color(0xFF7D5200)

/** A assinatura do X-OS: da primeira para a segunda cor, em linhas finas. */
fun ColorScheme.linhaDeDestaque(): Brush = Brush.horizontalGradient(listOf(primary, tertiary))

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private val LETRAS = Typography().run {
    fun TextStyle.inter(peso: FontWeight? = null) = copy(fontFamily = Inter, fontWeight = peso ?: fontWeight, letterSpacing = 0.sp)
    copy(
        displayLarge = displayLarge.inter(), displayMedium = displayMedium.inter(), displaySmall = displaySmall.inter(),
        headlineLarge = headlineLarge.inter(FontWeight.SemiBold), headlineMedium = headlineMedium.inter(FontWeight.SemiBold), headlineSmall = headlineSmall.inter(FontWeight.SemiBold),
        titleLarge = titleLarge.inter(FontWeight.SemiBold), titleMedium = titleMedium.inter(FontWeight.SemiBold), titleSmall = titleSmall.inter(FontWeight.SemiBold),
        bodyLarge = bodyLarge.inter(), bodyMedium = bodyMedium.inter(), bodySmall = bodySmall.inter(),
        labelLarge = labelLarge.inter(), labelMedium = labelMedium.inter(), labelSmall = labelSmall.inter(),
    )
}

private fun claro(d: Destaque) = lightColorScheme(
    primary = d.noClaro,
    onPrimary = Color.White,
    primaryContainer = d.cheio,
    onPrimaryContainer = d.sobre,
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
    MaterialTheme(colorScheme = cores, typography = LETRAS) {
        // Textos sem estilo próprio, como o relógio, também usam a letra do X-OS.
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = Inter), content)
    }
}
