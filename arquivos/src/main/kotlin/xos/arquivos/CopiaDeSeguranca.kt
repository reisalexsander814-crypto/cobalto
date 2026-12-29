package xos.arquivos

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** [ignorados] são os itens que não entraram: atalhos simbólicos e arquivos que não puderam ser lidos. */
data class ResumoDaCopia(val criadaEm: Long, val versao: String, val arquivos: Int, val bytes: Long, val ignorados: List<String>)

/** [aoLado] são arquivos que já existiam com outro conteúdo: a versão do backup entrou com outro nome. */
data class Devolucao(val restaurados: Int, val iguais: Int, val aoLado: List<String>)

class CopiaExtraida(val resumo: ResumoDaCopia, val casa: File, val dados: File)

/**
 * Backup do X-OS em um ZIP comum, que qualquer computador abre. O manifesto vai no fim, com o tamanho
 * e o SHA-256 de cada arquivo: sem ele, ou com qualquer diferença, o backup é recusado inteiro.
 */
object CopiaDeSeguranca {
    const val PASTA_DE_ARQUIVOS = "arquivos"
    const val PASTA_DE_DADOS = "dados"
    private const val MANIFESTO = "manifesto.txt"
    private const val ASSINATURA = "X-OS-BACKUP 1"
    private const val LIMITE_DO_MANIFESTO = 64 * 1024 * 1024

    private class Ficha(val sha: String, val tamanho: Long, val executavel: Boolean)

    /** Copia a pasta [casa], menos a Lixeira, e os [dados] do aplicativo. Fecha [saida]. */
    fun criar(saida: OutputStream, casa: File, dados: Map<String, () -> InputStream>, versao: String, agora: Long): ResumoDaCopia {
        val fichas = LinkedHashMap<String, Ficha>()
        val ignorados = mutableListOf<String>()
        ZipOutputStream(saida.buffered()).use { zip ->
            fun gravar(nome: String, em: Long, executavel: Boolean, entrada: InputStream) = entrada.use {
                zip.putNextEntry(ZipEntry(nome).apply { time = em })
                val conta = MessageDigest.getInstance("SHA-256")
                val total = passar(it, zip, conta)
                zip.closeEntry()
                fichas[nome] = Ficha(hexa(conta), total, executavel)
            }

            fun percorrer(pasta: File, caminho: String) {
                val filhos = pasta.listFiles()
                if (filhos == null) { ignorados += caminho; return }
                zip.putNextEntry(ZipEntry("$caminho/").apply { time = pasta.lastModified() })
                zip.closeEntry()
                filhos.sortedBy { it.name }.forEach { f ->
                    val nome = "$caminho/${f.name}"
                    when {
                        pasta == casa && f.name == Lixeira.NOME -> Unit
                        Files.isSymbolicLink(f.toPath()) || !f.isDirectory && !f.isFile -> ignorados += nome
                        f.isDirectory -> percorrer(f, nome)
                        else -> {
                            // Abre antes de criar a entrada: um arquivo bloqueado não estraga o backup dos outros.
                            val entrada = try { f.inputStream() } catch (e: IOException) { null }
                            if (entrada == null) ignorados += nome else gravar(nome, f.lastModified(), f.canExecute(), entrada)
                        }
                    }
                }
            }
            percorrer(casa, PASTA_DE_ARQUIVOS)
            dados.forEach { (nome, abrir) -> gravar("$PASTA_DE_DADOS/$nome", agora, false, abrir()) }

            zip.putNextEntry(ZipEntry(MANIFESTO).apply { time = agora })
            val texto = buildString {
                appendLine(ASSINATURA)
                appendLine("criado\t$agora")
                appendLine("versao\t${proteger(versao)}")
                ignorados.forEach { appendLine("ignorado\t${proteger(it)}") }
                fichas.forEach { (nome, f) -> appendLine("arquivo\t${f.sha}\t${f.tamanho}\t${if (f.executavel) "x" else "-"}\t${proteger(nome)}") }
            }
            zip.write(texto.toByteArray())
            zip.closeEntry()
        }
        return resumir(agora, versao, fichas, ignorados)
    }

