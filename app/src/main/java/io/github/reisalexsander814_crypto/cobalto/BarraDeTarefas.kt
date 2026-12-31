package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.util.Date

enum class Rede(val titulo: String, val icone: Int) {
    WIFI("Wi-Fi", R.drawable.ic_wifi), DADOS("Dados móveis", R.drawable.ic_celular_rede),
    OUTRA("Conectado", R.drawable.ic_wifi), NENHUMA("Sem conexão", R.drawable.ic_sem_rede)
}

data class Carga(val porcento: Int, val carregando: Boolean)

/** Avisado pelo Android a cada mudança; não fica consultando. */
@Composable
fun redeAtual(): State<Rede> {
    val cm = LocalContext.current.getSystemService(ConnectivityManager::class.java)
    return produceState(Rede.NENHUMA) {
        val ouvinte = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(rede: Network, c: NetworkCapabilities) {
                value = when {
                    c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Rede.WIFI
                    c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Rede.DADOS
                    else -> Rede.OUTRA
                }
            }
            override fun onLost(rede: Network) { value = Rede.NENHUMA }
        }
        cm.registerDefaultNetworkCallback(ouvinte)
        awaitDispose { cm.unregisterNetworkCallback(ouvinte) }
    }
}

@Composable
fun cargaAtual(): State<Carga?> {
    val contexto = LocalContext.current.applicationContext
    return produceState<Carga?>(null) {
        fun ler(i: Intent?) {
            val nivel = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val total = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            value = if (nivel < 0 || total <= 0) null
            else Carga(nivel * 100 / total, (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0)
        }
        val ouvinte = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = ler(i)
        }
        ler(contexto.registerReceiver(ouvinte, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        awaitDispose { contexto.unregisterReceiver(ouvinte) }
    }
}

/** Nulo quando o aparelho não tem Bluetooth ou não informa. */
fun bluetoothLigado(contexto: Context): Boolean? =
    runCatching { contexto.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled }.getOrNull()

/** Estado do Bluetooth, avisado pelo Android a cada mudança. */
@Composable
fun bluetoothAtual(): State<Boolean?> {
    val contexto = LocalContext.current.applicationContext
    return produceState(remember { bluetoothLigado(contexto) }) {
        val ouvinte = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { value = bluetoothLigado(contexto) }
        }
        // O aviso é protegido: só o Android pode enviar. O serviço de Bluetooth não roda como sistema, por isso EXPORTED.
        ContextCompat.registerReceiver(contexto, ouvinte, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        value = bluetoothLigado(contexto)
        awaitDispose { contexto.unregisterReceiver(ouvinte) }
    }
}

fun descreverBluetooth(ligado: Boolean?): String = when (ligado) { true -> "Ligado"; false -> "Desligado"; null -> "Indisponível" }

/** Barra fixa de ponta a ponta. Fica fora da área das janelas: nada consegue cobrir o botão de sair. */
@Composable
fun BarraDeTarefas(sistema: Sistema, largura: Float, aoSair: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    val ampla = largura >= 640f
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(cores.surfaceContainerHigh, cores.background)))) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(cores.outlineVariant))
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (largura >= BARRA_CENTRALIZADA) {
                // Os lados têm o mesmo peso, então o meio fica no centro da tela. O limite garante lugar para a bandeja e o Sair.
                Row(Modifier.weight(1f).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotaoDasAreas(sistema)
                    Visao(sistema)
                }
                Row(Modifier.widthIn(max = (largura - 2 * LADO_DA_BARRA).dp), verticalAlignment = Alignment.CenterVertically) {
                    Iniciar(sistema)
                    Pesquisa(sistema, if (largura >= 900f) 170 else 120)
                    Programas(sistema, Modifier.weight(1f, fill = false))
                }
                Row(Modifier.weight(1f), Arrangement.End, Alignment.CenterVertically) { Fim(sistema, ampla, aoSair) }
            } else {
                Iniciar(sistema)
                if (ampla) Pesquisa(sistema, 150)
                Visao(sistema)
                BotaoDasAreas(sistema)
                Programas(sistema, Modifier.weight(1f))
                Fim(sistema, ampla, aoSair)
            }
        }
    }
}

/** Com esta largura, em dp, cabe o arranjo de computador: programas no meio e relógio na ponta. */
const val BARRA_CENTRALIZADA = 720f
private const val LADO_DA_BARRA = 185f

