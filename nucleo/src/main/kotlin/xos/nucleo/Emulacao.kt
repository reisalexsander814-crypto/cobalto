package xos.nucleo

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile

/** O que dá para instalar neste aparelho. [impedimento] nulo quer dizer que dá para preparar. */
data class PlanoDeEmulacao(val impedimento: String?, val nota: Nota, val motivos: List<String>, val conselho: String)

/** [arm64] é o processador para o qual o motor foi compilado. [falta] são os bytes que o preparo ainda vai usar. */
fun planejarEmulacao(f: FichaDoAparelho, arm64: Boolean, falta: Long): PlanoDeEmulacao {
    val a = avaliar(f).first { it.uso == UsoDoAparelho.WINDOWS }
    val impedimento = when {
        !arm64 || !f.bits64 -> "O emulador precisa de um processador ARM de 64 bits, e este celular não informa um."
        f.vulkan == null -> "O emulador precisa de Vulkan para mostrar os gráficos, e este celular não informa ter."
        f.espacoLivre < falta -> "Falta espaço: o preparo precisa de ${formatarBytes(falta)}, e há ${formatarBytes(f.espacoLivre)} livres."
        else -> null
    }
    return PlanoDeEmulacao(impedimento, a.nota, a.motivos, a.conselho)
}

/**
 * Monta um arquivo novo com pedaços de um antigo mais o que veio no remendo. O formato está em emulador/remendo.py.
 * Quem chama confere o resultado: aqui só se garante que nada passa de [limite] nem sai dos dois arquivos.
 */
fun aplicarRemendo(antigo: RandomAccessFile, remendo: InputStream, saida: OutputStream, limite: Long, aoAndar: (Long) -> Unit = {}) {
    fun linha(): String {
        val s = StringBuilder()
        while (true) {
            val b = remendo.read()
            if (b < 0) throw EOFException("remendo cortado")
            if (b == '\n'.code) return s.toString()
            if (s.length > 64) throw IOException("remendo inválido")
            s.append(b.toChar())
        }
    }
    fun numero(t: String?) = t?.toLongOrNull()?.takeIf { it >= 0 } ?: throw IOException("remendo inválido")
    val quantos = numero(linha())
    if (quantos > 100_000) throw IOException("remendo inválido")
    val trechos = List(quantos.toInt()) { linha().split(' ') }
    val bloco = ByteArray(128 * 1024)
    var total = 0L
    for (t in trechos) {
        val copia = t[0] == "C"
        if (!copia && t[0] != "L") throw IOException("remendo inválido")
        var resta = numero(t.getOrNull(if (copia) 2 else 1))
        if (copia) antigo.seek(numero(t.getOrNull(1)))
        while (resta > 0) {
            val pedir = minOf(resta, bloco.size.toLong()).toInt()
            val n = if (copia) antigo.read(bloco, 0, pedir) else remendo.read(bloco, 0, pedir)
            if (n < 0) throw EOFException("remendo cortado")
            total += n
            if (total > limite) throw IOException("remendo maior que o esperado")
            saida.write(bloco, 0, n)
            resta -= n
            aoAndar(total)
        }
    }
}
