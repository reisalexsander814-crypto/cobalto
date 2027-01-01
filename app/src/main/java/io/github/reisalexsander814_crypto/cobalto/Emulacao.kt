package io.github.reisalexsander814_crypto.cobalto

import android.app.ApplicationExitInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class EtapaDoPreparo(val titulo: String) {
    MOTOR("Baixar o emulador"), INSTALAR("Instalar no Android"), SISTEMA("Preparar o sistema"), PROTON("Baixar o Proton, que roda os programas"), AMBIENTE("Criar o Windows virtual para este celular"),
}

sealed interface EstadoDaEmulacao {
    /** Ainda não se perguntou ao Android. */
    data object Olhando : EstadoDaEmulacao
    data class Falta(val atualizar: Boolean, val motivo: String? = null) : EstadoDaEmulacao
    data class Preparando(val etapa: EtapaDoPreparo, val fracao: Float?, val recado: String? = null) : EstadoDaEmulacao
    data object Pronta : EstadoDaEmulacao
}

/** O que o motor respondeu. [ambiente] 0 quer dizer que o Windows virtual ainda não existe. */
private data class Resposta(val ativo: Boolean, val fase: String, val fracao: Float, val erro: String?, val ambiente: Int, val tentativas: Int)

/**
 * Conduz a emulação do começo ao fim com um toque: baixa o motor, instala, e pede a ele que prepare o sistema, o
 * Proton e um ambiente ajustado ao aparelho. O motor é uma peça separada porque o Android só deixa rodar programas
 * do Windows em aplicativos com uma regra antiga; por isso ele também pode ser removido sem mexer no X-OS.
 */
class Emulacao(private val contexto: Context, private val escopo: CoroutineScope, val motor: InstaladorDoMotor, private val doAndroid: AplicativosDoAndroid, private val aoMudar: () -> Unit) {
    private val dados = contexto.getSharedPreferences("emulacao", Context.MODE_PRIVATE)
    var estado by mutableStateOf<EstadoDaEmulacao>(EstadoDaEmulacao.Olhando)
        private set
    var ambiente by mutableIntStateOf(0)
        private set
    /** Por que o emulador fechou sozinho da última vez. Nulo quando a saída foi normal. */
    var fechouSozinho by mutableStateOf<String?>(null)
        private set
    private var tarefa: Job? = null
    private var instalacao: CompletableDeferred<String?>? = null
    val ativa: Boolean get() = tarefa?.isActive == true

    /** A tela do X-OS que está aberta, de onde os programas são abertos. */
    var tela: Context? = null

    init {
        RespostaDaInstalacao.ouvintes[PACOTE] = { fim, texto ->
            when (fim) {
                FimDaInstalacao.INSTALOU -> instalacao?.complete(null)
                FimDaInstalacao.FALHOU -> instalacao?.complete(texto)
                FimDaInstalacao.ESPERANDO -> if (instalacao?.isActive == true) estado = EstadoDaEmulacao.Preparando(EtapaDoPreparo.INSTALAR, null, "Confirme na tela do Android.")
            }
        }
    }

    private fun versaoInstalada(): Long = runCatching { contexto.packageManager.getPackageInfo(PACOTE, 0).longVersionCode }.getOrDefault(0)
    private fun apkInstalado(): File? = runCatching { File(contexto.packageManager.getApplicationInfo(PACOTE, 0).sourceDir) }.getOrNull()

    /** O remendo só serve a quem tem o motor anterior. */
    fun aBaixar(): Long = motor.fonte.let { it.remendoPara(apkInstalado())?.tamanho ?: it.tamanho }

    /** Espaço que o preparo ainda vai usar: o arquivo, a instalação e o que o motor abre dentro dele. */
    fun aOcupar(): Long = if (versaoInstalada() > 0) 3_500_000_000 else 4_500_000_000

