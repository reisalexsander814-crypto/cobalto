package io.github.reisalexsander814_crypto.cobalto

import android.graphics.ImageDecoder
import android.os.Environment
import android.util.LruCache
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.Descartado
import xos.arquivos.Item
import xos.arquivos.Lixeira
import xos.janelas.Janela
import xos.nucleo.formatarBytes
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date

private enum class Ordem(val titulo: String) { NOME("Nome"), DATA("Data de modificação"), TAMANHO("Tamanho") }
private enum class Dialogo { NOVA_PASTA, NOVO_ARQUIVO, RENOMEAR, LIXEIRA, DETALHES }

/** Explorador no padrão de PC: navegação e endereço em cima, locais à esquerda, itens no centro e situação embaixo. */
@Composable
fun TelaDeArquivos(janela: Janela, sistema: Sistema) {
    val ex = sistema.explorador
    val contexto = LocalContext.current
    val painel = remember { FocusRequester() }
    val naFrente = sistema.janelas.ativa?.id == janela.id && !sistema.visaoGeral
    LaunchedEffect(naFrente) { if (naFrente) painel.requestFocus() }
    val escopo = rememberCoroutineScope()
    val cores = MaterialTheme.colorScheme

    // O lugar atual é o argumento da janela; o caminho percorrido fica com ela.
    val destino = janela.argumento ?: Local.COMPUTADOR.chave
    var historia by rememberSaveable { mutableStateOf(listOf(destino)) }
    var ponto by rememberSaveable { mutableStateOf(0) }
    val especial = Local.entries.find { it.chave == destino }
    val pasta = if (especial == null) File(destino) else null

    var itens by remember { mutableStateOf<List<Item>>(emptyList()) }
    var descartados by remember { mutableStateOf<List<Pair<Lixeira, Descartado>>>(emptyList()) }
    var escolhidos by remember { mutableStateOf<Set<String>>(emptySet()) }
    var varios by remember { mutableStateOf(false) }
    var ordem by rememberSaveable { mutableStateOf(Ordem.NOME) }
    var decrescente by rememberSaveable { mutableStateOf(false) }
    var emLista by rememberSaveable { mutableStateOf(false) }
    var ocultos by rememberSaveable { mutableStateOf(false) }
    var busca by remember(destino) { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    var menuVazio by remember { mutableStateOf<IntOffset?>(null) }
    var exportando by rememberSaveable { mutableStateOf<String?>(null) }
    var acesso by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { acesso = Environment.isExternalStorageManager() }
    val noCelular = pasta?.startsWith(sistema.memoriaDoCelular) == true
    val semAcesso = noCelular && !acesso

    fun nomeDoLugar(d: String) = Local.entries.find { it.chave == d }?.titulo ?: when (File(d)) {
        ex.raiz -> "Pasta pessoal"
        sistema.memoriaDoCelular -> "Memória do celular"
        else -> File(d).name
    }
    fun mostrar(d: String) { escolhidos = emptySet(); erro = null; sistema.mostrarNoExplorador(janela.id, d, nomeDoLugar(d)) }
    fun ir(d: String) {
        if (d == destino) return
        historia = historia.take(ponto + 1) + d
        ponto = historia.lastIndex
        mostrar(d)
    }
    fun andar(passo: Int) { ponto += passo; mostrar(historia[ponto]) }

    /** Executa em segundo plano, mostra o erro se houver e atualiza as outras janelas. */
    fun fazer(acao: () -> Unit) {
        escopo.launch {
            erro = try {
                withContext(Dispatchers.IO) { acao() }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "$e"
            }
            escolhidos = emptySet()
            sistema.avisarMudancaNosArquivos()
        }
    }

    LaunchedEffect(destino, sistema.versaoDosArquivos, busca, acesso) {
        val termo = busca.trim()
        try {
            when {
                especial == Local.LIXEIRA -> descartados = withContext(Dispatchers.IO) { sistema.lixeiras().flatMap { l -> l.listar().map { l to it } } }
                pasta == null || semAcesso -> itens = emptyList()
                termo.isEmpty() -> itens = withContext(Dispatchers.IO) { ex.listar(pasta) }
                else -> {
                    delay(300)
                    buscando = true
                    itens = withContext(Dispatchers.IO) { ex.pesquisar(pasta, termo) { isActive } }
                }
            }
        } catch (e: IOException) {
            // A pasta pode ter sido apagada em outra janela ou pelo terminal.
            if (pasta?.exists() == false) ir(Local.COMPUTADOR.chave) else erro = e.message
        } finally {
            buscando = false
        }
    }

    val visiveis = remember(itens, ordem, decrescente, ocultos) {
        val base = itens.filter { (ocultos || !it.nome.startsWith(".")) && it.nome != Lixeira.NOME && Lixeira.NOME + "/" !in it.arquivo.path }
        val comparador = when (ordem) {
            Ordem.NOME -> compareBy(String.CASE_INSENSITIVE_ORDER) { i: Item -> i.nome }
            Ordem.DATA -> compareBy { i: Item -> i.modificadoEm }
            Ordem.TAMANHO -> compareBy { i: Item -> i.tamanho }
        }
        base.sortedWith(compareByDescending<Item> { it.pasta }.then(if (decrescente) comparador.reversed() else comparador))
    }
    val selecao = visiveis.filter { it.arquivo.path in escolhidos }

    fun abrir(item: Item) {
        if (item.pasta) ir(item.arquivo.path)
        else erro = runCatching { sistema.abrirArquivo(item.arquivo) }.exceptionOrNull()?.let { it.message ?: "$it" }
    }
    fun transferir(recortar: Boolean) { sistema.transferencia = Transferencia(selecao.map { it.arquivo }, recortar); varios = false }
    fun colar() { if (pasta != null) fazer { sistema.colarEm(pasta) } }

    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (pasta != null && uris.isNotEmpty()) fazer {
            uris.forEach { uri ->
                val novo = ex.criarArquivo(pasta, ex.nomeLivre(pasta, nomeDe(contexto, uri)))
                try {
                    val entrada = contexto.contentResolver.openInputStream(uri) ?: throw IOException("Não foi possível ler o arquivo")
                    entrada.use { e -> novo.outputStream().use(e::copyTo) }
                } catch (e: IOException) {
                    novo.delete()
                    throw e
                }
            }
        }
    }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val origem = exportando?.let(::File)
        exportando = null
        if (uri != null && origem != null) fazer {
            val saida = contexto.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Não foi possível gravar o arquivo")
            saida.use { s -> origem.inputStream().use { it.copyTo(s) } }
        }
    }

    val temSelecao = selecao.isNotEmpty()
    val podeColar = pasta != null && !semAcesso && sistema.transferencia != null
    fun menuDoItem(): List<ItemDeMenu?> = listOfNotNull(
        ItemDeMenu("Abrir", ativo = selecao.size == 1) { abrir(selecao.single()) },
        if (selecao.singleOrNull()?.pasta != false) null else ItemDeMenu("Abrir com outro aplicativo") { sistema.abrirComOutro(selecao.single().arquivo) },
        if (selecao.none { !it.pasta }) null else ItemDeMenu("Compartilhar") { sistema.compartilhar(selecao.map { it.arquivo }) },
        if (selecao.singleOrNull()?.pasta != false) null else ItemDeMenu("Editar como texto") {
            erro = runCatching { sistema.abrirNoEditor(selecao.single().arquivo) }.exceptionOrNull()?.message
        },
    ) + listOf(
        null,
        ItemDeMenu("Recortar", atalho = "Ctrl+X") { transferir(true) },
        ItemDeMenu("Copiar", atalho = "Ctrl+C") { transferir(false) },
        ItemDeMenu("Renomear", ativo = selecao.size == 1, atalho = "F2") { dialogo = Dialogo.RENOMEAR },
        ItemDeMenu("Mover para a Lixeira", atalho = "Del") { dialogo = Dialogo.LIXEIRA },
        null,
        ItemDeMenu("Exportar uma cópia", ativo = selecao.singleOrNull()?.pasta == false) {
            exportando = selecao.single().arquivo.path
            exportar.launch(selecao.single().nome)
        },
        ItemDeMenu("Propriedades", ativo = selecao.size == 1) { dialogo = Dialogo.DETALHES },
    )
    val menuDaPasta = listOf(
        ItemDeMenu("Nova pasta") { dialogo = Dialogo.NOVA_PASTA },
        ItemDeMenu("Novo arquivo") { dialogo = Dialogo.NOVO_ARQUIVO },
        ItemDeMenu("Importar do Android") { importar.launch(arrayOf("*/*")) },
        null,
        ItemDeMenu("Colar", ativo = podeColar, atalho = "Ctrl+V") { colar() },
        ItemDeMenu("Selecionar tudo", ativo = visiveis.isNotEmpty(), atalho = "Ctrl+A") { varios = true; escolhidos = visiveis.map { it.arquivo.path }.toSet() },
        null,
        ItemDeMenu("Abrir no Terminal") { pasta?.let { sistema.abrirTerminal(it) } },
        ItemDeMenu("Atualizar", atalho = "F5") { sistema.avisarMudancaNosArquivos() },
    )
    val menuExibir = Ordem.entries.map { o ->
        ItemDeMenu("Ordenar por ${o.titulo.lowercase()}", marcado = ordem == o) { if (ordem == o) decrescente = !decrescente else { ordem = o; decrescente = o != Ordem.NOME } }
    } + listOf(
        null,
        ItemDeMenu("Ícones", marcado = !emLista) { emLista = false },
        ItemDeMenu("Lista", marcado = emLista) { emLista = true },
        null,
        ItemDeMenu("Itens ocultos", marcado = ocultos) { ocultos = !ocultos },
    )

    BoxWithConstraints(
        Modifier.fillMaxSize().testTag("arquivos").onKeyEvent { e ->
            if (e.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onKeyEvent false
            when (e.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_F5 -> sistema.avisarMudancaNosArquivos()
                KeyEvent.KEYCODE_F2 -> if (selecao.size == 1) dialogo = Dialogo.RENOMEAR
                KeyEvent.KEYCODE_FORWARD_DEL -> if (temSelecao) dialogo = Dialogo.LIXEIRA
                KeyEvent.KEYCODE_C -> if (e.isCtrlPressed && temSelecao) transferir(false) else return@onKeyEvent false
                KeyEvent.KEYCODE_X -> if (e.isCtrlPressed && temSelecao) transferir(true) else return@onKeyEvent false
                KeyEvent.KEYCODE_V -> if (e.isCtrlPressed && podeColar) colar() else return@onKeyEvent false
                KeyEvent.KEYCODE_A -> if (e.isCtrlPressed) escolhidos = visiveis.map { it.arquivo.path }.toSet() else return@onKeyEvent false
                else -> return@onKeyEvent false
            }
            true
        }.focusRequester(painel).focusable(),
    ) {
        val estreita = maxWidth < 520.dp
        Column(Modifier.fillMaxSize()) {
            // Navegação e endereço
            BarraDeFerramentas {
                BotaoDeFerramenta(R.drawable.ic_esquerda, "Voltar", "explorador-voltar", ponto > 0) { andar(-1) }
                BotaoDeFerramenta(R.drawable.ic_avancar, "Avançar", "explorador-avancar", ponto < historia.lastIndex) { andar(1) }
                val acima = pasta?.takeIf { it != ex.raiz && it != sistema.memoriaDoCelular }?.parentFile
                BotaoDeFerramenta(R.drawable.ic_voltar, "Subir uma pasta", "pasta-acima", especial == null) { ir(acima?.path ?: Local.COMPUTADOR.chave) }
                if (!estreita) BotaoDeFerramenta(R.drawable.ic_recarregar, "Atualizar", "atualizar") { sistema.avisarMudancaNosArquivos() }
                Endereco(destino, ::nomeDoLugar, sistema, Modifier.weight(1f)) { digitado ->
                    val f = File(if (digitado.startsWith("~")) ex.raiz.path + digitado.drop(1) else digitado)
                    if (f.isDirectory) ir(f.path) else erro = "Esta pasta não existe: $digitado"
                }
                CampoPC(
                    busca, { busca = it }, "Pesquisar", "busca-de-arquivos", Modifier.width(if (estreita) 104.dp else 170.dp).padding(start = 5.dp),
                    if (estreita) null else R.drawable.ic_pesquisar,
                )
            }
            // Comandos
            if (pasta != null && !semAcesso && !LocalApertado.current) {
                BarraDeFerramentas(rolar = true) {
                    MenuEmBotao("Novo", R.drawable.ic_nova, "novo", menuDaPasta.take(3))
                    DivisorVertical()
                    BotaoDeFerramenta(R.drawable.ic_recortar, "Recortar", "recortar", temSelecao) { transferir(true) }
                    BotaoDeFerramenta(R.drawable.ic_copiar, "Copiar", "copiar", temSelecao) { transferir(false) }
                    BotaoDeFerramenta(R.drawable.ic_colar, "Colar", "colar", podeColar) { colar() }
                    BotaoDeFerramenta(R.drawable.ic_renomear, "Renomear", "renomear", selecao.size == 1) { dialogo = Dialogo.RENOMEAR }
                    BotaoDeFerramenta(R.drawable.ic_excluir, "Mover para a Lixeira", "excluir", temSelecao) { dialogo = Dialogo.LIXEIRA }
                    DivisorVertical()
                    BotaoDeFerramenta(R.drawable.ic_selecionar, "Selecionar vários", "selecionar-varios", ligado = varios) {
                        varios = !varios
                        if (!varios) escolhidos = emptySet()
                    }
                    MenuEmBotao("Exibir", if (emLista) R.drawable.ic_lista else R.drawable.ic_grade, "exibir", menuExibir)
                }
            }
            erro?.let { Aviso(it) }
            Row(Modifier.weight(1f)) {
                Locais(sistema, destino, estreita, ::ir)
                Box(Modifier.width(1.dp).fillMaxHeight().background(cores.outlineVariant))
                Box(
                    Modifier.weight(1f).fillMaxHeight().background(cores.background)
                        .pointerInput(destino) {
                            detectTapGestures(
                                onPress = { painel.requestFocus() },
                                onTap = { escolhidos = emptySet() }, onLongPress = { if (pasta != null) menuVazio = it.round() },
                            )
                        }
                        .botaoDireitoEm { if (pasta != null) menuVazio = it },
                ) {
                    when {
                        especial == Local.COMPUTADOR -> EsteComputador(sistema, acesso, ::ir)
                        especial == Local.LIXEIRA -> ConteudoDaLixeira(descartados, sistema, ::fazer)
                        semAcesso -> SemAcesso { pedirAcessoAosArquivos(sistema, contexto.packageName) }
                        visiveis.isEmpty() -> Text(
                            if (buscando) "Procurando..." else if (busca.isBlank()) "Esta pasta está vazia." else "Nada encontrado.",
                            Modifier.padding(16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                        else -> Itens(
                            visiveis, escolhidos, varios, emLista, sistema.transferencia, sistema.configuracoes.abrirComUmToque,
                            pesquisaEm = if (busca.isBlank()) null else destino,
                            aoEscolher = { item, somar ->
                                painel.requestFocus()
                                val p = item.arquivo.path
                                escolhidos = if (somar || varios) { if (p in escolhidos) escolhidos - p else escolhidos + p } else setOf(p)
                            },
                            aoAbrir = ::abrir, menu = ::menuDoItem,
                        )
                    }
                    if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    MenuPC(menuVazio != null, { menuVazio = null }, menuDaPasta, menuVazio)
                }
            }
            Situacao(
                when {
                    especial == Local.LIXEIRA -> "Itens: ${descartados.size}"
                    pasta == null || semAcesso -> ""
                    temSelecao -> "Selecionados: ${selecao.size} de ${visiveis.size}" + selecao.sumOf { it.tamanho }.let { if (it > 0) ", ${formatarBytes(it)}" else "" }
                    else -> "Itens: ${visiveis.size}"
                },
                if (noCelular) sistema.memoriaDoCelular else ex.raiz,
            )
        }
    }

    when (dialogo) {
        Dialogo.NOVA_PASTA, Dialogo.NOVO_ARQUIVO -> {
            val ehPasta = dialogo == Dialogo.NOVA_PASTA
            PedirNome(
                if (ehPasta) "Nova pasta" else "Novo arquivo", if (ehPasta) "Nova pasta" else "Novo documento.txt",
                { n -> dialogo = null; fazer { if (ehPasta) ex.criarPasta(pasta!!, n) else ex.criarArquivo(pasta!!, n) } }, { dialogo = null },
            )
        }
        Dialogo.RENOMEAR -> selecao.singleOrNull()?.let { i ->
            PedirNome("Renomear", i.nome, { n -> dialogo = null; fazer { ex.renomear(i.arquivo, n) } }, { dialogo = null })
        }
        Dialogo.LIXEIRA -> Confirmacao(
            if (selecao.size == 1) "Mover ${selecao[0].nome} para a Lixeira?" else "Mover ${selecao.size} itens para a Lixeira?",
            "Você pode restaurar depois, pela Lixeira.", "Mover",
            { val alvos = selecao.map { it.arquivo }; dialogo = null; varios = false; fazer { alvos.forEach { sistema.lixeiraDe(it).descartar(it) } } },
            { dialogo = null },
        )
        Dialogo.DETALHES -> selecao.singleOrNull()?.let { i -> Mensagem(i.nome, detalhes(i)) { dialogo = null } }
        null -> Unit
    }
}

/** Mostra o caminho por nome; ao tocar, vira um campo para digitar o endereço. */
@Composable
private fun Endereco(destino: String, nome: (String) -> String, sistema: Sistema, modifier: Modifier, aoIr: (String) -> Unit) {
    val foco = LocalFocusManager.current
    val casa = sistema.explorador.raiz.path
    fun legivel(d: String) = when {
        d.startsWith("@") -> nome(d)
        d.startsWith(casa) -> "~" + d.removePrefix(casa)
        else -> d
    }
    var texto by remember(destino) { mutableStateOf(legivel(destino)) }
    CampoPC(
        texto, { texto = it }, "Endereço", "endereco-da-pasta", modifier.padding(start = 3.dp),
        teclado = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
        acoes = KeyboardActions(onGo = { foco.clearFocus(); if (texto != legivel(destino)) aoIr(texto.trim()) }),
    )
}

@Composable
private fun MenuEmBotao(texto: String, icone: Int, etiqueta: String, itens: List<ItemDeMenu?>) {
    var aberto by remember { mutableStateOf(false) }
    Box {
        BotaoDeFerramenta(icone, texto, etiqueta, texto = texto) { aberto = true }
        MenuPC(aberto, { aberto = false }, itens)
    }
}

@Composable
private fun Locais(sistema: Sistema, destino: String, estreita: Boolean, aoIr: (String) -> Unit) {
    Column(
        Modifier.width(if (estreita) 46.dp else 168.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState()).padding(4.dp),
    ) {
        ItemLateral(Local.COMPUTADOR.icone, Local.COMPUTADOR.titulo, destino == Local.COMPUTADOR.chave, "local-COMPUTADOR", estreita) { aoIr(Local.COMPUTADOR.chave) }
        ItemLateral(R.drawable.pc_celular, "Memória do celular", destino == sistema.memoriaDoCelular.path, "local-celular", estreita) { aoIr(sistema.memoriaDoCelular.path) }
        Local.entries.filter { it.pasta != null }.forEach { l ->
            val alvo = sistema.pastaDe(l).path
            ItemLateral(l.icone, l.titulo, destino == alvo, "local-${l.name}", estreita) { aoIr(alvo) }
        }
        ItemLateral(R.drawable.pc_pasta, "Pasta pessoal", destino == sistema.explorador.raiz.path, "local-xos", estreita) { aoIr(sistema.explorador.raiz.path) }
        ItemLateral(Local.LIXEIRA.icone, Local.LIXEIRA.titulo, destino == Local.LIXEIRA.chave, "local-LIXEIRA", estreita) { aoIr(Local.LIXEIRA.chave) }
    }
}

@Composable
private fun EsteComputador(sistema: Sistema, acesso: Boolean, aoIr: (String) -> Unit) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(6.dp)) {
        Text("Pastas", color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Local.entries.filter { it.pasta != null }.chunked(3).forEach { linha ->
            Row {
                linha.forEach { l ->
                    Celula(l.icone, l.titulo, "pasta-${l.name}", Modifier.weight(1f)) { aoIr(sistema.pastaDe(l).path) }
                }
                repeat(3 - linha.size) { Box(Modifier.weight(1f)) }
            }
        }
        Text("Dispositivos", Modifier.padding(top = 6.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        val espaco by produceState<Pair<Long, Long>?>(null) {
            value = withContext(Dispatchers.IO) { sistema.memoriaDoCelular.let { it.usableSpace to it.totalSpace } }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).toque("disco") { aoIr(sistema.memoriaDoCelular.path) }.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.pc_celular), null, Modifier.size(40.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text("Memória do celular", color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
                espaco?.takeIf { it.second > 0 }?.let { (livre, total) ->
                    LinearProgressIndicator({ 1f - livre.toFloat() / total }, Modifier.fillMaxWidth(), trackColor = cores.outlineVariant)
                    Text("${formatarBytes(livre)} livres de ${formatarBytes(total)}", color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                if (!acesso) Text("Precisa da sua permissão para abrir", color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Locais do computador abrem com um toque, como os da barra lateral. */
@Composable
private fun Modifier.toque(etiqueta: String, aoAbrir: () -> Unit): Modifier {
    val abrir by rememberUpdatedState(aoAbrir)
    return testTag(etiqueta).semantics { onClick("Abrir") { abrir(); true } }.pointerInput(Unit) { detectTapGestures(onTap = { abrir() }) }
}

@Composable
private fun Celula(icone: Int, nome: String, etiqueta: String, modifier: Modifier, aoAbrir: () -> Unit) = Column(
    modifier.clip(RoundedCornerShape(6.dp)).toque(etiqueta, aoAbrir).padding(vertical = 8.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
) {
    Image(painterResource(icone), null, Modifier.size(42.dp))
    Text(nome, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Itens(
    itens: List<Item>, escolhidos: Set<String>, varios: Boolean, emLista: Boolean, transferencia: Transferencia?, umToque: Boolean,
    pesquisaEm: String?, aoEscolher: (Item, Boolean) -> Unit, aoAbrir: (Item) -> Unit, menu: () -> List<ItemDeMenu?>,
) {
    val cores = MaterialTheme.colorScheme
    @Composable
    fun Um(item: Item, conteudo: @Composable () -> Unit) {
        val escolhido = item.arquivo.path in escolhidos
        val recortado = transferencia?.recortar == true && item.arquivo in transferencia.arquivos
        var ponto by remember { mutableStateOf<IntOffset?>(null) }
        val escolher by rememberUpdatedState(aoEscolher)
        val abrir by rememberUpdatedState(aoAbrir)
        val jaEscolhido by rememberUpdatedState(escolhido)
        val muitos by rememberUpdatedState(varios)
        val direto by rememberUpdatedState(umToque)
        var ctrl by remember { mutableStateOf(false) }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp))
                .background(if (escolhido) cores.secondaryContainer else Color.Transparent).alpha(if (recortado) 0.5f else 1f)
                .semantics(mergeDescendants = true) { selected = escolhido; onClick("Abrir") { abrir(item); true } }
                .testTag("item-${item.nome}")
                .pointerInput(Unit) {
                    // Guarda se o Ctrl estava pressionado no clique do mouse.
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Press) ctrl = e.keyboardModifiers.isCtrlPressed } }
                }
                .pointerInput(item.arquivo.path) {
                    detectTapGestures(
                        onPress = { if (!muitos && !ctrl && !jaEscolhido) escolher(item, false) },
                        onTap = { if (direto && !muitos && !ctrl) abrir(item) else if (muitos || ctrl) escolher(item, true) else escolher(item, false) },
                        onDoubleTap = { if (!muitos) abrir(item) },
                        onLongPress = { if (!jaEscolhido) escolher(item, muitos); ponto = it.round() },
                    )
                }
                .botaoDireitoEm { if (!jaEscolhido) escolher(item, false); ponto = it },
        ) {
            conteudo()
            MenuPC(ponto != null, { ponto = null }, if (ponto != null) menu() else emptyList(), ponto)
        }
    }

    if (emLista || pesquisaEm != null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(4.dp)) {
            items(itens, key = { it.arquivo.path }) { item ->
                Um(item) {
                    Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
                        Image(painterResource(iconeDoArquivo(item.nome, item.pasta)), null, Modifier.size(24.dp))
                        Text(item.nome, Modifier.weight(1.6f), color = cores.onSurface, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            pesquisaEm?.let { item.arquivo.parent?.removePrefix(it)?.trim('/') } ?: dataCurta(item.modificadoEm), Modifier.weight(1f),
                            color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.StartEllipsis, style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            if (item.pasta) "" else formatarBytes(item.tamanho), Modifier.width(66.dp), textAlign = TextAlign.End,
                            color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(GridCells.Adaptive(86.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(6.dp)) {
            items(itens, key = { it.arquivo.path }) { item ->
                Um(item) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 3.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                        Miniatura(item)
                        Text(
                            item.nome, Modifier.height(32.dp), color = cores.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

/** Miniaturas pequenas e poucas: em um celular simples, cada foto inteira na memória pesaria. */
private val MINIATURAS = LruCache<String, ImageBitmap>(60)

@Composable
private fun Miniatura(item: Item) {
    val ehImagem = !item.pasta && Sistema.tipoDe(item.nome).startsWith("image/")
    val chave = "${item.arquivo.path}:${item.modificadoEm}"
    val foto by produceState(MINIATURAS.get(chave), chave) {
        if (value == null && ehImagem) value = withContext(Dispatchers.IO) {
            runCatching { abrirImagem(ImageDecoder.createSource(item.arquivo), 120) }.getOrNull()?.also { MINIATURAS.put(chave, it) }
        }
    }
    val f = foto
    if (f == null) Image(painterResource(iconeDoArquivo(item.nome, item.pasta)), null, Modifier.size(46.dp))
    else Image(f, null, Modifier.size(62.dp, 46.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop)
}

@Composable
private fun ConteudoDaLixeira(itens: List<Pair<Lixeira, Descartado>>, sistema: Sistema, fazer: (() -> Unit) -> Unit) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp)) {
            BotaoPC("Esvaziar Lixeira", "esvaziar", ativo = itens.isNotEmpty()) { sistema.confirmandoEsvaziar = true }
        }
        if (itens.isEmpty()) Text("A Lixeira está vazia.", Modifier.padding(16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        LazyColumn(Modifier.weight(1f)) {
            items(itens, key = { it.second.id }) { (lixeira, d) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Image(painterResource(iconeDoArquivo(d.nome, d.pasta)), null, Modifier.size(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodyMedium)
                        Text("Excluído em ${dataCurta(d.em)}, de ${d.origem.parentFile?.name}", color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                    BotaoPC("Restaurar", "restaurar-${d.nome}") { fazer { lixeira.restaurar(d) } }
                }
            }
        }
    }
}

@Composable
private fun Situacao(texto: String, raiz: File) {
    val cores = MaterialTheme.colorScheme
    val livre by produceState("", raiz) { value = withContext(Dispatchers.IO) { formatarBytes(raiz.usableSpace) } }
    Row(
        Modifier.fillMaxWidth().height(26.dp).background(cores.surfaceVariant).padding(start = 10.dp, end = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f).testTag("situacao"), color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.labelSmall)
        Text("Livre: $livre", color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SemAcesso(aoPedir: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Text("Para mostrar seus arquivos, o X-OS precisa do acesso a todos os arquivos do celular.", color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
        Text(
            "Com ele, o Explorador e o Terminal podem ler, mudar e apagar qualquer arquivo seu. Sem ele, use Importar e " +
                "Exportar. Dá para retirar o acesso em Configurações.",
            color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        BotaoPC("Abrir a permissão no Android", "pedir-acesso", principal = true, aoTocar = aoPedir)
    }
}

private fun dataCurta(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))

private fun detalhes(i: Item): String {
    val f = i.arquivo
    val pode = listOfNotNull("ler".takeIf { f.canRead() }, "alterar".takeIf { f.canWrite() }, "executar".takeIf { f.canExecute() })
    return listOfNotNull(
        "Tipo: " + if (i.pasta) "pasta" else Sistema.tipoDe(i.nome),
        if (i.pasta) null else "Tamanho: ${formatarBytes(i.tamanho)}",
        "Modificado: ${dataCurta(i.modificadoEm)}",
        "O X-OS pode: ${pode.joinToString().ifEmpty { "nada" }}",
        "Local: ${f.parent}",
    ).joinToString("\n")
}
