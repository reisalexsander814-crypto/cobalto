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
import xos.janelas.Area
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

/** Só entram aqui programas que funcionam. O que está em desenvolvimento fica em docs/arquitetura.md. */
enum class Programa(
    val titulo: String,
    val descricao: String,
    @param:DrawableRes val icone: Int,
    val usaTeclado: Boolean = false,
    /** Mostra sempre a mesma coisa, então uma janela basta. */
    val unico: Boolean = false,
) {
    TERMINAL("Terminal", "Shell real do Android", R.drawable.ic_terminal, usaTeclado = true),
    ARQUIVOS("Arquivos", "Pastas do X-OS e do celular", R.drawable.ic_arquivos),
    NAVEGADOR("Navegador", "Páginas da web", R.drawable.ic_navegador, usaTeclado = true),
    EDITOR("Editor", "Textos, scripts e código", R.drawable.ic_editor, usaTeclado = true),
    DOWNLOADS("Downloads", "Arquivos baixados", R.drawable.ic_downloads, unico = true),
    VISUALIZADOR("Visualizador", "Imagens e PDF", R.drawable.ic_visualizador),
    MIDIA("Mídia", "Áudio e vídeo", R.drawable.ic_midia),
    CALCULADORA("Calculadora", "Contas exatas", R.drawable.ic_calculadora),
    APLICATIVOS("Aplicativos", "O que está instalado no celular", R.drawable.ic_aplicativos, unico = true),
    MONITOR("Monitor", "Memória, bateria, rede e sensores", R.drawable.ic_monitor, unico = true),
    PROCESSOS("Processos", "O que o X-OS está executando", R.drawable.ic_processos, unico = true),
    HISTORICO("Histórico", "Eventos e falhas registrados", R.drawable.ic_historico, unico = true),
    CONFIGURACOES("Configurações", "Aparência, permissões e atalhos", R.drawable.ic_configuracoes, unico = true),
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

data class Aviso(val id: Int, val titulo: String, val texto: String, val instante: Long, val aoTocar: (() -> Unit)? = null)

enum class Painel { MENU, AVISOS }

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

    /** Texto de várias linhas esperando a confirmação antes de ir para um terminal. */
    var colagem by mutableStateOf<Pair<Int, String>?>(null)

    /** Muda a cada operação em arquivos, para que as janelas abertas se atualizem. */
    var versaoDosArquivos by mutableIntStateOf(0)
        private set

    val terminais = mutableStateMapOf<Int, Result<SessaoDeTerminal>>()
    val documentos = mutableStateMapOf<Int, Documento>()
    val abas = mutableStateMapOf<Int, AbaDoNavegador>()
    val reprodutores = mutableStateMapOf<Int, Reprodutor>()
    val downloads = GerenciadorDeDownloads(viewModelScope, explorador, ::aoMudarDownload)

    val avisos = mutableStateListOf<Aviso>()
    var avisosNovos by mutableIntStateOf(0)
    private var proximoAviso = 1

    var aplicativos by mutableStateOf<List<AppInstalado>>(emptyList())
        private set

    private val sessao = SessaoSalva(File(app.filesDir, "sessao"))

    init { recuperarSessao() }

    // region Janelas

    fun abrir(programa: Programa) {
        painel = null
        val aberta = if (programa.unico) janelas.janelas.find { it.programa == programa.name } else null
        when {
            aberta != null -> focar(aberta.id)
            programa == Programa.TERMINAL -> abrirTerminal()
            programa == Programa.EDITOR -> documentos[novaJanela(programa, "Sem título")] = Documento(null, "")
            programa == Programa.NAVEGADOR -> abrirPagina(PAGINA_INICIAL)
            else -> novaJanela(programa)
        }
    }

    fun abrirPagina(url: String) {
        val id = novaJanela(Programa.NAVEGADOR, argumento = url)
        abas[id] = novaAba(id, url)
    }

    fun abrirTerminal(pasta: File = explorador.raiz, comando: String? = null) =
        iniciarTerminal(novaJanela(Programa.TERMINAL, argumento = pasta.path), pasta, comando)

    /** Escolhe o programa pelo tipo do arquivo. */
    fun abrirArquivo(arquivo: File) = when (tipoDe(arquivo.name).substringBefore('/')) {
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

    fun avisarMudancaNosArquivos() { versaoDosArquivos++ }

    fun focar(id: Int) { janelas = janelas.focar(id) }
    fun alternarMaximizada(id: Int) { janelas = janelas.alternarMaximizada(id) }
    fun alternarPelaBarra(id: Int) { painel = null; janelas = janelas.alternarPelaBarra(id); aoEsconderJanelas() }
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
        terminais.remove(id)?.getOrNull()?.encerrar()
        documentos.remove(id)
        abas.remove(id)?.destruir()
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
        aoNavegar = { endereco, titulo ->
            // Mudar o estado das janelas a cada evento da página redesenharia o desktop à toa.
            val atual = janelas.janelas.find { it.id == id }
            val nome = titulo.ifBlank { Programa.NAVEGADOR.titulo }
            if (atual != null && (atual.titulo != nome || atual.argumento != endereco)) {
                janelas = janelas.renomear(id, nome).mudarArgumento(id, endereco)
            }
        },
        aoBaixar = { pedido ->
            downloads.iniciar(pedido)
            avisar("Download iniciado", pedido.nome) { abrir(Programa.DOWNLOADS) }
        },
    )

    private fun iniciarTerminal(id: Int, pasta: File, comando: String? = null) {
        // Falha ao carregar o código nativo é Error, não Exception; não pode derrubar o desktop.
        terminais[id] = runCatching {
            SessaoDeTerminal(explorador.raiz, pasta, contexto.cacheDir, ouvinte(id)).apply {
                iniciar()
                comando?.let { escrever(it + "\r") }
            }
        }.onFailure { historico.registrar(Nivel.ERRO, "Terminal", "Não abriu: $it") }
            .onSuccess { historico.registrar(Nivel.INFO, "Terminal", "Shell iniciado (processo ${it.pid})") }
        atualizarServico()
    }

    private fun aoEsconderJanelas() = janelas.janelas.filter { it.minimizada }.forEach { abas[it.id]?.esconder() }

    // endregion
    // region Avisos

    fun avisar(titulo: String, texto: String, aoTocar: (() -> Unit)? = null) {
        avisos.add(0, Aviso(proximoAviso++, titulo, texto, System.currentTimeMillis(), aoTocar))
        if (avisos.size > 50) avisos.removeAt(avisos.lastIndex)
        avisosNovos++
    }

    fun alternarPainel(qual: Painel) {
        painel = if (painel == qual) null else qual
        if (painel == Painel.AVISOS) avisosNovos = 0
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
        janelas.janelas.filter { it.minimizada }.forEach { abas[it.id]?.descartar() }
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
        terminais.values.forEach { it.getOrNull()?.encerrar() }
        terminais.clear()
        abas.values.forEach { it.destruir() }
        abas.clear()
        reprodutores.values.forEach { it.fechar() }
        reprodutores.clear()
        janelas = EstadoDasJanelas()
        sessao.encerrar()
        ServicoDeSessao.atualizar(contexto, 0, 0)
    }

    override fun onCleared() = encerrarTudo()

    private fun terminaisAtivos() = terminais.values.count { it.getOrNull()?.executando == true }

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
            Programa.TERMINAL -> iniciarTerminal(j.id, argumento?.let(::File)?.takeIf { it.isDirectory } ?: explorador.raiz)
            Programa.NAVEGADOR -> (argumento ?: PAGINA_INICIAL).let { abas[j.id] = novaAba(j.id, it) }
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

    private fun ouvinte(id: Int) = object : OuvinteDoTerminal {
        private val transferencia = contexto.getSystemService(ClipboardManager::class.java)

        override fun aoTerminar(codigo: Int) {
            // Fechar a janela já encerra o shell; só interessa quando ele termina sozinho.
            if (id in terminais) {
                historico.registrar(Nivel.INFO, "Terminal", "Shell terminou com código $codigo")
                janelas = janelas.renomear(id, "Terminal (encerrado)")
                atualizarServico()
            }
        }

        override fun aoCopiar(texto: String) = transferencia.setPrimaryClip(ClipData.newPlainText("Terminal", texto))

        /** Texto com quebra de linha executaria comandos na hora; nesse caso, mostra antes de colar. */
        override fun aoPedirColagem(): String? {
            val texto = transferencia.primaryClip?.getItemAt(0)?.coerceToText(contexto)?.toString() ?: return null
            if ('\n' !in texto.trimEnd('\n') && !texto.endsWith('\n')) return texto
            colagem = id to texto
            return null
        }
    }

    companion object {
        private const val TEMPO_PARA_CONFIAR_MS = 8_000L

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
