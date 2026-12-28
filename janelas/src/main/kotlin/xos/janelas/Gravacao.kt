package xos.janelas

import java.net.URLDecoder
import java.net.URLEncoder

/** Texto com uma janela por linha, para reabrir o desktop depois de um encerramento inesperado. */
fun EstadoDasJanelas.gravar(): String = janelas.joinToString("\n") { j ->
    val p = j.posicao
    listOf(j.id, j.programa, j.titulo, p.x, p.y, p.largura, p.altura, j.minimizada, j.maximizada, j.argumento.orEmpty())
        .joinToString("\t") { URLEncoder.encode(it.toString(), "UTF-8") }
}

/** Ignora linhas que não entender: um arquivo estragado nunca pode impedir o X-OS de abrir. */
fun lerJanelas(texto: String): EstadoDasJanelas {
    val lidas = texto.lines().mapNotNull { linha ->
        runCatching {
            val c = linha.split('\t').map { URLDecoder.decode(it, "UTF-8") }
            val medidas = c.subList(3, 7).map { it.toFloat().also { v -> require(v.isFinite()) } }
            Janela(
                id = c[0].toInt(), programa = c[1], titulo = c[2],
                posicao = Retangulo(medidas[0], medidas[1], medidas[2], medidas[3]),
                minimizada = c[7].toBooleanStrict(), maximizada = c[8].toBooleanStrict(),
                argumento = c[9].ifEmpty { null },
            )
        }.getOrNull()
    }.distinctBy { it.id }
    return EstadoDasJanelas(lidas, (lidas.maxOfOrNull { it.id } ?: 0) + 1)
}
