package io.github.reisalexsander814_crypto.cobalto

import kotlinx.coroutines.delay
import android.provider.Settings
import android.os.SystemClock
import android.os.Build
import android.net.Uri
import android.content.pm.PackageInstaller
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    data class Pronta(val versao: VersaoNova, val arquivo: File, val motivo: String? = null) : EstadoDaAtualizacao
    data class Instalando(val versao: VersaoNova) : EstadoDaAtualizacao
    data class Falhou(val motivo: String) : EstadoDaAtualizacao
}

/**
 * Procura versões novas no repositório do projeto toda vez que o X-OS é aberto. Um toque em Atualizar baixa,
 * confere e instala. Do Android 12 em diante, o próprio X-OS pode se atualizar sem outra confirmação; quando o
 * Android ainda quer uma, ela aparece. A assinatura é conferida aqui e, de novo, pelo Android.
 */
class Atualizador(private val contexto: Context, private val escopo: CoroutineScope, private val doAndroid: AplicativosDoAndroid, private val antesDeInstalar: () -> Unit) {
    private val dados = contexto.getSharedPreferences("atualizacao", Context.MODE_PRIVATE)
    internal var endereco = "https://raw.githubusercontent.com/reisalexsander814-crypto/cobalto/atualizacoes/versao.json"
    var estado by mutableStateOf<EstadoDaAtualizacao>(EstadoDaAtualizacao.Parado)
        private set

    private var dispensada = 0L
    private var dispensadaEm = 0L
    private var procuradoEm = 0L

    init { RespostaDaInstalacao.aoResponder = ::receberResposta }

    /** Versão que deve ser oferecida na área de trabalho. Nula por uma hora depois de Agora não. */
    var oferta by mutableStateOf<VersaoNova?>(null)
        private set
    val codigoAtual: Long get() = contexto.packageManager.getPackageInfo(contexto.packageName, 0).longVersionCode

    /** Em silêncio se não houver internet. O intervalo só evita repetir a consulta ao ir e voltar de outro aplicativo. */
    fun aoAbrir() {
        val e = estado
        if (e is EstadoDaAtualizacao.Pronta) {
            // Voltou da permissão: continua sozinho. Senão, oferece de novo.
            if (dados.getLong("continuar", 0) == e.versao.codigo && podeInstalar()) instalar(e.versao, e.arquivo)
            else if (!foiDispensada(e.versao)) oferta = e.versao
            return
        }
        // Guardado só na memória: aberto do zero, o X-OS sempre procura.
        if (e !is EstadoDaAtualizacao.Parado && SystemClock.elapsedRealtime() - procuradoEm < INTERVALO_MS) return
        escopo.launch {
            // Espera o desktop aparecer: procurar nunca pode atrasar a abertura.
            delay(2_000)
            procurar(silencioso = true)
        }
    }

    fun procurar(silencioso: Boolean = false) {
        if (estado is EstadoDaAtualizacao.Procurando || ocupado) return
        estado = EstadoDaAtualizacao.Procurando
        escopo.launch {
            var continuar = false
            estado = try {
                val v = withContext(Dispatchers.IO) { consultar() }
                procuradoEm = SystemClock.elapsedRealtime()
                if (v.codigo > codigoAtual) {
                    // O Android fecha o X-OS ao receber a permissão de instalar; na volta, segue de onde parou.
                    continuar = dados.getLong("continuar", 0) == v.codigo && podeInstalar()
                    if (!continuar && silencioso && !foiDispensada(v)) oferta = v
                    EstadoDaAtualizacao.Disponivel(v)
                } else EstadoDaAtualizacao.EmDia
            } catch (e: IOException) {
                if (silencioso) EstadoDaAtualizacao.Parado else EstadoDaAtualizacao.Falhou("Não foi possível procurar. Confira a internet. ${e.message.orEmpty()}")
            }
            if (continuar) (estado as? EstadoDaAtualizacao.Disponivel)?.let { baixar(it.versao) }
        }
    }

    fun agoraNao() {
        oferta?.let(::dispensar)
        oferta = null
    }

    private fun dispensar(v: VersaoNova) { dispensada = v.codigo; dispensadaEm = SystemClock.elapsedRealtime() }
    private fun foiDispensada(v: VersaoNova) = dispensada == v.codigo && SystemClock.elapsedRealtime() - dispensadaEm < UMA_HORA_MS

    fun aceitarOferta() { oferta = null }

