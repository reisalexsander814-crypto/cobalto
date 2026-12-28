package io.github.reisalexsander814_crypto.cobalto

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import java.util.Date
import kotlinx.coroutines.delay
import xos.janelas.Area
import xos.janelas.Janela
import xos.janelas.visivelEm

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Desktop(sistema: Sistema, aoSair: () -> Unit) {
    val ativa = sistema.janelas.ativa
    BackHandler(enabled = ativa != null) {
        val aba = ativa?.let { sistema.abas[it.id] }
        if (aba?.podeVoltar == true) aba.voltar() else ativa?.let { sistema.minimizar(it.id) }
    }
    BackHandler(enabled = sistema.painel != null) { sistema.painel = null }

    val foco = LocalFocusManager.current
    val teclado = LocalSoftwareKeyboardController.current
    val precisaDeTeclado = ativa != null && Programa.valueOf(ativa.programa).usaTeclado
    LaunchedEffect(ativa?.id) {
        // Sem isto, o texto digitado continuaria indo para a janela de trás.
        if (!precisaDeTeclado) {
            foco.clearFocus(force = true)
            teclado?.hide()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .papelDeParede(sistema.configuracoes)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .imePadding()
            .semantics { testTagsAsResourceId = true },
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val area = Area(maxWidth.value, maxHeight.value)
            SideEffect { sistema.area = area }
            // Coberta por uma janela maximizada, a área de trabalho não precisa gastar bateria.
            if (ativa?.maximizada != true) AreaDeTrabalho(sistema)
            Janelas(sistema, area)
            if (sistema.painel != null) {
                Box(
                    Modifier.fillMaxSize().zIndex(CAMADA_DOS_PAINEIS)
                        .clickable(remember { MutableInteractionSource() }, indication = null) { sistema.painel = null },
                )
            }
            PainelFlutuante(sistema.painel == Painel.MENU, Alignment.BottomStart, area) { MenuInicial(sistema) }
            PainelFlutuante(sistema.painel == Painel.AVISOS, Alignment.BottomEnd, area) { CentralDeAvisos(sistema) }
            AvisoRapido(sistema, Modifier.align(Alignment.TopCenter).zIndex(CAMADA_DOS_PAINEIS + 1))
        }
        // A barra fica fora da área das janelas: nada consegue cobrir o botão Sair.
        BarraDeTarefas(sistema, ativa?.id, aoSair)
    }

    sistema.colagem?.let { (id, texto) ->
        Confirmacao(
            titulo = "Colar várias linhas no terminal?",
            texto = "Cada linha pode ser executada na hora. Início do texto:\n\n" + texto.take(300),
            acao = "Colar",
            aoConfirmar = { sistema.colagem = null; sistema.terminais[id]?.getOrNull()?.colar(texto) },
            aoCancelar = { sistema.colagem = null },
        )
    }
}

private const val CAMADA_DOS_PAINEIS = 1_000f

