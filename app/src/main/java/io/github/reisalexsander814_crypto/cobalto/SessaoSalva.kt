package io.github.reisalexsander814_crypto.cobalto

import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Cópia do desktop em disco. Existe enquanto o X-OS está aberto e é apagada ao sair; se estiver lá
 * na abertura, o encerramento anterior foi inesperado.
 */
class SessaoSalva(private val pasta: File) {
    class Anterior(val janelas: String, val textos: Map<Int, String>, val falhouAoRecuperar: Boolean)

    private val arquivo = File(pasta, "janelas")
    private val tentativa = File(pasta, "tentando")
    private var ultimo: Pair<String, Map<Int, String>>? = null
    private var encerrada = false
    private val numeros = AtomicLong()
    private var gravado = 0L

    /** Ordem em que o retrato foi tirado: uma gravação atrasada nunca passa por cima de uma mais nova. */
    fun novoNumero(): Long = numeros.incrementAndGet()

    fun ler(): Anterior? = runCatching {
        if (!arquivo.exists()) return null
        val textos = pasta.listFiles().orEmpty().mapNotNull { f ->
            f.name.removePrefix("texto-").toIntOrNull()?.let { it to f.readText() }
        }.toMap()
        Anterior(arquivo.readText(), textos, tentativa.exists()).also { tentativa.createNewFile() }
    }.getOrNull()

    /** A recuperação deu certo, ou foi abandonada. */
    fun confirmar() { tentativa.delete() }

    @Synchronized
    fun guardar(numero: Long, janelas: String, textos: Map<Int, String>) {
        if (numero <= gravado) return
        gravado = numero
        val novo = janelas to textos
        if (encerrada || novo == ultimo) return
        runCatching {
            pasta.mkdirs()
            pasta.listFiles().orEmpty().forEach { f ->
                f.name.removePrefix("texto-").toIntOrNull()?.let { if (it !in textos) f.delete() }
            }
            textos.forEach { (id, texto) -> if (ultimo?.second?.get(id) != texto) trocar(File(pasta, "texto-$id"), texto) }
            if (janelas.isEmpty()) arquivo.delete() else trocar(arquivo, janelas)
            ultimo = novo
        }
    }

    @Synchronized
    fun encerrar() {
        encerrada = true
        pasta.deleteRecursively()
    }

    private fun trocar(destino: File, texto: String) {
        val novo = File(pasta, "novo")
        novo.writeText(texto)
        novo.renameTo(destino)
    }
}
