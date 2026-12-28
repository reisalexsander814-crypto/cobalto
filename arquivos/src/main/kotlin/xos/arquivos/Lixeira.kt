package xos.arquivos

import java.io.File
import java.util.Properties
import java.util.UUID

data class Descartado(val id: String, val nome: String, val origem: File, val em: Long, val pasta: Boolean, val tamanho: Long, val local: File)

/**
 * Lixeira de uma raiz do [explorador]. Fica dentro da própria raiz, em uma pasta oculta, para que
 * descartar seja só trocar o item de lugar, sem copiar nada, mesmo com arquivos grandes.
 */
class Lixeira(private val explorador: Explorador, raiz: File, private val relogio: () -> Long = System::currentTimeMillis) {
    private val pasta = File(raiz, NOME)

    fun descartar(item: File) {
        if (item.name == NOME || item.path.startsWith(pasta.path + File.separator)) throw ErroDeArquivo("Este item já está na Lixeira")
        val id = UUID.randomUUID().toString()
        val destino = File(pasta, id)
        if (!destino.mkdirs()) throw ErroDeArquivo("Não foi possível usar a Lixeira")
        try {
            // A ficha é gravada antes: se cair no meio, o item continua no lugar original.
            File(destino, FICHA).outputStream().use { saida ->
                Properties().apply {
                    setProperty("origem", item.absolutePath)
                    setProperty("em", relogio().toString())
                }.store(saida, null)
            }
            explorador.mover(item, File(destino, CONTEUDO).apply { mkdir() })
        } catch (e: Exception) {
            if (File(destino, CONTEUDO).list().isNullOrEmpty()) destino.deleteRecursively()
            throw e
        }
    }

    fun listar(): List<Descartado> = pasta.listFiles().orEmpty().mapNotNull { d ->
        runCatching {
            val ficha = Properties().apply { File(d, FICHA).inputStream().use(::load) }
            val item = File(d, CONTEUDO).listFiles()!!.single()
            Descartado(
                d.name, item.name, File(ficha.getProperty("origem")), ficha.getProperty("em").toLong(),
                item.isDirectory, if (item.isFile) item.length() else 0, item,
            )
        }.getOrNull()
    }.sortedByDescending { it.em }

    /** Devolve ao lugar de origem. Se a pasta sumiu, recria; se o nome foi ocupado, usa outro. */
    fun restaurar(d: Descartado): File {
        val para = d.origem.parentFile ?: explorador.raiz
        para.mkdirs()
        val voltou = explorador.mover(d.local, para)
        File(pasta, d.id).deleteRecursively()
        return voltou
    }

    fun apagar(d: Descartado) = explorador.excluir(File(pasta, d.id))

    fun esvaziar() { if (pasta.exists()) explorador.excluir(pasta) }

    companion object {
        const val NOME = ".lixeira-xos"
        private const val FICHA = "ficha"
        private const val CONTEUDO = "item"
    }
}
