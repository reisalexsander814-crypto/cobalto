package io.github.reisalexsander814_crypto.cobalto

import xos.nucleo.planejarEmulacao
import xos.nucleo.formatarBytes
import xos.nucleo.PlanoDeEmulacao
import xos.nucleo.Nota
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ColumnScope
import android.os.Environment
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import android.net.ConnectivityManager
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
import java.text.DateFormat
import java.util.Date

@Composable
fun TelaDoWindows(sistema: Sistema) {
    val w = sistema.windows
    val e = sistema.emulacao
    // Relê ao voltar: a pessoa pode ter instalado ou removido alguma coisa.
    var volta by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++ }
    LaunchedEffect(volta, e.estado == EstadoDaEmulacao.Pronta) {
        e.olhar()
        withContext(Dispatchers.IO) { w.procurar() }
    }
    val d = sistema.diagnostico
    LaunchedEffect(Unit) { if (d.atual == null) d.analisar() }
    val plano = d.atual?.let { planejarEmulacao(it.ficha.copy(espacoLivre = sistema.explorador.raiz.usableSpace), Emulacao.ARM64, e.aOcupar()) }

    LazyColumn(Modifier.fillMaxSize().testTag("windows"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            when (val s = e.estado) {
                EstadoDaEmulacao.Olhando -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is EstadoDaEmulacao.Falta -> Falta(s, plano, sistema)
                is EstadoDaEmulacao.Preparando -> Andamento(s, sistema)
                EstadoDaEmulacao.Pronta -> Pronta(plano, sistema)
            }
        }
        val outros = w.motores.filter { it.pacote != Emulacao.PACOTE }
        if (outros.isNotEmpty()) item {
            Cartao {
                Titulo("Outros emuladores neste celular")
                outros.forEach { m ->
                    Linha(m.nome + if (m == w.motor) " (em uso)" else "", if (m.execucao != null) "Abre programas direto pelo X-OS" else "Não aceita ser comandado: só dá para abrir o aplicativo") {
                        if (m != w.motor) BotaoPC("Usar este", "usar-${m.pacote}") { w.preferir(m) }
                        BotaoPC("Abrir", "motor-${m.pacote}") { w.abrirMotor(m) }
                    }
                }
            }
        }
        if (w.programas.isNotEmpty()) {
            item { TituloDeSecao("Seus programas") }
            items(w.programas, key = { it.chave }) { p -> LinhaDePrograma(p, sistema) }
        }
    }
}

@Composable
private fun Cartao(conteudo: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(14.dp), Arrangement.spacedBy(10.dp), content = conteudo)

@Composable
private fun Titulo(t: String) = Text(t, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)

@Composable
private fun EsteCelular(plano: PlanoDeEmulacao?) {
    if (plano == null) return Texto("Lendo o aparelho…")
    val cores = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text("Este celular", Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
        Text(plano.nota.titulo, color = when (plano.nota) { Nota.BOA -> cores.sucesso; Nota.LIMITADA -> cores.atencao; Nota.DIFICIL -> cores.error; Nota.SEM_DADOS -> cores.onSurfaceVariant }, style = MaterialTheme.typography.titleSmall)
    }
    Texto(plano.motivos.joinToString("; ").replaceFirstChar { it.uppercase() } + ".")
    Texto(plano.conselho)
}

