package xos.nucleo

import java.io.File

enum class Nivel { INFO, AVISO, ERRO }

data class Evento(val instante: Long, val nivel: Nivel, val modulo: String, val mensagem: String)

/**
 * Histórico persistente em arquivo de texto, um evento por linha.
 * Registrar nunca lança exceção: um disco cheio não pode derrubar quem está registrando.
 */
class Historico(
    private val arquivo: File,
    private val limite: Int = 500,
    private val relogio: () -> Long = System::currentTimeMillis,
) {
    private val eventos = ArrayDeque<Evento>()

    init {
        runCatching {
            if (arquivo.exists()) arquivo.forEachLine { linha -> ler(linha)?.let(eventos::addLast) }
        }
        while (eventos.size > limite) eventos.removeFirst()
    }

    @Synchronized
    fun registrar(nivel: Nivel, modulo: String, mensagem: String) {
        val evento = Evento(relogio(), nivel, modulo, mensagem)
        eventos.addLast(evento)
        runCatching {
            arquivo.parentFile?.mkdirs()
            if (eventos.size > limite) {
                while (eventos.size > limite) eventos.removeFirst()
                arquivo.writeText(eventos.joinToString("") { escrever(it) })
            } else {
                arquivo.appendText(escrever(evento))
            }
        }
    }

    /** Do mais novo para o mais antigo. */
    @Synchronized
    fun listar(): List<Evento> = eventos.asReversed().toList()

    @Synchronized
    fun limpar() {
        eventos.clear()
        runCatching { arquivo.delete() }
    }

    private fun escrever(e: Evento) =
        "${e.instante}\t${e.nivel}\t${proteger(e.modulo)}\t${proteger(e.mensagem)}\n"

    private fun ler(linha: String): Evento? {
        val p = linha.split('\t')
        if (p.size != 4) return null
        val nivel = Nivel.entries.find { it.name == p[1] } ?: return null
        return Evento(p[0].toLongOrNull() ?: return null, nivel, restaurar(p[2]), restaurar(p[3]))
    }

    private fun proteger(t: String) =
        t.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

    private fun restaurar(t: String): String {
        val saida = StringBuilder()
        var i = 0
        while (i < t.length) {
            val c = t[i++]
            if (c != '\\' || i == t.length) saida.append(c)
            else when (val d = t[i++]) {
                't' -> saida.append('\t')
                'n' -> saida.append('\n')
                else -> saida.append(d)
            }
        }
        return saida.toString()
    }
}
