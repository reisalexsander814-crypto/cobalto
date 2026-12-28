package io.github.reisalexsander814_crypto.cobalto

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import xos.arquivos.Explorador
import xos.janelas.Area
import xos.janelas.EstadoDasJanelas
import xos.nucleo.Nivel
import xos.nucleo.entreAspas
import xos.terminal.OuvinteDoTerminal
import xos.terminal.SessaoDeTerminal
import java.io.File

/** Só entram aqui programas que funcionam. O que está em desenvolvimento fica em docs/plano.md. */
enum class Programa(
    val titulo: String,
    val descricao: String,
    @param:DrawableRes val icone: Int,
    val usaTeclado: Boolean = false,
) {
    TERMINAL("Terminal", "Shell real do Android", R.drawable.ic_terminal, usaTeclado = true),
    ARQUIVOS("Arquivos", "Pastas e arquivos do X-OS", R.drawable.ic_arquivos),
    EDITOR("Editor", "Textos, scripts e código", R.drawable.ic_editor, usaTeclado = true),
    MONITOR("Monitor", "Memória, bateria, rede e sensores", R.drawable.ic_monitor),
    PROCESSOS("Processos", "O que o X-OS está executando", R.drawable.ic_processos),
    HISTORICO("Histórico", "Eventos e falhas registrados", R.drawable.ic_historico),
    CONFIGURACOES("Configurações", "Preferências e permissões", R.drawable.ic_configuracoes),
}

/** Texto aberto em uma janela do editor. */
class Documento(arquivo: File?, texto: String) {
    var arquivo by mutableStateOf(arquivo)
    var texto by mutableStateOf(texto)
    var salvo by mutableStateOf(texto)
    val alterado: Boolean get() = texto != salvo
}

/**
 * Dono do estado do desktop. Vive mais que a tela, por isso janelas, shells e textos continuam
 * iguais quando o celular gira ou a pessoa atende uma ligação.
 */
class Sistema(app: Application) : AndroidViewModel(app) {
    val historico = (app as XosApp).historico
    val configuracoes = Configuracoes(app)
    val explorador = Explorador(File(app.filesDir, "home"))

    var janelas by mutableStateOf(EstadoDasJanelas())
        private set
    var area = Area(360f, 640f)

    /** Muda a cada operação em arquivos, para que as janelas abertas se atualizem. */
    var versaoDosArquivos by mutableIntStateOf(0)
        private set

    val terminais = mutableStateMapOf<Int, Result<SessaoDeTerminal>>()
    val documentos = mutableStateMapOf<Int, Documento>()

    fun abrir(programa: Programa) {
        when (programa) {
            Programa.TERMINAL -> abrirTerminal()
            Programa.EDITOR -> abrirDocumento(Documento(null, ""), "Sem título")
            Programa.ARQUIVOS -> novaJanela(programa)
            else -> {
                // Estes mostram sempre a mesma coisa: uma janela basta.
                val aberta = janelas.janelas.find { it.programa == programa.name }
                if (aberta != null) janelas = janelas.focar(aberta.id) else novaJanela(programa)
            }
        }
    }

    fun abrirTerminal(pasta: File = explorador.raiz, comando: String? = null) {
        val id = novaJanela(Programa.TERMINAL)
        // Falha ao carregar o código nativo é Error, não Exception; não pode derrubar o desktop.
        terminais[id] = runCatching {
            SessaoDeTerminal(explorador.raiz, pasta, getApplication<Application>().cacheDir, ouvinte(id)).apply {
                iniciar()
                comando?.let { escrever(it + "\r") }
            }
        }.onFailure { historico.registrar(Nivel.ERRO, "Terminal", "Não abriu: $it") }
            .onSuccess { historico.registrar(Nivel.INFO, "Terminal", "Shell iniciado (processo ${it.pid})") }
    }

    fun abrirArquivoNoEditor(arquivo: File) {
        val aberto = documentos.entries.find { it.value.arquivo == arquivo }
        if (aberto != null) janelas = janelas.focar(aberto.key)
        else abrirDocumento(Documento(arquivo, explorador.lerTexto(arquivo)), arquivo.name)
    }

