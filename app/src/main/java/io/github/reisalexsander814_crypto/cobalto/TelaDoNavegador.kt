package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import android.widget.FrameLayout
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import xos.janelas.Janela
import xos.nucleo.PAGINA_INICIAL
import xos.nucleo.enderecoOuPesquisa

@Composable
fun TelaDoNavegador(janela: Janela, sistema: Sistema) {
    val atividade = LocalActivity.current ?: return
    val grupo = sistema.paginas[janela.id] ?: return
    val aba = grupo.pagina ?: return
    val dados = sistema.web
    val foco = LocalFocusManager.current
    val interacao = remember { MutableInteractionSource() }
    val digitando by interacao.collectIsFocusedAsState()
    var endereco by remember(aba) { mutableStateOf(aba.url) }
    LaunchedEffect(aba.url, digitando) { if (!digitando) endereco = aba.url }
    var menu by remember { mutableStateOf(false) }
    var historico by remember { mutableStateOf(false) }
    val favorita = dados.favoritos.any { it.url == aba.url }

    Column(Modifier.fillMaxSize()) {
        FaixaDeAbas(
            grupo.abas.map { it.titulo.ifBlank { "Nova aba" } }, grupo.atual,
            { sistema.escolherPagina(janela.id, it) }, { sistema.fecharPagina(janela.id, it) }, { sistema.novaPagina(janela.id) }, "Nova aba",
        )
        BarraDeFerramentas {
            BotaoDeFerramenta(R.drawable.ic_esquerda, "Voltar", "pagina-voltar", aba.podeVoltar, aoTocar = aba::voltar)
            BotaoDeFerramenta(R.drawable.ic_avancar, "Avançar", "pagina-avancar", aba.podeAvancar, aoTocar = aba::avancar)
            BotaoDeFerramenta(R.drawable.ic_recarregar, "Atualizar", "pagina-recarregar", aoTocar = aba::recarregar)
            BotaoDeFerramenta(R.drawable.ic_casa, "Página inicial", "pagina-inicial") { aba.ir(PAGINA_INICIAL) }
            CampoPC(
                endereco, { endereco = it }, "Endereço ou pesquisa", "endereco", Modifier.weight(1f).padding(horizontal = 3.dp),
                teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                acoes = KeyboardActions(onGo = { aba.ir(enderecoOuPesquisa(endereco)); foco.clearFocus() }), interacao = interacao,
            )
            BotaoDeFerramenta(
                if (favorita) R.drawable.ic_estrela_cheia else R.drawable.ic_estrela, if (favorita) "Tirar dos favoritos" else "Pôr nos favoritos", "favoritar",
                cor = if (favorita) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            ) { dados.alternarFavorito(Endereco(aba.titulo.ifBlank { aba.url }, aba.url)) }
            Box {
                BotaoDeFerramenta(R.drawable.ic_mais, "Menu do navegador", "menu-do-navegador") { menu = true }
                MenuPC(menu, { menu = false }, listOf(
                    ItemDeMenu("Nova aba") { sistema.novaPagina(janela.id) },
                    ItemDeMenu("Nova janela") { sistema.abrir(Programa.NAVEGADOR) },
                    null,
                    ItemDeMenu("Downloads") { sistema.abrir(Programa.DOWNLOADS) },
                    ItemDeMenu("Histórico") { historico = true },
                    ItemDeMenu("Limpar histórico", ativo = dados.historico.isNotEmpty()) { dados.limparHistorico() },
                ))
                MenuPC(historico, { historico = false }, if (dados.historico.isEmpty()) listOf(ItemDeMenu("Nenhuma página visitada", ativo = false) {})
                else dados.historico.take(20).map { e -> ItemDeMenu(e.titulo) { aba.ir(e.url) } })
            }
        }
        if (dados.favoritos.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
                dados.favoritos.forEach { f ->
                    key(f.url) { BotaoDeFerramenta(R.drawable.ic_estrela_cheia, f.titulo, "favorito", texto = f.titulo.take(22)) { aba.ir(f.url) } }
                }
            }
        }
        if (aba.url.trimEnd('/') == PAGINA_INICIAL.trimEnd('/')) Atalhos(aba::ir)
        if (aba.progresso < 100) LinearProgressIndicator(progress = { aba.progresso / 100f }, Modifier.fillMaxWidth())
        aba.erro?.let { Aviso(it) }
        if (aba.caiu) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BotaoPC("Recarregar a página", "recarregar", principal = true, aoTocar = aba::recarregar)
            }
        } else {
            key(aba, aba.versao) {
                AndroidView(
                    factory = { FrameLayout(it).apply { addView(aba.visualizacao(atividade)) } },
                    onRelease = { it.removeAllViews() },
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds().testTag("pagina"),
                )
            }
        }
    }
}

private val ATALHOS = listOf(
    Endereco("Google", "https://www.google.com/"), Endereco("YouTube", "https://m.youtube.com/"), Endereco("Twitch", "https://m.twitch.tv/"),
    Endereco("Discord", "https://discord.com/app"), Endereco("Wikipédia", "https://pt.wikipedia.org/"),
)

/** Só na página inicial. Os sites da própria pessoa ficam na barra de favoritos. */
@Composable
private fun Atalhos(aoIr: (String) -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(cores.background).horizontalScroll(rememberScrollState()).padding(8.dp)) {
        ATALHOS.forEach { a ->
            Column(
                Modifier.width(76.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { aoIr(a.url) }.testTag("atalho-${a.titulo}").padding(vertical = 6.dp),
                Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(38.dp).background(Brush.verticalGradient(listOf(cores.primaryContainer, cores.tertiary)), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Text(a.titulo.take(1), color = cores.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
                }
                Text(a.titulo, color = cores.onSurface, maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
