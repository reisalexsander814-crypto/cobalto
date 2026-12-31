package io.github.reisalexsander814_crypto.cobalto

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** Tamanho da interface em relação ao do Android, como a escala de tela de um computador. */
val LocalEscala = staticCompositionLocalOf { 1f }

/** Teclado aberto e pouca altura, como no celular deitado: sobra espaço só para o que se digita. */
val LocalApertado = staticCompositionLocalOf { false }

/** Tudo o que está dentro usa a escala. Menus e diálogos abrem em outra camada e precisam disto de novo. */
@Composable
fun NaEscala(escala: Float = LocalEscala.current, conteudo: @Composable () -> Unit) {
    val tela = LocalContext.current.resources.displayMetrics.density
    val letra = LocalConfiguration.current.fontScale
    CompositionLocalProvider(
        LocalEscala provides escala,
        LocalDensity provides remember(tela, letra, escala) { Density(tela * escala, letra) },
        LocalMinimumInteractiveComponentSize provides 34.dp,
        content = conteudo,
    )
}

// region Menus

/** Uma linha de menu. Um item nulo na lista é uma linha separadora. */
class ItemDeMenu(
    val texto: String,
    val ativo: Boolean = true,
    val marcado: Boolean = false,
    val atalho: String? = null,
    val acao: () -> Unit,
)

private class PosicaoDoMenu(private val ponto: IntOffset?) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left + (ponto?.x ?: 0)
        val abaixo = if (ponto == null) anchorBounds.bottom else anchorBounds.top + ponto.y
        val acima = (if (ponto == null) anchorBounds.top else abaixo) - popupContentSize.height
        val y = if (abaixo + popupContentSize.height <= windowSize.height || acima < 0) abaixo else acima
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
    }
}

