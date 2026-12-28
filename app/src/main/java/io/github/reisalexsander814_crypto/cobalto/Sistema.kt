package io.github.reisalexsander814_crypto.cobalto

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.Explorador
import xos.arquivos.Lixeira
import xos.janelas.Area
import xos.janelas.Encaixe
import xos.janelas.EstadoDasJanelas
import xos.janelas.Janela
import xos.janelas.gravar
import xos.janelas.lerJanelas
import xos.nucleo.GrupoDeLeituras
import xos.nucleo.Leitura
import xos.nucleo.Nivel
import xos.nucleo.PAGINA_INICIAL
import xos.nucleo.entreAspas
import xos.terminal.OuvinteDoTerminal
import xos.terminal.SessaoDeTerminal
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

/** Sessões de terminal em abas de uma mesma janela. */
class GrupoDeTerminais {
    class Aba(val id: Int, val sessao: Result<SessaoDeTerminal>)

    val abas = mutableStateListOf<Aba>()
    var atual by mutableIntStateOf(0)
    val sessao: Result<SessaoDeTerminal>? get() = abas.getOrNull(atual)?.sessao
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

data class AppInstalado(val componente: ComponentName, val nome: String, val icone: ImageBitmap?, val doSistema: Boolean) {
    val pacote: String get() = componente.packageName
    val chave: String get() = componente.flattenToString()
}

/** Itens esperando para serem colados. */
data class Transferencia(val arquivos: List<File>, val recortar: Boolean)

data class Aviso(val id: Int, val titulo: String, val texto: String, val instante: Long, val aoTocar: (() -> Unit)? = null)

enum class Painel { MENU, RAPIDO, AGENDA }

/**
 * Dono do estado do desktop. Vive mais que a tela, por isso janelas, shells e textos continuam
 * iguais quando a pessoa atende uma ligação ou a tela é recriada.
 */
class Sistema(app: Application) : AndroidViewModel(app) {
    private val contexto: Context get() = getApplication()
    val historico = (app as XosApp).historico
    val configuracoes = Configuracoes(app)

    @Suppress("DEPRECATION") // Continua sendo o caminho certo com a permissão de acesso a todos os arquivos.
    val memoriaDoCelular: File = Environment.getExternalStorageDirectory()
    val explorador = Explorador(File(app.filesDir, "home"), listOf(memoriaDoCelular))

    var janelas by mutableStateOf(EstadoDasJanelas())
        private set
    var area = Area(360f, 640f)
    var painel by mutableStateOf<Painel?>(null)

    /** Janela com texto não salvo que a pessoa tentou fechar. */
    var confirmandoFechar by mutableStateOf<Int?>(null)

    var confirmandoEsvaziar by mutableStateOf(false)

    /** Categoria aberta nas Configurações. */
    var categoria by mutableStateOf("SISTEMA")

    /** Texto de várias linhas esperando a confirmação antes de ir para um terminal. */
    var colagem by mutableStateOf<Pair<SessaoDeTerminal, String>?>(null)

    /** Muda a cada operação em arquivos, para que as janelas abertas se atualizem. */
    var versaoDosArquivos by mutableIntStateOf(0)
        private set

    /** Recortados ou copiados no explorador, comuns a todas as janelas. */
    var transferencia by mutableStateOf<Transferencia?>(null)

    /** Mostra todas as janelas em miniatura. */
    var visaoGeral by mutableStateOf(false)

    val terminais = mutableStateMapOf<Int, GrupoDeTerminais>()
    val documentos = mutableStateMapOf<Int, Documento>()
    val paginas = mutableStateMapOf<Int, GrupoDePaginas>()
    val web = DadosDoNavegador(app)
    val reprodutores = mutableStateMapOf<Int, Reprodutor>()
    val downloads = GerenciadorDeDownloads(viewModelScope, explorador, ::aoMudarDownload)

    val avisos = mutableStateListOf<Aviso>()
    var avisosNovos by mutableIntStateOf(0)
    private var proximoAviso = 1
    private var proximoTerminal = 1

    var aplicativos by mutableStateOf<List<AppInstalado>>(emptyList())
        private set

