package io.github.reisalexsander814_crypto.cobalto

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import xos.nucleo.Historico
import xos.nucleo.Nivel
import xos.terminal.OuvinteDoTerminal
import xos.terminal.SessaoDeTerminal
import java.io.File

/** Sessões de terminal em abas de uma mesma janela. */
class GrupoDeTerminais {
    class Aba(val id: Int, val sessao: Result<SessaoDeTerminal>)

    val abas = mutableStateListOf<Aba>()
    var atual by mutableIntStateOf(0)
    val sessao: Result<SessaoDeTerminal>? get() = abas.getOrNull(atual)?.sessao
}

/** Shells de todas as janelas. Cada aba é outro processo do Android, encerrado junto com ela. */
class Terminais(
    private val contexto: Context,
    private val casa: File,
    private val historico: Historico,
    /** Chamado quando um shell começa ou termina. */
    private val aoMudar: () -> Unit,
) {
    val grupos = mutableStateMapOf<Int, GrupoDeTerminais>()
    val ativos: Int get() = grupos.values.sumOf { g -> g.abas.count { it.sessao.getOrNull()?.executando == true } }

    /** Texto de várias linhas esperando a confirmação antes de ir para um terminal. */
    var colagem by mutableStateOf<Pair<SessaoDeTerminal, String>?>(null)
    private var proximaAba = 1

    fun abrir(id: Int, pasta: File, comando: String? = null) {
        grupos[id] = GrupoDeTerminais()
        novaAba(id, pasta, comando)
    }

    fun novaAba(id: Int, pasta: File, comando: String? = null) {
        val grupo = grupos[id] ?: return
        val aba = proximaAba++
        // Falha ao carregar o código nativo é Error, não Exception; não pode derrubar o desktop.
        val sessao = runCatching {
            SessaoDeTerminal(casa, pasta, contexto.cacheDir, ouvinte(id, aba)).apply {
                iniciar()
                comando?.let { escrever(it + "\r") }
            }
        }.onFailure { historico.registrar(Nivel.ERRO, "Terminal", "Não abriu: $it") }
            .onSuccess { historico.registrar(Nivel.INFO, "Terminal", "Shell iniciado (processo ${it.pid})") }
        grupo.abas += GrupoDeTerminais.Aba(aba, sessao)
        grupo.atual = grupo.abas.lastIndex
        aoMudar()
    }

    /** Falso quando é a última aba: nesse caso, quem chama fecha a janela. */
    fun fecharAba(id: Int, indice: Int): Boolean {
        val g = grupos[id] ?: return true
        if (g.abas.size == 1) return false
        g.abas.removeAt(indice).sessao.getOrNull()?.encerrar()
        g.atual = (if (indice < g.atual) g.atual - 1 else g.atual).coerceAtMost(g.abas.lastIndex)
        aoMudar()
        return true
    }

    fun fechar(id: Int) { grupos.remove(id)?.abas?.forEach { it.sessao.getOrNull()?.encerrar() } }

    fun encerrarTodos() {
        grupos.values.forEach { g -> g.abas.forEach { it.sessao.getOrNull()?.encerrar() } }
        grupos.clear()
    }

    private fun ouvinte(id: Int, aba: Int) = object : OuvinteDoTerminal {
        private val transferencia = contexto.getSystemService(ClipboardManager::class.java)

        override fun aoTerminar(codigo: Int) {
            // Fechar a janela já encerra o shell; só interessa quando ele termina sozinho.
            if (grupos[id]?.abas?.any { it.id == aba } == true) {
                historico.registrar(Nivel.INFO, "Terminal", "Shell terminou com código $codigo")
                aoMudar()
            }
        }

        override fun aoCopiar(texto: String) = transferencia.setPrimaryClip(ClipData.newPlainText("Terminal", texto))

        /** Texto com quebra de linha executaria comandos na hora; nesse caso, mostra antes de colar. */
        override fun aoPedirColagem(): String? {
            val texto = transferencia.primaryClip?.getItemAt(0)?.coerceToText(contexto)?.toString() ?: return null
            if ('\n' !in texto.trimEnd('\n') && !texto.endsWith('\n')) return texto
            colagem = grupos[id]?.abas?.find { it.id == aba }?.sessao?.getOrNull()?.let { it to texto }
            return null
        }
    }
}
