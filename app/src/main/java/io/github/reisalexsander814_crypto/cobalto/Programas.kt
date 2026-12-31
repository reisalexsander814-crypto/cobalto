package io.github.reisalexsander814_crypto.cobalto

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.janelas.Janela
import xos.monitor.GerenciadorDeProcessos
import xos.monitor.MonitorDeHardware
import xos.monitor.Processo
import xos.nucleo.Evento
import xos.nucleo.GrupoDeLeituras
import xos.nucleo.Leitura
import xos.nucleo.Nivel
import xos.nucleo.formatarBytes
import xos.nucleo.formatarDuracao
import xos.terminal.TelaDoTerminal

@Composable
fun ConteudoDaJanela(janela: Janela, sistema: Sistema) {
    when (Programa.valueOf(janela.programa)) {
        Programa.TERMINAL -> JanelaDoTerminal(janela, sistema)
        Programa.ARQUIVOS -> TelaDeArquivos(janela, sistema)
        Programa.EDITOR -> sistema.documentos[janela.id]?.let { Editor(it, janela.id, sistema) }
        Programa.NAVEGADOR -> TelaDoNavegador(janela, sistema)
        Programa.DOWNLOADS -> TelaDeDownloads(sistema)
        Programa.VISUALIZADOR -> TelaDoVisualizador(janela, sistema)
        Programa.MIDIA -> TelaDeMidia(janela, sistema)
        Programa.CALCULADORA -> TelaDaCalculadora()
        Programa.APLICATIVOS -> TelaDeAplicativos(sistema)
        Programa.MONITOR -> DesempenhoEProcessos(sistema)
        Programa.JOGOS -> TelaDeJogos(sistema)
        Programa.DIAGNOSTICO -> TelaDeDiagnostico(sistema)
        Programa.PERIFERICOS -> TelaDePerifericos(sistema)
        Programa.TESTES -> TelaDeTestes(sistema)
        Programa.WINDOWS -> TelaDoWindows(sistema)
        Programa.LINUX -> TelaDoLinux(sistema)
        Programa.HISTORICO -> HistoricoDeEventos(sistema)
        Programa.CONFIGURACOES -> TelaDeConfiguracoes(sistema)
    }
}

/** Repete a leitura fora da linha principal e só enquanto o X-OS está visível. */
@Composable
private fun <T> lerPeriodicamente(inicial: T, intervaloMs: Long, leitura: () -> T): State<T> {
    val atividade = LocalActivity.current as ComponentActivity
    return produceState(inicial, atividade, intervaloMs) {
        atividade.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = withContext(Dispatchers.IO) { leitura() }
                delay(intervaloMs)
            }
        }
    }
}

/** Leitura contínua: as taxas, como a velocidade da rede, só existem a partir da segunda. */
@Composable
internal fun leiturasDoAparelho(intervaloMs: Long): State<List<GrupoDeLeituras>> {
    val contexto = LocalContext.current.applicationContext
    val monitor = remember { MonitorDeHardware(contexto) }
    return lerPeriodicamente(emptyList(), intervaloMs, monitor::lerTudo)
}

/** Uma ou mais sessões, cada aba com o seu próprio shell. */
@Composable
private fun JanelaDoTerminal(janela: Janela, sistema: Sistema) {
    val grupo = sistema.terminais[janela.id] ?: return
    Column(Modifier.fillMaxSize()) {
        FaixaDeAbas(
            grupo.abas.mapIndexed { i, a ->
                "Sessão ${i + 1}" + if (a.sessao.getOrNull()?.executando == false) " (encerrada)" else ""
            },
            grupo.atual, { grupo.atual = it }, { sistema.fecharTerminal(janela.id, it) }, { sistema.novoTerminal(janela.id) }, "Nova sessão",
        )
        val aba = grupo.abas.getOrNull(grupo.atual) ?: return@Column
        key(aba.id) {
            aba.sessao.fold(
                onSuccess = {
                    TelaDoTerminal(it, sistema.configuracoes.fonteDoTerminal, Modifier.weight(1f).fillMaxWidth().testTag("terminal-${janela.id}"))
                },
                onFailure = { Aviso("O terminal não abriu: ${it.message ?: it}") },
            )
        }
    }
}

private enum class AbaDoMonitor(val titulo: String) { DESEMPENHO("Desempenho"), PROCESSOS("Processos") }

/** Só a aba da frente faz leituras. */
@Composable
private fun DesempenhoEProcessos(sistema: Sistema) {
    var aba by rememberSaveable { mutableStateOf(AbaDoMonitor.DESEMPENHO) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp)) { Escolha(AbaDoMonitor.entries, aba, { it.titulo }, "aba-do-monitor") { aba = it } }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (aba) {
                AbaDoMonitor.DESEMPENHO -> Monitor(sistema)
                AbaDoMonitor.PROCESSOS -> Processos(sistema)
            }
        }
    }
}

@Composable
private fun Monitor(sistema: Sistema) {
    val leituras by leiturasDoAparelho(sistema.configuracoes.modoDeUso.intervaloMs)
    // Mostrar parte dos grupos antes da primeira leitura faria a lista abrir rolada no fim.
    if (leituras.isEmpty()) return
    val grupos = leituras + sistema.servicosInternos()
    LazyColumn(Modifier.fillMaxSize().testTag("monitor"), contentPadding = PaddingValues(16.dp)) {
        grupos.forEach { grupo ->
            item(key = grupo.titulo) { TituloDeSecao(grupo.titulo) }
            items(grupo.leituras) { LinhaDeLeitura(it, Modifier.padding(bottom = 14.dp)) }
        }
    }
}

