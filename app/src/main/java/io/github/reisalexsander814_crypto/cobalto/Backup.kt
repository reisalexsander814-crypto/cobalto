package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.CopiaDeSeguranca
import xos.arquivos.Devolucao
import xos.arquivos.ErroDeArquivo
import xos.arquivos.Explorador
import xos.arquivos.ResumoDaCopia
import xos.nucleo.Historico
import xos.nucleo.Nivel
import java.io.File
import java.io.IOException
import java.io.InputStream

sealed interface EstadoDoBackup {
    data object Parado : EstadoDoBackup
    data class Trabalhando(val texto: String) : EstadoDoBackup
    /** O arquivo escolhido foi conferido inteiro e espera a confirmação da pessoa. */
    data class Conferido(val origem: Uri, val resumo: ResumoDaCopia) : EstadoDoBackup
    data class Feito(val texto: String) : EstadoDoBackup
    data class Falhou(val texto: String) : EstadoDoBackup
}

/**
 * Copia e devolve os dados do X-OS por um arquivo que a pessoa escolhe no seletor do Android: memória
 * do celular, cartão ou nuvem. O trabalho continua mesmo com a janela fechada.
 */
class Backup(
    private val contexto: Context,
    private val escopo: CoroutineScope,
    private val explorador: Explorador,
    private val configuracoes: Configuracoes,
    private val historico: Historico,
    private val aoRestaurar: () -> Unit,
) {
    private val registro = contexto.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private fun preferencias(nome: String) = contexto.getSharedPreferences(nome, Context.MODE_PRIVATE)

    var estado by mutableStateOf<EstadoDoBackup>(EstadoDoBackup.Parado)
        private set

    /** Data do último backup conferido, ou zero. */
    var ultimo by mutableLongStateOf(registro.getLong("ultimo", 0))
        private set

    fun dispensar() { estado = EstadoDoBackup.Parado }

    /** [naoSalvos] são os textos abertos no Editor que ainda não estão em nenhum arquivo. */
    fun copiarPara(destino: Uri, naoSalvos: List<Pair<String, String>>) = trabalhar("Copiando e conferindo…") {
        val r = withContext(Dispatchers.IO) { copiar(destino, naoSalvos) }
        ultimo = r.criadaEm
        registro.edit().putLong("ultimo", ultimo).apply()
        historico.registrar(Nivel.INFO, "Backup", "Criado e conferido: ${r.arquivos} arquivos")
        val fora = if (r.ignorados.isEmpty()) "" else " Ficaram de fora, por serem atalhos ou não poderem ser lidos: ${r.ignorados.take(5).joinToString()}."
        EstadoDoBackup.Feito("Backup pronto e conferido: ${contar(r.arquivos)}.$fora")
    }

    fun conferir(origem: Uri) = trabalhar("Conferindo o backup…") {
        EstadoDoBackup.Conferido(origem, withContext(Dispatchers.IO) { abrir(origem).use(CopiaDeSeguranca::conferir) })
    }

    fun restaurarDe(origem: Uri) = trabalhar("Restaurando…") {
        val d = restaurar(origem)
        historico.registrar(Nivel.INFO, "Backup", "Restaurado: ${d.restaurados} arquivos, ${d.iguais} já existiam")
        val lado = if (d.aoLado.isEmpty()) "" else " Já existiam com outro conteúdo e voltaram com outro nome: ${d.aoLado.take(5).joinToString()}."
        EstadoDoBackup.Feito("Voltaram ${contar(d.restaurados)}. Já estavam iguais: ${d.iguais}.$lado")
    }

    private fun contar(n: Int) = if (n == 1) "1 arquivo" else "$n arquivos"

    private fun trabalhar(texto: String, acao: suspend () -> EstadoDoBackup) {
        if (estado is EstadoDoBackup.Trabalhando) return
        estado = EstadoDoBackup.Trabalhando(texto)
        escopo.launch {
            estado = try {
                acao()
            } catch (e: IOException) {
                falhar(e)
            } catch (e: RuntimeException) { // O provedor do arquivo pode lançar SecurityException e outras.
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                falhar(e)
            }
        }
    }

    private fun falhar(e: Exception): EstadoDoBackup {
        historico.registrar(Nivel.ERRO, "Backup", "Falhou: ${e.message ?: e}")
        return EstadoDoBackup.Falhou(if (e is ErroDeArquivo) e.message!! else "Não deu certo: ${e.message ?: e}")
    }

    internal fun copiar(destino: Uri, naoSalvos: List<Pair<String, String>>): ResumoDaCopia {
        val dados = LinkedHashMap<String, () -> InputStream>()
        PREFERENCIAS.forEach { nome -> dados["$nome.json"] = { exportarPreferencias(preferencias(nome)).byteInputStream() } }
        arquivoDaFoto(contexto).takeIf { it.isFile }?.let { f -> dados[FOTO] = { f.inputStream() } }
        naoSalvos.forEachIndexed { i, (nome, texto) -> dados["$RASCUNHOS/${i + 1} ${nome.replace('/', '-')}"] = { texto.byteInputStream() } }
        val versao = contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName.orEmpty()
        val feito = try {
            // "wt" apaga o conteúdo anterior quando a pessoa escolhe um arquivo que já existe; nem todo provedor aceita.
            val saida = runCatching { contexto.contentResolver.openOutputStream(destino, "wt") }.getOrNull()
                ?: contexto.contentResolver.openOutputStream(destino) ?: throw IOException("O destino não abriu")
            CopiaDeSeguranca.criar(saida, explorador.raiz, dados, versao, System.currentTimeMillis())
        } catch (e: Exception) {
            // Um backup pela metade é pior que nenhum.
            runCatching { DocumentsContract.deleteDocument(contexto.contentResolver, destino) }
            throw e
        }
        val lido = try {
            abrir(destino).use(CopiaDeSeguranca::conferir)
        } catch (e: IOException) {
            throw ErroDeArquivo("O arquivo foi gravado, mas não pôde ser conferido. Não conte com ele. ${e.message}")
        }
        if (lido != feito) throw ErroDeArquivo("O arquivo gravado não é igual ao original. Tente outro lugar")
        return feito
    }

    internal suspend fun restaurar(origem: Uri): Devolucao {
        val provisoria = File(contexto.filesDir, "restaurando")
        try {
            val copia = withContext(Dispatchers.IO) { abrir(origem).use { CopiaDeSeguranca.extrair(it, provisoria) } }
            // Os arquivos vêm primeiro: se as configurações falharem, nada do que é da pessoa se perde.
            val devolvidos = withContext(Dispatchers.IO) {
                CopiaDeSeguranca.devolver(copia.casa, explorador).also { devolverRascunhos(File(copia.dados, RASCUNHOS)) }
            }
            PREFERENCIAS.forEach { nome ->
                val json = File(copia.dados, "$nome.json").takeIf { it.isFile } ?: return@forEach
                importarPreferencias(preferencias(nome), json.readText()) { if (nome == "configuracoes") configuracoes.reler() }
            }
            File(copia.dados, FOTO).takeIf { it.isFile }?.let { f ->
                runCatching { withContext(Dispatchers.IO) { guardarFotoDeFundo(contexto, Uri.fromFile(f)) } }.onSuccess { configuracoes.versaoDaFoto++ }
            }
            aoRestaurar()
            return devolvidos
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { provisoria.deleteRecursively() }
        }
    }

    private fun devolverRascunhos(de: File) {
        val textos = de.listFiles().orEmpty()
        if (textos.isEmpty()) return
        val pasta = File(explorador.raiz, "Rascunhos").apply { mkdirs() }
        textos.forEach { f ->
            val nome = explorador.nomeLivre(pasta, f.name.substringAfter(' '))
            explorador.salvarTexto(explorador.criarArquivo(pasta, nome), f.readText())
        }
    }

    private fun abrir(uri: Uri): InputStream = contexto.contentResolver.openInputStream(uri) ?: throw IOException("O arquivo não abriu")

    private companion object {
        /** O que entra no backup além dos arquivos. Chaves de API nunca devem ser colocadas aqui. */
        val PREFERENCIAS = listOf("configuracoes", "navegador", "windows", "jogos", "testes", "perifericos")
        const val FOTO = "fundo.img"
        const val RASCUNHOS = "rascunhos"
    }
}
