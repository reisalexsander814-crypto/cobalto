package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.Explorador
import xos.nucleo.formatarBytes
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

enum class EstadoDoDownload { BAIXANDO, CONCLUIDO, FALHOU, CANCELADO }

/** O necessário para pedir o arquivo como o navegador pediria, inclusive em sites com login. */
data class PedidoDeDownload(val url: String, val nome: String, val cookies: String? = null, val agente: String? = null)

class Download(val id: Int, val pedido: PedidoDeDownload) {
    var recebido by mutableLongStateOf(0L)
    var total by mutableLongStateOf(-1L)
    var estado by mutableStateOf(EstadoDoDownload.BAIXANDO)
    var erro by mutableStateOf<String?>(null)
    var arquivo by mutableStateOf<File?>(null)
    internal var tarefa: Job? = null
    @Volatile internal var conexao: HttpURLConnection? = null
}

/** Baixa para a pasta Downloads do X-OS. O arquivo só ganha o nome final quando chega inteiro. */
class GerenciadorDeDownloads(
    private val escopo: CoroutineScope,
    private val explorador: Explorador,
    private val aoMudar: (Download) -> Unit,
) {
    val lista = mutableStateListOf<Download>()
    val ativos: Int get() = lista.count { it.estado == EstadoDoDownload.BAIXANDO }
    val pasta: File get() = File(explorador.raiz, "Downloads").apply { mkdirs() }

    fun iniciar(pedido: PedidoDeDownload): Download {
        val d = Download((lista.maxOfOrNull { it.id } ?: 0) + 1, pedido)
        lista.add(0, d)
        d.tarefa = escopo.launch {
            try {
                d.arquivo = withContext(Dispatchers.IO) { baixar(d) }
                d.estado = EstadoDoDownload.CONCLUIDO
            } catch (e: CancellationException) {
                d.estado = EstadoDoDownload.CANCELADO
                throw e
            } catch (e: Exception) {
                // Ao cancelar, a conexão é cortada e a leitura falha antes de a corrotina perceber.
                if (d.estado == EstadoDoDownload.BAIXANDO) {
                    d.erro = e.message ?: "Falha na conexão"
                    d.estado = EstadoDoDownload.FALHOU
                }
            } finally {
                aoMudar(d)
            }
        }
        aoMudar(d)
        return d
    }

    fun cancelar(d: Download) {
        if (d.estado != EstadoDoDownload.BAIXANDO) return
        d.estado = EstadoDoDownload.CANCELADO
        d.tarefa?.cancel()
        escopo.launch(Dispatchers.IO) { d.conexao?.disconnect() }
    }

    fun tentarDeNovo(d: Download) {
        lista.remove(d)
        iniciar(d.pedido)
    }

    fun cancelarTodos() = lista.forEach(::cancelar)

    fun limparTerminados() { lista.removeAll { it.estado != EstadoDoDownload.BAIXANDO } }

    private suspend fun baixar(d: Download): File {
        val url = URL(d.pedido.url)
        if (url.protocol != "https" && url.protocol != "http") throw IOException("Este tipo de link não pode ser baixado")
        val c = url.openConnection() as HttpURLConnection
        d.conexao = c
        var parcial: File? = null
        try {
            c.connectTimeout = 20_000
            c.readTimeout = 30_000
            d.pedido.cookies?.let { c.setRequestProperty("Cookie", it) }
            d.pedido.agente?.let { c.setRequestProperty("User-Agent", it) }
            if (c.responseCode !in 200..299) throw IOException("O site respondeu com erro ${c.responseCode}")
            val tamanho = c.contentLengthLong
            d.total = tamanho
            if (tamanho > pasta.usableSpace - RESERVA) {
                throw IOException("Falta espaço: o arquivo tem ${formatarBytes(tamanho)}")
            }
            val destino = File.createTempFile("baixando", ".parcial", pasta).also { parcial = it }
            destino.outputStream().use { saida ->
                c.inputStream.use { entrada ->
                    val bloco = ByteArray(64 * 1024)
                    var soma = 0L
                    var mostradoEm = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = entrada.read(bloco)
                        if (n < 0) break
                        saida.write(bloco, 0, n)
                        soma += n
                        val agora = System.nanoTime()
                        if (agora - mostradoEm > 250_000_000L) {
                            mostradoEm = agora
                            d.recebido = soma
                            if (pasta.usableSpace < RESERVA) throw IOException("O espaço do celular acabou")
                        }
                    }
                    d.recebido = soma
                    if (tamanho >= 0 && soma != tamanho) throw IOException("A conexão caiu antes do fim")
                }
            }
            coroutineContext.ensureActive()
            return explorador.renomear(destino, explorador.nomeLivre(pasta, limparNome(d.pedido.nome)))
        } finally {
            c.disconnect()
            parcial?.delete()
        }
    }

    /** O nome vem do site: não pode virar caminho, arquivo oculto nem passar do limite do sistema. */
    private fun limparNome(nome: String): String {
        val limpo = nome.filterNot { it.isISOControl() }.replace('/', '_').trim().trimStart('.')
        val fim = limpo.substringAfterLast('.', "").take(10)
        val base = if (fim.isEmpty()) limpo else limpo.substringBeforeLast('.')
        return (base.take(80) + if (fim.isEmpty()) "" else ".$fim").ifBlank { "download" }
    }

    private companion object { const val RESERVA = 50L * 1024 * 1024 }
}
