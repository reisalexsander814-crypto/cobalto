package io.github.reisalexsander814_crypto.cobalto

import xos.nucleo.aplicarRemendo
import java.util.zip.GZIPInputStream
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
}

/** O arquivo vem em pedaços de [parte] bytes, porque o GitHub não guarda arquivos maiores que 100 MB. */
data class FonteDoMotor(val pedacos: List<String>, val parte: Long, val tamanho: Long, val sha256: String, val folga: Long, val remendos: List<Remendo> = emptyList()) {
    fun remendoPara(instalado: File?) = instalado?.length()?.let { t -> remendos.find { it.base == t } }
}

/** Só o que mudou, para quem já tem o motor com exatamente [base] bytes. */
data class Remendo(val url: String, val base: Long, val tamanho: Long)

/** Traz o motor que roda programas do Windows. Se a internet cair, continua do último pedaço inteiro. */
class InstaladorDoMotor(private val contexto: Context, private val escopo: CoroutineScope) {
    internal var fonte = ORIGINAL
    private val pasta = File(contexto.filesDir, "motor")
    private val parcial = File(pasta, "motor.parcial")
    internal val pronto = File(pasta, "X_os.1.apk")
    @Volatile private var conexao: HttpURLConnection? = null

    // O nome final só é dado depois da conferência; se ele existe, o arquivo está inteiro.
    var estado by mutableStateOf<EstadoDoMotor>(if (pronto.exists()) EstadoDoMotor.Pronto else EstadoDoMotor.Parado)
        private set
    val ativo: Boolean get() = estado is EstadoDoMotor.Baixando || estado is EstadoDoMotor.Conferindo
    val tamanho: String get() = formatarBytes(fonte.tamanho)

    /** O arquivo conferido: o que já estava pronto, ou remendado a partir do motor instalado, ou baixado inteiro. */
    suspend fun obter(instalado: File?): File = withContext(Dispatchers.IO) {
        if (pronto.exists() && pronto.length() == fonte.tamanho) return@withContext pronto.also { estado = EstadoDoMotor.Pronto }
        estado = EstadoDoMotor.Baixando(0f)
        try {
            val r = fonte.remendoPara(instalado)
            val f = if (r != null && instalado != null) {
                try { remendar(instalado, r) } catch (e: IOException) { coroutineContext.ensureActive(); trazer() }
            } else trazer()
            estado = EstadoDoMotor.Pronto
            f
        } catch (e: IOException) {
            // Desligar a conexão ao cancelar também aparece como erro de rede.
            coroutineContext.ensureActive()
            throw e
        } finally {
            if (estado != EstadoDoMotor.Pronto) estado = EstadoDoMotor.Parado
        }
    }

    fun interromper() { escopo.launch(Dispatchers.IO) { conexao?.disconnect() } }

    internal suspend fun remendar(instalado: File, r: Remendo): File {
        val f = fonte
        pasta.mkdirs()
        if (contexto.filesDir.usableSpace < f.tamanho + f.folga) throw IOException("Falta espaço: libere pelo menos ${formatarBytes(f.tamanho + f.folga)}")
        val montado = File(pasta, "motor.remendado")
        val c = (URL(r.url).openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 30_000 }
        conexao = c
        val ativo = coroutineContext
        try {
            if (c.responseCode != 200) throw IOException("O servidor respondeu ${c.responseCode}")
            var mostrado = 0L
            RandomAccessFile(instalado, "r").use { antigo ->
                GZIPInputStream(c.inputStream.buffered()).use { e ->
                    montado.outputStream().buffered(256 * 1024).use { s ->
                        aplicarRemendo(antigo, e, s, f.tamanho) { total ->
                            if (total - mostrado > 4_000_000) { mostrado = total; ativo.ensureActive(); estado = EstadoDoMotor.Baixando(total.toFloat() / f.tamanho) }
                        }
                    }
                }
            }
            estado = EstadoDoMotor.Conferindo
            if (resumo(montado) != f.sha256) throw IOException("O remendo não formou o arquivo certo")
            if (!montado.renameTo(pronto)) throw IOException("Não foi possível guardar o motor")
            return pronto
        } finally {
            c.disconnect()
            montado.delete()
        }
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
        /** O endereço aponta para um commit, e não para a ramificação: o arquivo não muda sem uma versão nova do X-OS. */
        private const val ENDERECO = "https://raw.githubusercontent.com/reisalexsander814-crypto/cobalto/2bfb188eaa9f1db0186ae9e420c111e4a94ef501"
        internal val ORIGINAL = FonteDoMotor(
            List(9) { "$ENDERECO/xos-pc.apk.parte%02d".format(it) },
            parte = 47_185_920, tamanho = 410_067_243, sha256 = "a27183060c62242c84236bc458568741f366684c6fe6d92c306bb22c3295f4d8", folga = 1_000_000_000,
            remendos = listOf(
                Remendo("$ENDERECO/remendo-1.gz", base = 409_978_553, tamanho = 4_738_186),
                Remendo("$ENDERECO/remendo-2.gz", base = 409_985_551, tamanho = 4_733_598),
                Remendo("$ENDERECO/remendo-3.gz", base = 409_985_722, tamanho = 4_518_796),
            ),
        )
    }
}
