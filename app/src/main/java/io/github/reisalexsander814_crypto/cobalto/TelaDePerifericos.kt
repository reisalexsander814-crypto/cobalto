package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import xos.nucleo.formatarDecimal
import xos.nucleo.nomeDaClasseUsb
import xos.nucleo.orientacaoUsb
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaDePerifericos(sistema: Sistema) {
    val p = sistema.perifericos
    var limpando by remember { mutableStateOf(false) }
    // Fechar ou minimizar a janela encerra o teste.
    DisposableEffect(Unit) { onDispose { p.pararTeste() } }
    LazyColumn(Modifier.fillMaxSize().testTag("perifericos"), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BotaoPC(if (p.testando) "Parar teste" else "Testar", "testar-entrada", principal = true) { if (p.testando) p.pararTeste() else p.comecarTeste() }
                BotaoPC("Atualizar", "atualizar-perifericos") { p.atualizar() }
                BotaoPC("Bluetooth do Android", "perifericos-bluetooth") { sistema.tentarAbrir(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "A tela de Bluetooth não abriu") }
                BotaoPC("Layout do teclado", "perifericos-teclado") { sistema.tentarAbrir(Intent(Settings.ACTION_HARD_KEYBOARD_SETTINGS), "A tela de teclado físico não abriu") }
            }
        }
        item { val bluetooth by bluetoothAtual(); Par("Bluetooth", descreverBluetooth(bluetooth)) }
        if (p.testando) item { PainelDeTeste(p) }
        item { TituloDeSecao("Conectados agora") }
        if (p.conectados.isEmpty()) item { Texto("Nenhum teclado, mouse ou controle externo. Pareie pelo Bluetooth do Android ou ligue pelo adaptador USB OTG: a lista se atualiza sozinha.") }
        items(p.conectados, key = { it.chave }) { d ->
            Cartao("periferico-${d.chave}") {
                Text(d.nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                Texto(listOfNotNull(
                    d.tipos.joinToString(" e ") { it.titulo }, "Conexão: ${d.conexao}", d.bateria?.let { "Bateria: $it %" },
                    d.eixos.takeIf { it > 0 }?.let { "Analógicos, gatilhos e direcional: $it eixos" }, "Modelo: ${d.chave}",
                ).joinToString("\n"))
                if (d.vibra) BotaoPC("Vibrar", "vibrar-${d.chave}") { p.vibrar(d) }
            }
        }
        if (p.dispositivosUsb.isNotEmpty()) {
            item { TituloDeSecao("Ligados por USB") }
            items(p.dispositivosUsb) { u ->
                Cartao("usb-${u.chave}") {
                    Text(u.nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                    Texto("Tipo: " + u.classes.joinToString { nomeDaClasseUsb(it) }.ifEmpty { "não informado" } + "\n" + orientacaoUsb(u.classes))
                }
            }
        }
        item { TituloDeSecao("Já usados com o X-OS") }
        if (p.historico.isEmpty()) item { Texto("Nada registrado ainda.") }
        items(p.historico, key = { "h-${it.chave}" }) { h ->
            Texto("${h.nome}. ${h.tipos}. Conexões: ${h.vezes}. Última: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(h.ultima))}")
        }
        if (p.historico.isNotEmpty()) item { BotaoPC("Limpar lista", "limpar-perifericos") { limpando = true } }
        item { TituloDeSecao("Se não funcionar") }
        item {
            Texto(
                "• Bluetooth: funciona com teclados, mouses e controles do padrão HID. Outros modelos podem parear e mesmo assim não responder.\n" +
                    "• USB: o celular precisa aceitar OTG, e o adaptador também. Aparelhos que puxam muita energia pedem um hub com fonte.\n" +
                    "• Controle: se houver um modo Android ou X-Input, use esse modo.\n" +
                    "• Sem root, o X-OS não envia teclas a outros aplicativos nem muda os botões dentro deles.",
            )
        }
    }
    if (limpando) Confirmacao("Limpar a lista?", "O histórico de periféricos usados será apagado.", "Limpar", { p.limparHistorico(); limpando = false }, { limpando = false })
}

@Composable
private fun Cartao(etiqueta: String, conteudo: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(12.dp).testTag(etiqueta), Arrangement.spacedBy(6.dp)) { conteudo() }

@Composable
private fun PainelDeTeste(p: Perifericos) = Cartao("painel-de-teste") {
    val cores = MaterialTheme.colorScheme
    Texto("Aperte teclas e botões, mova o mouse e os analógicos. Durante o teste, teclas do teclado externo não fazem mais nada. Nada é guardado.")
    Text("Teclas e botões: ${p.totalDeTeclas}", Modifier.testTag("total-de-teclas"), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
    Par("Apertados agora", p.pressionadas.values.joinToString().ifEmpty { "nenhum" })
    Text(p.teclas.joinToString("  ").ifEmpty { "Esperando a primeira tecla" }, Modifier.testTag("ultimas-teclas"), color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
    p.mouse?.let {
        Par("Mouse", it)
        Par("Botões do mouse", p.botoesDoMouse)
        Par("Rolagem", formatarDecimal(p.rolagem.toDouble()))
    }
    p.eixos.toSortedMap().values.forEach { e ->
        Par(e.nome, formatarDecimal(e.valor.toDouble(), 2))
        LinearProgressIndicator({ e.fracao }, Modifier.fillMaxWidth(), trackColor = cores.outlineVariant)
    }
}