    fun baixar(v: VersaoNova) {
        if (ocupado) return
        estado = EstadoDaAtualizacao.Baixando(v, 0f)
        escopo.launch {
            try {
                val f = withContext(Dispatchers.IO) { trazer(v) { estado = EstadoDaAtualizacao.Baixando(v, it) } }
                estado = EstadoDaAtualizacao.Pronta(v, f)
                instalar(v, f)
            } catch (e: IOException) {
                dados.edit().remove("continuar").apply()
                estado = EstadoDaAtualizacao.Falhou("A atualização não foi baixada. ${e.message.orEmpty()}")
            }
        }
    }

    private val ocupado get() = estado is EstadoDaAtualizacao.Baixando || estado is EstadoDaAtualizacao.Instalando

    fun podeInstalar(): Boolean = contexto.packageManager.canRequestPackageInstalls()

    fun instalar(v: VersaoNova, arquivo: File) {
        if (ocupado) return
        if (!podeInstalar()) {
            dados.edit().putLong("continuar", v.codigo).commit()
            estado = EstadoDaAtualizacao.Pronta(v, arquivo, "Falta uma permissão, só na primeira vez: ligue \"Permitir desta fonte\" para o X-OS e volte. A instalação continua sozinha.")
            doAndroid.tentar(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contexto.packageName}")),
                "O Android não abriu a tela de permissão",
            )
            return
        }
        dados.edit().remove("continuar").commit()
        antesDeInstalar()
        estado = EstadoDaAtualizacao.Instalando(v)
        emInstalacao = v to arquivo
        escopo.launch {
            try {
                withContext(Dispatchers.IO) { entregarAoAndroid(arquivo) }
            } catch (e: IOException) {
                receberResposta("Não instalou. ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                receberResposta("Não instalou. O Android recusou o pedido.")
            }
        }
    }

    private var emInstalacao: Pair<VersaoNova, File>? = null

    /** Só chega aqui se não instalou: quando dá certo, o Android troca o aplicativo e este processo termina. */
    private fun receberResposta(motivo: String) {
        val (v, f) = emInstalacao ?: return
        // Não oferece de novo logo em seguida; o botão Instalar continua em Configurações.
        dispensar(v)
        estado = EstadoDaAtualizacao.Pronta(v, f, motivo)
    }

    private fun entregarAoAndroid(arquivo: File) {
        val instalador = contexto.packageManager.packageInstaller
        // Sobras de tentativas interrompidas.
        instalador.mySessions.forEach { runCatching { instalador.abandonSession(it.sessionId) } }
        val pedido = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(contexto.packageName)
            setSize(arquivo.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val numero = instalador.createSession(pedido)
        instalador.openSession(numero).use { sessao ->
            sessao.openWrite("X-OS.apk", 0, arquivo.length()).use { saida ->
                arquivo.inputStream().use { it.copyTo(saida) }
                sessao.fsync(saida)
            }
            // O Android precisa preencher a resposta, por isso MUTABLE. O destino é fixo e não é exportado.
            val mutavel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val resposta = PendingIntent.getBroadcast(contexto, numero, Intent(contexto, RespostaDaInstalacao::class.java), PendingIntent.FLAG_UPDATE_CURRENT or mutavel)
            sessao.commit(resposta.intentSender)
        }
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
        val pasta = File(contexto.cacheDir, "atualizacao")
        val f = File(pasta, "X-OS-${v.codigo}.apk")
        // Já baixado antes de o Android fechar o X-OS para dar a permissão: confere de novo e usa.
        if (f.length() == v.tamanho && resumo(f) == v.sha256) return f.also { conferirAplicativo(it, v) }
        pasta.deleteRecursively()
        pasta.mkdirs()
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
            conferirAplicativo(f, v)
            return f
        } catch (e: IOException) {
            f.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }

    private fun conferirAplicativo(f: File, v: VersaoNova) {
        @Suppress("DEPRECATION", "PackageManagerGetSignatures") // Alguns aparelhos só preenchem a forma antiga para arquivos.
        val info = contexto.packageManager.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES) ?: throw IOException("O arquivo não é um aplicativo")
        if (info.packageName != contexto.packageName || info.longVersionCode != v.codigo) throw IOException("O arquivo não é esta versão do X-OS")
        if (!mesmaOrigem(assinaturasAtuais(), assinaturasDe(info))) throw IOException("O arquivo não foi assinado por quem fez esta versão do X-OS")
    }

    private fun resumo(f: File): String {
        val conta = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { e ->
            val bloco = ByteArray(64 * 1024)
            while (true) { val n = e.read(bloco); if (n < 0) break; conta.update(bloco, 0, n) }
        }
        return conta.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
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

    private companion object {
        const val LIMITE = 200L * 1024 * 1024
        const val INTERVALO_MS = 60_000L
        const val UMA_HORA_MS = 3_600_000L
    }
}
