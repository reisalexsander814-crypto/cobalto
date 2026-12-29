package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
fun TelaDeTestes(sistema: Sistema) {
    val t = sistema.testes
    val cores = MaterialTheme.colorScheme
    val versao = t.versao
    val feitos = remember(versao) { TesteDoAparelho.entries.count { t.resultado(it) != ResultadoDoTeste.PENDENTE } }
    var anotando by remember { mutableStateOf<TesteDoAparelho?>(null) }
    LazyColumn(Modifier.fillMaxSize().testTag("testes"), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(10.dp)).padding(14.dp), Arrangement.spacedBy(8.dp)) {
                Text("Feitos: $feitos de ${TesteDoAparelho.entries.size}", Modifier.testTag("testes-feitos"), color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator({ feitos / TesteDoAparelho.entries.size.toFloat() }, Modifier.fillMaxWidth())
                Texto("Faça cada teste e marque o resultado. No fim, envie o relatório: ele não leva nomes de arquivos, sites nem contas.")
                BotaoPC("Enviar relatório", "enviar-relatorio", principal = true) { sistema.enviarRelatorio() }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val medindo = t.inicioDoUso != null
                Linha("Bateria e temperatura", if (medindo) "Medindo. Use o celular por uns 30 minutos e volte aqui." else "Mede agora e de novo depois do uso, sem o carregador.") {
                    BotaoPC(if (medindo) "Terminar" else "Começar", "medir-uso") { if (medindo) t.terminarUso() else t.comecarUso() }
                }
                t.ultimoUso?.let { Text(it, Modifier.testTag("uso-medido"), color = cores.onSurface, style = MaterialTheme.typography.bodySmall) }
            }
        }
        items(TesteDoAparelho.entries, key = { it.name }) { teste ->
            val nota = remember(versao) { t.nota(teste) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Linha(teste.titulo, teste.como + if (nota.isBlank()) "" else "\nAnotação: $nota") { BotaoPC("Anotar", "anotar-${teste.name}") { anotando = teste } }
                Escolha(ResultadoDoTeste.entries, remember(versao) { t.resultado(teste) }, { it.titulo }, "teste-${teste.name}") { t.marcar(teste, it) }
            }
        }
    }
    anotando?.let { x -> PedirNome(x.titulo, t.nota(x).ifBlank { "O que aconteceu: " }, { t.anotar(x, it.trim()); anotando = null }, { anotando = null }) }
}
