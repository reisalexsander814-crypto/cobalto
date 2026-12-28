package xos.nucleo

import java.util.Locale

private val local: Locale = Locale.forLanguageTag("pt-BR")

/** Base 1024, com os nomes que o Android usa nas próprias telas. */
fun formatarBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var valor = bytes.toDouble()
    var unidade = -1
    while (valor >= 1024 && unidade < 3) {
        valor /= 1024
        unidade++
    }
    return String.format(local, "%.1f %s", valor, listOf("KB", "MB", "GB", "TB")[unidade])
}

fun formatarDecimal(valor: Double, casas: Int = 1): String =
    String.format(local, "%.${casas}f", valor)

fun formatarDuracao(segundos: Long): String {
    val h = segundos / 3600
    val m = segundos % 3600 / 60
    return when {
        h > 0 -> "$h h $m min"
        m > 0 -> "$m min"
        else -> "$segundos s"
    }
}

/** Bytes por segundo entre duas amostras de um contador que só cresce; nulo se o contador zerou. */
fun taxaPorSegundo(antes: Long, agora: Long, intervaloMs: Long): Long? =
    if (intervaloMs <= 0 || agora < antes) null else (agora - antes) * 1000 / intervaloMs