@Composable
internal fun LinhaDeLeitura(leitura: Leitura, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(leitura.nome, color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        when (leitura) {
            is Leitura.Disponivel -> {
                Text(leitura.valor + if (leitura.estimativa) " (estimativa)" else "", color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
                leitura.fracao?.let { f ->
                    LinearProgressIndicator(progress = { f }, Modifier.fillMaxWidth(), trackColor = cores.outlineVariant)
                }
            }
            is Leitura.Indisponivel ->
                Text("Indisponível. ${leitura.motivo}", color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "Origem: ${leitura.origem}", color = cores.onSurfaceVariant,
            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Processos(sistema: Sistema) {
    val gerenciador = remember { GerenciadorDeProcessos() }
    val processos by lerPeriodicamente(emptyList<Processo>(), sistema.configuracoes.modoDeUso.intervaloMs, gerenciador::listar)
    val escopo = rememberCoroutineScope()
    var encerrar by remember { mutableStateOf<Processo?>(null) }

    LazyColumn(Modifier.fillMaxSize().testTag("processos"), contentPadding = PaddingValues(16.dp)) {
        item {
            Text(
                "O Android só permite ver os processos do próprio X-OS.",
                Modifier.padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(processos, key = { it.pid }) { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (p.principal) "X-OS (este aplicativo)" else p.nome,
                        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Processo ${p.pid}, ${p.estado}. ${formatarBytes(p.memoria)} de RAM, " +
                            "${formatarDuracao(p.segundosDeCpu)} de CPU",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!p.principal) {
                    BotaoPC("Encerrar", "encerrar-${p.pid}") { encerrar = p }
                }
            }
        }
    }
    encerrar?.let { p ->
        Confirmacao(
            "Encerrar processo ${p.pid}?", "${p.nome} será fechado na hora e pode perder o que estava fazendo.", "Encerrar",
            aoConfirmar = {
                encerrar = null
                escopo.launch {
                    val ok = withContext(Dispatchers.IO) { gerenciador.encerrar(p.pid) }
                    sistema.historico.registrar(
                        if (ok) Nivel.INFO else Nivel.AVISO, "Processos",
                        if (ok) "Processo ${p.pid} encerrado: ${p.nome}" else "Processo ${p.pid} já não existia",
                    )
                }
            },
            aoCancelar = { encerrar = null },
        )
    }
}

@Composable
private fun Editor(d: Documento, id: Int, sistema: Sistema) {
    var erro by remember { mutableStateOf<String?>(null) }
    var pedindoNome by remember { mutableStateOf(false) }
    fun tentar(acao: () -> Unit) { erro = runCatching(acao).exceptionOrNull()?.let { it.message ?: "$it" } }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (d.alterado) "Não salvo" else if (d.arquivo == null) "Novo" else "Salvo",
                Modifier.weight(1f).padding(start = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge,
            )
            if (d.arquivo?.extension == "sh") {
                BotaoPC("Salvar e executar", "executar-$id") { tentar { sistema.salvar(id); sistema.executar(id) } }
                Box(Modifier.padding(start = 6.dp))
            }
            BotaoPC("Salvar", "salvar-$id", ativo = d.alterado || d.arquivo == null) { if (d.arquivo == null) pedindoNome = true else tentar { sistema.salvar(id) } }
        }
        erro?.let { Aviso(it) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BasicTextField(
            value = d.texto,
            onValueChange = { d.texto = it },
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .testTag("texto-$id").padding(12.dp),
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 14.sp,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        )
    }
    if (pedindoNome) {
        PedirNome(
            "Salvar como", "Sem título.txt",
            aoConfirmar = { nome -> pedindoNome = false; tentar { sistema.salvar(id, nome) } },
            aoCancelar = { pedindoNome = false },
        )
    }
}

@Composable
private fun HistoricoDeEventos(sistema: Sistema) {
    var recarga by remember { mutableIntStateOf(0) }
    val eventos by lerPeriodicamente(emptyList<Evento>(), sistema.configuracoes.modoDeUso.intervaloMs, sistema.historico::listar)
    var limpando by remember { mutableStateOf(false) }
    // A lista some na hora ao limpar, sem esperar a próxima leitura.
    val visiveis = remember(eventos, recarga) { sistema.historico.listar() }
    val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Eventos guardados: ${visiveis.size}", Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge,
            )
            BotaoPC("Limpar", "limpar-historico", ativo = visiveis.isNotEmpty()) { limpando = true }
        }
        LazyColumn(Modifier.weight(1f).testTag("historico"), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(visiveis) { e ->
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text(
                        e.mensagem,
                        color = if (e.nivel == Nivel.ERRO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val nivel = when (e.nivel) {
                        Nivel.INFO -> ""
                        Nivel.AVISO -> ", aviso"
                        Nivel.ERRO -> ", erro"
                    }
                    Text(
                        "${formato.format(Date(e.instante))}, ${e.modulo}$nivel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    if (limpando) {
        Confirmacao(
            "Limpar o histórico?", "Todos os eventos guardados serão apagados.", "Limpar",
            aoConfirmar = { limpando = false; sistema.historico.limpar(); recarga++ },
            aoCancelar = { limpando = false },
        )
    }
}

@Composable
internal fun TituloDeSecao(texto: String) = Text(
    texto, Modifier.padding(top = 8.dp, bottom = 8.dp),
    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium,
)

@Composable
internal fun Aviso(texto: String) = Text(
    texto, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("aviso"),
    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
)

