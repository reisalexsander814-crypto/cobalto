package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import xos.janelas.Area
import xos.janelas.Encaixe
import xos.janelas.Janela
import xos.janelas.Retangulo
import xos.janelas.visivelEm
import kotlin.math.ceil
import kotlin.math.min

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun Desktop(sistema: Sistema, aoSair: () -> Unit) = NaEscala(sistema.configuracoes.escala / 100f) {
    val ativa = sistema.janelas.ativa
    BackHandler(enabled = ativa != null) {
        val pagina = ativa?.let { sistema.paginas[it.id]?.pagina }
        if (pagina?.podeVoltar == true) pagina.voltar() else ativa?.let { sistema.minimizar(it.id) }
    }
    BackHandler(enabled = sistema.visaoGeral) { sistema.visaoGeral = false }
    BackHandler(enabled = sistema.painel != null) { sistema.painel = null }

    val repouso = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    val precisaDeTeclado = ativa != null && !sistema.visaoGeral && Programa.valueOf(ativa.programa).usaTeclado
    LaunchedEffect(ativa?.id, sistema.visaoGeral) {
        // Sem isto, o texto digitado continuaria indo para a janela de trás.
        if (!precisaDeTeclado) {
            // O foco descansa aqui. Solto, a primeira tecla o levaria a um campo e abriria o teclado virtual.
            // O Explorador guarda o próprio foco, para os atalhos de arquivo funcionarem.
            if (ativa?.programa != Programa.ARQUIVOS.name || sistema.visaoGeral) repouso.requestFocus()
            teclado?.hide()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().papelDeParede(sistema.configuracoes).windowInsetsPadding(WindowInsets.displayCutout).imePadding()
            .semantics { testTagsAsResourceId = true },
    ) {
        Box(Modifier.size(1.dp).focusRequester(repouso).focusable())
        val largura = maxWidth.value
        val apertado = WindowInsets.isImeVisible && maxHeight < 300.dp && ativa != null
        CompositionLocalProvider(LocalApertado provides apertado) { Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                val area = Area(maxWidth.value, maxHeight.value)
                // O espaço que sobra com o teclado é passageiro: não serve para posicionar janelas.
                SideEffect { if (!apertado) sistema.area = area }
                // Coberta por uma janela maximizada ou pela visão geral, a área de trabalho não precisa gastar bateria.
                if (ativa?.maximizada != true && !sistema.visaoGeral) AreaDeTrabalho(sistema, area)
                Janelas(sistema, area)
                if (sistema.painel != null) {
                    Box(
                        Modifier.fillMaxSize().zIndex(CAMADA_DOS_PAINEIS)
                            .clickable(remember { MutableInteractionSource() }, indication = null) { sistema.painel = null },
                    )
                }
                val largo = area.largura >= 560f
                PainelSuspenso(sistema, Painel.MENU, Alignment.BottomStart, area, if (largo) 600f else 420f) { MenuIniciar(sistema, largo, aoSair) }
                PainelSuspenso(sistema, Painel.RAPIDO, Alignment.BottomEnd, area, 330f) { AjustesRapidos(sistema) }
                PainelSuspenso(sistema, Painel.AGENDA, Alignment.BottomEnd, area, if (area.altura < 460f) 640f else 340f) {
                    Agenda(sistema, ladoALado = area.altura < 460f && area.largura >= 640f)
                }
                AvisoRapido(sistema, Modifier.align(Alignment.BottomEnd).zIndex(CAMADA_DOS_PAINEIS + 1))
            }
            if (!apertado) BarraDeTarefas(sistema, largura, aoSair)
        } }
    }

    sistema.colagem?.let { (sessao, texto) ->
        Confirmacao(
            titulo = "Colar várias linhas no terminal?",
            texto = "Cada linha pode ser executada na hora. Início do texto:\n\n" + texto.take(300),
            acao = "Colar",
            aoConfirmar = { sistema.colagem = null; sessao.colar(texto) },
            aoCancelar = { sistema.colagem = null },
        )
    }
    if (sistema.confirmandoEsvaziar) {
        Confirmacao(
            "Esvaziar a Lixeira?", "Tudo que está nela será apagado. Não dá para desfazer.", "Esvaziar",
            aoConfirmar = { sistema.confirmandoEsvaziar = false; sistema.esvaziarLixeira() },
            aoCancelar = { sistema.confirmandoEsvaziar = false },
        )
    }
    when {
        sistema.mostrarNovidades -> JanelaDeNovidades(sistema)
        else -> sistema.atualizador.oferta?.let { OfertaDeAtualizacao(it, sistema) }
    }
    LaunchedEffect(Unit) {
        // Espera o desktop aparecer: procurar atualização nunca pode atrasar a abertura.
        delay(5_000)
        if (sistema.configuracoes.avisarAtualizacao) sistema.atualizador.procurarSozinho()
    }
    sistema.confirmandoFechar?.let { id ->
        Confirmacao(
            titulo = "Fechar sem salvar?",
            texto = "As alterações em ${sistema.janelas.janelas.find { it.id == id }?.titulo} serão perdidas.",
            acao = "Fechar sem salvar",
            aoConfirmar = { sistema.fechar(id) },
            aoCancelar = { sistema.confirmandoFechar = null },
        )
    }
}

