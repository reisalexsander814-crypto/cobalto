package io.github.reisalexsander814_crypto.cobalto

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import xos.nucleo.AmbienteDeComandos
import xos.nucleo.Comando
import xos.nucleo.ResultadoDoComando
import xos.nucleo.Situacao
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fala com o Termux pelo mecanismo oficial dele (RUN_COMMAND). O X-OS só envia comandos escritos aqui
 * dentro ou pedidos pela pessoa na tela; nada que venha de páginas, arquivos ou outros aplicativos.
 */
class Termux(private val contexto: Context) : AmbienteDeComandos {
    override val nome = "Termux"

    override fun situacao(): Situacao = when {
        runCatching { contexto.packageManager.getApplicationInfo(PACOTE, 0) }.isFailure -> Situacao.NAO_INSTALADO
        contexto.checkSelfPermission(PERMISSAO) != PackageManager.PERMISSION_GRANTED -> Situacao.FALTA_PERMISSAO
        else -> Situacao.PRONTO
    }

    /** Roda sem abrir o Termux e espera a resposta. O comando não é interrompido se o tempo de espera acabar. */
    override suspend fun executar(comando: Comando): ResultadoDoComando {
        when (situacao()) {
            Situacao.NAO_INSTALADO -> return falha("O Termux não está instalado")
            Situacao.FALTA_PERMISSAO -> return falha("Falta a permissão para usar o Termux")
            Situacao.PRONTO -> Unit
        }
        val numero = proximo.incrementAndGet()
        val resposta = CompletableDeferred<ResultadoDoComando>()
        esperando[numero] = resposta
        return try {
            // Precisa ser mutável: é o Termux que coloca o resultado. O destino é fixo e só aceita uma entrega.
            val volta = PendingIntent.getBroadcast(
                contexto, numero, Intent(contexto, RespostaDoTermux::class.java).putExtra(NUMERO, numero),
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_MUTABLE,
            )
            contexto.startService(pedido(comando).putExtra("$PACOTE.RUN_COMMAND_BACKGROUND", true).putExtra("$PACOTE.RUN_COMMAND_PENDING_INTENT", volta))
                ?: return falha("O Termux não respondeu")
            withTimeoutOrNull(ESPERA_MS) { resposta.await() } ?: falha("O Termux não respondeu em ${ESPERA_MS / 1000} segundos")
        } catch (e: RuntimeException) { // SecurityException ou recusa do Android em iniciar o serviço.
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            falha("O Android não deixou falar com o Termux: ${e.message}")
        } finally {
            esperando.remove(numero)
        }
    }

    /** Abre uma sessão visível no Termux. É ele quem mostra o espaço necessário e pede a confirmação. */
    fun abrirSessao(comando: Comando): Boolean = situacao() == Situacao.PRONTO && runCatching {
        contexto.startService(pedido(comando).putExtra("$PACOTE.RUN_COMMAND_SESSION_ACTION", "0"))
        abrirAplicativo()
    }.getOrDefault(false)

    fun abrirAplicativo(): Boolean = runCatching {
        contexto.startActivity(contexto.packageManager.getLaunchIntentForPackage(PACOTE)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    private fun pedido(c: Comando) = Intent("$PACOTE.RUN_COMMAND").setClassName(PACOTE, "$PACOTE.app.RunCommandService")
        .putExtra("$PACOTE.RUN_COMMAND_PATH", c.programa)
        .putExtra("$PACOTE.RUN_COMMAND_ARGUMENTS", c.argumentos.toTypedArray())
        .apply { c.entrada?.let { putExtra("$PACOTE.RUN_COMMAND_STDIN", it) } }

    private fun falha(motivo: String) = ResultadoDoComando("", "", null, motivo)

    companion object {
        const val PACOTE = "com.termux"
        const val PERMISSAO = "com.termux.permission.RUN_COMMAND"
        const val PROGRAMAS = "/data/data/com.termux/files/usr/bin"
        /** O que a pessoa cola uma vez no Termux para aceitar comandos de fora. */
        const val LIBERAR = "mkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties"
        private const val NUMERO = "numero"
        private const val ESPERA_MS = 20_000L
        private val proximo = AtomicInteger()
        private val esperando = ConcurrentHashMap<Int, CompletableDeferred<ResultadoDoComando>>()

        internal fun receber(i: Intent) { esperando[i.getIntExtra(NUMERO, -1)]?.complete(interpretar(i.getBundleExtra("result"))) }

        internal fun interpretar(r: Bundle?): ResultadoDoComando {
            if (r == null) return ResultadoDoComando("", "", null, "O Termux respondeu sem resultado")
            val saida = r.getString("stdout").orEmpty()
            val erro = r.getString("stderr").orEmpty()
            // -1 é o sucesso interno do Termux; qualquer outro valor quer dizer que o comando não rodou.
            val falha = r.getString("errmsg")?.takeIf { it.isNotBlank() && r.getInt("err", -1) != -1 }
            fun original(chave: String) = r.getString("${chave}_original_length")?.toIntOrNull() ?: 0
            return ResultadoDoComando(
                saida, erro, r.getInt("exitCode", -1).takeIf { falha == null && r.containsKey("exitCode") }, falha,
                cortada = original("stdout") > saida.length || original("stderr") > erro.length,
            )
        }
    }
}

/** Não é exportado: só o próprio X-OS, pelo pedido que entregou ao Termux, chega aqui. */
class RespostaDoTermux : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intencao: Intent) = Termux.receber(intencao)
}