    /** Ao abrir a janela e ao voltar para o X-OS. */
    fun olhar() {
        if (ativa) return
        comecar {
            if (dados.getBoolean("continuar", false) && contexto.packageManager.canRequestPackageInstalls()) return@comecar conduzir()
            val v = withContext(Dispatchers.IO) { versaoInstalada() }
            if (v < VERSAO) {
                ambiente = 0
                val motivo = (estado as? EstadoDaEmulacao.Falta)?.motivo
                estado = EstadoDaEmulacao.Falta(v > 0, motivo)
                return@comecar
            }
            motor.limpar()
            val r = perguntar()
            when {
                r?.ativo == true -> tentar { acompanhar() }
                r != null && r.ambiente > 0 -> { ambiente = r.ambiente; estado = EstadoDaEmulacao.Pronta; fechouSozinho = withContext(Dispatchers.IO) { lerFechamento() } }
                else -> { ambiente = 0; estado = EstadoDaEmulacao.Falta(true, r?.erro ?: (estado as? EstadoDaEmulacao.Falta)?.motivo) }
            }
        }
    }

    fun preparar() {
        if (ativa) return
        comecar { conduzir() }
    }

    private fun comecar(trabalho: suspend () -> Unit) {
        val t = escopo.launch { trabalho() }
        tarefa = t
        // Só depois de terminar: é quando [ativa] já responde não, e o serviço em segundo plano pode parar.
        t.invokeOnCompletion { escopo.launch { aoMudar() } }
    }

    fun parar() {
        motor.interromper()
        tarefa?.cancel()
        estado = EstadoDaEmulacao.Falta(false)
        aoMudar()
    }

    private suspend fun conduzir() = tentar {
        if (withContext(Dispatchers.IO) { versaoInstalada() } < VERSAO) {
            estado = EstadoDaEmulacao.Preparando(EtapaDoPreparo.MOTOR, null)
            aoMudar()
            val f = motor.obter(withContext(Dispatchers.IO) { apkInstalado() })
            if (!contexto.packageManager.canRequestPackageInstalls()) {
                // O Android pode fechar o X-OS ao dar a permissão; na volta, segue daqui.
                dados.edit().putBoolean("continuar", true).commit()
                doAndroid.tentar(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contexto.packageName}")), "O Android não abriu a tela de permissão")
                throw IOException("Falta uma permissão, só na primeira vez: ligue \"Permitir desta fonte\" para o X-OS e volte. Continua sozinho.")
            }
            dados.edit().remove("continuar").commit()
            estado = EstadoDaEmulacao.Preparando(EtapaDoPreparo.INSTALAR, null)
            val fim = CompletableDeferred<String?>().also { instalacao = it }
            withContext(Dispatchers.IO) { instalarPacote(contexto, f, PACOTE) }
            fim.await()?.let { throw IOException(it) }
            motor.limpar()
        }
        dados.edit().remove("continuar").apply()
        val antes = perguntar()
        if ((antes?.ambiente ?: 0) == 0) {
            estado = EstadoDaEmulacao.Preparando(EtapaDoPreparo.SISTEMA, null, "Se o Android perguntar, permita o acesso aos arquivos.")
            if (!abrir("com.winlator.cmod.xos.PrepararActivity")) throw IOException("O emulador não respondeu. Abra o X-OS e tente de novo.")
        }
        acompanhar(antes?.tentativas ?: 0)
    }

    /** O motor trabalha sozinho; aqui só se mostra como vai. */
    private suspend fun acompanhar(tentativasAntes: Int = -1) {
        val inicio = SystemClock.elapsedRealtime()
        var comecou = false
        var mudo = 0
        while (true) {
            val r = perguntar()
            if (r == null) { if (++mudo > 20) throw IOException("O emulador parou de responder. Tente de novo.") } else {
                mudo = 0
                if (r.tentativas > tentativasAntes) comecou = true
                if (r.ambiente > 0 && !r.ativo) { ambiente = r.ambiente; estado = EstadoDaEmulacao.Pronta; return }
                if (r.ativo) {
                    comecou = true
                    val (etapa, medida) = when (r.fase) {
                        "sistema" -> EtapaDoPreparo.SISTEMA to true
                        "proton" -> EtapaDoPreparo.PROTON to true
                        "instalando_proton" -> EtapaDoPreparo.PROTON to false
                        else -> EtapaDoPreparo.AMBIENTE to false
                    }
                    estado = EstadoDaEmulacao.Preparando(etapa, r.fracao.takeIf { medida })
                } else if (r.erro != null && comecou) throw IOException(r.erro)
                // Fechado pelo Android no meio, ou a pergunta de permissão ainda está na tela.
                else if (comecou || SystemClock.elapsedRealtime() - inicio > 120_000) throw IOException(r.erro ?: "O preparo parou no meio. Toque de novo para continuar.")
            }
            delay(700)
        }
    }

