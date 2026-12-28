package io.github.reisalexsander814_crypto.cobalto

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Programas do X-OS e aplicativos do celular, com busca. */
@Composable
fun MenuInicial(sistema: Sistema) {
    var busca by remember { mutableStateOf("") }
    val c = sistema.configuracoes
    val programas = Programa.entries.filter { it.titulo.contains(busca.trim(), ignoreCase = true) }
    val aplicativos = sistema.aplicativos.filter { it.nome.contains(busca.trim(), ignoreCase = true) }

    @Composable
    fun favoritar(chave: String): Pair<String, () -> Unit> =
        if (chave in c.favoritos) "Tirar da área de trabalho" to { c.favoritos -= chave }
        else "Pôr na área de trabalho" to { c.favoritos += chave }

    Column {
        OutlinedTextField(
            busca, { busca = it },
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).testTag("busca-do-menu"),
            placeholder = { Text("Buscar programas e aplicativos") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_pesquisar), null, Modifier.size(20.dp)) },
            singleLine = true,
        )
        LazyVerticalGrid(
            GridCells.Adaptive(82.dp),
            Modifier.weight(1f, fill = false).testTag("lista-do-menu"),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            items(programas, key = { it.name }) { p ->
                val (acao, aplicar) = favoritar(p.name)
                Icone(p.titulo, "menu-${p.name}", { sistema.abrir(p) }, acao, aplicar) { FiguraDoPrograma(p, null) }
            }
            if (aplicativos.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text("Aplicativos do celular", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Abrem em tela cheia, fora do X-OS",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            items(aplicativos, key = { it.chave }) { a ->
                val (acao, aplicar) = favoritar(a.chave)
                Icone(a.nome, "app-${a.pacote}", { sistema.abrirDoAndroid(a.componente) }, acao, aplicar) { FiguraDoPrograma(null, a) }
            }
            if (programas.isEmpty() && aplicativos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Nada encontrado para \"$busca\"", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            val algumaVisivel = sistema.janelas.ativa != null
            TextButton(sistema::organizar, Modifier.testTag("organizar"), enabled = algumaVisivel) { Text("Organizar janelas") }
            TextButton(sistema::mostrarAreaDeTrabalho, enabled = algumaVisivel) { Text("Minimizar todas") }
        }
    }
}

@Composable
fun CentralDeAvisos(sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.testTag("central-de-avisos")) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Avisos do X-OS", Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
            TextButton({ sistema.avisos.clear() }, enabled = sistema.avisos.isNotEmpty()) { Text("Limpar") }
        }
        if (sistema.avisos.isEmpty()) {
            Text(
                "Nenhum aviso. Downloads concluídos, falhas e sessões recuperadas aparecem aqui.",
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
        LazyColumn {
            items(sistema.avisos, key = { it.id }) { a ->
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = a.aoTocar != null) { a.aoTocar?.invoke() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(a.titulo, color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
                    Text(a.texto, color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        DateUtils.getRelativeTimeSpanString(a.instante).toString(),
                        color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
