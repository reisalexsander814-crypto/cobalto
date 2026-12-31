package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.janelas.Area
import xos.janelas.Casa
import xos.janelas.distribuirIcones
import java.io.File
import kotlin.math.roundToInt

private const val LARGURA_DA_CASA = 84f
private const val ALTURA_DA_CASA = 86f

fun atalhoDe(f: File, s: Sistema) = ItemAbrivel(f.path, f.name, { Image(painterResource(iconeDoArquivo(f.name, f.isDirectory)), null, it) }) {
    if (f.isDirectory) s.abrirNoExplorador(f.path, f.name)
    else runCatching { s.abrirArquivo(f) }.onFailure { s.avisar("Não abriu", it.message ?: "$it") }
}

private fun atalhoDe(p: ProgramaDoWindows, s: Sistema) = ItemAbrivel(p.chave, p.atalho.nome, { Image(painterResource(R.drawable.pc_windows), null, it) }) { s.windows.abrir(p) }

private fun atalhoDe(l: Local, cheia: Boolean, s: Sistema) = ItemAbrivel(l.chave, l.titulo, {
    Image(painterResource(if (l == Local.LIXEIRA && cheia) R.drawable.pc_lixeira_cheia else l.icone), null, it)
}) { s.abrirLocal(l) }

private enum class Criando { PASTA, TEXTO }

/**
 * Ícones de atalhos e dos arquivos da pasta Área de Trabalho. Um toque seleciona, dois abrem,
 * arrastar muda de casa e o toque longo ou o botão direito mostra o menu.
 */