    private suspend fun tentar(acao: suspend () -> Unit) {
        try {
            acao()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            falhar(e.message)
        } catch (e: SecurityException) {
            falhar("O Android recusou o pedido.")
        } finally {
            instalacao = null
        }
    }

    private fun falhar(motivo: String?) { estado = EstadoDaEmulacao.Falta(versaoInstalada() > 0, motivo ?: "Não deu certo. Tente de novo.") }

    private fun chamar(metodo: String): Bundle? = runCatching { contexto.contentResolver.call(Uri.parse("content://$PACOTE.ponte"), metodo, null, null) }.getOrNull()

    private suspend fun perguntar(): Resposta? = withContext(Dispatchers.IO) {
        chamar("estado")?.let { Resposta(it.getBoolean("ativo"), it.getString("fase").orEmpty(), it.getFloat("fracao"), it.getString("erro"), it.getInt("ambiente"), it.getInt("tentativas")) }
    }

    private fun lerFechamento(): String? = chamar("fim")?.let { b ->
        val doAndroid = when (b.getInt("motivo")) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> "faltou memória no celular"
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "o emulador travou"
            ApplicationExitInfo.REASON_ANR -> "o emulador parou de responder"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "o Android achou que ele gastava demais"
            ApplicationExitInfo.REASON_SIGNALED, ApplicationExitInfo.REASON_OTHER, ApplicationExitInfo.REASON_FREEZER -> "o Android encerrou o emulador"
            else -> null
        }?.let { m -> m + b.getString("detalhe")?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty() }
        // 9 é o sinal com que o Android mata um processo; 137 é o mesmo sinal visto de dentro.
        val doWine = if (b.getInt("wine_estado") and 0x7F == 9 || b.getInt("wine_estado") == 137) "o Android encerrou o programa por baixo" else null
        if (b.getLong("wine_quando") > b.getLong("quando") - 10_000 && doWine != null) doWine else doAndroid
    }

    /** A página do emulador nas configurações do Android, onde se tira a restrição de bateria. */
    fun abrirBateria() = doAndroid.tentar(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$PACOTE")), "O Android não abriu a página do emulador")

    /** Programas que a pessoa instalou dentro do Windows virtual. Chamar fora da linha principal. */
    fun instalados(): List<Triple<String, String, Int>> {
        val b = if (versaoInstalada() >= VERSAO) chamar("programas") else null
        val nomes = b?.getStringArrayList("nomes") ?: return emptyList()
        val caminhos = b.getStringArrayList("caminhos") ?: return emptyList()
        val ambientes = b.getIntegerArrayList("ambientes") ?: return emptyList()
        return nomes.indices.mapNotNull { i -> Triple(nomes[i], caminhos.getOrNull(i) ?: return@mapNotNull null, ambientes.getOrNull(i) ?: return@mapNotNull null) }
    }

    /** [programa] nulo abre a área de trabalho do Windows virtual. */
    fun abrirPrograma(programa: String?, nome: String, onde: Int = ambiente): Boolean = onde > 0 && abrir("com.winlator.cmod.XServerDisplayActivity") {
        putExtra("container_id", onde)
        if (programa != null) putExtra("shortcut_path", programa).putExtra("shortcut_name", nome)
    }

    /** Os ajustes do próprio emulador, por cima do X-OS. Ninguém precisa passar por aqui para usar. */
    fun abrirAjustes() = abrir("com.winlator.cmod.MainActivity")

    /** O Android pede a confirmação. O X-OS continua como está. */
    fun remover() = doAndroid.tentar(Intent(Intent.ACTION_DELETE, Uri.parse("package:$PACOTE")), "O Android não abriu a remoção")

    private fun abrir(classe: String, mais: Intent.() -> Unit = {}): Boolean {
        val de = tela ?: return false
        return try {
            // O programa abre em uma tarefa só dele, definida no motor, e ao fechar volta para o X-OS. Os ajustes ficam por cima do X-OS.
            de.startActivity(Intent().setComponent(ComponentName(PACOTE, classe)).apply(mais))
            true
        } catch (e: RuntimeException) {
            false
        }
    }

    companion object {
        const val PACOTE = "io.xos.pc"
        /** A que continua aberta quando a pessoa troca de aplicativo. */
        const val VERSAO = 4L
        val ARM64: Boolean get() = "arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS
    }
}