private const val CAMADA_DOS_PAINEIS = 1_000f
private const val CAMADA_DA_PREVIA = 900f

@Composable
private fun BoxScope.PainelSuspenso(
    sistema: Sistema, qual: Painel, lado: Alignment, area: Area, largura: Float, conteudo: @Composable () -> Unit,
) {
    val animar = sistema.configuracoes.animar
    AnimatedVisibility(
        sistema.painel == qual,
        Modifier.align(lado).zIndex(CAMADA_DOS_PAINEIS),
        enter = fadeIn(tween(if (animar) 110 else 0)) + slideInVertically(tween(if (animar) 150 else 0)) { it / 14 },
        exit = fadeOut(tween(if (animar) 90 else 0)),
    ) {
        Surface(
            Modifier.padding(6.dp).widthIn(max = largura.dp).fillMaxWidth().heightIn(max = (area.altura - 12f).coerceIn(0f, 580f).dp),
            RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shadowElevation = 14.dp,
        ) { conteudo() }
    }
}

@Composable
private fun AvisoRapido(sistema: Sistema, modifier: Modifier) {
    val ultimo = sistema.avisos.firstOrNull()
    var visto by remember { mutableIntStateOf(0) }
    if (ultimo == null || ultimo.id <= visto || sistema.painel != null) return
    LaunchedEffect(ultimo.id) {
        delay(4_000)
        visto = ultimo.id
    }
    Surface(
        onClick = { visto = ultimo.id; ultimo.aoTocar?.invoke() },
        modifier = modifier.padding(10.dp).widthIn(max = 330.dp).testTag("aviso-rapido"),
        shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
            Text(ultimo.titulo, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Text(ultimo.texto, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// region Janelas

/** Uma célula por janela, com espaço para o nome em cima. Usa as colunas que deixam as miniaturas maiores. */
private fun celulasDaVisaoGeral(janelas: List<Janela>, area: Area): List<Retangulo> {
    val lugares = janelas.map { it.visivelEm(area) }
    fun celulas(colunas: Int): List<Retangulo> {
        val linhas = ceil(janelas.size / colunas.toFloat())
        val l = area.largura / colunas
        val a = area.altura / linhas
        return List(janelas.size) { Retangulo(it % colunas * l + 12f, it / colunas * a + 40f, l - 24f, a - 52f) }
    }
    return (1..janelas.size.coerceAtLeast(1)).map(::celulas).maxBy { cs ->
        cs.zip(lugares).minOfOrNull { (c, w) -> min(c.largura / w.largura, c.altura / w.altura) } ?: 0f
    }
}

@Composable
private fun BoxScope.Janelas(sistema: Sistema, area: Area) {
    val guardado = rememberSaveableStateHolder()
    val estado = sistema.janelas
    var previa by remember { mutableStateOf<Encaixe?>(null) }
    val porId = estado.janelas.withIndex().filter { it.value.mesa == estado.mesa }.sortedBy { it.value.id }
    val celulas = if (sistema.visaoGeral) celulasDaVisaoGeral(porId.map { it.value }, area) else emptyList()

    if (sistema.visaoGeral) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).testTag("fundo-da-visao-geral")
                .clickable(remember { MutableInteractionSource() }, indication = null) { sistema.visaoGeral = false },
        )
    }
    // Composição em ordem fixa e empilhamento por zIndex: trazer para a frente não recria a janela.
    porId.forEachIndexed { posicao, (ordem, janela) ->
        if (janela.minimizada && !sistema.visaoGeral) return@forEachIndexed
        key(janela.id) {
            Moldura(janela, janela.id == estado.ativa?.id, area, celulas.getOrNull(posicao), sistema, { previa = it }, Modifier.zIndex(ordem.toFloat())) {
                guardado.SaveableStateProvider(janela.id) { ConteudoDaJanela(janela, sistema) }
            }
        }
    }
    if (sistema.visaoGeral) {
        porId.forEachIndexed { posicao, (_, janela) ->
            key(janela.id) { CapaDaMiniatura(janela, celulas[posicao], sistema) }
        }
    }
    previa?.em(area)?.let { p ->
        Box(
            Modifier.offset(p.x.dp, p.y.dp).size(p.largura.dp, p.altura.dp).zIndex(CAMADA_DA_PREVIA).padding(5.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(8.dp)),
        )
    }
    LaunchedEffect(estado.janelas.map { it.id }) {
        // Esquece o estado das janelas que não existem mais.
        guardadas.removeAll { id -> (estado.janelas.none { it.id == id }).also { if (it) guardado.removeState(id) } }
        guardadas.addAll(estado.janelas.map { it.id })
    }
}

private val guardadas = mutableSetOf<Int>()

/** Cobre a miniatura: um toque escolhe a janela, em vez de mexer no conteúdo dela. */
@Composable
private fun CapaDaMiniatura(j: Janela, celula: Retangulo, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    Column(
        Modifier.offset((celula.x - 6f).dp, (celula.y - 34f).dp).size((celula.largura + 12f).dp, (celula.altura + 42f).dp)
            .zIndex(CAMADA_DA_PREVIA).clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button) { sistema.focar(j.id) }.testTag("miniatura-${j.id}"),
    ) {
        Row(Modifier.fillMaxWidth().height(32.dp).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Programa.valueOf(j.programa).icone), null, Modifier.size(18.dp))
            Text(
                j.titulo, Modifier.weight(1f).padding(horizontal = 7.dp), color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
            )
            Box(
                Modifier.size(32.dp).clickable(role = Role.Button) { sistema.pedirFechar(j.id) }.testTag("fechar-miniatura-${j.id}"),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_fechar), "Fechar ${j.titulo}", Modifier.size(15.dp), tint = Color.White) }
        }
    }
}

