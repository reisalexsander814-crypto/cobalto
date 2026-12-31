package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import xos.nucleo.mesmaOrigem
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class VersaoNova(val codigo: Long, val nome: String, val apk: String, val sha256: String, val tamanho: Long, val novidades: List<String>)

sealed interface EstadoDaAtualizacao {
    data object Parado : EstadoDaAtualizacao
    data object Procurando : EstadoDaAtualizacao
    data object EmDia : EstadoDaAtualizacao
    data class Disponivel(val versao: VersaoNova) : EstadoDaAtualizacao
    data class Baixando(val versao: VersaoNova, val fracao: Float) : EstadoDaAtualizacao
    data class Pronta(val versao: VersaoNova, val arquivo: File) : EstadoDaAtualizacao
    data class Falhou(val motivo: String) : EstadoDaAtualizacao
}

/**
 * Procura versões novas no repositório do projeto. Só baixa quando a pessoa manda, e quem instala é o
 * Android, com a confirmação dele. A assinatura é conferida aqui e, de novo, pelo Android.
 */
class Atualizador(private val contexto: Context, private val escopo: CoroutineScope, private val doAndroid: AplicativosDoAndroid) {
    private val dados = contexto.getSharedPreferences("atualizacao", Context.MODE_PRIVATE)
    internal var endereco = "https://raw.githubusercontent.com/reisalexsander814-crypto/cobalto/atualizacoes/versao.json"
    var estado by mutableStateOf<EstadoDaAtualizacao>(EstadoDaAtualizacao.Parado)
        private set

    /** Versão que deve ser oferecida na área de trabalho. Nula se a pessoa já respondeu Agora não. */
    var oferta by mutableStateOf<VersaoNova?>(null)
        private set
    val codigoAtual: Long get() = contexto.packageManager.getPackageInfo(contexto.packageName, 0).longVersionCode

    /** No máximo uma vez a cada 12 horas, e em silêncio se não houver internet. */
    fun procurarSozinho() {
        if (System.currentTimeMillis() - dados.getLong("procurado", 0) < 12 * 3_600_000L) return
        procurar(silencioso = true)
    }

    fun procurar(silencioso: Boolean = false) {
        if (estado is EstadoDaAtualizacao.Procurando || estado is EstadoDaAtualizacao.Baixando) return
        estado = EstadoDaAtualizacao.Procurando
        escopo.launch {
            estado = try {
                val v = withContext(Dispatchers.IO) { consultar() }
                dados.edit().putLong("procurado", System.currentTimeMillis()).apply()
                if (v.codigo > codigoAtual) {
                    if (silencioso && dados.getLong("ignorada", 0) < v.codigo) oferta = v
                    EstadoDaAtualizacao.Disponivel(v)
                } else EstadoDaAtualizacao.EmDia
            } catch (e: IOException) {
                if (silencioso) EstadoDaAtualizacao.Parado else EstadoDaAtualizacao.Falhou("Não foi possível procurar. Confira a internet. ${e.message.orEmpty()}")
            }
        }
    }

    fun agoraNao() {
        oferta?.let { dados.edit().putLong("ignorada", it.codigo).apply() }
        oferta = null
    }

    fun aceitarOferta() { oferta = null }

    fun baixar(v: VersaoNova) {
        if (estado is EstadoDaAtualizacao.Baixando) return
        estado = EstadoDaAtualizacao.Baixando(v, 0f)
        escopo.launch {
            estado = try {
                val f = withContext(Dispatchers.IO) { trazer(v) { estado = EstadoDaAtualizacao.Baixando(v, it) } }
                EstadoDaAtualizacao.Pronta(v, f).also { instalar(f) }
            } catch (e: IOException) {
                EstadoDaAtualizacao.Falhou("A atualização não foi baixada. ${e.message.orEmpty()}")
            }
        }
    }

    fun instalar(arquivo: File) {
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", arquivo)
        doAndroid.tentar(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "O Android não abriu a tela de instalação",
        )
    }

    private fun abrir(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        useCaches = false
        if (responseCode != 200) throw IOException("O servidor respondeu $responseCode")
    }

    internal fun consultar(): VersaoNova {
        val c = abrir(endereco)
        val texto = try { c.inputStream.use { it.readNBytesAte(64 * 1024) }.decodeToString() } finally { c.disconnect() }
        return try {
            val o = JSONObject(texto)
            val notas = o.getJSONArray("novidades")
            VersaoNova(
                o.getLong("codigo"), o.getString("versao").take(20), URL(URL(endereco), o.getString("apk")).toString(), o.getString("sha256").lowercase(),
                o.getLong("tamanho"), List(notas.length()) { notas.getString(it).take(200) }.take(10),
            )
        } catch (e: JSONException) {
            throw IOException("Resposta inesperada")
        }
    }

    internal fun trazer(v: VersaoNova, aoAvancar: (Float) -> Unit = {}): File {
        if (v.tamanho !in 1..LIMITE) throw IOException("Tamanho inesperado")
        // O APK só pode vir do mesmo servidor que anunciou a versão.
        if (URL(v.apk).host != URL(endereco).host) throw IOException("Endereço inesperado")
        val f = File(File(contexto.cacheDir, "atualizacao").apply { deleteRecursively(); mkdirs() }, "X-OS-${v.codigo}.apk")
        val conta = MessageDigest.getInstance("SHA-256")
        val c = abrir(v.apk)
        try {
            c.inputStream.use { e ->
                f.outputStream().use { s ->
                    val bloco = ByteArray(64 * 1024)
                    var soma = 0L
                    while (true) {
                        val n = e.read(bloco)
                        if (n < 0) break
                        soma += n
                        if (soma > v.tamanho) throw IOException("O arquivo é maior que o anunciado")
                        conta.update(bloco, 0, n)
                        s.write(bloco, 0, n)
                        aoAvancar(soma.toFloat() / v.tamanho)
                    }
                }
            }
            if (conta.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) } != v.sha256) throw IOException("O arquivo não confere com o anunciado")
            @Suppress("DEPRECATION", "PackageManagerGetSignatures") // Alguns aparelhos só preenchem a forma antiga para arquivos.
            val info = contexto.packageManager.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES) ?: throw IOException("O arquivo não é um aplicativo")
            if (info.packageName != contexto.packageName || info.longVersionCode != v.codigo) throw IOException("O arquivo não é esta versão do X-OS")
            if (!mesmaOrigem(assinaturasAtuais(), assinaturasDe(info))) throw IOException("O arquivo não foi assinado por quem fez esta versão do X-OS")
            return f
        } catch (e: IOException) {
            f.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }

    private fun assinaturasAtuais(): Set<String> =
        contexto.packageManager.getPackageInfo(contexto.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners.orEmpty().map(::impressao).toSet()

    /** Inclui as chaves anteriores declaradas no arquivo: é assim que uma troca de chave legítima é reconhecida. */
    @Suppress("DEPRECATION")
    private fun assinaturasDe(info: PackageInfo): Set<String> {
        val s = info.signingInfo
        val todas = (if (s == null) null else if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory) ?: info.signatures
        return todas.orEmpty().map(::impressao).toSet()
    }

    private fun impressao(s: Signature): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun java.io.InputStream.readNBytesAte(limite: Int): ByteArray {
        val saida = java.io.ByteArrayOutputStream()
        val bloco = ByteArray(8192)
        while (true) {
            val n = read(bloco)
            if (n < 0) return saida.toByteArray()
            if (saida.size() + n > limite) throw IOException("Resposta grande demais")
            saida.write(bloco, 0, n)
        }
    }

    private companion object { const val LIMITE = 200L * 1024 * 1024 }
}