@Composable
private fun Iniciar(sistema: Sistema) = Box(
    Modifier.width(46.dp).fillMaxHeight()
        .background(if (sistema.painel == Painel.MENU) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
        .clickable(role = Role.Button) { sistema.alternarPainel(Painel.MENU) }
        .semantics { contentDescription = "Iniciar" }.testTag("menu"),
    contentAlignment = Alignment.Center,
) { Image(painterResource(R.drawable.pc_inicio), null, Modifier.size(32.dp)) }

@Composable
private fun Pesquisa(sistema: Sistema, largura: Int) {
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.width(largura.dp).height(32.dp).background(cores.background, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { sistema.alternarPainel(Painel.MENU) }.testTag("pesquisa-da-barra").padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_pesquisar), null, Modifier.size(16.dp), tint = cores.onSurfaceVariant)
        Text("Pesquisar", color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Visao(sistema: Sistema) = BotaoDeFerramenta(R.drawable.ic_visao, "Visão geral das janelas", "visao-geral", sistema.janelas.daMesa.isNotEmpty(), sistema.visaoGeral) {
    sistema.alternarVisaoGeral()
}

@Composable
private fun Fim(sistema: Sistema, ampla: Boolean, aoSair: () -> Unit) {
    Bandeja(sistema, ampla)
    BotaoDeFerramenta(R.drawable.ic_energia, "Sair do X-OS", "sair", cor = MaterialTheme.colorScheme.error, aoTocar = aoSair)
    Spacer(Modifier.width(4.dp))
}

/** Mostra em qual área de trabalho a pessoa está, troca de área e leva a janela da frente para outra. */
@Composable
private fun BotaoDasAreas(sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    val e = sistema.janelas
    var aberto by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(30.dp, 44.dp).clickable(role = Role.Button) { sistema.painel = null; aberto = true }
                .semantics { contentDescription = "Área de trabalho ${e.mesa + 1} de ${xos.janelas.AREAS_DE_TRABALHO}" }.testTag("areas"),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(20.dp).background(cores.surfaceContainerHighest, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                Text("${e.mesa + 1}", color = cores.onSurface, fontSize = 12.sp, lineHeight = 14.sp)
            }
        }
        MenuPC(aberto, { aberto = false }, buildList {
            repeat(xos.janelas.AREAS_DE_TRABALHO) { n ->
                val quantas = e.janelas.count { it.mesa == n }
                add(ItemDeMenu("Área ${n + 1}" + if (quantas > 0) ", janelas: $quantas" else "", marcado = n == e.mesa) { sistema.irParaMesa(n) })
            }
            e.ativa?.let { j ->
                add(null)
                repeat(xos.janelas.AREAS_DE_TRABALHO) { n -> if (n != e.mesa) add(ItemDeMenu("Levar ${j.titulo.take(18)} para a área ${n + 1}") { sistema.levarParaMesa(j.id, n) }) }
            }
        })
    }
}