@Composable
private fun BoxScope.PainelFlutuante(aberto: Boolean, lado: Alignment, area: Area, conteudo: @Composable () -> Unit) {
    AnimatedVisibility(
        aberto,
        Modifier.align(lado).zIndex(CAMADA_DOS_PAINEIS),
        enter = fadeIn(tween(120)) + slideInVertically(tween(160)) { it / 12 },
        exit = fadeOut(tween(100)),
    ) {
        Surface(
            Modifier.padding(8.dp).widthIn(max = 380.dp).fillMaxWidth()
                .heightIn(max = (area.altura - 16f).coerceIn(0f, 620f).dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 12.dp,
        ) { conteudo() }
    }
}

@Composable
private fun AvisoRapido(sistema: Sistema, modifier: Modifier) {
    val ultimo = sistema.avisos.firstOrNull()
    var visto by remember { mutableIntStateOf(0) }
    if (ultimo == null || ultimo.id <= visto || sistema.painel == Painel.AVISOS) return
    LaunchedEffect(ultimo.id) {
        delay(4_000)
        visto = ultimo.id
    }
    Surface(
        onClick = { visto = ultimo.id; ultimo.aoTocar?.invoke() },
        modifier = modifier.padding(12.dp).widthIn(max = 420.dp).testTag("aviso-rapido"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(ultimo.titulo, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Text(ultimo.texto, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaDeTrabalho(sistema: Sistema) {
    val c = sistema.configuracoes
    LaunchedEffect(Unit) { if (c.favoritos.any { '/' in it }) sistema.carregarAplicativos() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            c.favoritos.forEach { chave ->
                val programa = Programa.entries.find { it.name == chave }
                val app = if (programa == null) sistema.aplicativos.find { it.chave == chave } else null
                if (programa != null || app != null) {
                    Icone(
                        nome = programa?.titulo ?: app!!.nome,
                        etiqueta = "icone-$chave",
                        aoTocar = { if (programa != null) sistema.abrir(programa) else sistema.abrirDoAndroid(app!!.componente) },
                        acao = "Tirar da área de trabalho",
                        aoEscolherAcao = { c.favoritos -= chave },
                    ) { FiguraDoPrograma(programa, app) }
                }
            }
        }
        if (c.mostrarPainel) PainelDoDesktop()
    }
}

/** Quadrado com a cor de destaque para o que é do X-OS; os aplicativos do Android mantêm o ícone deles. */
@Composable
internal fun FiguraDoPrograma(programa: Programa?, app: AppInstalado?) {
    val cores = MaterialTheme.colorScheme
    if (programa != null) {
        Box(
            Modifier.size(44.dp).background(cores.secondaryContainer, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(programa.icone), null, Modifier.size(24.dp), tint = cores.primary) }
    } else if (app?.icone != null) {
        Image(app.icone, null, Modifier.size(44.dp).padding(2.dp))
    } else {
        Icon(painterResource(R.drawable.ic_aplicativos), null, Modifier.size(44.dp).padding(8.dp), tint = cores.onSurfaceVariant)
    }
}

/** Toque abre; toque longo ou botão direito do mouse mostra a ação extra. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Icone(
    nome: String,
    etiqueta: String,
    aoTocar: () -> Unit,
    acao: String,
    aoEscolherAcao: () -> Unit,
    modifier: Modifier = Modifier,
    figura: @Composable () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier
                .width(82.dp)
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(onLongClick = { menu = true }, onLongClickLabel = acao, onClick = aoTocar)
                .botaoDireito { menu = true }
                .testTag(etiqueta)
                .padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            figura()
            Text(
                nome,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(acao) }, { menu = false; aoEscolherAcao() })
        }
    }
}

internal fun Modifier.botaoDireito(acao: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent()
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                e.changes.forEach { it.consume() }
                acao()
            }
        }
    }
}

@Composable
private fun Janelas(sistema: Sistema, area: Area) {
    val guardado = rememberSaveableStateHolder()
    val estado = sistema.janelas
    // Composição em ordem fixa e empilhamento por zIndex: trazer para a frente não recria a janela.
    estado.janelas.withIndex().sortedBy { it.value.id }.forEach { (ordem, janela) ->
        if (janela.minimizada) return@forEach
        key(janela.id) {
            Moldura(
                janela = janela,
                ativa = janela.id == estado.ativa?.id,
                area = area,
                aoFocar = { sistema.focar(janela.id) },
                aoMinimizar = { sistema.minimizar(janela.id) },
                aoMaximizar = { sistema.alternarMaximizada(janela.id) },
                aoFechar = { sistema.pedirFechar(janela.id) },
                aoMover = { dx, dy -> sistema.mover(janela.id, dx, dy) },
                aoRedimensionar = { dx, dy -> sistema.redimensionar(janela.id, dx, dy) },
                modifier = Modifier.zIndex(ordem.toFloat()),
            ) {
                guardado.SaveableStateProvider(janela.id) { ConteudoDaJanela(janela, sistema) }
            }
        }
    }
    sistema.confirmandoFechar?.let { id ->
        Confirmacao(
            titulo = "Fechar sem salvar?",
            texto = "As alterações em ${estado.janelas.find { it.id == id }?.titulo} serão perdidas.",
            acao = "Fechar sem salvar",
            aoConfirmar = { sistema.fechar(id) },
            aoCancelar = { sistema.confirmandoFechar = null },
        )
    }
}

@Composable
private fun Moldura(
    janela: Janela,
    ativa: Boolean,
    area: Area,
    aoFocar: () -> Unit,
    aoMinimizar: () -> Unit,
    aoMaximizar: () -> Unit,
    aoFechar: () -> Unit,
    aoMover: (Float, Float) -> Unit,
    aoRedimensionar: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    conteudo: @Composable () -> Unit,
) {
    val lugar = janela.visivelEm(area)
    val forma = RoundedCornerShape(if (janela.maximizada) 0.dp else 14.dp)
    val cores = MaterialTheme.colorScheme
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(150)) }

    Column(
        modifier
            .offset(lugar.x.dp, lugar.y.dp)
            .size(lugar.largura.dp, lugar.altura.dp)
            .testTag("janela-${janela.id}")
            .graphicsLayer {
                alpha = entrada.value
                scaleX = 0.96f + 0.04f * entrada.value
                scaleY = scaleX
            }
            .shadow(if (ativa) 12.dp else 3.dp, forma)
            .clip(forma)
            .background(cores.surface)
            .border(1.dp, if (ativa) cores.primary else cores.outlineVariant, forma)
            .pointerInput(janela.id) {
                // Passo inicial: a janela vem para a frente sem roubar o toque do conteúdo.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    aoFocar()
                }
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(if (ativa) cores.secondaryContainer else cores.surfaceVariant)
                .arrastar(janela.id, aoMover)
                .pointerInput(janela.id) { detectTapGestures(onDoubleTap = { aoMaximizar() }) }
                .testTag("titulo-${janela.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cor = if (ativa) cores.onSecondaryContainer else cores.onSurfaceVariant
            Icon(
                painterResource(Programa.valueOf(janela.programa).icone), null,
                Modifier.padding(start = 12.dp, end = 8.dp).size(18.dp), tint = cor,
            )
            Text(
                janela.titulo, Modifier.weight(1f), color = cor,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
            )
            BotaoDeIcone(R.drawable.ic_minimizar, "Minimizar", "minimizar-${janela.id}", cor, aoMinimizar)
            BotaoDeIcone(
                if (janela.maximizada) R.drawable.ic_restaurar else R.drawable.ic_maximizar,
                if (janela.maximizada) "Restaurar" else "Maximizar", "maximizar-${janela.id}", cor, aoMaximizar,
            )
            BotaoDeIcone(R.drawable.ic_fechar, "Fechar", "fechar-${janela.id}", cor, aoFechar)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { conteudo() }
        if (!janela.maximizada) {
            Box(
                Modifier.fillMaxWidth().height(24.dp).background(cores.surfaceVariant),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier.width(64.dp).fillMaxHeight().arrastar(janela.id, aoRedimensionar)
                        .testTag("redimensionar-${janela.id}"),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_redimensionar), "Redimensionar",
                        Modifier.padding(end = 4.dp).size(18.dp), tint = cores.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Entrega o deslocamento em dp, a mesma unidade do gerenciador de janelas. */
private fun Modifier.arrastar(chave: Any, aoArrastar: (Float, Float) -> Unit) =
    pointerInput(chave) {
        detectDragGestures { mudanca, d ->
            mudanca.consume()
            aoArrastar(d.x / density, d.y / density)
        }
    }

@Composable
internal fun BotaoDeIcone(
    @DrawableRes icone: Int,
    descricao: String,
    etiqueta: String,
    cor: Color = MaterialTheme.colorScheme.onSurface,
    aoTocar: () -> Unit,
) {
    IconButton(onClick = aoTocar, modifier = Modifier.size(48.dp).testTag(etiqueta)) {
        Icon(painterResource(icone), descricao, Modifier.size(20.dp), tint = cor)
    }
}

@Composable
private fun BarraDeTarefas(sistema: Sistema, ativa: Int?, aoSair: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    val janelas = sistema.janelas.janelas.sortedBy { it.id }
    Surface(color = cores.surface, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp), shadowElevation = 6.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoDeIcone(R.drawable.ic_menu, "Menu", "menu", cores.primary) { sistema.alternarPainel(Painel.MENU) }
            val rolagem = rememberScrollState()
            val passo = with(LocalDensity.current) { 50.dp.roundToPx() }
            // Com muitas janelas, mantém à vista o botão da que está na frente.
            LaunchedEffect(ativa) {
                val posicao = janelas.indexOfFirst { it.id == ativa }
                if (posicao >= 0) rolagem.animateScrollTo(posicao * passo)
            }
            Row(
                Modifier.weight(1f).horizontalScroll(rolagem),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) { janelas.forEach { BotaoDaJanela(it, it.id == ativa, sistema) } }
            Relogio()
            Box {
                BotaoDeIcone(R.drawable.ic_avisos, "Avisos: ${sistema.avisosNovos} novos", "avisos", cores.onSurface) {
                    sistema.alternarPainel(Painel.AVISOS)
                }
                if (sistema.avisosNovos > 0) {
                    Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(9.dp).background(cores.primary, CircleShape))
                }
            }
            Button(
                onClick = aoSair,
                modifier = Modifier.heightIn(min = 48.dp).testTag("sair"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = cores.error, contentColor = cores.onError),
            ) { Text("Sair") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotaoDaJanela(j: Janela, ativa: Boolean, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (ativa) cores.secondaryContainer else Color.Transparent)
                .combinedClickable(onLongClick = { menu = true }, onLongClickLabel = "Opções da janela") {
                    sistema.alternarPelaBarra(j.id)
                }
                .botaoDireito { menu = true }
                .testTag("barra-${j.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(Programa.valueOf(j.programa).icone), j.titulo,
                Modifier.size(22.dp), tint = if (j.minimizada) cores.onSurfaceVariant else cores.onSurface,
            )
            if (!j.minimizada) {
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).width(18.dp).height(3.dp)
                        .background(cores.primary, RoundedCornerShape(2.dp)),
                )
            }
        }
        DropdownMenu(menu, { menu = false }) {
            Text(
                j.titulo, Modifier.padding(horizontal = 12.dp, vertical = 6.dp).widthIn(max = 220.dp),
                color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
            DropdownMenuItem({ Text(if (j.minimizada) "Mostrar" else "Minimizar") }, {
                menu = false
                if (j.minimizada) sistema.focar(j.id) else sistema.minimizar(j.id)
            })
            DropdownMenuItem({ Text("Fechar") }, { menu = false; sistema.pedirFechar(j.id) })
        }
    }
}

@Composable
private fun Relogio() {
    val contexto = LocalContext.current
    var agora by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            agora = Date()
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    Text(
        DateFormat.getTimeFormat(contexto).format(agora),
        Modifier.padding(start = 6.dp),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        style = MaterialTheme.typography.labelMedium,
    )
}