    private val sessao = SessaoSalva(File(app.filesDir, "sessao"))

    init {
        Local.entries.forEach { l -> l.pasta?.let { File(explorador.raiz, it).mkdirs() } }
        recuperarSessao()
    }

    // region Janelas

    fun abrir(programa: Programa) {
        painel = null
        lembrar(programa.name)
        val aberta = if (programa.unico) janelas.janelas.find { it.programa == programa.name } else null
        when {
            aberta != null -> focar(aberta.id)
            programa == Programa.TERMINAL -> abrirTerminal()
            programa == Programa.EDITOR -> documentos[novaJanela(programa, "Sem título")] = Documento(null, "")
            programa == Programa.NAVEGADOR -> abrirPagina(PAGINA_INICIAL)
            programa == Programa.ARQUIVOS -> abrirLocal(Local.COMPUTADOR)
            else -> novaJanela(programa)
        }
    }

    fun pastaDe(local: Local): File = local.pasta?.let { File(explorador.raiz, it) } ?: explorador.raiz

    fun abrirLocal(local: Local) = abrirNoExplorador(if (local.pasta == null) local.chave else pastaDe(local).path, local.titulo)

    /** O destino é um caminho ou a chave de um [Local] especial. */
    fun abrirNoExplorador(destino: String, titulo: String) {
        painel = null
        novaJanela(Programa.ARQUIVOS, titulo, destino)
    }

    fun mostrarNoExplorador(id: Int, destino: String, titulo: String) {
        janelas = janelas.renomear(id, titulo).mudarArgumento(id, destino)
    }

    fun abrirPagina(url: String) {
        val id = novaJanela(Programa.NAVEGADOR, argumento = url)
        paginas[id] = GrupoDePaginas().apply { abas += novaAba(id, url) }
    }

    fun novaPagina(id: Int, url: String = PAGINA_INICIAL) {
        val g = paginas[id] ?: return
        g.abas += novaAba(id, url)
        escolherPagina(id, g.abas.lastIndex)
    }

    fun escolherPagina(id: Int, indice: Int) {
        val g = paginas[id] ?: return
        if (indice != g.atual) g.pagina?.esconder()
        g.atual = indice
        g.pagina?.let { aoNavegar(id, it) }
    }

    fun fecharPagina(id: Int, indice: Int) {
        val g = paginas[id] ?: return
        if (g.abas.size == 1) return fechar(id)
        g.abas.removeAt(indice).destruir()
        escolherPagina(id, (if (indice < g.atual) g.atual - 1 else g.atual).coerceAtMost(g.abas.lastIndex))
    }

    fun abrirTerminal(pasta: File = explorador.raiz, comando: String? = null) {
        val id = novaJanela(Programa.TERMINAL, argumento = pasta.path)
        terminais[id] = GrupoDeTerminais()
        novoTerminal(id, pasta, comando)
    }

    fun fecharTerminal(id: Int, indice: Int) {
        val g = terminais[id] ?: return
        if (g.abas.size == 1) return fechar(id)
        g.abas.removeAt(indice).sessao.getOrNull()?.encerrar()
        g.atual = (if (indice < g.atual) g.atual - 1 else g.atual).coerceAtMost(g.abas.lastIndex)
        atualizarServico()
    }

    /** Escolhe o programa pelo tipo do arquivo. */
    fun abrirArquivo(arquivo: File) {
        painel = null
        abrirPeloTipo(arquivo)
        lembrar(arquivo.path)
    }

    private fun abrirPeloTipo(arquivo: File) = when (tipoDe(arquivo.name).substringBefore('/')) {
        "image" -> abrirNoVisualizador(arquivo.path, arquivo.name)
        "audio", "video" -> abrirMidia(arquivo.path, arquivo.name)
        else -> if (arquivo.extension.lowercase() == "pdf") abrirNoVisualizador(arquivo.path, arquivo.name) else abrirNoEditor(arquivo)
    }

