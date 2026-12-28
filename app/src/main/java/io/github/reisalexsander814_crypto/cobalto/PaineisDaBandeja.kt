package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Só o que um aplicativo comum controla: volume de mídia, brilho desta tela e orientação do X-OS.
 * Wi-Fi e Bluetooth mostram o estado e abrem o painel do Android, que é quem pode ligar e desligar.
 */
@Composable
fun AjustesRapidos(sistema: Sistema) {
    val contexto = LocalContext.current
    val cores = MaterialTheme.colorScheme
    val rede by redeAtual()
    val carga by cargaAtual()
    val bluetooth = remember { bluetoothLigado(contexto) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp).testTag("ajustes-rapidos"), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quadro(rede.icone, "Internet", rede.titulo, rede != Rede.NENHUMA, Modifier.weight(1f)) {
                sistema.tentarAbrir(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), "O painel de internet não abriu")
            }
            Quadro(
                R.drawable.ic_bluetooth, "Bluetooth", when (bluetooth) { true -> "Ligado"; false -> "Desligado"; null -> "Indisponível" },
                bluetooth == true, Modifier.weight(1f),
            ) { sistema.tentarAbrir(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "A tela de Bluetooth não abriu") }
        }
        val c = sistema.configuracoes
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quadro(R.drawable.ic_girar, "Tela", c.orientacao.titulo, c.orientacao != Orientacao.AUTOMATICA, Modifier.weight(1f)) {
                c.orientacao = Orientacao.entries[(c.orientacao.ordinal + 1) % Orientacao.entries.size]
            }
            Quadro(R.drawable.ic_configuracoes, "Ajustes", "Abrir", false, Modifier.weight(1f)) { sistema.abrir(Programa.CONFIGURACOES) }
        }
        ControleDeVolume()
        ControleDeBrilho(sistema)
        carga?.let {
            Text(
                "Bateria: ${it.porcento} %" + if (it.carregando) ", na tomada" else "",
                color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun Quadro(icone: Int, nome: String, estado: String, ligado: Boolean, modifier: Modifier, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(7.dp))
            .background(if (ligado) cores.secondaryContainer else cores.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = aoTocar).testTag("quadro-$nome").padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icone), null, Modifier.size(18.dp), tint = if (ligado) cores.tertiary else cores.onSurface)
        Column {
            Text(nome, color = cores.onSurface, maxLines = 1, style = MaterialTheme.typography.bodySmall)
            Text(estado, color = cores.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun ControleDeVolume() {
    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
    val maximo = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    Controle(if (volume == 0) R.drawable.ic_mudo else R.drawable.ic_volume, "Volume de mídia", "volume", volume.toFloat(), 0f..maximo.toFloat(), "${volume * 100 / maximo} %") {
        val novo = Math.round(it)
        if (novo != volume) {
            // Em "não perturbe" alguns aparelhos recusam; mostra o que ficou valendo.
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, novo, 0) }
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
    }
}

@Composable
fun ControleDeBrilho(sistema: Sistema) {
    val c = sistema.configuracoes
    var mexendo by remember { mutableFloatStateOf(if (c.brilho < 0) 0.5f else c.brilho) }
    Column {
        Controle(R.drawable.ic_brilho, "Brilho do X-OS", "brilho", mexendo, 0.02f..1f, if (c.brilho < 0) "Do Android" else "${(mexendo * 100).toInt()} %") {
            mexendo = it
            c.brilho = it
        }
        if (c.brilho >= 0) BotaoPC("Usar o brilho do Android", "brilho-automatico") { c.brilho = -1f }
    }
}

@Composable
private fun Controle(
    icone: Int, nome: String, etiqueta: String, valor: Float, faixa: ClosedFloatingPointRange<Float>, texto: String, aoMudar: (Float) -> Unit,
) {
    val cores = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(icone), null, Modifier.size(19.dp), tint = cores.onSurface)
        Slider(valor, aoMudar, Modifier.weight(1f).height(36.dp).semantics { contentDescription = nome }.testTag(etiqueta), valueRange = faixa)
        Text(texto, Modifier.heightIn(min = 18.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun Agenda(sistema: Sistema, ladoALado: Boolean) {
    if (ladoALado) {
        Row(Modifier.testTag("agenda")) {
            Column(Modifier.weight(1f)) { Avisos(sistema) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Calendario() }
        }
    } else {
        Column(Modifier.testTag("agenda")) {
            Column(Modifier.weight(1f, fill = false)) { Avisos(sistema) }
            Calendario()
        }
    }
}

@Composable
private fun ColumnScope.Avisos(sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Notificações do X-OS", Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
        BotaoDeFerramenta(null, "Limpar notificações", "limpar-avisos", sistema.avisos.isNotEmpty(), texto = "Limpar") { sistema.avisos.clear() }
    }
    val baixando = sistema.downloads.lista.filter { it.estado == EstadoDoDownload.BAIXANDO }
    LazyColumn(Modifier.weight(1f, fill = false)) {
        items(baixando, key = { "d${it.id}" }) { d ->
            Column(Modifier.fillMaxWidth().clickable { sistema.abrir(Programa.DOWNLOADS) }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text("Baixando ${d.pedido.nome}", color = cores.onSurface, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                if (d.total > 0) LinearProgressIndicator({ d.recebido.toFloat() / d.total }, Modifier.fillMaxWidth().padding(top = 5.dp))
                else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 5.dp))
            }
        }
        if (baixando.isEmpty() && sistema.avisos.isEmpty()) {
            item {
                Text("Nenhuma notificação", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(sistema.avisos, key = { it.id }) { a ->
            Column(
                Modifier.fillMaxWidth().clickable(enabled = a.aoTocar != null) { a.aoTocar?.invoke() }.padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(a.titulo, color = cores.onSurface, style = MaterialTheme.typography.labelLarge)
                Text(a.texto, color = cores.onSurface, style = MaterialTheme.typography.bodySmall)
                Text(DateUtils.getRelativeTimeSpanString(a.instante).toString(), color = cores.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val PORTUGUES: Locale = Locale.forLanguageTag("pt-BR")

@Composable
private fun Calendario() {
    val cores = MaterialTheme.colorScheme
    val hoje = remember { LocalDate.now() }
    var desvio by remember { mutableIntStateOf(0) }
    val mes = YearMonth.from(hoje).plusMonths(desvio.toLong())
    Column(Modifier.background(cores.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(
            hoje.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PORTUGUES)), Modifier.padding(start = 6.dp),
            color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                mes.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PORTUGUES)).replaceFirstChar { it.uppercase() },
                Modifier.weight(1f).padding(start = 6.dp).clickable { desvio = 0 }, color = cores.onSurface, style = MaterialTheme.typography.titleSmall,
            )
            BotaoDeFerramenta(R.drawable.ic_esquerda, "Mês anterior", "mes-anterior") { desvio-- }
            BotaoDeFerramenta(R.drawable.ic_avancar, "Próximo mês", "mes-seguinte") { desvio++ }
        }
        Row {
            // Semana começando no domingo, como nos calendários brasileiros.
            (0..6).forEach { n ->
                val dia = DayOfWeek.SUNDAY.plus(n.toLong())
                Text(
                    dia.getDisplayName(TextStyle.NARROW, PORTUGUES), Modifier.weight(1f), color = cores.onSurfaceVariant,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        val vazios = mes.atDay(1).dayOfWeek.value % 7
        val semanas = (vazios + mes.lengthOfMonth() + 6) / 7
        repeat(semanas) { s ->
            Row {
                repeat(7) { n ->
                    val dia = s * 7 + n - vazios + 1
                    val ehHoje = desvio == 0 && dia == hoje.dayOfMonth
                    Box(Modifier.weight(1f).aspectRatio(1.35f), contentAlignment = Alignment.Center) {
                        if (dia in 1..mes.lengthOfMonth()) {
                            Box(
                                Modifier.size(28.dp).background(if (ehHoje) cores.primaryContainer else Color.Transparent, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$dia", color = if (ehHoje) cores.onPrimaryContainer else cores.onSurface,
                                    fontWeight = if (ehHoje) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
