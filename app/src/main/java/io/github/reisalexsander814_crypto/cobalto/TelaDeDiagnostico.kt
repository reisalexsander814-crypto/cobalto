package io.github.reisalexsander814_crypto.cobalto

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

@Composable
fun TelaDeDiagnostico(sistema: Sistema) {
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
            BotaoPC("Enviar relatório", "diagnostico-enviar") { sistema.enviarRelatorio() }
        }
    }
}

@Composable
private fun CartaoDeNota(x: Avaliacao) {
    val cores = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(10.dp)).padding(12.dp).testTag("nota-${x.uso.name}"), Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(x.uso.titulo, Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
            val cor = when (x.nota) { Nota.BOA -> cores.tertiary; Nota.LIMITADA -> cores.primary; Nota.DIFICIL -> cores.error; Nota.SEM_DADOS -> cores.onSurfaceVariant }
            Text(x.nota.titulo, color = cor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        }
        Texto(x.motivos.joinToString("; ").replaceFirstChar { it.uppercase() } + ".")
        Text(x.conselho, color = cores.onSurface, style = MaterialTheme.typography.bodySmall)
    }
}
