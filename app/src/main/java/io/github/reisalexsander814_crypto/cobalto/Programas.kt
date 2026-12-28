package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import java.text.DateFormat
import java.util.Date

@Composable
fun ConteudoDaJanela(janela: Janela, sistema: Sistema) {
    when (Programa.valueOf(janela.programa)) {
        Programa.TERMINAL -> sistema.terminais[janela.id]?.fold(
            onSuccess = {
                TelaDoTerminal(it, sistema.configuracoes.fonteDoTerminal, Modifier.fillMaxSize().testTag("terminal-${janela.id}"))
            },
            onFailure = { Aviso("O terminal não abriu: ${it.message ?: it}") },
        )
        Programa.ARQUIVOS -> TelaDeArquivos(sistema)
        Programa.EDITOR -> sistema.documentos[janela.id]?.let { Editor(it, janela.id, sistema) }
        Programa.MONITOR -> Monitor()
        Programa.PROCESSOS -> Processos(sistema)
        Programa.HISTORICO -> HistoricoDeEventos(sistema)
        Programa.CONFIGURACOES -> TelaDeConfiguracoes(sistema)
    }
}

/** Repete a leitura fora da linha principal e só enquanto o X-OS está visível. */
@Composable
private fun <T> lerPeriodicamente(inicial: T, intervaloMs: Long, leitura: () -> T): State<T> {
    val atividade = LocalActivity.current as ComponentActivity
    return produceState(inicial, atividade) {
        atividade.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = withContext(Dispatchers.IO) { leitura() }
                delay(intervaloMs)
            }
        }
    }
}

@Composable
private fun leiturasDoAparelho(intervaloMs: Long): State<List<GrupoDeLeituras>> {
    val contexto = LocalContext.current.applicationContext
    val monitor = remember { MonitorDeHardware(contexto) }
    return lerPeriodicamente(emptyList(), intervaloMs, monitor::lerTudo)
}

/** Resumo no fundo do desktop: só leituras reais que têm um máximo conhecido. */
@Composable
fun PainelDoDesktop() {
    val grupos by leiturasDoAparelho(5_000)
    val resumo = grupos.filter { it.titulo in setOf("Memória", "Armazenamento", "Bateria") }
        .flatMap { it.leituras }.filterIsInstance<Leitura.Disponivel>().filter { it.fracao != null }
    if (resumo.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .testTag("painel").padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { resumo.forEach { LinhaDeLeitura(it) } }
}

@Composable
private fun Monitor() {
    val grupos by leiturasDoAparelho(2_000)
    LazyColumn(Modifier.fillMaxSize().testTag("monitor"), contentPadding = PaddingValues(16.dp)) {
        grupos.forEach { grupo ->
            item(key = grupo.titulo) { TituloDeSecao(grupo.titulo) }
            items(grupo.leituras) { LinhaDeLeitura(it, Modifier.padding(bottom = 14.dp)) }
        }
    }
}

@Composable
private fun LinhaDeLeitura(leitura: Leitura, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(leitura.nome, color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        when (leitura) {
            is Leitura.Disponivel -> {
                Text(leitura.valor, color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
                leitura.fracao?.let { f ->
                    LinearProgressIndicator(progress = { f }, Modifier.fillMaxWidth(), trackColor = cores.outline)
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
    val processos by lerPeriodicamente(emptyList<Processo>(), 1_500, gerenciador::listar)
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
                    TextButton(onClick = { encerrar = p }, Modifier.testTag("encerrar-${p.pid}")) { Text("Encerrar") }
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
                TextButton(onClick = { tentar { sistema.salvar(id); sistema.executar(id) } }) { Text("Salvar e executar") }
            }
            TextButton(
                onClick = { if (d.arquivo == null) pedindoNome = true else tentar { sistema.salvar(id) } },
                enabled = d.alterado || d.arquivo == null,
                modifier = Modifier.testTag("salvar-$id"),
            ) { Text("Salvar") }
        }
        erro?.let { Aviso(it) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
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
    val eventos by lerPeriodicamente(emptyList<Evento>(), 2_000, sistema.historico::listar)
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
            TextButton(onClick = { limpando = true }, enabled = visiveis.isNotEmpty()) { Text("Limpar") }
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
private fun TelaDeConfiguracoes(sistema: Sistema) {
    val c = sistema.configuracoes
    val contexto = LocalContext.current
    val permissoes = remember { lerPermissoes(contexto.packageManager, contexto.packageName) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("configuracoes").padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TituloDeSecao("Preferências")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Letra do terminal: ${c.fonteDoTerminal}", Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(onClick = { c.fonteDoTerminal-- }, enabled = c.fonteDoTerminal > Configuracoes.FONTES.first) { Text("Menor") }
            TextButton(
                onClick = { c.fonteDoTerminal++ }, enabled = c.fonteDoTerminal < Configuracoes.FONTES.last,
                modifier = Modifier.testTag("fonte-maior"),
            ) { Text("Maior") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Manter a tela ligada no X-OS", Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge,
            )
            Switch(checked = c.manterTelaLigada, onCheckedChange = { c.manterTelaLigada = it })
        }
        TituloDeSecao("Permissões do X-OS")
        permissoes.forEach { (nome, concedida) ->
            Text(nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (concedida) "Concedida" else "Não concedida",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = {
            contexto.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)),
            )
        }) { Text("Abrir nas configurações do Android") }
    }
}

private fun lerPermissoes(pm: PackageManager, pacote: String): List<Pair<String, Boolean>> {
    val info = pm.getPackageInfo(pacote, PackageManager.GET_PERMISSIONS)
    val estados = info.requestedPermissionsFlags ?: return emptyList()
    return info.requestedPermissions.orEmpty().mapIndexed { i, nome ->
        val texto = when (nome) {
            "android.permission.INTERNET" -> "Internet, para comandos de rede no Terminal"
            "android.permission.ACCESS_NETWORK_STATE" -> "Ver o tipo de conexão, para o Monitor"
            else -> if (nome.startsWith(pacote)) "Uso interno do próprio X-OS" else nome
        }
        texto to (estados[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0)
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

@Composable
internal fun Confirmacao(
    titulo: String,
    texto: String,
    acao: String,
    aoConfirmar: () -> Unit,
    aoCancelar: () -> Unit,
) = AlertDialog(
    onDismissRequest = aoCancelar,
    title = { Text(titulo) },
    text = { Text(texto) },
    confirmButton = { TextButton(onClick = aoConfirmar, Modifier.testTag("confirmar")) { Text(acao) } },
    dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
)

@Composable
internal fun PedirNome(titulo: String, inicial: String, aoConfirmar: (String) -> Unit, aoCancelar: () -> Unit) {
    var nome by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(nome, { nome = it }, Modifier.testTag("nome"), label = { Text("Nome") }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { aoConfirmar(nome) }, Modifier.testTag("confirmar"), enabled = nome.isNotBlank()) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}