@Composable
fun AreaDeTrabalho(sistema: Sistema, area: Area) {
    val c = sistema.configuracoes
    val mesa = sistema.pastaDe(Local.MESA)
    var arquivos by remember { mutableStateOf<List<File>>(emptyList()) }
    var lixeiraCheia by remember { mutableStateOf(false) }
    var escolhido by remember { mutableStateOf<String?>(null) }
    var menuDaMesa by remember { mutableStateOf<IntOffset?>(null) }
    var criando by remember { mutableStateOf<Criando?>(null) }
    var renomeando by remember { mutableStateOf<File?>(null) }
    val escopo = rememberCoroutineScope()

    fun fazer(acao: () -> Unit) {
        escopo.launch {
            withContext(Dispatchers.IO) { runCatching(acao) }.onFailure { sistema.avisar("Área de Trabalho", it.message ?: "$it") }
            sistema.avisarMudancaNosArquivos()
        }
    }

    LaunchedEffect(sistema.versaoDosArquivos) {
        withContext(Dispatchers.IO) {
            val lidos = runCatching { sistema.explorador.listar(mesa).map { it.arquivo } }.getOrDefault(emptyList())
            val cheia = sistema.lixeiras().any { it.listar().isNotEmpty() }
            withContext(Dispatchers.Main) { arquivos = lidos; lixeiraCheia = cheia }
        }
    }
    LaunchedEffect(Unit) {
        if (c.atalhos.any { '/' in it && !it.startsWith(ProgramasDoWindows.CHAVE) }) sistema.carregarAplicativos()
        if (c.atalhos.any { it.startsWith(ProgramasDoWindows.CHAVE) }) withContext(Dispatchers.IO) { sistema.windows.procurar() }
    }

    val itens = c.atalhos.mapNotNull { k ->
        Local.entries.find { it.chave == k }?.let { atalhoDe(it, lixeiraCheia, sistema) }
            ?: Programa.entries.find { it.name == k && c.mostra(it) }?.let { atalhoDe(it, sistema) }
            ?: sistema.windows.programas.find { it.chave == k }?.let { atalhoDe(it, sistema) }
            ?: sistema.aplicativos.find { it.chave == k }?.let { atalhoDe(it, sistema) }
    } + arquivos.map { atalhoDe(it, sistema) }
    val linhas = (area.altura / ALTURA_DA_CASA).toInt()
    val colunas = (area.largura / LARGURA_DA_CASA).toInt()
    val casas = distribuirIcones(itens.map { it.chave }, c.casas, colunas, linhas)

    Box(
        Modifier.fillMaxSize().testTag("mesa")
            .pointerInput(Unit) { detectTapGestures(onTap = { escolhido = null }, onLongPress = { menuDaMesa = it.round() }) }
            .botaoDireitoEm { menuDaMesa = it },
    ) {
        itens.forEach { item ->
            key(item.chave) {
                IconeDaMesa(
                    item, casas.getValue(item.chave), escolhido == item.chave, c.abrirComUmToque,
                    aoEscolher = { escolhido = item.chave },
                    aoMover = { dx, dy ->
                        val casa = casas.getValue(item.chave)
                        val nova = Casa(
                            (casa.coluna + (dx / LARGURA_DA_CASA).roundToInt()).coerceIn(0, (colunas - 1).coerceAtLeast(0)),
                            (casa.linha + (dy / ALTURA_DA_CASA).roundToInt()).coerceIn(0, (linhas - 1).coerceAtLeast(0)),
                        )
                        // Guarda todas: mover um ícone não pode fazer os outros andarem. Na casa ocupada, trocam.
                        val outro = casas.entries.find { it.value == nova && it.key != item.chave }?.key
                        c.casas = casas + listOfNotNull(item.chave to nova, outro?.let { it to casa })
                    },
                    menu = menuDoIcone(item, lixeiraCheia, sistema, { renomeando = it }, ::fazer),
                )
            }
        }
        MenuPC(menuDaMesa != null, { menuDaMesa = null }, listOf(
            ItemDeMenu("Nova pasta") { criando = Criando.PASTA },
            ItemDeMenu("Novo documento de texto") { criando = Criando.TEXTO },
            ItemDeMenu("Colar", ativo = sistema.transferencia != null) { fazer { sistema.colarEm(mesa) } },
            null,
            ItemDeMenu("Organizar ícones") { c.casas = emptyMap() },
            ItemDeMenu("Atualizar") { sistema.avisarMudancaNosArquivos() },
            ItemDeMenu("Janelas lado a lado", ativo = sistema.janelas.ativa != null) { sistema.organizar() },
            null,
            ItemDeMenu("Abrir no Terminal") { sistema.abrirTerminal(mesa) },
            ItemDeMenu("Personalizar") { sistema.abrirConfiguracoes("PERSONALIZACAO") },
        ), menuDaMesa)
    }

    criando?.let { tipo ->
        PedirNome(
            if (tipo == Criando.PASTA) "Nova pasta" else "Novo documento de texto",
            sistema.explorador.nomeLivre(mesa, if (tipo == Criando.PASTA) "Nova pasta" else "Novo documento.txt"),
            aoConfirmar = { n ->
                criando = null
                fazer { if (tipo == Criando.PASTA) sistema.explorador.criarPasta(mesa, n) else sistema.explorador.criarArquivo(mesa, n) }
            },
            aoCancelar = { criando = null },
        )
    }
    renomeando?.let { f ->
        PedirNome("Renomear", f.name, { n -> renomeando = null; fazer { sistema.explorador.renomear(f, n) } }, { renomeando = null })
    }
}

private fun menuDoIcone(
    item: ItemAbrivel, lixeiraCheia: Boolean, sistema: Sistema, aoRenomear: (File) -> Unit, fazer: (() -> Unit) -> Unit,
): List<ItemDeMenu?> = buildList {
    add(ItemDeMenu("Abrir", acao = item.abrir))
    if (item.chave.startsWith("/")) {
        val f = File(item.chave)
        if (f.isFile) {
            add(ItemDeMenu("Abrir com outro aplicativo") { sistema.abrirComOutro(f) })
            add(ItemDeMenu("Compartilhar") { sistema.compartilhar(listOf(f)) })
        }
        add(null)
        add(ItemDeMenu("Recortar") { sistema.transferencia = Transferencia(listOf(f), recortar = true) })
        add(ItemDeMenu("Copiar") { sistema.transferencia = Transferencia(listOf(f), recortar = false) })
        add(ItemDeMenu("Renomear") { aoRenomear(f) })
        add(ItemDeMenu("Mover para a Lixeira") { fazer { sistema.lixeiraDe(f).descartar(f) } })
    } else {
        if (item.chave == Local.LIXEIRA.chave) {
            add(ItemDeMenu("Esvaziar Lixeira", ativo = lixeiraCheia) { sistema.confirmandoEsvaziar = true })
        }
        add(null)
        add(ItemDeMenu("Remover atalho") { sistema.configuracoes.atalhos -= item.chave })
    }
}

