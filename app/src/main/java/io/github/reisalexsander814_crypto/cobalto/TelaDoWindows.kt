package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xos.nucleo.Compatibilidade
import xos.nucleo.Situacao
import java.text.DateFormat
import java.util.Date

@Composable
fun TelaDoWindows(sistema: Sistema) {
    val w = sistema.windows
    val contexto = LocalContext.current
    // Relê ao voltar: a pessoa pode ter instalado o motor ou exportado um atalho.
    var volta by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++ }
    val situacao by produceState<Situacao?>(null, volta) { value = withContext(Dispatchers.IO) { w.procurar(); w.situacao() } }

    LazyColumn(Modifier.fillMaxSize().testTag("windows"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto("Experimental. Os programas rodam em outro aplicativo, em tela cheia. Nem todo programa abre, e jogos pesados não são esperados neste tipo de celular.")
                when (situacao) {
                    null -> Unit
                    Situacao.NAO_INSTALADO -> Text(
                        "Nenhum motor encontrado. Instale o X_os.1, crie um ambiente nele e adicione um programa.", Modifier.testTag("windows-sem-motor"),
                        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium,
                    )
                    Situacao.FALTA_PERMISSAO -> Linha("Arquivos do celular", "Necessário para ler os atalhos que o motor exporta") {
                        BotaoPC("Permitir", "windows-permitir") { pedirAcessoAosArquivos(sistema, contexto.packageName) }
                    }
                    Situacao.PRONTO -> if (w.programas.isEmpty()) Texto("Nenhum programa ainda. No X_os.1, abra Jogos e atalhos, toque nos três pontos do programa e escolha exportar.")
                }
                w.motores.forEach { m ->
                    Linha(m.nome + if (m == w.motor && w.motores.size > 1) " (em uso)" else "", if (m.execucao != null) "Abre programas direto pelo X-OS" else "Não aceita ser comandado: só dá para abrir o aplicativo") {
                        if (w.motores.size > 1 && m != w.motor) BotaoPC("Usar este", "usar-${m.pacote}") { w.preferir(m) }
                        BotaoPC("Abrir", "motor-${m.pacote}") { w.abrirMotor(m) }
                    }
                }
            }
        }
        items(w.programas, key = { it.chave }) { p -> LinhaDePrograma(p, sistema) }
    }
}

@Composable
private fun LinhaDePrograma(p: ProgramaDoWindows, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    val c = sistema.configuracoes
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().testTag("programa-${p.atalho.nome}"), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Image(painterResource(R.drawable.pc_windows), null, Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(p.atalho.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            p.atalho.programa?.let { Text(it, color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodySmall) }
            val historico = if (p.vezes == 0) "nunca aberto pelo X-OS" else
                "aberto ${p.vezes} vez(es), a última em ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.ultimaVez))}"
            Texto("${p.compatibilidade.titulo}. Ambiente ${p.atalho.ambiente ?: "não informado"}, $historico")
        }
        BotaoPC("Abrir", "abrir-programa-${p.atalho.nome}", principal = true) { sistema.windows.abrir(p) }
        Box {
            BotaoDeIcone(R.drawable.ic_mais, "Mais opções de ${p.atalho.nome}", "mais-${p.atalho.nome}") { menu = true }
            MenuPC(menu, { menu = false }, listOf(
                ItemDeMenu("Atalho na área de trabalho", marcado = p.chave in c.atalhos) { c.atalhos = if (p.chave in c.atalhos) c.atalhos - p.chave else c.atalhos + p.chave },
                null,
            ) + Compatibilidade.entries.map { k -> ItemDeMenu(k.titulo, marcado = k == p.compatibilidade) { sistema.windows.classificar(p, k) } })
        }
    }
}