    fun abrirNoEditor(arquivo: File) {
        val aberto = documentos.entries.find { it.value.arquivo == arquivo }
        if (aberto != null) return focar(aberto.key)
        val texto = explorador.lerTexto(arquivo)
        documentos[novaJanela(Programa.EDITOR, arquivo.name, arquivo.path)] = Documento(arquivo, texto)
    }

    fun abrirNoVisualizador(origem: String, nome: String, janela: Int? = null) = usarOuCriar(Programa.VISUALIZADOR, origem, nome, janela)

    fun abrirMidia(origem: String, nome: String, janela: Int? = null) {
        val id = usarOuCriar(Programa.MIDIA, origem, nome, janela)
        reprodutores.values.forEach { it.pausar() }
        reprodutores.remove(id)?.fechar()
        reprodutores[id] = Reprodutor(contexto, enderecoDe(origem))
    }

    fun salvar(id: Int, comoNome: String? = null) {
        val d = documentos[id] ?: return
        val destino = d.arquivo ?: explorador.criarArquivo(explorador.raiz, comoNome ?: return)
        val texto = d.texto
        explorador.salvarTexto(destino, texto)
        d.arquivo = destino
        d.salvo = texto
        janelas = janelas.renomear(id, destino.name).mudarArgumento(id, destino.path)
        avisarMudancaNosArquivos()
    }

    fun executar(id: Int) {
        val arquivo = documentos[id]?.arquivo ?: return
        abrirTerminal(arquivo.parentFile ?: explorador.raiz, "sh ${entreAspas(arquivo.path)}")
    }

    fun abrirConfiguracoes(qual: String) {
        categoria = qual
        abrir(Programa.CONFIGURACOES)
    }

    /** Copia ou move o que está na área de transferência. Chamar fora da linha principal. */
    fun colarEm(pasta: File) {
        val t = transferencia ?: return
        if (t.recortar) transferencia = null
        t.arquivos.forEach { f ->
            when {
                !t.recortar -> explorador.copiar(f, pasta)
                f.parentFile != pasta -> explorador.mover(f, pasta)
            }
        }
    }