@Composable
private fun Moldura(
    janela: Janela,
    ativa: Boolean,
    area: Area,
    celula: Retangulo?,
    sistema: Sistema,
    aoPrever: (Encaixe?) -> Unit,
    modifier: Modifier = Modifier,
    conteudo: @Composable () -> Unit,
) {
    val id = janela.id
    val cheia = LocalApertado.current && ativa
    val lugar = if (cheia) Retangulo(0f, 0f, area.largura, area.altura) else janela.visivelEm(area)
    val forma = RoundedCornerShape(if (cheia || janela.maximizada && celula == null) 0.dp else 12.dp)
    val cores = MaterialTheme.colorScheme
    val animar = sistema.configuracoes.animar
    val entrada = remember { Animatable(if (animar) 0f else 1f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(140)) }

    // Vai da posição normal à miniatura e volta. A janela continua viva: nada é fotografado.
    val passagem by animateFloatAsState(if (celula != null) 1f else 0f, if (animar) tween(190) else snap(), label = "visao")
    var ultimaCelula by remember { mutableStateOf(celula) }
    if (celula != null && celula != ultimaCelula) ultimaCelula = celula
    val alvo = ultimaCelula ?: lugar
    val reducao = min(1f, min(alvo.largura / lugar.largura, alvo.altura / lugar.altura))
    val escala = lerp(1f, reducao, passagem)
    val x = lerp(lugar.x, alvo.x + (alvo.largura - lugar.largura * reducao) / 2, passagem)
    val y = lerp(lugar.y, alvo.y + (alvo.altura - lugar.altura * reducao) / 2, passagem)

    Box(
        modifier
            .offset(x.dp, y.dp)
            .size(lugar.largura.dp, lugar.altura.dp)
            .testTag("janela-$id")
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                alpha = entrada.value
                scaleX = escala
                scaleY = escala
            }
            .shadow(if (!sistema.configuracoes.modoDeUso.sombras) 0.dp else if (ativa) 14.dp else 4.dp, forma)
            .clip(forma)
            .background(cores.surface)
            .border(1.dp, if (ativa) cores.outline.copy(alpha = 0.55f) else cores.outlineVariant, forma)
            .pointerInput(id) {
                // Passo inicial: a janela vem para a frente sem roubar o toque do conteúdo.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (sistema.janelas.ativa?.id != id) sistema.focar(id)
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!cheia) BarraDeTitulo(janela, ativa, lugar, area, sistema, aoPrever)
            Box(Modifier.weight(1f).fillMaxWidth()) { conteudo() }
        }
        // A linha de luz diz qual janela está em uso.
        if (ativa && !cheia) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(cores.linhaDeDestaque()))
        if (!janela.maximizada && !cheia) Alcas(id, sistema)
    }
}