    fun salvar(id: Int, comoNome: String? = null) {
        val d = documentos[id] ?: return
        val destino = d.arquivo ?: explorador.criarArquivo(explorador.raiz, comoNome ?: return)
        val texto = d.texto
        explorador.salvarTexto(destino, texto)
        d.arquivo = destino
        d.salvo = texto
        janelas = janelas.renomear(id, destino.name)
        avisarMudancaNosArquivos()
    }

    fun executar(id: Int) {
        val arquivo = documentos[id]?.arquivo ?: return
        abrirTerminal(arquivo.parentFile ?: explorador.raiz, "sh ${entreAspas(arquivo.path)}")
    }

    fun avisarMudancaNosArquivos() { versaoDosArquivos++ }

    fun focar(id: Int) { janelas = janelas.focar(id) }
    fun minimizar(id: Int) { janelas = janelas.minimizar(id) }
    fun alternarMaximizada(id: Int) { janelas = janelas.alternarMaximizada(id) }
    fun alternarPelaBarra(id: Int) { janelas = janelas.alternarPelaBarra(id) }
    fun mover(id: Int, dx: Float, dy: Float) { janelas = janelas.mover(id, dx, dy, area) }
    fun redimensionar(id: Int, dl: Float, da: Float) { janelas = janelas.redimensionar(id, dl, da, area) }

    fun fechar(id: Int) {
        terminais.remove(id)?.getOrNull()?.encerrar()
        documentos.remove(id)
        janelas = janelas.fechar(id)
    }

    /** Chamado ao sair. Texto não salvo vira rascunho, para o toque em Sair ser imediato e seguro. */
    fun encerrarTudo() {
        documentos.values.filter { it.alterado }.forEach { d ->
            runCatching {
                val pasta = File(explorador.raiz, "Rascunhos").apply { mkdirs() }
                val nome = explorador.nomeLivre(pasta, d.arquivo?.name ?: "Sem título.txt")
                explorador.salvarTexto(explorador.criarArquivo(pasta, nome), d.texto)
                historico.registrar(Nivel.AVISO, "Editor", "Texto não salvo guardado em Rascunhos/$nome")
            }.onFailure { historico.registrar(Nivel.ERRO, "Editor", "Rascunho não foi guardado: ${it.message}") }
        }
        documentos.clear()
        terminais.values.forEach { it.getOrNull()?.encerrar() }
        terminais.clear()
        janelas = EstadoDasJanelas()
    }

    override fun onCleared() = encerrarTudo()

    private fun abrirDocumento(d: Documento, titulo: String) {
        documentos[novaJanela(Programa.EDITOR, titulo)] = d
    }

    private fun novaJanela(programa: Programa, titulo: String = programa.titulo): Int {
        janelas = janelas.abrir(programa.name, titulo, area)
        return janelas.proximoId - 1
    }

    private fun ouvinte(id: Int) = object : OuvinteDoTerminal {
        private val transferencia = getApplication<Application>().getSystemService(ClipboardManager::class.java)

        override fun aoTerminar(codigo: Int) {
            // Fechar a janela já encerra o shell; só interessa quando ele termina sozinho.
            if (id in terminais) {
                historico.registrar(Nivel.INFO, "Terminal", "Shell terminou com código $codigo")
                janelas = janelas.renomear(id, "Terminal (encerrado)")
            }
        }

        override fun aoCopiar(texto: String) =
            transferencia.setPrimaryClip(ClipData.newPlainText("Terminal", texto))

        override fun aoPedirColagem() =
            transferencia.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
    }
}

/** Preferências guardadas no aparelho. */
class Configuracoes(contexto: Context) {
    private val dados = contexto.getSharedPreferences("configuracoes", Context.MODE_PRIVATE)

    private var fonte by mutableIntStateOf(dados.getInt("fonteDoTerminal", 12))
    private var ligada by mutableStateOf(dados.getBoolean("manterTelaLigada", false))

    var fonteDoTerminal: Int
        get() = fonte
        set(valor) {
            fonte = valor.coerceIn(FONTES)
            dados.edit().putInt("fonteDoTerminal", fonte).apply()
        }

    var manterTelaLigada: Boolean
        get() = ligada
        set(valor) {
            ligada = valor
            dados.edit().putBoolean("manterTelaLigada", valor).apply()
        }

    companion object { val FONTES = 8..24 }
}
