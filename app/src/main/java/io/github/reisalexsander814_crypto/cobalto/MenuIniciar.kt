package io.github.reisalexsander814_crypto.cobalto

import android.text.format.DateUtils
import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import xos.arquivos.Item
import java.io.File

/** Algo que se abre pelo menu ou pela área de trabalho. */
data class ItemAbrivel(val chave: String, val nome: String, val figura: @Composable (Modifier) -> Unit, val abrir: () -> Unit)

fun atalhoDe(p: Programa, s: Sistema) = ItemAbrivel(p.name, p.titulo, { Image(painterResource(p.icone), null, it) }) { s.abrir(p) }

fun atalhoDe(a: AppInstalado, s: Sistema) = ItemAbrivel(a.chave, a.nome, { m ->
    if (a.icone != null) Image(a.icone, null, m) else Image(painterResource(R.drawable.pc_aplicativos), null, m)
}) { s.abrirDoAndroid(a.componente) }

private enum class Secao(val titulo: String, val categoria: Categoria? = null) {
    INICIO("‹ Fixado"), TODOS("Todos"), ACESSORIOS("Acessórios", Categoria.ACESSORIOS), INTERNET("Internet", Categoria.INTERNET),
    MULTIMIDIA("Multimídia", Categoria.MULTIMIDIA), SISTEMA("Sistema", Categoria.SISTEMA), CELULAR("Do celular")
}

