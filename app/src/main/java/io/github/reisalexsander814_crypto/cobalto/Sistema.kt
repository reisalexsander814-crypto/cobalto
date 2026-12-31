package io.github.reisalexsander814_crypto.cobalto

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.WebStorage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import xos.nucleo.formatarDecimal
import java.io.File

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

    /** Muda a cada operação em arquivos, para que as janelas abertas se atualizem. */
    var versaoDosArquivos by mutableIntStateOf(0)
        private set

    /** Recortados ou copiados no explorador, comuns a todas as janelas. */
    var transferencia by mutableStateOf<Transferencia?>(null)

    /** Mostra todas as janelas em miniatura. */
    var visaoGeral by mutableStateOf(false)

    private val central = CentralDeAvisos()
    val avisos: List<Aviso> get() = central.lista
    val avisosNovos: Int get() = central.novos

    private val doAndroid = AplicativosDoAndroid(app, viewModelScope, central) { painel = null }
    private val shells: Terminais = Terminais(app, explorador.raiz, historico, ::atualizarServico)
    val terminais: Map<Int, GrupoDeTerminais> get() = shells.grupos
    var colagem by shells::colagem

    val documentos = mutableStateMapOf<Int, Documento>()
    val paginas = mutableStateMapOf<Int, GrupoDePaginas>()
    val web = DadosDoNavegador(app)
    val reprodutores = mutableStateMapOf<Int, Reprodutor>()
    val downloads = GerenciadorDeDownloads(viewModelScope, explorador, ::aoMudarDownload)
    val motor: InstaladorDoMotor = InstaladorDoMotor(app, viewModelScope)
    val emulacao: Emulacao = Emulacao(app, viewModelScope, motor, doAndroid, ::atualizarServico)
    val windows = ProgramasDoWindows(app, memoriaDoCelular, central, emulacao)
    val loja = Loja(app, viewModelScope, memoriaDoCelular)
    val termux = Termux(app)
    val jogos = Jogos(app)
    val testes = Testes(app)
    val diagnostico = Diagnostico(app, viewModelScope)
    val perifericos = Perifericos(app) { nome, tipos -> avisar("$tipos conectado", nome) { abrir(Programa.PERIFERICOS) } }

    /** O teste só recebe as teclas enquanto a janela dele está na frente. */
    val testandoEntrada: Boolean get() = perifericos.testando && painel == null && !visaoGeral && janelas.ativa?.programa == Programa.PERIFERICOS.name
    val atualizador = Atualizador(app, viewModelScope, doAndroid, antesDeInstalar = { guardarSessao() })

    /** Mostrada uma vez a quem veio de uma versão anterior. */
    var mostrarNovidades by mutableStateOf(false)
        private set
    val backup = Backup(app, viewModelScope, explorador, configuracoes, historico, aoRestaurar = {
        web.reler()
        windows.reler()
        jogos.reler()
        testes.reler()
        perifericos.reler()
        avisarMudancaNosArquivos()
    })

    /** Do início do processo até o primeiro quadro na tela. Nulo se esta tela não abriu do zero. */
    var tempoDeAberturaMs by mutableStateOf<Long?>(null)

    private val sessao = SessaoSalva(File(app.filesDir, "sessao"))

    init {
        Local.entries.forEach { l -> l.pasta?.let { File(explorador.raiz, it).mkdirs() } }
        recuperarSessao()
        receberVersaoNova()
        if (!diagnostico.jaFeito) diagnostico.analisar {
            avisar("Análise do aparelho pronta", "Veja o que este celular aguenta e o ajuste recomendado") { abrir(Programa.DIAGNOSTICO) }
        }
    }

    /** Quem atualiza mantém os próprios atalhos, então os programas novos precisam ser colocados à vista. */
    private fun receberVersaoNova() {
        val marca = contexto.getSharedPreferences("novidades", Context.MODE_PRIVATE)
        val vista = marca.getInt("vista", 0)
        if (vista >= VERSAO_DAS_NOVIDADES) return
        marca.edit().putInt("vista", VERSAO_DAS_NOVIDADES).apply()
        val info = contexto.packageManager.getPackageInfo(contexto.packageName, 0)
        if (info.firstInstallTime == info.lastUpdateTime) return
        // Só os que a pessoa ainda não viu: atalhos que ela já tirou não voltam.
        val novos = listOfNotNull(
            Programa.JOGOS.takeIf { vista < 6 }, Programa.WINDOWS.takeIf { vista < 6 },
            Programa.LOJA.takeIf { vista < 11 }, Programa.DIAGNOSTICO.takeIf { vista < 7 }, Programa.PERIFERICOS.takeIf { vista < 7 },
        ).map { it.name }
        // "Este Computador" e "Explorador" abriam a mesma coisa. Só tira o segundo de quem nunca mexeu nos ícones originais.
        if (vista < 8 && configuracoes.atalhos.take(ICONES_ORIGINAIS.size) == ICONES_ORIGINAIS) configuracoes.atalhos -= Programa.ARQUIVOS.name
        configuracoes.atalhos += novos - configuracoes.atalhos.toSet()
        if (vista < 11 && Programa.LOJA.name !in configuracoes.fixados) configuracoes.fixados += Programa.LOJA.name
        configuracoes.noMenu += novos - configuracoes.noMenu.toSet()
        mostrarNovidades = true
    }

    fun fecharNovidades() { mostrarNovidades = false }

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
        limitarPaginas()
    }

    /** Sai de todos os sites: apaga cookies e dados guardados por eles. Favoritos e histórico ficam. */
    fun encerrarSessoesDosSites() {
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies { apagou ->
            CookieManager.getInstance().flush()
            paginas.values.forEach { g -> g.abas.forEach { it.recarregar() } }
            avisar("Navegador", if (apagou) "Você saiu de todos os sites" else "Não havia sessões guardadas")
        }
    }

    fun fecharPagina(id: Int, indice: Int) {
        val g = paginas[id] ?: return
        if (g.abas.size == 1) return fechar(id)
        g.abas.removeAt(indice).destruir()
        escolherPagina(id, (if (indice < g.atual) g.atual - 1 else g.atual).coerceAtMost(g.abas.lastIndex))
    }

    fun abrirTerminal(pasta: File = explorador.raiz, comando: String? = null) {
        val id = novaJanela(Programa.TERMINAL, argumento = pasta.path)
        shells.abrir(id, pasta, comando)
    }

    fun fecharTerminal(id: Int, indice: Int) { if (!shells.fecharAba(id, indice)) fechar(id) }

    /** Escolhe o programa pelo tipo do arquivo. */
    fun abrirArquivo(arquivo: File) {
        painel = null
        abrirPeloTipo(arquivo)
        lembrar(arquivo.path)
    }

    private fun abrirPeloTipo(arquivo: File) = when (tipoDe(arquivo.name).substringBefore('/')) {
        "image" -> abrirNoVisualizador(arquivo.path, arquivo.name)
        "audio", "video" -> abrirMidia(arquivo.path, arquivo.name)
        else -> when (arquivo.extension.lowercase()) {
            "pdf" -> abrirNoVisualizador(arquivo.path, arquivo.name)
            "exe" -> abrirDoWindows(arquivo)
            else -> abrirNoEditor(arquivo)
        }
    }

    /** O emulador não enxerga a pasta particular do X-OS: de lá, o programa é copiado para a memória do celular. */
    fun abrirDoWindows(arquivo: File) {
        if (emulacao.estado != EstadoDaEmulacao.Pronta) {
            avisar(arquivo.name, "Toque em Preparar emulação e depois abra o programa de novo")
            return abrir(Programa.WINDOWS)
        }
        viewModelScope.launch {
            val r = runCatching {
                if (arquivo.startsWith(memoriaDoCelular)) arquivo else withContext(Dispatchers.IO) {
                    val pasta = File(memoriaDoCelular, "X-OS/Programas").apply { mkdirs() }
                    File(pasta, arquivo.name).takeIf { it.length() == arquivo.length() } ?: explorador.copiar(arquivo, pasta)
                }
            }
            r.onSuccess { windows.abrirArquivo(it) }.onFailure { avisar(arquivo.name, "Permita o acesso aos arquivos do celular para o emulador ler este programa") }
        }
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

    fun alternarVisaoGeral() { painel = null; visaoGeral = !visaoGeral && janelas.daMesa.isNotEmpty() }

    fun irParaMesa(n: Int) { painel = null; visaoGeral = false; janelas = janelas.irPara(n); aoEsconderJanelas() }
    fun levarParaMesa(id: Int, n: Int) { janelas = janelas.levar(id, n); aoEsconderJanelas() }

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
        shells.fechar(id)
        documentos.remove(id)
        paginas.remove(id)?.abas?.forEach { it.destruir() }
        if (janelas.daMesa.isEmpty()) visaoGeral = false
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

    fun novoTerminal(id: Int) = shells.novaAba(id, explorador.raiz)

    private fun aoEsconderJanelas() {
        janelas.janelas.filterNot(janelas::naTela).forEach { paginas[it.id]?.pagina?.esconder() }
        limitarPaginas()
    }

    /** Descarrega as páginas escondidas há mais tempo, conforme o modo de uso. Ao voltar, elas são recarregadas. */
    fun limitarPaginas() {
        val naTela = janelas.janelas.filter(janelas::naTela).mapNotNull { paginas[it.id]?.pagina }
        paginas.values.flatMap { it.abas }.filter { it.carregada && it !in naTela }
            .sortedByDescending { it.vistaEm }.drop(configuracoes.modoDeUso.paginasEmEspera).forEach { it.descartar() }
    }

    // endregion
    // region Avisos

    fun avisar(titulo: String, texto: String, aoTocar: (() -> Unit)? = null) = central.avisar(titulo, texto, aoTocar)

    fun limparAvisos() = central.lista.clear()

    fun alternarPainel(qual: Painel) {
        painel = if (painel == qual) null else qual
        visaoGeral = false
        if (painel == Painel.AGENDA) central.marcarVistos()
        if (painel == Painel.MENU) carregarAplicativos()
    }

    // endregion
    // region Aplicativos do Android

    val aplicativos: List<AppInstalado> get() = doAndroid.lista
    fun carregarAplicativos() = doAndroid.carregar()
    fun abrirDoAndroid(app: ComponentName) = doAndroid.abrir(app)
    fun abrirComOutro(arquivo: File) = doAndroid.abrirArquivo(arquivo)
    fun permissoesDe(app: AppInstalado): List<String> = doAndroid.permissoesConcedidas(app.pacote)

    fun jogar(app: AppInstalado) {
        if (jogos.perfil(app.pacote).liberarMemoria) { mostrarAreaDeTrabalho(); liberarMemoria() }
        jogos.aoAbrir(app.pacote)
        doAndroid.abrir(app.componente)
    }

    /** O X-OS voltou à frente: fecha a medida da partida, se houver uma. */
    fun aoVoltarParaAFrente() {
        if (configuracoes.avisarAtualizacao) atualizador.aoAbrir()
        emulacao.olhar()
        val pacote = jogos.aoVoltar() ?: return
        val nome = aplicativos.find { it.pacote == pacote }?.nome ?: "o jogo"
        avisar("Partida medida", "Veja bateria, temperatura e RAM de $nome em Jogos") { abrir(Programa.JOGOS) }
    }

    fun enviarRelatorio() {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val saidas = historico.listar().filter { it.modulo == "Saída" }.take(10).map { it.mensagem }
                    val pasta = pastaDe(Local.DOCUMENTOS).apply { mkdirs() }
                    val f = File(pasta, "Relatorio do X-OS.txt")
                    if (!f.exists()) f.createNewFile()
                    f.also { explorador.salvarTexto(it, testes.relatorio(configuracoes.modoDeUso.titulo, tempoDeAberturaMs, saidas, diagnostico.resumo() + perifericos.resumo())) }
                }
            }
            avisarMudancaNosArquivos()
            r.onSuccess { compartilhar(listOf(it)) }.onFailure { avisar("Testes", "O relatório não foi criado: ${it.message}") }
        }
    }

    fun compartilhar(arquivos: List<File>) = doAndroid.compartilhar(arquivos)
    fun abrirSeHouver(intencao: Intent): Boolean = runCatching { contexto.startActivity(intencao) }.isSuccess
    fun tentarAbrir(intencao: Intent, seFalhar: String): Boolean = doAndroid.tentar(intencao, seFalhar)

    // endregion
    // region Ciclo de vida

    fun pausarMidia() = reprodutores.values.forEach { it.pausar() }

    /** Descarta o que dá para refazer: páginas em janelas minimizadas e ícones. */
    fun liberarMemoria() {
        janelas.janelas.filterNot(janelas::naTela).forEach { j -> paginas[j.id]?.abas?.forEach { it.descartar() } }
        paginas.values.forEach { g -> g.abas.forEach { if (it !== g.pagina) it.descartar() } }
        if (painel != Painel.MENU) doAndroid.descartar()
        historico.registrar(Nivel.AVISO, "Memória", "O Android pediu memória; páginas minimizadas foram descartadas")
    }

    fun servicosInternos() = GrupoDeLeituras(
        "Serviços do X-OS",
        listOf(
            Leitura.Disponivel("Serviço em segundo plano", if (ServicoDeSessao.ativo) "Ativo" else "Parado, sem trabalho pendente", "ServicoDeSessao"),
            Leitura.Disponivel("Terminais ativos", "${shells.ativos}", "SessaoDeTerminal"),
            Leitura.Disponivel("Downloads ativos", "${downloads.ativos}", "GerenciadorDeDownloads"),
            tempoDeAberturaMs?.let { Leitura.Disponivel("Tempo de abertura", "${formatarDecimal(it / 1000.0, 2)} s", "Process.getStartUptimeMillis") }
                ?: Leitura.Indisponivel("Tempo de abertura", "Só é medido quando o X-OS abre do zero", "Process.getStartUptimeMillis"),
            Leitura.Disponivel("Páginas carregadas", "${paginas.values.sumOf { g -> g.abas.count { it.carregada } }}", "AbaDoNavegador"),
            Leitura.Disponivel("Janelas abertas", "${janelas.janelas.size}", "EstadoDasJanelas"),
        ),
    )

    fun atualizarServico() { ServicoDeSessao.atualizar(contexto, shells.ativos, downloads.ativos + if (emulacao.ativa) 1 else 0) }

    fun textosNaoSalvos(): List<Pair<String, String>> =
        documentos.values.filter { it.alterado }.map { (it.arquivo?.name ?: "Sem título.txt") to it.texto }

    private fun textosAlterados() = documentos.filterValues { it.alterado }.mapValues { it.value.texto }

    /** Grava na hora. Para quando o X-OS está saindo da frente e pode ser encerrado logo depois. */
    fun guardarSessao() = sessao.guardar(sessao.novoNumero(), janelas.gravar(), textosAlterados())

    /** Cópia periódica: o retrato é tirado na linha principal, e só a gravação espera o armazenamento. */
    suspend fun guardarSessaoAosPoucos() {
        val numero = sessao.novoNumero()
        val retrato = janelas.gravar()
        val textos = textosAlterados()
        withContext(Dispatchers.IO) { sessao.guardar(numero, retrato, textos) }
    }

    /** Chamado ao sair. Texto não salvo vira rascunho, para o toque em Sair ser imediato e seguro. */
    fun encerrarTudo() {
        textosNaoSalvos().forEach { (nome, texto) -> guardarRascunho(nome, texto) }
        documentos.clear()
        downloads.cancelarTodos()
        if (emulacao.ativa) emulacao.parar()
        shells.encerrarTodos()
        paginas.values.forEach { g -> g.abas.forEach { it.destruir() } }
        paginas.clear()
        reprodutores.values.forEach { it.fechar() }
        reprodutores.clear()
        janelas = EstadoDasJanelas()
        sessao.encerrar()
        ServicoDeSessao.atualizar(contexto, 0, 0)
    }

    override fun onCleared() {
        encerrarTudo()
        perifericos.fechar()
    }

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
                shells.abrir(j.id, argumento?.let(::File)?.takeIf { it.isDirectory } ?: explorador.raiz)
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

    companion object {
        private const val TEMPO_PARA_CONFIAR_MS = 8_000L
        /** Aumentar junto com a lista em NOVIDADES. */
        private const val VERSAO_DAS_NOVIDADES = 11
        private const val MAXIMO_DE_ABAS_RECUPERADAS = 8

        /** Como a área de trabalho começava até a versão 0.7.0. */
        private val ICONES_ORIGINAIS = listOf(
            Local.COMPUTADOR.chave, Local.LIXEIRA.chave, Programa.NAVEGADOR.name, Programa.ARQUIVOS.name, Programa.TERMINAL.name,
            Local.DOCUMENTOS.chave, Local.DOWNLOADS.chave, Programa.CONFIGURACOES.name, Programa.APLICATIVOS.name,
        )

        fun tipoDe(nome: String): String =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(nome.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"

        /** A origem de um arquivo aberto é um caminho ou um endereço dado pelo seletor do Android. */
        fun enderecoDe(origem: String): Uri = if (origem.startsWith("content://")) Uri.parse(origem) else Uri.fromFile(File(origem))
    }
}
