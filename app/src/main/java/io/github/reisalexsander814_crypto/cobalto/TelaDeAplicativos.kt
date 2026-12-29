package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
fun TelaDeAplicativos(sistema: Sistema) {
    var busca by remember { mutableStateOf("") }
    // Relê ao voltar: a pessoa pode ter acabado de desinstalar algo.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { sistema.carregarAplicativos() }
    val lista = sistema.aplicativos.filter { it.nome.contains(busca.trim(), true) || it.pacote.contains(busca.trim(), true) }
    val cores = MaterialTheme.colorScheme
    var permissoes by remember { mutableStateOf<AppInstalado?>(null) }
    permissoes?.let { app ->
        val dadas = remember(app) { sistema.permissoesDe(app) }
        DialogoPC("Permissões de ${app.nome}", { permissoes = null }, botoes = {
            BotaoPC("Mudar no Android", "mudar-permissoes") {
                permissoes = null
                sistema.tentarAbrir(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pacote, null)), "A tela do Android não abriu")
            }
            BotaoPC("Fechar", "fechar-permissoes", principal = true) { permissoes = null }
        }) {
            Text(
                if (dadas.isEmpty()) "Nenhuma permissão sensível concedida." else "Pode usar agora:\n" + dadas.joinToString("\n") { "• $it" },
                Modifier.testTag("permissoes-do-app"), color = cores.onSurface, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Column(Modifier.fillMaxSize()) {
        CampoPC(busca, { busca = it }, "Pesquisar aplicativos", "busca-de-aplicativos", Modifier.fillMaxWidth().padding(10.dp), R.drawable.ic_pesquisar)
        Text(
            "Com ícone no celular: ${sistema.aplicativos.size}. Eles abrem em tela cheia, fora do X-OS.",
            Modifier.padding(horizontal = 16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        LazyColumn(Modifier.weight(1f).testTag("lista-de-aplicativos")) {
            items(lista, key = { it.chave }) { app ->
                var menu by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clickable { sistema.abrirDoAndroid(app.componente) }.padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    atalhoDe(app, sistema).figura(Modifier.size(34.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(app.nome, color = cores.onSurface, maxLines = 1, style = MaterialTheme.typography.bodyLarge)
                        Text(app.pacote, color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                    }
                    Box {
                        BotaoDeIcone(R.drawable.ic_mais, "Ações para ${app.nome}", "acoes-${app.pacote}") { menu = true }
                        MenuPC(menu, { menu = false }, listOfNotNull(
                            ItemDeMenu("Abrir") { sistema.abrirDoAndroid(app.componente) },
                            ItemDeMenu("Ver permissões") { permissoes = app },
                            ItemDeMenu("Informações, espaço e permissões") {
                                sistema.tentarAbrir(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pacote, null)),
                                    "A tela do Android não abriu",
                                )
                            },
                            // O Android mostra a confirmação dele; o X-OS não consegue desinstalar sozinho.
                            if (app.doSistema) null else ItemDeMenu("Desinstalar") {
                                sistema.tentarAbrir(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.pacote, null)), "O Android não permitiu")
                            },
                        ))
                    }
                }
            }
        }
    }
}