/** Fixados primeiro, depois os abertos que não estão fixados, um botão por programa. */
@Composable
private fun Programas(sistema: Sistema, modifier: Modifier) {
    val abertos = sistema.janelas.janelas.groupBy { it.programa }
    val fixados = sistema.configuracoes.fixados.filter { n -> Programa.entries.find { it.name == n }?.let(sistema.configuracoes::mostra) == true }
    val ordem = (fixados + sistema.janelas.janelas.sortedBy { it.id }.map { it.programa }).distinct()
        .mapNotNull { nome -> Programa.entries.find { it.name == nome } }
    val rolagem = rememberScrollState()
    val passo = with(LocalDensity.current) { 44.dp.roundToPx() }
    // Em pé cabem poucos: o programa da frente nunca fica escondido fora da barra.
    val ativo = ordem.indexOfFirst { it.name == sistema.janelas.ativa?.programa }
    LaunchedEffect(ativo, rolagem.viewportSize, rolagem.maxValue) {
        if (ativo >= 0 && rolagem.viewportSize > 0) {
            if (ativo * passo < rolagem.value) rolagem.scrollTo(ativo * passo)
            else if ((ativo + 1) * passo > rolagem.value + rolagem.viewportSize) rolagem.scrollTo((ativo + 1) * passo - rolagem.viewportSize)
        }
    }
    Row(modifier.horizontalScroll(rolagem), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        ordem.forEach { p -> BotaoDoPrograma(p, abertos[p.name].orEmpty(), p.name in fixados, sistema) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotaoDoPrograma(p: Programa, janelas: List<xos.janelas.Janela>, fixado: Boolean, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    val c = sistema.configuracoes
    val ativa = sistema.janelas.ativa
    val naFrente = ativa?.programa == p.name && !sistema.visaoGeral
    var escolhendo by remember { mutableStateOf(false) }
    var opcoes by remember { mutableStateOf(false) }
    val lista = janelas.sortedBy { it.id }.map { j ->
        ItemDeMenu(j.titulo, marcado = j.id == ativa?.id) { sistema.focar(j.id) }
    }
    Box {
        Box(
            Modifier.size(42.dp, 44.dp).padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp))
                .background(if (naFrente) cores.surfaceContainerHighest else Color.Transparent)
                .combinedClickable(role = Role.Button, onLongClick = { opcoes = true }, onLongClickLabel = "Opções") {
                    sistema.painel = null
                    when (janelas.size) {
                        0 -> sistema.abrir(p)
                        1 -> sistema.alternarPelaBarra(janelas[0].id)
                        else -> escolhendo = true
                    }
                }
                .botaoDireito { opcoes = true }
                .semantics { contentDescription = p.titulo + if (janelas.isEmpty()) "" else ", abertas: ${janelas.size}" }
                .testTag("barra-${p.name}"),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(p.icone), null, Modifier.size(29.dp))
            if (janelas.isNotEmpty()) {
                Box(
                    Modifier.align(Alignment.BottomCenter).width(if (naFrente) 18.dp else 7.dp).height(3.dp)
                        .background(if (naFrente) cores.linhaDeDestaque() else SolidColor(cores.outline), RoundedCornerShape(2.dp)),
                )
            }
        }
        MenuPC(escolhendo, { escolhendo = false }, lista)
        MenuPC(opcoes, { opcoes = false }, buildList {
            addAll(lista)
            if (lista.isNotEmpty()) add(null)
            if (!p.unico || janelas.isEmpty()) add(ItemDeMenu("Nova janela") { sistema.abrir(p) })
            add(ItemDeMenu(if (fixado) "Desafixar da barra" else "Fixar na barra") {
                c.fixados = if (fixado) c.fixados - p.name else c.fixados + p.name
            })
            if (janelas.isNotEmpty()) add(ItemDeMenu(if (janelas.size == 1) "Fechar janela" else "Fechar todas") { sistema.fecharPrograma(p) })
        })
    }
}

@Composable
private fun Bandeja(sistema: Sistema, ampla: Boolean) {
    val cores = MaterialTheme.colorScheme
    val rede by redeAtual()
    val carga by cargaAtual()
    Row(
        Modifier.fillMaxHeight().background(if (sistema.painel == Painel.RAPIDO) cores.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button) { sistema.alternarPainel(Painel.RAPIDO) }
            .semantics { contentDescription = "Ajustes rápidos. ${rede.titulo}, bateria ${carga?.porcento ?: "desconhecida"} %" }
            .testTag("rapido").padding(horizontal = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(rede.icone), null, Modifier.size(17.dp), tint = cores.onSurface)
        if (ampla) {
            val ligado by bluetoothAtual()
            if (ligado == true) Icon(painterResource(R.drawable.ic_bluetooth), null, Modifier.size(16.dp), tint = cores.onSurface)
            Icon(painterResource(R.drawable.ic_volume), null, Modifier.size(17.dp), tint = cores.onSurface)
        }
        carga?.let { Text("${it.porcento}%", color = cores.onSurface, fontSize = 12.sp) }
    }
    Box(
        Modifier.fillMaxHeight().background(if (sistema.painel == Painel.AGENDA) cores.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button) { sistema.alternarPainel(Painel.AGENDA) }
            .testTag("relogio").padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Relogio()
        if (sistema.avisosNovos > 0) {
            Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp).size(7.dp).background(cores.tertiary, CircleShape))
        }
    }
}

@Composable
private fun Relogio() {
    val contexto = LocalContext.current
    var agora by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            agora = Date()
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(DateFormat.getTimeFormat(contexto).format(agora), color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
        Text(DateFormat.getDateFormat(contexto).format(agora), color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
    }
}
