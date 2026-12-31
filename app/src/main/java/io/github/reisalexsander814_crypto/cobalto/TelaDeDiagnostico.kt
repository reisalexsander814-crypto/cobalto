package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xos.nucleo.Avaliacao
import xos.nucleo.Nota
import xos.nucleo.modoRecomendado
import java.text.DateFormat
import java.util.Date

private enum class AbaDaAnalise(val titulo: String) { ANALISE("Análise"), TESTES("Testes") }

/** O que o X-OS lê sozinho e o que a pessoa confere à mão. O relatório leva os dois. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnaliseETestes(sistema: Sistema) {
    var aba by rememberSaveable { mutableStateOf(AbaDaAnalise.ANALISE) }
    Column(Modifier.fillMaxSize()) {
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Escolha(AbaDaAnalise.entries, aba, { it.titulo }, "aba-da-analise") { aba = it }
            BotaoPC("Enviar relatório", "enviar-relatorio") { sistema.enviarRelatorio() }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (aba) {
                AbaDaAnalise.ANALISE -> TelaDeDiagnostico(sistema)
                AbaDaAnalise.TESTES -> TelaDeTestes(sistema)
            }
        }
    }
}

@Composable
private fun TelaDeDiagnostico(sistema: Sistema) {
    val d = sistema.diagnostico
    LaunchedEffect(Unit) { if (d.atual == null) d.analisar() }
    val a = d.atual
    LazyColumn(Modifier.fillMaxSize().testTag("diagnostico"), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Resumo(a, sistema) }
        if (a == null) return@LazyColumn
        item { TituloDeSecao("O que este aparelho aguenta") }
        items(a.notas, key = { it.uso.name }) { CartaoDeNota(it) }
        item { Texto("As notas são estimativas do X-OS, por regras fixas sobre as leituras abaixo. Só o teste mostra como cada programa roda.") }
        a.leituras.forEach { g ->
            item(key = "grupo-${g.titulo}") { TituloDeSecao(g.titulo) }
            items(g.leituras) { LinhaDeLeitura(it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Resumo(a: Analise?, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(10.dp)).padding(14.dp), Arrangement.spacedBy(8.dp)) {
        if (a == null) Texto("Lendo o aparelho…") else {
            Text("Análise de ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(a.em))}", color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
            val (modo, motivo) = modoRecomendado(a.ficha)
            val emUso = sistema.configuracoes.modoDeUso == modo
            Linha("Modo recomendado: ${modo.titulo}", motivo) {
                BotaoPC(if (emUso) "Em uso" else "Aplicar", "aplicar-modo", ativo = !emUso, principal = !emUso) { sistema.configuracoes.modoDeUso = modo }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BotaoPC(if (sistema.diagnostico.analisando) "Analisando…" else "Analisar de novo", "analisar", ativo = !sistema.diagnostico.analisando) { sistema.diagnostico.analisar() }
            BotaoPC("Tempo real", "abrir-desempenho") { sistema.abrir(Programa.MONITOR) }
        }
    }
}

@Composable
private fun CartaoDeNota(x: Avaliacao) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(10.dp)).padding(12.dp).testTag("nota-${x.uso.name}"), Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(x.uso.titulo, Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
            val cor = when (x.nota) { Nota.BOA -> cores.sucesso; Nota.LIMITADA -> cores.atencao; Nota.DIFICIL -> cores.error; Nota.SEM_DADOS -> cores.onSurfaceVariant }
            Text(x.nota.titulo, color = cor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        }
        Texto(x.motivos.joinToString("; ").replaceFirstChar { it.uppercase() } + ".")
        Text(x.conselho, color = cores.onSurface, style = MaterialTheme.typography.bodySmall)
    }
}