@Composable
private fun Falta(s: EstadoDaEmulacao.Falta, plano: PlanoDeEmulacao?, sistema: Sistema) = Cartao {
    val e = sistema.emulacao
    var confirmando by remember { mutableStateOf(false) }
    Titulo("Programas do Windows no X-OS")
    EsteCelular(plano)
    Text(
        if (s.atualizar) "Falta atualizar ou terminar de instalar o emulador. O que já estava nele continua no lugar." else "Toque em Instalar emulador. O X-OS baixa, instala e configura tudo para este celular. Não precisa procurar nem baixar nada fora daqui.",
        Modifier.testTag("windows-sem-motor"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium,
    )
    s.motivo?.let { Text(it, Modifier.testTag("emulacao-motivo"), color = MaterialTheme.colorScheme.atencao, style = MaterialTheme.typography.bodyMedium) }
    plano?.impedimento?.let { Text(it, Modifier.testTag("emulacao-impedimento"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    BotaoPC(if (s.atualizar) "Continuar instalação" else "Instalar emulador", "preparar-emulacao", principal = true, ativo = plano != null && plano.impedimento == null) { confirmando = true }
    if (s.atualizar) BotaoPC("Remover emulador", "remover-emulador") { e.remover() }
    if (confirmando) {
        val contexto = LocalContext.current
        val limitada = remember { contexto.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }
        Confirmacao(
            "Instalar o emulador?",
            (if (limitada) "Você parece estar nos dados móveis. O ideal é esperar uma rede Wi-Fi. " else "") +
                "O emulador tem ${formatarBytes(e.aBaixar())} para baixar, e depois vem o Proton. No fim, ocupa cerca de ${formatarBytes(e.aOcupar())}. " +
                "O Android vai pedir para confirmar a instalação e para permitir o acesso aos arquivos. É experimental: nem todo programa funciona.",
            "Instalar", aoConfirmar = { confirmando = false; e.preparar() }, aoCancelar = { confirmando = false },
        )
    }
}

@Composable
private fun Andamento(s: EstadoDaEmulacao.Preparando, sistema: Sistema) = Cartao {
    val cores = MaterialTheme.colorScheme
    val m = sistema.motor.estado
    Titulo("Instalando o emulador")
    EtapaDoPreparo.entries.forEach { etapa ->
        val feita = etapa < s.etapa
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).background(if (feita) cores.sucesso else if (etapa == s.etapa) cores.primaryContainer else cores.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                Text(if (feita) "✓" else "${etapa.ordinal + 1}", color = if (feita || etapa == s.etapa) cores.background else cores.onSurface, style = MaterialTheme.typography.labelSmall)
            }
            Text(etapa.titulo, color = if (etapa <= s.etapa) cores.onSurface else cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
    val fracao = if (s.etapa == EtapaDoPreparo.MOTOR) (m as? EstadoDoMotor.Baixando)?.fracao else s.fracao
    if (fracao != null) { LinearProgressIndicator({ fracao }, Modifier.fillMaxWidth()); Texto("${(fracao * 100).toInt()} %") } else LinearProgressIndicator(Modifier.fillMaxWidth())
    s.recado?.let { Texto(it) }
    Texto("Pode usar o resto do X-OS enquanto isso.")
    if (s.etapa == EtapaDoPreparo.MOTOR) BotaoPC("Parar", "parar-emulacao") { sistema.emulacao.parar() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pronta(plano: PlanoDeEmulacao?, sistema: Sistema) = Cartao {
    val e = sistema.emulacao
    val contexto = LocalContext.current
    var removendo by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.sucesso, CircleShape))
        Text("Emulador pronto", Modifier.testTag("emulacao-pronta"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    }
    EsteCelular(plano?.copy(impedimento = null))
    Texto("Já está configurado para este celular. Escolha um arquivo .exe na memória do celular: ele abre em tela cheia e continua aberto se você trocar de aplicativo. Para fechar, toque em Voltar e escolha Exit.")
    e.fechouSozinho?.let {
        Text("Da última vez fechou sozinho: $it. Na página do emulador, em Bateria, escolha Sem restrições.", Modifier.testTag("emulacao-fechou"), color = MaterialTheme.colorScheme.atencao, style = MaterialTheme.typography.bodyMedium)
        BotaoPC("Abrir essa página", "emulacao-bateria") { e.abrirBateria() }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BotaoPC("Escolher programa", "escolher-programa", principal = true) {
            if (Environment.isExternalStorageManager()) sistema.abrirNoExplorador(sistema.memoriaDoCelular.path, "Memória do celular")
            else pedirAcessoAosArquivos(sistema, contexto.packageName)
        }
        BotaoPC("Abrir o Windows", "abrir-windows") { if (!e.abrirPrograma(null, "Windows")) sistema.avisar("Emulação", "O emulador não abriu") }
        BotaoPC("Ajustes avançados", "ajustes-emulador") { if (!e.abrirAjustes()) sistema.avisar("Emulação", "Os ajustes não abriram") }
        BotaoPC("Remover emulador", "remover-emulador") { removendo = true }
    }
    if (removendo) Confirmacao(
        "Remover o emulador?",
        "Apaga o Windows virtual, com os programas instalados e os jogos salvos dentro dele. Os arquivos na memória do celular e o resto do X-OS ficam como estão.",
        "Remover", aoConfirmar = { removendo = false; e.remover() }, aoCancelar = { removendo = false },
    )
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
            Texto("${p.compatibilidade.titulo}, $historico")
        }
        BotaoPC("Abrir", "abrir-programa-${p.atalho.nome}", principal = true) { sistema.windows.abrir(p) }
        Box {
            BotaoDeIcone(R.drawable.ic_mais, "Mais opções de ${p.atalho.nome}", "mais-${p.atalho.nome}") { menu = true }
            MenuPC(menu, { menu = false }, listOfNotNull(
                ItemDeMenu("Atalho na área de trabalho", marcado = p.chave in c.atalhos) { c.atalhos = if (p.chave in c.atalhos) c.atalhos - p.chave else c.atalhos + p.chave },
                ItemDeMenu("Tirar da lista") { sistema.windows.tirarDaLista(p) }.takeIf { sistema.windows.ehEscolhido(p) },
            ) + listOf(null) + Compatibilidade.entries.map { k -> ItemDeMenu(k.titulo, marcado = k == p.compatibilidade) { sistema.windows.classificar(p, k) } })
        }
    }
}
