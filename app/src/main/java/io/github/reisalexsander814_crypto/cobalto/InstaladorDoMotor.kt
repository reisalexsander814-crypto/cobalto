package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.nucleo.formatarBytes
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed interface EstadoDoMotor {
    data object Parado : EstadoDoMotor
    data class Baixando(val fracao: Float) : EstadoDoMotor
    data object Conferindo : EstadoDoMotor
    data object Pronto : EstadoDoMotor
    data class Falhou(val motivo: String) : EstadoDoMotor
}

/** O arquivo vem em pedaços de [parte] bytes, porque o GitHub não guarda arquivos maiores que 100 MB. */
data class FonteDoMotor(val pedacos: List<String>, val parte: Long, val tamanho: Long, val sha256: String, val folga: Long)

/**
 * Traz o X_os.1, o motor que roda programas do Windows, e entrega ao instalador do Android. Só baixa quando a
 * pessoa manda. Se a internet cair, continua do último pedaço inteiro.
 */
class InstaladorDoMotor(private val contexto: Context, private val escopo: CoroutineScope, private val doAndroid: AplicativosDoAndroid, private val aoMudar: () -> Unit) {
    internal var fonte = ORIGINAL
    private val pasta = File(contexto.filesDir, "motor")
    private val parcial = File(pasta, "motor.parcial")
    internal val pronto = File(pasta, "X_os.1.apk")
    private var tarefa: Job? = null
    @Volatile private var conexao: HttpURLConnection? = null

    // O nome final só é dado depois da conferência; se ele existe, o arquivo está inteiro.
    var estado by mutableStateOf<EstadoDoMotor>(if (pronto.exists()) EstadoDoMotor.Pronto else EstadoDoMotor.Parado)
        private set
    val ativo: Boolean get() = estado is EstadoDoMotor.Baixando || estado is EstadoDoMotor.Conferindo
    val tamanho: String get() = formatarBytes(fonte.tamanho)

    fun baixar() {
        if (ativo) return
        estado = EstadoDoMotor.Baixando(0f)
        tarefa = escopo.launch {
            estado = try {
                withContext(Dispatchers.IO) { trazer() }
                instalar()
                EstadoDoMotor.Pronto
            } catch (e: CancellationException) {
                estado = EstadoDoMotor.Parado
                throw e
            } catch (e: IOException) {
                if (estado is EstadoDoMotor.Parado) EstadoDoMotor.Parado
                else EstadoDoMotor.Falhou("${e.message ?: "A conexão falhou"}. Toque de novo para continuar de onde parou.")
            } finally {
                aoMudar()
            }
        }
        aoMudar()
    }

    fun cancelar() {
        if (!ativo) return
        estado = EstadoDoMotor.Parado
        tarefa?.cancel()
        escopo.launch(Dispatchers.IO) { conexao?.disconnect() }
        aoMudar()
    }

    fun instalar() {
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", pronto)
        doAndroid.tentar(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "O Android não abriu a tela de instalação",
        )
    }

    /** Depois de instalado, o arquivo só ocupa espaço. */
    fun limpar() {
        if (ativo || !pasta.exists()) return
        pasta.deleteRecursively()
        estado = EstadoDoMotor.Parado
    }

    internal suspend fun trazer(): File {
        val f = fonte
        pasta.mkdirs()
        pronto.delete()
        val inteiros = (parcial.length() / f.parte).coerceAtMost(f.pedacos.size.toLong()).toInt()
        val faltam = f.tamanho - inteiros * f.parte
        if (contexto.filesDir.usableSpace < faltam + f.folga) throw IOException("Falta espaço: libere pelo menos ${formatarBytes(faltam + f.folga)}")
        RandomAccessFile(parcial, "rw").use { saida ->
            saida.setLength(minOf(inteiros * f.parte, f.tamanho))
            saida.seek(saida.length())
            for (i in inteiros until f.pedacos.size) baixarPedaco(f, i, saida)
        }
        estado = EstadoDoMotor.Conferindo
        if (resumo(parcial) != f.sha256) {
            parcial.delete()
            throw IOException("O arquivo baixado não confere com o original e foi apagado")
        }
        if (!parcial.renameTo(pronto)) throw IOException("Não foi possível guardar o motor")
        return pronto
    }

    private suspend fun baixarPedaco(f: FonteDoMotor, i: Int, saida: RandomAccessFile) {
        val esperado = if (i == f.pedacos.lastIndex) f.tamanho - f.parte * i else f.parte
        val c = (URL(f.pedacos[i]).openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 30_000 }
        conexao = c
        try {
            if (c.responseCode != 200) throw IOException("O servidor respondeu ${c.responseCode}")
            c.inputStream.use { e ->
                val bloco = ByteArray(128 * 1024)
                var soma = 0L
                var mostrado = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val n = e.read(bloco)
                    if (n < 0) break
                    soma += n
                    if (soma > esperado) throw IOException("O servidor mandou um arquivo diferente do esperado")
                    saida.write(bloco, 0, n)
                    val agora = System.nanoTime()
                    if (agora - mostrado > 250_000_000L) {
                        mostrado = agora
                        coroutineContext.ensureActive()
                        estado = EstadoDoMotor.Baixando(((f.parte * i + soma).toFloat() / f.tamanho).coerceIn(0f, 1f))
                    }
                }
                if (soma != esperado) throw IOException("A conexão caiu antes do fim")
            }
        } finally {
            c.disconnect()
        }
    }

    private suspend fun resumo(arquivo: File): String {
        val conta = MessageDigest.getInstance("SHA-256")
        arquivo.inputStream().use { e ->
            val bloco = ByteArray(256 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val n = e.read(bloco)
                if (n < 0) break
                conta.update(bloco, 0, n)
            }
        }
        return conta.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    companion object {
        /** X_os.1 compilado do commit 8a96f78. O endereço aponta para um commit, e não para a ramificação: o arquivo não muda sem uma versão nova do X-OS. */
        internal val ORIGINAL = FonteDoMotor(
            List(9) { "https://raw.githubusercontent.com/reisalexsander814-crypto/cobalto/326ac1474027af90bdcd740adb0f20049aa63079/xos-pc.apk.parte%02d".format(it) },
            parte = 47_185_920, tamanho = 409_978_553, sha256 = "2e29f61980ca52b28e6a7a8c02318282d6b659f1bdc5a90466a49db7c20d39b1",
            folga = 2_500_000_000,
        )
    }
}
