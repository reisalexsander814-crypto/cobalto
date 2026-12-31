package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
fun TelaDaLoja(sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    var secao by rememberSaveable { mutableStateOf(SecaoDaLoja.INICIO) }
    var busca by rememberSaveable { mutableStateOf("") }
    // Relê ao voltar: a pessoa pode ter acabado de instalar.
    var volta by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++; sistema.carregarAplicativos() }
    val termo = busca.trim()
    val lista = when {
        termo.isNotEmpty() -> Loja.ITENS.filter { it.nome.contains(termo, true) || it.descricao.contains(termo, true) }
        secao == SecaoDaLoja.INICIO -> Loja.ITENS.filter { it.destaque }
        else -> Loja.ITENS.filter { it.secao == secao }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val largo = maxWidth >= 420.dp
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(if (largo) 104.dp else 78.dp).fillMaxHeight().background(cores.background).verticalScroll(rememberScrollState()).padding(6.dp),
                Arrangement.spacedBy(4.dp),
            ) {
                SecaoDaLoja.entries.forEach { s ->
                    val escolhida = termo.isEmpty() && s == secao
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (escolhida) cores.secondaryContainer else Color.Transparent)
                            .clickable(role = Role.Tab) { busca = ""; secao = s }.testTag("loja-${s.name}").padding(vertical = 8.dp, horizontal = 2.dp),
                        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
                    ) {
                        Image(painterResource(s.icone), null, Modifier.size(24.dp))
                        Text(s.titulo, color = if (escolhida) cores.onSecondaryContainer else cores.onSurface, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(if (largo) 150.dp else 120.dp), Modifier.weight(1f).fillMaxHeight().testTag("loja"),
                contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CampoPC(busca, { busca = it }, "Pesquisar jogos e aplicativos", "loja-busca", Modifier.fillMaxWidth(), R.drawable.ic_pesquisar)
                }
                sistema.loja.baixando?.let { (nome, fracao) ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Texto("Baixando $nome")
                            if (fracao != null) LinearProgressIndicator({ fracao }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
                if (termo.isEmpty() && (secao == SecaoDaLoja.INICIO || secao == SecaoDaLoja.PC)) item(span = { GridItemSpan(maxLineSpan) }) { Destaque(secao, sistema) { secao = SecaoDaLoja.JOGOS } }
                item(span = { GridItemSpan(maxLineSpan) }) { TituloDeSecao(if (termo.isNotEmpty()) "Resultados" else if (secao == SecaoDaLoja.INICIO) "Mais procurados" else secao.titulo) }
                if (lista.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Texto("A Loja do X-OS não tem \"$termo\".")
                        BotaoPC("Procurar na loja do Android", "loja-procurar-fora", principal = true) { abrirNaLoja(sistema, "market://search?c=apps&q=${Uri.encode(termo)}", "https://play.google.com/store/search?c=apps&q=${Uri.encode(termo)}") }
                    }
                }
                items(lista, key = { it.nome }) { Cartao(it, volta, sistema) }
            }
        }
    }
}

@Composable
private fun Destaque(secao: SecaoDaLoja, sistema: Sistema, aoVerJogos: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(cores.secondaryContainer, cores.tertiary.copy(alpha = 0.55f)))).padding(16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        val pronto = sistema.emulacao.estado == EstadoDaEmulacao.Pronta
        if (secao == SecaoDaLoja.INICIO) {
            Text("Jogos e programas no seu X-OS", color = cores.onSurface, style = MaterialTheme.typography.titleLarge)
            Text("Cada um vem da loja ou do site oficial de quem faz", color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
            BotaoPC("Ver jogos", "loja-ver-jogos", principal = true, aoTocar = aoVerJogos)
        } else {
            Text(if (pronto) "Emulador pronto" else "Prepare o emulador primeiro", color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
            Text("Jogos leves e antigos têm mais chance. Os que têm antitrapaça forte, como Valorant, não abrem em emulador de celular.", color = cores.onSurface, style = MaterialTheme.typography.bodySmall)
            BotaoPC(if (pronto) "Abrir Emulação" else "Preparar", "loja-emulacao", principal = true) { sistema.abrir(Programa.WINDOWS) }
        }
    }
}

@Composable
private fun Cartao(item: ItemDaLoja, volta: Int, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    val contexto = LocalContext.current
    val pacote = when (val o = item.origem) { is Origem.Celular -> o.pacote; is Origem.Site -> o.pacote; is Origem.Computador -> null }
    val app = sistema.aplicativos.find { it.pacote == pacote }
    val instalado = remember(volta, pacote) { pacote != null && sistema.loja.instalado(pacote) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(cores.surfaceVariant).testTag("loja-item-${item.nome}").padding(10.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        val icone = app?.icone
        if (icone != null) Image(icone, null, Modifier.size(44.dp))
        else Box(Modifier.size(44.dp).background(Brush.verticalGradient(listOf(cores.primaryContainer, cores.tertiary)), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(item.nome.take(1), color = cores.onSurface, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        }
        Text(item.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
        Text(item.descricao, color = cores.onSurfaceVariant, minLines = 2, maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        when (val o = item.origem) {
            is Origem.Computador -> BotaoPC("Instalar", "loja-instalar-${item.nome}", principal = true, ativo = sistema.loja.baixando == null) {
                when {
                    sistema.emulacao.estado != EstadoDaEmulacao.Pronta -> { sistema.avisar(item.nome, "Toque em Preparar emulação e depois volte à Loja"); sistema.abrir(Programa.WINDOWS) }
                    !Environment.isExternalStorageManager() -> pedirAcessoAosArquivos(sistema, contexto.packageName)
                    else -> sistema.loja.baixar(item, o, aoFalhar = { sistema.avisar(item.nome, it) }) { sistema.abrirDoWindows(it) }
                }
            }
            is Origem.Celular -> BotaoPC(if (instalado) "Abrir" else "Instalar", "loja-instalar-${item.nome}", principal = !instalado) {
                if (!abrirInstalado(sistema, contexto, o.pacote, instalado)) abrirNaLoja(sistema, "market://details?id=${o.pacote}", "https://play.google.com/store/apps/details?id=${o.pacote}")
            }
            is Origem.Site -> BotaoPC(if (instalado) "Abrir" else "Ver página", "loja-instalar-${item.nome}", principal = !instalado) {
                if (!abrirInstalado(sistema, contexto, o.pacote, instalado)) sistema.abrirPagina(o.endereco)
            }
        }
    }
}

private fun abrirInstalado(sistema: Sistema, contexto: android.content.Context, pacote: String?, instalado: Boolean): Boolean {
    val intencao = if (instalado && pacote != null) contexto.packageManager.getLaunchIntentForPackage(pacote) else null
    return intencao != null && sistema.tentarAbrir(intencao, "O aplicativo não abriu")
}

/** Sem loja no celular, abre a página dela no navegador do X-OS. */
private fun abrirNaLoja(sistema: Sistema, naLoja: String, naWeb: String) {
    val intencao = Intent(Intent.ACTION_VIEW, Uri.parse(naLoja)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (!sistema.abrirSeHouver(intencao)) sistema.abrirPagina(naWeb)
}
