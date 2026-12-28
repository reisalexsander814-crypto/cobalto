package io.github.reisalexsander814_crypto.cobalto

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.delay
import xos.janelas.Area
import xos.janelas.Janela
import xos.janelas.visivelEm
import java.util.Date

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Desktop(sistema: Sistema, aoSair: () -> Unit) {
    var menuAberto by rememberSaveable { mutableStateOf(false) }
    val ativa = sistema.janelas.ativa
    BackHandler(enabled = ativa != null) { ativa?.let { sistema.minimizar(it.id) } }
    BackHandler(enabled = menuAberto) { menuAberto = false }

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
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .imePadding()
            .semantics { testTagsAsResourceId = true },
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(0.dp))) {
            val area = Area(maxWidth.value, maxHeight.value)
            SideEffect { sistema.area = area }
            AreaDeTrabalho(aoAbrir = sistema::abrir)
            Janelas(sistema, area)
            if (menuAberto) {
                Menu(
                    aoAbrir = { menuAberto = false; sistema.abrir(it) },
                    aoFechar = { menuAberto = false },
                    alturaMaxima = area.altura,
                )
            }
        }
        // A barra fica fora da área das janelas: nada consegue cobrir o botão Sair.
        BarraDeTarefas(
            janelas = sistema.janelas.janelas.sortedBy { it.id },
            ativa = ativa?.id,
            aoAbrirMenu = { menuAberto = !menuAberto },
            aoTocarJanela = { menuAberto = false; sistema.alternarPelaBarra(it) },
            aoSair = aoSair,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaDeTrabalho(aoAbrir: (Programa) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Programa.entries.forEach { p ->
                Column(
                    Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { aoAbrir(p) }
                        .testTag("icone-${p.name}")
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painterResource(p.icone), null,
                        Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        p.titulo,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        PainelDoDesktop()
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
                aoFechar = { sistema.fechar(janela.id); guardado.removeState(janela.id) },
                podeFecharDireto = { sistema.documentos[janela.id]?.alterado != true },
                aoMover = { dx, dy -> sistema.mover(janela.id, dx, dy) },
                aoRedimensionar = { dx, dy -> sistema.redimensionar(janela.id, dx, dy) },
                modifier = Modifier.zIndex(ordem.toFloat()),
            ) {
                guardado.SaveableStateProvider(janela.id) { ConteudoDaJanela(janela, sistema) }
            }
        }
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
    podeFecharDireto: () -> Boolean,
    aoMover: (Float, Float) -> Unit,
    aoRedimensionar: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    conteudo: @Composable () -> Unit,
) {
    val lugar = janela.visivelEm(area)
    val forma = RoundedCornerShape(if (janela.maximizada) 0.dp else 10.dp)
    val cores = MaterialTheme.colorScheme
    var confirmando by remember { mutableStateOf(false) }

    Column(
        modifier
            .offset(lugar.x.dp, lugar.y.dp)
            .size(lugar.largura.dp, lugar.altura.dp)
            .testTag("janela-${janela.id}")
            .shadow(if (ativa) 12.dp else 3.dp, forma)
            .clip(forma)
            .background(cores.surface)
            .border(1.dp, if (ativa) cores.primary else cores.outline, forma)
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
            BotaoDeIcone(R.drawable.ic_fechar, "Fechar", "fechar-${janela.id}", cor) {
                if (podeFecharDireto()) aoFechar() else confirmando = true
            }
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
    if (confirmando) {
        Confirmacao(
            titulo = "Fechar sem salvar?",
            texto = "As alterações em ${janela.titulo} serão perdidas.",
            acao = "Fechar sem salvar",
            aoConfirmar = { confirmando = false; aoFechar() },
            aoCancelar = { confirmando = false },
        )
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
private fun Menu(aoAbrir: (Programa) -> Unit, aoFechar: () -> Unit, alturaMaxima: Float) {
    Box(
        Modifier.fillMaxSize().zIndex(Float.MAX_VALUE)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = aoFechar),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            Modifier
                .padding(8.dp)
                .widthIn(max = 320.dp)
                .heightIn(max = (alturaMaxima - 16f).coerceAtLeast(0f).dp)
                .shadow(16.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            Programa.entries.forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { aoAbrir(p) }.testTag("menu-${p.name}")
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(p.icone), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(p.titulo, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                        Text(
                            p.descricao,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BarraDeTarefas(
    janelas: List<Janela>,
    ativa: Int?,
    aoAbrirMenu: () -> Unit,
    aoTocarJanela: (Int) -> Unit,
    aoSair: () -> Unit,
) {
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(cores.surface).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotaoDeIcone(R.drawable.ic_menu, "Menu de programas", "menu", cores.primary, aoAbrirMenu)
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            janelas.forEach { j ->
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (j.id == ativa) cores.secondaryContainer else Color.Transparent)
                        .clickable { aoTocarJanela(j.id) }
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
            }
        }
        Relogio()
        Button(
            onClick = aoSair,
            modifier = Modifier.heightIn(min = 48.dp).testTag("sair"),
            colors = ButtonDefaults.buttonColors(containerColor = cores.error, contentColor = cores.onError),
        ) { Text("Sair") }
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
        Modifier.padding(horizontal = 10.dp),
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelLarge,
    )
}