    fun esvaziarLixeira() {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { lixeiras().forEach { it.esvaziar() } } }
            r.onFailure { avisar("Lixeira", "Nem tudo foi apagado: ${it.message}") }
            avisarMudancaNosArquivos()
        }
    }

    private fun lembrar(chave: String) {
        configuracoes.recentes = (listOf(chave) + (configuracoes.recentes - chave)).take(8)
    }

    fun lixeiraDe(arquivo: File) = Lixeira(explorador, explorador.raizDe(arquivo))

    /** Uma lixeira na pasta do X-OS e, com permissão, outra na memória do celular. */
    fun lixeiras(): List<Lixeira> = listOf(explorador.raiz, memoriaDoCelular)
        .filter { it == explorador.raiz || Environment.isExternalStorageManager() }.map { Lixeira(explorador, it) }

    fun avisarMudancaNosArquivos() { versaoDosArquivos++ }

    fun focar(id: Int) { visaoGeral = false; janelas = janelas.focar(id) }
    fun encaixar(id: Int, onde: Encaixe) { janelas = janelas.encaixar(id, onde, area) }

    /** Arrastar uma janela maximizada a solta sob o ponteiro, no tamanho que tinha antes. */
    fun soltarMaximizada(id: Int, x: Float) {
        val j = janelas.janelas.find { it.id == id && it.maximizada } ?: return
        janelas = janelas.alternarMaximizada(id)
        mover(id, x - j.posicao.largura / 2 - j.posicao.x, -j.posicao.y)
    }

    fun alternarVisaoGeral() { painel = null; visaoGeral = !visaoGeral && janelas.janelas.isNotEmpty() }

    fun fecharPrograma(programa: Programa) = janelas.janelas.filter { it.programa == programa.name }.forEach { pedirFechar(it.id) }
    fun alternarMaximizada(id: Int) { janelas = janelas.alternarMaximizada(id) }
    fun alternarPelaBarra(id: Int) { painel = null; visaoGeral = false; janelas = janelas.alternarPelaBarra(id); aoEsconderJanelas() }
    fun minimizar(id: Int) { janelas = janelas.minimizar(id); aoEsconderJanelas() }
    fun mostrarAreaDeTrabalho() { painel = null; janelas = janelas.minimizarTodas(); aoEsconderJanelas() }
    fun organizar() { painel = null; janelas = janelas.organizar(area); aoEsconderJanelas() }
    fun proximaJanela() { painel = null; janelas = janelas.proxima() }
    fun mover(id: Int, dx: Float, dy: Float) { janelas = janelas.mover(id, dx, dy, area) }
    fun redimensionar(id: Int, dl: Float, da: Float) { janelas = janelas.redimensionar(id, dl, da, area) }

    /** Fecha, ou pergunta antes se houver texto não salvo. */
    fun pedirFechar(id: Int) {
        if (documentos[id]?.alterado == true) {
            focar(id)
            confirmandoFechar = id
        } else fechar(id)
    }

    fun fechar(id: Int) {
        confirmandoFechar = null
        janelas = janelas.fechar(id)
        terminais.remove(id)?.abas?.forEach { it.sessao.getOrNull()?.encerrar() }
        documentos.remove(id)
        paginas.remove(id)?.abas?.forEach { it.destruir() }
        if (janelas.janelas.isEmpty()) visaoGeral = false
        reprodutores.remove(id)?.fechar()
        atualizarServico()
    }

    private fun usarOuCriar(p: Programa, origem: String, nome: String, janela: Int?): Int {
        if (janela == null) return novaJanela(p, nome, origem)
        janelas = janelas.renomear(janela, nome).mudarArgumento(janela, origem)
        return janela
    }

    private fun novaJanela(programa: Programa, titulo: String = programa.titulo, argumento: String? = null): Int {
        janelas = janelas.abrir(programa.name, titulo, area, argumento)
        return janelas.proximoId - 1
    }

    private fun novaAba(id: Int, url: String): AbaDoNavegador = AbaDoNavegador(
        url,
        aoNavegar = { aba ->
            web.visitar(aba.titulo, aba.url)
            if (paginas[id]?.pagina === aba) aoNavegar(id, aba)
        },
        aoBaixar = { pedido ->
            downloads.iniciar(pedido)
            avisar("Download iniciado", pedido.nome) { abrir(Programa.DOWNLOADS) }
        },
    )

    /** O título da janela acompanha a aba da frente. Só muda o estado se algo mudou mesmo. */
    private fun aoNavegar(id: Int, aba: AbaDoNavegador) {
        val atual = janelas.janelas.find { it.id == id } ?: return
        val nome = aba.titulo.ifBlank { Programa.NAVEGADOR.titulo }
        val enderecos = paginas[id]?.abas?.joinToString("\n") { it.url } ?: aba.url
        if (atual.titulo != nome || atual.argumento != enderecos) {
            janelas = janelas.renomear(id, nome).mudarArgumento(id, enderecos)
        }
    }

    fun novoTerminal(id: Int, pasta: File = explorador.raiz, comando: String? = null) {
        val grupo = terminais[id] ?: return
        val aba = proximoTerminal++
        // Falha ao carregar o código nativo é Error, não Exception; não pode derrubar o desktop.
        val sessao = runCatching {
            SessaoDeTerminal(explorador.raiz, pasta, contexto.cacheDir, ouvinte(id, aba)).apply {
                iniciar()
                comando?.let { escrever(it + "\r") }
            }
        }.onFailure { historico.registrar(Nivel.ERRO, "Terminal", "Não abriu: $it") }
            .onSuccess { historico.registrar(Nivel.INFO, "Terminal", "Shell iniciado (processo ${it.pid})") }
        grupo.abas += GrupoDeTerminais.Aba(aba, sessao)
        grupo.atual = grupo.abas.lastIndex
        atualizarServico()
    }

    private fun aoEsconderJanelas() = janelas.janelas.filter { it.minimizada }.forEach { paginas[it.id]?.pagina?.esconder() }

    // endregion
    // region Avisos

    fun avisar(titulo: String, texto: String, aoTocar: (() -> Unit)? = null) {
        avisos.add(0, Aviso(proximoAviso++, titulo, texto, System.currentTimeMillis(), aoTocar))
        if (avisos.size > 50) avisos.removeAt(avisos.lastIndex)
        avisosNovos++
    }

    fun alternarPainel(qual: Painel) {
        painel = if (painel == qual) null else qual
        visaoGeral = false
        if (painel == Painel.AGENDA) avisosNovos = 0
        if (painel == Painel.MENU) carregarAplicativos()
    }

    // endregion
    // region Aplicativos do Android

    fun carregarAplicativos() {
        viewModelScope.launch {
            aplicativos = withContext(Dispatchers.IO) {
                val pm = contexto.packageManager
                val lado = (40 * contexto.resources.displayMetrics.density).toInt()
                val jaLidos = aplicativos.associateBy { it.componente }
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .filter { it.activityInfo.packageName != contexto.packageName }
                    .map { r ->
                        val c = ComponentName(r.activityInfo.packageName, r.activityInfo.name)
                        jaLidos[c] ?: AppInstalado(
                            c, r.loadLabel(pm).toString(),
                            runCatching { r.loadIcon(pm).toBitmap(lado, lado).asImageBitmap() }.getOrNull(),
                            r.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                        )
                    }.sortedBy { it.nome.lowercase() }
            }
        }
    }

    /** O Android não deixa um aplicativo comum abrir outro dentro de uma janela sua: abre em tela cheia. */
    fun abrirDoAndroid(app: ComponentName) = tentarAbrir(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app)
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        "Este aplicativo não abriu. Ele pode ter sido desinstalado",
    )

    fun abrirComOutro(arquivo: File) {
        val uri = runCatching { FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", arquivo) }.getOrNull()
            ?: return avisar("Arquivos", "Este arquivo não pode ser compartilhado")
        tentarAbrir(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, tipoDe(arquivo.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Nenhum aplicativo do celular abre este tipo de arquivo",
        )
    }

    fun tentarAbrir(intencao: Intent, seFalhar: String): Boolean = try {
        painel = null
        contexto.startActivity(intencao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) { // ActivityNotFoundException ou SecurityException
        avisar("Não abriu", seFalhar)
        false
    }

    // endregion
    // region Ciclo de vida

    fun pausarMidia() = reprodutores.values.forEach { it.pausar() }

    /** Descarta o que dá para refazer: páginas em janelas minimizadas e ícones. */
    fun liberarMemoria() {
        janelas.janelas.filter { it.minimizada }.forEach { j -> paginas[j.id]?.abas?.forEach { it.descartar() } }
        paginas.values.forEach { g -> g.abas.forEach { if (it !== g.pagina) it.descartar() } }
        if (painel != Painel.MENU) aplicativos = emptyList()
        historico.registrar(Nivel.AVISO, "Memória", "O Android pediu memória; páginas minimizadas foram descartadas")
    }

    fun servicosInternos() = GrupoDeLeituras(
        "Serviços do X-OS",
        listOf(
            Leitura.Disponivel("Serviço em segundo plano", if (ServicoDeSessao.ativo) "Ativo" else "Parado, sem trabalho pendente", "ServicoDeSessao"),
            Leitura.Disponivel("Terminais ativos", "${terminaisAtivos()}", "SessaoDeTerminal"),
            Leitura.Disponivel("Downloads ativos", "${downloads.ativos}", "GerenciadorDeDownloads"),
            Leitura.Disponivel("Janelas abertas", "${janelas.janelas.size}", "EstadoDasJanelas"),
        ),
    )

    fun atualizarServico() = ServicoDeSessao.atualizar(contexto, terminaisAtivos(), downloads.ativos)

    fun guardarSessao() {
        val textos = documentos.filterValues { it.alterado }.mapValues { it.value.texto }
        sessao.guardar(janelas.gravar(), textos)
    }

    /** Chamado ao sair. Texto não salvo vira rascunho, para o toque em Sair ser imediato e seguro. */
    fun encerrarTudo() {
        documentos.values.filter { it.alterado }.forEach { guardarRascunho(it.arquivo?.name ?: "Sem título.txt", it.texto) }
        documentos.clear()
        downloads.cancelarTodos()
        terminais.values.forEach { g -> g.abas.forEach { it.sessao.getOrNull()?.encerrar() } }
        terminais.clear()
        paginas.values.forEach { g -> g.abas.forEach { it.destruir() } }
        paginas.clear()
        reprodutores.values.forEach { it.fechar() }
        reprodutores.clear()
        janelas = EstadoDasJanelas()
        sessao.encerrar()
        ServicoDeSessao.atualizar(contexto, 0, 0)
    }

    override fun onCleared() = encerrarTudo()

    private fun terminaisAtivos() = terminais.values.sumOf { g -> g.abas.count { it.sessao.getOrNull()?.executando == true } }

    private fun guardarRascunho(nome: String, texto: String) {
        runCatching {
            val pasta = File(explorador.raiz, "Rascunhos").apply { mkdirs() }
            val livre = explorador.nomeLivre(pasta, nome)
            explorador.salvarTexto(explorador.criarArquivo(pasta, livre), texto)
            historico.registrar(Nivel.AVISO, "Editor", "Texto não salvo guardado em Rascunhos/$livre")
        }.onFailure { historico.registrar(Nivel.ERRO, "Editor", "Rascunho não foi guardado: ${it.message}") }
    }

    private fun recuperarSessao() {
        val anterior = sessao.ler() ?: return
        if (anterior.falhouAoRecuperar) {
            // Alguma janela pode estar causando a queda: não insiste, mas não perde o texto.
            anterior.textos.forEach { (_, texto) -> guardarRascunho("Recuperado.txt", texto) }
            sessao.confirmar()
            avisar("Sessão anterior não reaberta", "O X-OS fechou ao tentar recuperá-la. Os textos estão em Rascunhos.")
            return
        }
        val lidas = lerJanelas(anterior.janelas)
        val boas = lidas.janelas.filter { j -> runCatching { recuperar(j, anterior.textos[j.id]) }.getOrDefault(false) }
        janelas = lidas.copy(janelas = boas)
        if (boas.isNotEmpty()) {
            historico.registrar(Nivel.INFO, "Sistema", "Sessão anterior recuperada: ${boas.size} de ${lidas.janelas.size} janelas")
            avisar("Sessão recuperada", "O X-OS não foi encerrado pelo botão Sair. Os terminais começaram um shell novo.")
        }
        viewModelScope.launch {
            delay(TEMPO_PARA_CONFIAR_MS)
            sessao.confirmar()
        }
    }

    private fun recuperar(j: Janela, texto: String?): Boolean {
        val argumento = j.argumento
        when (Programa.valueOf(j.programa)) {
            Programa.TERMINAL -> {
                terminais[j.id] = GrupoDeTerminais()
                novoTerminal(j.id, argumento?.let(::File)?.takeIf { it.isDirectory } ?: explorador.raiz)
            }
            Programa.NAVEGADOR -> paginas[j.id] = GrupoDePaginas().apply {
                (argumento ?: PAGINA_INICIAL).lines().take(MAXIMO_DE_ABAS_RECUPERADAS).forEach { abas += novaAba(j.id, it) }
            }
            Programa.MIDIA -> return argumento == null
            Programa.EDITOR -> {
                val arquivo = argumento?.let(::File)
                val salvo = arquivo?.let { f -> runCatching { explorador.lerTexto(f) }.getOrNull() }
                if (arquivo != null && salvo == null && texto == null) return false
                documentos[j.id] = Documento(arquivo.takeIf { salvo != null }, texto ?: salvo.orEmpty(), salvo.orEmpty())
            }
            else -> Unit
        }
        return true
    }

    private fun aoMudarDownload(d: Download) {
        atualizarServico()
        when (d.estado) {
            EstadoDoDownload.CONCLUIDO -> {
                avisarMudancaNosArquivos()
                historico.registrar(Nivel.INFO, "Downloads", "Concluído: ${d.arquivo?.name}")
                avisar("Download concluído", d.arquivo?.name.orEmpty()) { abrir(Programa.DOWNLOADS) }
            }
            EstadoDoDownload.FALHOU -> {
                historico.registrar(Nivel.AVISO, "Downloads", "Falhou: ${d.pedido.nome}. ${d.erro}")
                avisar("Download falhou", "${d.pedido.nome}. ${d.erro}") { abrir(Programa.DOWNLOADS) }
            }
            else -> Unit
        }
    }

    // endregion

    private fun ouvinte(id: Int, aba: Int) = object : OuvinteDoTerminal {
        private val transferencia = contexto.getSystemService(ClipboardManager::class.java)

        override fun aoTerminar(codigo: Int) {
            // Fechar a janela já encerra o shell; só interessa quando ele termina sozinho.
            if (terminais[id]?.abas?.any { it.id == aba } == true) {
                historico.registrar(Nivel.INFO, "Terminal", "Shell terminou com código $codigo")
                atualizarServico()
            }
        }

        override fun aoCopiar(texto: String) = transferencia.setPrimaryClip(ClipData.newPlainText("Terminal", texto))

        /** Texto com quebra de linha executaria comandos na hora; nesse caso, mostra antes de colar. */
        override fun aoPedirColagem(): String? {
            val texto = transferencia.primaryClip?.getItemAt(0)?.coerceToText(contexto)?.toString() ?: return null
            if ('\n' !in texto.trimEnd('\n') && !texto.endsWith('\n')) return texto
            colagem = terminais[id]?.abas?.find { it.id == aba }?.sessao?.getOrNull()?.let { it to texto }
            return null
        }
    }

    companion object {
        private const val TEMPO_PARA_CONFIAR_MS = 8_000L
        private const val MAXIMO_DE_ABAS_RECUPERADAS = 8

        fun tipoDe(nome: String): String =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(nome.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"

        /** A origem de um arquivo aberto é um caminho ou um endereço dado pelo seletor do Android. */
        fun enderecoDe(origem: String): Uri = if (origem.startsWith("content://")) Uri.parse(origem) else Uri.fromFile(File(origem))
    }
}

/**
 * Cópia do desktop em disco. Existe enquanto o X-OS está aberto e é apagada ao sair; se estiver lá
 * na abertura, o encerramento anterior foi inesperado.
 */
class SessaoSalva(private val pasta: File) {
    class Anterior(val janelas: String, val textos: Map<Int, String>, val falhouAoRecuperar: Boolean)

    private val arquivo = File(pasta, "janelas")
    private val tentativa = File(pasta, "tentando")
    private var ultimo: Pair<String, Map<Int, String>>? = null
    private var encerrada = false

    fun ler(): Anterior? = runCatching {
        if (!arquivo.exists()) return null
        val textos = pasta.listFiles().orEmpty().mapNotNull { f ->
            f.name.removePrefix("texto-").toIntOrNull()?.let { it to f.readText() }
        }.toMap()
        Anterior(arquivo.readText(), textos, tentativa.exists()).also { tentativa.createNewFile() }
    }.getOrNull()

    /** A recuperação deu certo, ou foi abandonada. */
    fun confirmar() { tentativa.delete() }

    @Synchronized
    fun guardar(janelas: String, textos: Map<Int, String>) {
        val novo = janelas to textos
        if (encerrada || novo == ultimo) return
        runCatching {
            pasta.mkdirs()
            pasta.listFiles().orEmpty().forEach { f ->
                f.name.removePrefix("texto-").toIntOrNull()?.let { if (it !in textos) f.delete() }
            }
            textos.forEach { (id, texto) -> if (ultimo?.second?.get(id) != texto) trocar(File(pasta, "texto-$id"), texto) }
            if (janelas.isEmpty()) arquivo.delete() else trocar(arquivo, janelas)
            ultimo = novo
        }
    }

    @Synchronized
    fun encerrar() {
        encerrada = true
        pasta.deleteRecursively()
    }

    private fun trocar(destino: File, texto: String) {
        val novo = File(pasta, "novo")
        novo.writeText(texto)
        novo.renameTo(destino)
    }
}
