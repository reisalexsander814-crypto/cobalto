package io.github.reisalexsander814_crypto.cobalto

import android.content.ComponentName
import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File

enum class Categoria(val titulo: String) { ACESSORIOS("Acessórios"), INTERNET("Internet"), MULTIMIDIA("Multimídia"), SISTEMA("Sistema") }

/** Só entram aqui programas que funcionam. O que está em desenvolvimento fica em docs/arquitetura.md. */
enum class Programa(
    val titulo: String,
    @param:DrawableRes val icone: Int,
    val categoria: Categoria,
    /** Mantém o teclado aberto ao vir para a frente. Nos outros, ele abre só ao tocar em um campo. */
    val usaTeclado: Boolean = false,
    /** Mostra sempre a mesma coisa, então uma janela basta. */
    val unico: Boolean = false,
) {
    ARQUIVOS("Explorador", R.drawable.pc_explorador, Categoria.ACESSORIOS),
    NAVEGADOR("Navegador", R.drawable.pc_navegador, Categoria.INTERNET, usaTeclado = true),
    TERMINAL("Terminal", R.drawable.pc_terminal, Categoria.SISTEMA, usaTeclado = true),
    EDITOR("Editor", R.drawable.pc_editor, Categoria.ACESSORIOS, usaTeclado = true),
    DOWNLOADS("Downloads", R.drawable.pc_downloads, Categoria.INTERNET, unico = true),
    VISUALIZADOR("Visualizador", R.drawable.pc_visualizador, Categoria.MULTIMIDIA),
    MIDIA("Reprodutor", R.drawable.pc_midia, Categoria.MULTIMIDIA),
    CALCULADORA("Calculadora", R.drawable.pc_calculadora, Categoria.ACESSORIOS),
    APLICATIVOS("Aplicativos", R.drawable.pc_aplicativos, Categoria.SISTEMA, unico = true),
    MONITOR("Desempenho", R.drawable.pc_monitor, Categoria.SISTEMA, unico = true),
    PROCESSOS("Processos", R.drawable.pc_processos, Categoria.SISTEMA, unico = true),
    JOGOS("Jogos", R.drawable.pc_jogos, Categoria.MULTIMIDIA, unico = true),
    DIAGNOSTICO("Análise do aparelho", R.drawable.pc_diagnostico, Categoria.SISTEMA, unico = true),
    PERIFERICOS("Periféricos", R.drawable.pc_perifericos, Categoria.SISTEMA, unico = true),
    TESTES("Testes do aparelho", R.drawable.pc_testes, Categoria.SISTEMA, unico = true),
    WINDOWS("Programas do Windows", R.drawable.pc_windows, Categoria.SISTEMA, unico = true),
    LINUX("Linux pelo Termux", R.drawable.pc_linux, Categoria.SISTEMA, unico = true),
    HISTORICO("Histórico", R.drawable.pc_historico, Categoria.SISTEMA, unico = true),
    CONFIGURACOES("Configurações", R.drawable.pc_configuracoes, Categoria.SISTEMA, unico = true),
}

/** Lugares fixos do computador. Os que têm [pasta] ficam na pasta pessoal do X-OS. */
enum class Local(val chave: String, val titulo: String, @param:DrawableRes val icone: Int, val pasta: String? = null) {
    COMPUTADOR("@pc", "Este Computador", R.drawable.pc_pc),
    LIXEIRA("@lixeira", "Lixeira", R.drawable.pc_lixeira),
    MESA("@mesa", "Área de Trabalho", R.drawable.pc_pasta, "Área de Trabalho"),
    DOWNLOADS("@downloads", "Downloads", R.drawable.pc_pasta_downloads, "Downloads"),
    DOCUMENTOS("@documentos", "Documentos", R.drawable.pc_pasta_documentos, "Documentos"),
    IMAGENS("@imagens", "Imagens", R.drawable.pc_pasta_imagens, "Imagens"),
    VIDEOS("@videos", "Vídeos", R.drawable.pc_pasta_videos, "Vídeos"),
    MUSICAS("@musicas", "Músicas", R.drawable.pc_pasta_musica, "Músicas"),
}

/** Páginas em abas de uma mesma janela do navegador. */
class GrupoDePaginas {
    val abas = mutableStateListOf<AbaDoNavegador>()
    var atual by mutableIntStateOf(0)
    val pagina: AbaDoNavegador? get() = abas.getOrNull(atual)
}

/** Texto aberto em uma janela do editor. */
class Documento(arquivo: File?, texto: String, salvo: String = texto) {
    var arquivo by mutableStateOf(arquivo)
    var texto by mutableStateOf(texto)
    var salvo by mutableStateOf(salvo)
    val alterado: Boolean get() = texto != salvo
}

data class AppInstalado(val componente: ComponentName, val nome: String, val icone: ImageBitmap?, val doSistema: Boolean, val jogo: Boolean = false) {
    val pacote: String get() = componente.packageName
    val chave: String get() = componente.flattenToString()
}

/** Itens esperando para serem colados. */
data class Transferencia(val arquivos: List<File>, val recortar: Boolean)

data class Aviso(val id: Int, val titulo: String, val texto: String, val instante: Long, val aoTocar: (() -> Unit)? = null)

enum class Painel { MENU, RAPIDO, AGENDA }