@Composable
private fun IconeDaMesa(
    item: ItemAbrivel, casa: Casa, escolhido: Boolean, umToque: Boolean,
    aoEscolher: () -> Unit, aoMover: (Float, Float) -> Unit, menu: List<ItemDeMenu?>,
) {
    val cores = MaterialTheme.colorScheme
    var arrasto by remember { mutableStateOf<Offset?>(null) }
    var ponto by remember { mutableStateOf<IntOffset?>(null) }
    val abrir by rememberUpdatedState(item.abrir)
    val escolher by rememberUpdatedState(aoEscolher)
    val mover by rememberUpdatedState(aoMover)
    val direto by rememberUpdatedState(umToque)
    val d = arrasto ?: Offset.Zero
    Box(
        Modifier
            .offset((casa.coluna * LARGURA_DA_CASA + d.x).dp, (casa.linha * ALTURA_DA_CASA + d.y).dp)
            .zIndex(if (arrasto != null) 1f else 0f)
            .size(LARGURA_DA_CASA.dp, ALTURA_DA_CASA.dp).padding(3.dp)
            .background(if (escolhido) cores.primary.copy(alpha = 0.26f) else Color.Transparent, RoundedCornerShape(6.dp))
            .border(1.dp, if (escolhido) cores.primary.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(6.dp))
            .semantics(mergeDescendants = true) { selected = escolhido; onClick("Abrir") { abrir(); true } }
            .testTag("icone-${item.chave}")
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { escolher() },
                    onDoubleTap = { if (!direto) abrir() },
                    onLongPress = { ponto = it.round() },
                    onTap = { if (direto) abrir() },
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { escolher(); ponto = null; arrasto = Offset.Zero },
                    onDragEnd = { arrasto?.let { mover(it.x, it.y) }; arrasto = null },
                    onDragCancel = { arrasto = null },
                ) { m, delta ->
                    m.consume()
                    arrasto = (arrasto ?: Offset.Zero) + Offset(delta.x / density, delta.y / density)
                }
            }
            .botaoDireitoEm { escolher(); ponto = it },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.width(78.dp).padding(top = 5.dp), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
            item.figura(Modifier.size(40.dp))
            Text(
                item.nome, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                // A sombra mantém o nome legível sobre qualquer imagem de fundo, inclusive clara.
                style = TextStyle(fontSize = 12.sp, lineHeight = 14.sp, shadow = Shadow(Color.Black, Offset(0f, 1f), 4f)),
            )
        }
        MenuPC(ponto != null, { ponto = null }, menu, ponto)
    }
}

/** Botão direito do mouse, com o lugar do clique para abrir o menu ali. */
internal fun Modifier.botaoDireitoEm(acao: (IntOffset) -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent()
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed && e.changes.none { it.isConsumed }) {
                e.changes.forEach { it.consume() }
                acao(e.changes.first().position.round())
            }
        }
    }
}

internal fun Modifier.botaoDireito(acao: () -> Unit) = botaoDireitoEm { acao() }

fun iconeDoArquivo(nome: String, pasta: Boolean): Int = when {
    pasta -> R.drawable.pc_pasta
    else -> when (nome.substringAfterLast('.', "").lowercase()) {
        "pdf" -> R.drawable.pc_arquivo_pdf
        "sh", "py", "js", "ts", "kt", "java", "c", "h", "cpp", "html", "css", "json", "xml", "yml", "yaml" -> R.drawable.pc_arquivo_codigo
        "txt", "md", "csv", "log" -> R.drawable.pc_arquivo_texto
        else -> when (Sistema.tipoDe(nome).substringBefore('/')) {
            "image" -> R.drawable.pc_arquivo_imagem
            "audio" -> R.drawable.pc_arquivo_audio
            "video" -> R.drawable.pc_arquivo_video
            "text" -> R.drawable.pc_arquivo_texto
            else -> R.drawable.pc_arquivo
        }
    }
}