@Composable
fun MenuIniciar(sistema: Sistema, largo: Boolean, aoSair: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    var busca by remember { mutableStateOf("") }
    var secao by rememberSaveable { mutableStateOf(Secao.INICIO) }
    val programas = Programa.entries.filter(sistema.configuracoes::mostra).map { atalhoDe(it, sistema) }
    val doCelular = sistema.aplicativos.map { atalhoDe(it, sistema) }
    val termo = busca.trim()
    var arquivos by remember { mutableStateOf<List<Item>>(emptyList()) }
    LaunchedEffect(termo) {
        arquivos = emptyList()
        if (termo.length < 2) return@LaunchedEffect
        delay(300)
        arquivos = withContext(Dispatchers.IO) {
            runCatching { sistema.explorador.pesquisar(sistema.explorador.raiz, termo, 12) { isActive } }.getOrDefault(emptyList())
                .filterNot { xos.arquivos.Lixeira.NOME in it.arquivo.path }
        }
    }

    Column {
        CampoPC(
            busca, { busca = it }, "Pesquisar programas, aplicativos e arquivos", "busca-do-menu",
            Modifier.fillMaxWidth().padding(12.dp), R.drawable.ic_pesquisar,
        )
        Row(Modifier.weight(1f, fill = false)) {
            Column(Modifier.weight(1f)) {
                if (termo.isEmpty() && secao != Secao.INICIO) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                        Secao.entries.forEach { s -> BotaoDeSecao(s, s == secao, Modifier) { secao = s } }
                    }
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(if (largo) 92.dp else 82.dp), Modifier.fillMaxWidth().testTag("lista-do-menu"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    if (termo.isNotEmpty()) {
                        fun List<ItemAbrivel>.achar() = filter { it.nome.contains(termo, ignoreCase = true) }
                        grupo("Programas", programas.achar(), sistema)
                        grupo("Aplicativos do celular", doCelular.achar(), sistema)
                        grupo("Arquivos", arquivos.map { atalhoDe(it.arquivo, sistema) }, sistema)
                        if (programas.achar().isEmpty() && doCelular.achar().isEmpty() && arquivos.isEmpty()) {
                            linha { Text("Nada encontrado para \"$termo\"", Modifier.padding(12.dp), color = cores.onSurfaceVariant) }
                        }
                    } else when (secao) {
                        Secao.INICIO -> {
                            val todos = (programas + doCelular).associateBy { it.chave }
                            linha {
                                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("Fixado", color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
                                    BotaoPC("Todos os aplicativos  ›", "secao-TODOS") { secao = Secao.TODOS }
                                }
                            }
                            grupo(null, sistema.configuracoes.noMenu.mapNotNull { todos[it] }, sistema)
                            // Só o que ainda não está à vista em outro lugar.
                            val aVista = sistema.configuracoes.run { noMenu + fixados + atalhos }.toSet()
                            val recentes = (sistema.configuracoes.recentes - aVista).mapNotNull { k ->
                                if (k.startsWith("/")) File(k).takeIf { it.exists() }?.let { atalhoDe(it, sistema) } else todos[k]
                            }
                            if (recentes.isNotEmpty()) linha { Text("Recomendações", Modifier.padding(start = 8.dp, top = 10.dp, bottom = 4.dp), color = cores.onSurface, style = MaterialTheme.typography.titleSmall) }
                            items(recentes, key = { "recente:" + it.chave }, span = { GridItemSpan((maxLineSpan / 2).coerceAtLeast(1)) }) { Recomendado(it) }
                        }
                        Secao.TODOS -> {
                            grupo("Programas do X-OS", programas.sortedBy { it.nome }, sistema)
                            grupo("Aplicativos do celular", doCelular, sistema)
                        }
                        Secao.CELULAR -> {
                            linha {
                                Text(
                                    "Abrem em tela cheia, fora do X-OS. O Android não permite colocá-los em janelas.",
                                    Modifier.padding(8.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            grupo(null, doCelular, sistema)
                        }
                        else -> grupo(secao.titulo, Programa.entries.filter { it.categoria == secao.categoria && sistema.configuracoes.mostra(it) }.map { atalhoDe(it, sistema) }, sistema)
                    }
                }
            }
        }
        Rodape(sistema, aoSair)
    }
}

/** O que a pessoa abriu por último. A data é a do próprio arquivo. */
@Composable
private fun Recomendado(a: ItemAbrivel) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = a.abrir).testTag("menu-recente:${a.chave}").padding(horizontal = 8.dp, vertical = 6.dp),
    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) {
    val quando = remember(a.chave) {
        if (!a.chave.startsWith("/")) "Aberto recentemente"
        else DateUtils.getRelativeTimeSpanString(File(a.chave).lastModified(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }
    a.figura(Modifier.size(28.dp))
    Column {
        Text(a.nome, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        Text(quando, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.labelSmall)
    }
}

private fun LazyGridScope.linha(conteudo: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { conteudo() }

private fun LazyGridScope.grupo(titulo: String?, itens: List<ItemAbrivel>, sistema: Sistema) {
    if (itens.isEmpty()) return
    if (titulo != null) linha {
        Text(
            titulo, Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
        )
    }
    items(itens, key = { it.chave }) { ItemDoMenu(it, sistema) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemDoMenu(a: ItemAbrivel, sistema: Sistema) {
    var menu by remember { mutableStateOf(false) }
    val c = sistema.configuracoes
    val fixavel = !a.chave.startsWith("recente:") && !a.chave.startsWith("/")
    Box {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                .combinedClickable(role = Role.Button, onLongClick = { menu = fixavel }, onClick = a.abrir)
                .botaoDireito { menu = fixavel }
                .testTag("menu-${a.chave}").padding(vertical = 7.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            a.figura(Modifier.size(34.dp))
            Text(
                a.nome, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            )
        }
        val programa = Programa.entries.any { it.name == a.chave }
        MenuPC(menu, { menu = false }, listOfNotNull(
            ItemDeMenu("Abrir", acao = a.abrir),
            ItemDeMenu("Fixar no menu", marcado = a.chave in c.noMenu) { c.noMenu = if (a.chave in c.noMenu) c.noMenu - a.chave else c.noMenu + a.chave },
            ItemDeMenu("Atalho na área de trabalho", marcado = a.chave in c.atalhos) { c.atalhos = if (a.chave in c.atalhos) c.atalhos - a.chave else c.atalhos + a.chave },
            if (!programa) null else ItemDeMenu("Fixar na barra de tarefas", marcado = a.chave in c.fixados) {
                c.fixados = if (a.chave in c.fixados) c.fixados - a.chave else c.fixados + a.chave
            },
        ))
    }
}

@Composable
private fun BotaoDeSecao(s: Secao, escolhida: Boolean, modifier: Modifier, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(6.dp))
            .background(if (escolhida) cores.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Tab, onClick = aoTocar).testTag("secao-${s.name}").padding(horizontal = 11.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(s.titulo, color = if (escolhida) cores.onSecondaryContainer else cores.onSurface, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun Rodape(sistema: Sistema, aoSair: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    var energia by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(cores.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val nome = sistema.configuracoes.perfil
        Box(Modifier.size(30.dp).background(cores.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Text(nome.take(1).uppercase(), color = cores.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
        }
        Column(Modifier.weight(1f)) {
            Text(nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(Build.MODEL, color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.labelSmall)
        }
        BotaoDeFerramenta(R.drawable.ic_configuracoes, "Configurações", "menu-configuracoes") { sistema.abrir(Programa.CONFIGURACOES) }
        Box {
            BotaoDeFerramenta(R.drawable.ic_energia, "Energia", "menu-energia") { energia = true }
            MenuPC(energia, { energia = false }, listOf(
                ItemDeMenu("Fechar todas as janelas", ativo = sistema.janelas.janelas.isNotEmpty()) {
                    sistema.janelas.janelas.map { it.id }.forEach(sistema::pedirFechar)
                },
                null,
                ItemDeMenu("Sair do X-OS", acao = aoSair),
            ))
        }
    }
}
