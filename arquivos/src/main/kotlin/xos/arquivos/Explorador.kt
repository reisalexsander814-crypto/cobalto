package xos.arquivos

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.file.FileSystemException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.text.Normalizer

data class Item(
    val arquivo: File,
    val nome: String,
    val pasta: Boolean,
    val atalho: Boolean,
    val tamanho: Long,
    val modificadoEm: Long,
)

/** Mensagem pronta para mostrar à pessoa. */
class ErroDeArquivo(mensagem: String) : IOException(mensagem)

/**
 * Gerenciador de arquivos preso à pasta do X-OS e, se houver, a [outrasRaizes]. Nenhuma operação
 * sai delas, nem por "..", nem por atalho simbólico, e excluir uma pasta nunca segue atalhos.
 */
class Explorador(raiz: File, outrasRaizes: List<File> = emptyList()) {
    val raiz: File = raiz.apply { mkdirs() }.canonicalFile
    private val raizes = listOf(this.raiz) + outrasRaizes.map { it.canonicalFile }

    /** A raiz a que o item pertence. */
    fun raizDe(f: File): File = f.canonicalFile.let { real -> raizes.find { dentro(real, it) } } ?: raiz

    fun listar(pasta: File): List<Item> {
        val dir = conferir(pasta)
        val filhos = dir.listFiles() ?: throw ErroDeArquivo("Não foi possível abrir ${pasta.name}")
        return filhos.map { f ->
            val atalho = Files.isSymbolicLink(f.toPath())
            Item(f, f.name, f.isDirectory, atalho, if (f.isFile) f.length() else 0, f.lastModified())
        }.sortedWith(compareByDescending<Item> { it.pasta }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nome })
    }

    fun criarPasta(em: File, nome: String): File =
        novo(em, nome).also { if (!it.mkdir()) throw ErroDeArquivo("Não foi possível criar a pasta") }

    fun criarArquivo(em: File, nome: String): File =
        novo(em, nome).also { if (!it.createNewFile()) throw ErroDeArquivo("Não foi possível criar o arquivo") }

    fun renomear(item: File, nome: String): File {
        conferirItem(item)
        val destino = novo(item.absoluteFile.parentFile, nome)
        Files.move(item.toPath(), destino.toPath())
        return destino
    }

    fun mover(item: File, para: File): File = transferir(item, para) { de, ate ->
        try {
            Files.move(de, ate)
        } catch (e: FileSystemException) {
            // Entre a pasta do X-OS e a memória do celular não dá para só trocar o nome.
            // O original só é apagado depois que a cópia inteira terminou.
            copiarArvore(de, ate)
            excluir(de.toFile())
        }
    }

    fun copiar(item: File, para: File): File = transferir(item, para, ::copiarArvore)

    /**
     * Procura pelo nome, sem diferenciar maiúsculas nem acentos. Para ao achar [limite] itens ou
     * quando [continuar] disser que não.
     */
    fun pesquisar(pasta: File, termo: String, limite: Int = 200, continuar: () -> Boolean = { true }): List<Item> {
        val inicio = conferir(pasta).toPath()
        val procurado = simplificar(termo.trim())
        if (procurado.isEmpty()) return emptyList()
        val achados = mutableListOf<Item>()
        fun olhar(p: Path, a: BasicFileAttributes): FileVisitResult {
            if (!continuar() || achados.size >= limite) return FileVisitResult.TERMINATE
            val nome = p.fileName.toString()
            if (p != inicio && procurado in simplificar(nome)) {
                achados += Item(p.toFile(), nome, a.isDirectory, a.isSymbolicLink, if (a.isRegularFile) a.size() else 0, a.lastModifiedTime().toMillis())
            }
            return FileVisitResult.CONTINUE
        }
        Files.walkFileTree(inicio, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(p: Path, a: BasicFileAttributes) = olhar(p, a)
            override fun visitFile(p: Path, a: BasicFileAttributes) = olhar(p, a)
            // O Android bloqueia algumas pastas; a busca segue sem elas.
            override fun visitFileFailed(p: Path, e: IOException) = FileVisitResult.CONTINUE
            override fun postVisitDirectory(p: Path, e: IOException?) = FileVisitResult.CONTINUE
        })
        return achados
    }

    fun excluir(item: File) {
        conferirItem(item)
        Files.walkFileTree(item.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(p: Path, a: BasicFileAttributes): FileVisitResult {
                Files.delete(p)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(p: Path, e: IOException?): FileVisitResult {
                if (e != null) throw e
                Files.delete(p)
                return FileVisitResult.CONTINUE
            }
        })
    }

    fun lerTexto(arquivo: File, limite: Long = LIMITE_DO_EDITOR): String {
        val f = conferir(arquivo)
        if (!f.isFile) throw ErroDeArquivo("${arquivo.name} não é um arquivo")
        if (f.length() > limite) throw ErroDeArquivo("Arquivo grande demais para o editor (máximo de ${limite / 1024} KB)")
        val bytes = f.readBytes()
        if (bytes.contains(0)) throw ErroDeArquivo("Este arquivo não é de texto")
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            // Abrir com caracteres trocados e salvar destruiria o original.
            throw ErroDeArquivo("Este arquivo não está em UTF-8")
        }
    }

    /** Grava em um arquivo temporário e troca no final: uma queda no meio não corrompe o original. */
    fun salvarTexto(arquivo: File, texto: String) {
        val destino = conferir(arquivo)
        val temporario = File.createTempFile(".salvando", null, destino.parentFile)
        try {
            temporario.writeText(texto)
            if (destino.exists()) temporario.setExecutable(destino.canExecute())
            Files.move(temporario.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temporario.delete()
        }
    }

    /** Um nome livre na pasta: "nota.txt", depois "nota (2).txt" e assim por diante. */
    fun nomeLivre(em: File, nome: String): String {
        if (!File(em, nome).existeMesmo()) return nome
        val base = nome.substringBeforeLast('.', nome).ifEmpty { nome }
        val fim = nome.removePrefix(base)
        return generateSequence(2) { it + 1 }.map { "$base ($it)$fim" }.first { !File(em, it).existeMesmo() }
    }

    private fun transferir(item: File, para: File, acao: (Path, Path) -> Unit): File {
        conferirItem(item)
        val pasta = conferir(para)
        val origem = item.absoluteFile
        val real = File(origem.parentFile.canonicalFile, origem.name)
        if (!Files.isSymbolicLink(origem.toPath()) && dentro(pasta, real)) {
            throw ErroDeArquivo("Não dá para colocar uma pasta dentro dela mesma")
        }
        val destino = novo(pasta, nomeLivre(pasta, item.name))
        acao(item.toPath(), destino.toPath())
        return destino
    }

    /** Se falhar no meio, por falta de espaço por exemplo, desfaz o que já tinha copiado. */
    private fun copiarArvore(de: Path, ate: Path) = try {
        copiarTudo(de, ate)
    } catch (e: IOException) {
        runCatching { excluir(ate.toFile()) }
        throw e
    }

    private fun copiarTudo(de: Path, ate: Path) {
        Files.walkFileTree(de, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(p: Path, a: BasicFileAttributes): FileVisitResult {
                Files.createDirectories(ate.resolve(de.relativize(p)))
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(p: Path, a: BasicFileAttributes): FileVisitResult {
                val alvo = if (p == de) ate else ate.resolve(de.relativize(p))
                Files.copy(p, alvo, LinkOption.NOFOLLOW_LINKS)
                return FileVisitResult.CONTINUE
            }
        })
    }

    private fun novo(em: File, nome: String): File {
        val limpo = nome.trim()
        if (limpo.isEmpty()) throw ErroDeArquivo("Digite um nome")
        if (limpo == "." || limpo == ".." || limpo.any { it == '/' || it == '\u0000' }) {
            throw ErroDeArquivo("Nome inválido")
        }
        val f = File(conferir(em), limpo)
        if (f.existeMesmo()) throw ErroDeArquivo("Já existe um item chamado $limpo")
        return f
    }

    /** O destino real, já resolvidos os atalhos, precisa estar dentro da raiz. */
    private fun conferir(f: File): File {
        val real = f.canonicalFile
        if (raizes.none { dentro(real, it) }) throw ErroDeArquivo("Fora das pastas que o X-OS pode usar")
        return real
    }

    /** Para mexer no próprio item, e não no alvo dele, basta que a pasta que o contém seja válida. */
    private fun conferirItem(f: File) {
        val abs = f.absoluteFile
        if (abs.name == ".." || abs.name == ".") throw ErroDeArquivo("Nome inválido")
        conferir(abs.parentFile ?: throw ErroDeArquivo("Fora da pasta do X-OS"))
        if (!f.existeMesmo()) throw ErroDeArquivo("${f.name} não existe mais")
    }

    private fun dentro(f: File, pasta: File) = f == pasta || f.path.startsWith(pasta.path + File.separator)

    private fun simplificar(t: String) =
        Normalizer.normalize(t, Normalizer.Form.NFD).replace(ACENTOS, "").lowercase()

    private fun File.existeMesmo() = Files.exists(toPath(), LinkOption.NOFOLLOW_LINKS)

    companion object {
        const val LIMITE_DO_EDITOR = 200L * 1024
        private val ACENTOS = Regex("\\p{M}+")
    }
}