@Composable
private fun BarraDeTitulo(janela: Janela, ativa: Boolean, lugar: Retangulo, area: Area, sistema: Sistema, aoPrever: (Encaixe?) -> Unit) {
    val id = janela.id
    val cores = MaterialTheme.colorScheme
    val lugarAtual by rememberUpdatedState(lugar)
    val areaAtual by rememberUpdatedState(area)
    val cor = if (ativa) cores.onSurface else cores.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth().height(38.dp)
            .background(if (ativa) Brush.verticalGradient(listOf(cores.surfaceContainerHighest, cores.surfaceVariant)) else SolidColor(cores.surfaceVariant))
            .pointerInput(id) {
                var encaixe: Encaixe? = null
                detectDragGestures(
                    onDragStart = { sistema.soltarMaximizada(id, it.x / density) },
                    onDragEnd = { encaixe?.let { sistema.encaixar(id, it) }; encaixe = null; aoPrever(null) },
                    onDragCancel = { encaixe = null; aoPrever(null) },
                ) { m, d ->
                    m.consume()
                    sistema.mover(id, d.x / density, d.y / density)
                    val px = lugarAtual.x + m.position.x / density
                    val py = lugarAtual.y + m.position.y / density
                    encaixe = Encaixe.aoSoltarEm(px, py, areaAtual)
                    aoPrever(encaixe)
                }
            }
            .pointerInput(id) { detectTapGestures(onDoubleTap = { sistema.alternarMaximizada(id) }) }
            .testTag("titulo-$id"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(Programa.valueOf(janela.programa).icone), null, Modifier.padding(start = 10.dp, end = 8.dp).size(18.dp))
        Text(
            janela.titulo, Modifier.weight(1f), color = cor, fontWeight = if (ativa) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
        )
        BotaoDaJanela(R.drawable.ic_minimizar, "Minimizar", "minimizar-$id", cor) { sistema.minimizar(id) }
        BotaoDaJanela(
            if (janela.maximizada) R.drawable.ic_restaurar else R.drawable.ic_maximizar,
            if (janela.maximizada) "Restaurar" else "Maximizar", "maximizar-$id", cor,
        ) { sistema.alternarMaximizada(id) }
        BotaoDaJanela(R.drawable.ic_fechar, "Fechar", "fechar-$id", cor, sobre = Color(0xFFC8372D)) { sistema.pedirFechar(id) }
    }
}

@Composable
private fun BotaoDaJanela(icone: Int, descricao: String, etiqueta: String, cor: Color, sobre: Color? = null, aoTocar: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    val ponteiro by interacao.collectIsHoveredAsState()
    Box(
        Modifier.width(44.dp).fillMaxHeight()
            .background(if (ponteiro) sobre ?: MaterialTheme.colorScheme.outlineVariant else Color.Transparent)
            .hoverable(interacao).clickable(role = Role.Button, onClick = aoTocar).testTag(etiqueta),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icone), descricao, Modifier.size(16.dp), tint = if (ponteiro && sobre != null) Color.White else cor) }
}

/** Bordas e canto que redimensionam. São mais largas que a linha visível, para acertar com o dedo. */
@Composable
private fun BoxScope.Alcas(id: Int, sistema: Sistema) {
    fun Modifier.alca(chave: String, acao: (Float, Float) -> Unit) = pointerInput(id, chave) {
        detectDragGestures { m, d -> m.consume(); acao(d.x / density, d.y / density) }
    }
    Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 38.dp, bottom = 26.dp).width(9.dp).alca("lado") { x, _ -> sistema.redimensionar(id, x, 0f) })
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(end = 26.dp).height(9.dp).alca("baixo") { _, y -> sistema.redimensionar(id, 0f, y) })
    Box(
        Modifier.align(Alignment.BottomEnd).size(28.dp).alca("canto") { x, y -> sistema.redimensionar(id, x, y) }.testTag("redimensionar-$id"),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Icon(
            painterResource(R.drawable.ic_redimensionar), "Redimensionar", Modifier.padding(2.dp).size(15.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

// endregion