/** Menu suspenso ou de contexto. Com [ponto], abre onde o dedo ou o ponteiro tocou o elemento pai. */
@Composable
fun MenuPC(aberto: Boolean, aoFechar: () -> Unit, itens: List<ItemDeMenu?>, ponto: IntOffset? = null) {
    if (!aberto) return
    Popup(PosicaoDoMenu(ponto), aoFechar, PopupProperties(focusable = true)) {
        NaEscala {
            val cores = MaterialTheme.colorScheme
            Surface(
                Modifier.padding(4.dp), RoundedCornerShape(8.dp), cores.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(1.dp, cores.outlineVariant), shadowElevation = 10.dp,
            ) {
                Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 190.dp, max = 320.dp).verticalScroll(rememberScrollState()).padding(4.dp)) {
                    itens.forEach { item ->
                        if (item == null) {
                            Spacer(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(1.dp).background(cores.outlineVariant))
                            return@forEach
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 38.dp).clip(RoundedCornerShape(5.dp))
                                .clickable(item.ativo, role = Role.Button) { aoFechar(); item.acao() }
                                .testTag("opcao-${item.texto}")
                                .alpha(if (item.ativo) 1f else 0.45f)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (item.marcado) "✓" else "", Modifier.width(18.dp), color = cores.tertiary, style = MaterialTheme.typography.bodyMedium)
                            Text(item.texto, Modifier.weight(1f), color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            item.atalho?.let {
                                Text(it, Modifier.padding(start = 24.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Barra de menus de um programa: Arquivo, Editar, Exibir. */
@Composable
fun BarraDeMenus(menus: List<Pair<String, List<ItemDeMenu?>>>) {
    Row(Modifier.fillMaxWidth().height(32.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 4.dp)) {
        menus.forEach { (nome, itens) ->
            var aberto by remember { mutableStateOf(false) }
            Box {
                Box(
                    Modifier.height(32.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (aberto) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable { aberto = true }.testTag("menu-de-$nome").padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
                MenuPC(aberto, { aberto = false }, itens)
            }
        }
    }
}

// endregion
// region Barras e botões

@Composable
fun BarraDeFerramentas(rolar: Boolean = false, conteudo: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().height(42.dp).background(MaterialTheme.colorScheme.surfaceVariant)
        .then(if (rolar) Modifier.horizontalScroll(rememberScrollState()) else Modifier).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically, content = conteudo,
)

@Composable
fun DivisorVertical() = Spacer(
    Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant),
)

/** Botão compacto de barra. Realça sob o ponteiro do mouse, como em um computador. */
@Composable
fun BotaoDeFerramenta(
    @DrawableRes icone: Int?,
    descricao: String,
    etiqueta: String,
    ativo: Boolean = true,
    ligado: Boolean = false,
    texto: String? = null,
    cor: Color = MaterialTheme.colorScheme.onSurface,
    aoTocar: () -> Unit,
) {
    val interacao = remember { MutableInteractionSource() }
    val sobre by interacao.collectIsHoveredAsState()
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.heightIn(min = 36.dp).widthIn(min = 36.dp).clip(RoundedCornerShape(8.dp))
            .background(if (ligado) cores.secondaryContainer else if (sobre && ativo) cores.surfaceContainerHighest else Color.Transparent)
            .hoverable(interacao)
            .clickable(ativo, role = Role.Button, onClick = aoTocar)
            .semantics { contentDescription = descricao }
            .testTag(etiqueta)
            .alpha(if (ativo) 1f else 0.4f)
            .padding(horizontal = if (texto != null) 8.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) Icon(painterResource(icone), null, Modifier.size(19.dp), tint = cor)
        if (texto != null) Text(texto, color = cor, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun BotaoDeIcone(@DrawableRes icone: Int, descricao: String, etiqueta: String, aoTocar: () -> Unit) =
    BotaoDeFerramenta(icone, descricao, etiqueta, aoTocar = aoTocar)

/** Botão com texto. O principal é preenchido com a cor de destaque. */
@Composable
fun BotaoPC(texto: String, etiqueta: String = "", principal: Boolean = false, ativo: Boolean = true, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = 36.dp).widthIn(min = 76.dp).clip(RoundedCornerShape(8.dp))
            .background(if (principal) cores.primaryContainer else cores.surfaceContainerHighest)
            .border(1.dp, if (principal) Color.Transparent else cores.outlineVariant, RoundedCornerShape(8.dp))
            .clickable(ativo, role = Role.Button, onClick = aoTocar)
            .testTag(etiqueta).alpha(if (ativo) 1f else 0.45f).padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texto, color = if (principal) cores.onPrimaryContainer else cores.onSurface,
            fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Campo de uma linha, com a altura de uma barra de endereço. */
@Composable
fun CampoPC(
    valor: String,
    aoMudar: (String) -> Unit,
    dica: String,
    etiqueta: String,
    modifier: Modifier = Modifier,
    @DrawableRes icone: Int? = null,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    acoes: KeyboardActions = KeyboardActions.Default,
    interacao: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val cores = MaterialTheme.colorScheme
    val focado by interacao.collectIsFocusedAsState()
    BasicTextField(
        valor, aoMudar, modifier.testTag(etiqueta),
        singleLine = true, keyboardOptions = teclado, keyboardActions = acoes, interactionSource = interacao,
        textStyle = TextStyle(color = cores.onSurface, fontSize = 14.sp),
        cursorBrush = SolidColor(cores.tertiary),
        decorationBox = { campo ->
            Row(
                Modifier.height(34.dp).background(cores.background, RoundedCornerShape(8.dp))
                    .border(1.dp, if (focado) cores.primary else cores.outlineVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icone != null) Icon(painterResource(icone), null, Modifier.size(16.dp), tint = cores.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    if (valor.isEmpty()) Text(dica, color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                    campo()
                }
            }
        },
    )
}

/** Faixa de abas de documentos, páginas ou sessões. */
@Composable
fun FaixaDeAbas(titulos: List<String>, atual: Int, aoEscolher: (Int) -> Unit, aoFechar: (Int) -> Unit, aoAbrir: () -> Unit, nomeDaNova: String) {
    if (LocalApertado.current) return
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(36.dp).background(cores.background).padding(start = 4.dp, top = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        titulos.forEachIndexed { i, titulo ->
            val escolhida = i == atual
            Row(
                Modifier.weight(1f, fill = false).widthIn(max = 190.dp).height(33.dp)
                    .background(if (escolhida) cores.surfaceVariant else Color.Transparent, RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                    .clickable { aoEscolher(i) }.testTag("aba-$i").padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    titulo, Modifier.weight(1f, fill = false), color = if (escolhida) cores.onSurface else cores.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                )
                Box(
                    Modifier.size(30.dp).clickable(role = Role.Button) { aoFechar(i) }.testTag("fechar-aba-$i"), contentAlignment = Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_fechar), "Fechar $titulo", Modifier.size(13.dp), tint = cores.onSurfaceVariant) }
            }
        }
        Box(Modifier.size(33.dp).clickable(role = Role.Button, onClick = aoAbrir).testTag("nova-aba"), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_nova), nomeDaNova, Modifier.size(16.dp), tint = cores.onSurface)
        }
    }
}

/** Linha de uma lista lateral, como as do explorador e das configurações. */
@Composable
fun ItemLateral(@DrawableRes icone: Int, texto: String, escolhido: Boolean, etiqueta: String, soIcone: Boolean = false, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp))
            .background(if (escolhido) cores.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Tab, onClick = aoTocar)
            .semantics { contentDescription = texto }.testTag(etiqueta).padding(horizontal = 8.dp),
        horizontalArrangement = if (soIcone) Arrangement.Center else Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icone), null, Modifier.size(20.dp), tint = Color.Unspecified)
        if (!soIcone) {
            Text(texto, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// endregion
// region Diálogos

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun DialogoPC(titulo: String, aoFechar: () -> Unit, botoes: @Composable RowScope.() -> Unit, conteudo: @Composable () -> Unit) {
    Dialog(aoFechar) {
        NaEscala {
            val cores = MaterialTheme.colorScheme
            Surface(
                // O diálogo é outra janela do Android: precisa expor as etiquetas de novo.
                Modifier.widthIn(max = 420.dp).fillMaxWidth().semantics { testTagsAsResourceId = true }, RoundedCornerShape(14.dp), cores.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, cores.outlineVariant), shadowElevation = 16.dp,
            ) {
                Column {
                    Text(
                        titulo, Modifier.fillMaxWidth().background(cores.surfaceVariant).padding(horizontal = 16.dp, vertical = 10.dp),
                        color = cores.onSurface, style = MaterialTheme.typography.titleSmall,
                    )
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) { conteudo() }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), content = botoes,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Confirmacao(titulo: String, texto: String, acao: String, aoConfirmar: () -> Unit, aoCancelar: () -> Unit) = DialogoPC(
    titulo, aoCancelar,
    botoes = {
        BotaoPC("Cancelar", "cancelar", aoTocar = aoCancelar)
        BotaoPC(acao, "confirmar", principal = true, aoTocar = aoConfirmar)
    },
) { Text(texto, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }

@Composable
internal fun PedirNome(titulo: String, inicial: String, aoConfirmar: (String) -> Unit, aoCancelar: () -> Unit) {
    var nome by remember { mutableStateOf(inicial) }
    DialogoPC(
        titulo, aoCancelar,
        botoes = {
            BotaoPC("Cancelar", "cancelar", aoTocar = aoCancelar)
            BotaoPC("OK", "confirmar", principal = true, ativo = nome.isNotBlank()) { aoConfirmar(nome) }
        },
    ) {
        CampoPC(nome, { nome = it }, "Nome", "nome", Modifier.fillMaxWidth(), acoes = KeyboardActions(onDone = { if (nome.isNotBlank()) aoConfirmar(nome) }))
    }
}

@Composable
internal fun Mensagem(titulo: String, texto: String, aoFechar: () -> Unit) = DialogoPC(
    titulo, aoFechar, botoes = { BotaoPC("Fechar", "fechar-mensagem", principal = true, aoTocar = aoFechar) },
) { Text(texto, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }

// endregion