    /** Lê o backup inteiro e confere cada arquivo, sem gravar nada. Fecha [entrada]. */
    fun conferir(entrada: InputStream): ResumoDaCopia = ler(entrada, null)

    /** Confere enquanto extrai para [para], uma pasta provisória. Se algo não bater, apaga tudo e lança o erro. */
    fun extrair(entrada: InputStream, para: File): CopiaExtraida {
        para.deleteRecursively()
        val casa = File(para, PASTA_DE_ARQUIVOS)
        val dados = File(para, PASTA_DE_DADOS)
        if (!casa.mkdirs() || !dados.mkdirs()) throw ErroDeArquivo("Não foi possível preparar a restauração")
        return try {
            CopiaExtraida(ler(entrada, para), casa, dados)
        } catch (e: Throwable) {
            para.deleteRecursively()
            throw e
        }
    }

    /** Leva os arquivos extraídos para a pasta do X-OS. Nunca apaga nem substitui o que já existe. */
    fun devolver(de: File, explorador: Explorador): Devolucao {
        var restaurados = 0
        var iguais = 0
        val aoLado = mutableListOf<String>()
        fun existe(f: File) = Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)
        fun mover(f: File, pasta: File, nome: String) { Files.move(f.toPath(), File(pasta, nome).toPath()); restaurados++ }
        fun percorrer(origem: File, pasta: File) {
            origem.listFiles().orEmpty().sortedBy { it.name }.forEach { f ->
                val alvo = File(pasta, f.name)
                when {
                    f.isDirectory -> percorrer(
                        f,
                        when {
                            !existe(alvo) -> explorador.criarPasta(pasta, f.name)
                            alvo.isDirectory && !Files.isSymbolicLink(alvo.toPath()) -> alvo
                            else -> explorador.criarPasta(pasta, explorador.nomeLivre(pasta, f.name))
                        },
                    )
                    !existe(alvo) -> mover(f, pasta, f.name)
                    alvo.isFile && !Files.isSymbolicLink(alvo.toPath()) && mesmoConteudo(f, alvo) -> iguais++
                    else -> explorador.nomeLivre(pasta, f.name).let { livre ->
                        mover(f, pasta, livre)
                        aoLado += File(pasta, livre).relativeTo(explorador.raiz).path
                    }
                }
            }
        }
        percorrer(de, explorador.raiz)
        return Devolucao(restaurados, iguais, aoLado)
    }

    private fun ler(entrada: InputStream, para: File?): ResumoDaCopia {
        val achados = HashMap<String, Pair<String, Long>>()
        var manifesto: List<String>? = null
        try {
            ZipInputStream(entrada.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    // Nada pode vir depois do manifesto, que é a última coisa gravada.
                    if (manifesto != null) throw ErroDeArquivo("O backup foi alterado")
                    if (e.name == MANIFESTO) {
                        val bytes = zip.lerAte(LIMITE_DO_MANIFESTO)
                        manifesto = String(bytes, Charsets.UTF_8).lines().filter { it.isNotEmpty() }
                        continue
                    }
                    val destino = para?.let { File(it, conferirNome(e.name)) } ?: run { conferirNome(e.name); null }
                    if (e.isDirectory) { destino?.mkdirs(); continue }
                    destino?.parentFile?.mkdirs()
                    val conta = MessageDigest.getInstance("SHA-256")
                    val total = destino?.outputStream()?.use { passar(zip, it, conta) } ?: passar(zip, null, conta)
                    if (achados.put(e.name, hexa(conta) to total) != null) throw ErroDeArquivo("O backup foi alterado")
                    if (e.time > 0) destino?.setLastModified(e.time)
                }
            }
        } catch (e: EOFException) {
            throw ErroDeArquivo("O backup está incompleto")
        } catch (e: ZipException) {
            throw ErroDeArquivo("O backup está danificado")
        }
        val linhas = manifesto ?: throw ErroDeArquivo(if (achados.isEmpty()) "Este arquivo não é um backup do X-OS" else "O backup está incompleto")
        if (linhas.firstOrNull() != ASSINATURA) throw ErroDeArquivo("Este backup não é compatível com esta versão do X-OS")

        var criado = 0L
        var versao = ""
        val ignorados = mutableListOf<String>()
        val fichas = LinkedHashMap<String, Ficha>()
        linhas.drop(1).forEach { linha ->
            val p = linha.split('\t')
            when (p[0]) {
                "criado" -> criado = p.getOrNull(1)?.toLongOrNull() ?: 0
                "versao" -> versao = restaurar(p.getOrElse(1) { "" })
                "ignorado" -> ignorados += restaurar(p.getOrElse(1) { "" })
                "arquivo" -> {
                    if (p.size != 5) throw ErroDeArquivo("O backup está danificado")
                    fichas[restaurar(p[4])] = Ficha(p[1], p[2].toLongOrNull() ?: -1, p[3] == "x")
                }
            }
        }
        if (fichas.keys != achados.keys) throw ErroDeArquivo("O backup está incompleto ou foi alterado")
        fichas.forEach { (nome, f) ->
            if (achados[nome] != (f.sha to f.tamanho)) throw ErroDeArquivo("O arquivo ${nome.substringAfterLast('/')} está danificado no backup")
            if (f.executavel && para != null) File(para, nome).setExecutable(true)
        }
        return resumir(criado, versao, fichas, ignorados)
    }

    /** Um backup adulterado não pode gravar fora da pasta provisória. */
    private fun conferirNome(nome: String): String {
        val partes = nome.removeSuffix("/").split('/')
        val valido = partes.first() in setOf(PASTA_DE_ARQUIVOS, PASTA_DE_DADOS) &&
            partes.none { it.isEmpty() || it == "." || it == ".." || '\u0000' in it }
        if (!valido) throw ErroDeArquivo("O backup tem um nome de arquivo inválido")
        return nome
    }

    private fun resumir(em: Long, versao: String, fichas: Map<String, Ficha>, ignorados: List<String>) = fichas
        .filterKeys { it.startsWith("$PASTA_DE_ARQUIVOS/") }
        .let { f -> ResumoDaCopia(em, versao, f.size, f.values.sumOf { it.tamanho }, ignorados.map { it.removePrefix("$PASTA_DE_ARQUIVOS/") }) }

    private fun mesmoConteudo(a: File, b: File): Boolean {
        if (a.length() != b.length()) return false
        fun sha(f: File) = MessageDigest.getInstance("SHA-256").also { c -> f.inputStream().use { passar(it, null, c) } }.let(::hexa)
        return sha(a) == sha(b)
    }

    private fun passar(de: InputStream, para: OutputStream?, conta: MessageDigest): Long {
        val bloco = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = de.read(bloco)
            if (n < 0) return total
            conta.update(bloco, 0, n)
            para?.write(bloco, 0, n)
            total += n
        }
    }

    private fun InputStream.lerAte(limite: Int): ByteArray {
        val saida = ByteArrayOutputStream()
        val bloco = ByteArray(8192)
        while (true) {
            val n = read(bloco)
            if (n < 0) return saida.toByteArray()
            if (saida.size() + n > limite) throw ErroDeArquivo("O backup está danificado")
            saida.write(bloco, 0, n)
        }
    }

    private fun hexa(c: MessageDigest) = c.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun proteger(t: String) = t.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun restaurar(t: String) = buildString {
        var i = 0
        while (i < t.length) {
            val c = t[i++]
            if (c != '\\' || i == t.length) append(c)
            else append(when (val d = t[i++]) { 't' -> '\t'; 'n' -> '\n'; 'r' -> '\r'; else -> d })
        }
    }
}
