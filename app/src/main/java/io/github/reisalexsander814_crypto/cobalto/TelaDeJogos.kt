package io.github.reisalexsander814_crypto.cobalto

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xos.nucleo.Compatibilidade
import xos.nucleo.Medida
import xos.nucleo.comparar
import xos.nucleo.conselhosParaJogar
import xos.nucleo.formatarBytes
import xos.nucleo.formatarDecimal
import java.text.DateFormat
import java.util.Date

@Composable
fun TelaDeJogos(sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    var volta by remember { mutableIntStateOf(0) }
    var todos by remember { mutableStateOf(false) }
    var explicando by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++; sistema.carregarAplicativos() }
    val medida by produceState<Medida?>(null, volta) { value = withContext(Dispatchers.IO) { sistema.jogos.medir() } }
    val controles = remember(volta) { sistema.jogos.controles() }
    val lista = sistema.aplicativos.filter { it.jogo || it.pacote in sistema.configuracoes.jogosExtras || todos }

    LazyColumn(Modifier.fillMaxSize().testTag("jogos"), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(10.dp)).padding(14.dp), Arrangement.spacedBy(6.dp)) {
                Text("Antes de jogar", color = cores.onSurface, style = MaterialTheme.typography.titleMedium)
                medida?.let { m ->
                    Texto(listOfNotNull(
                        m.bateria?.let { "Carga $it %" }, m.temperatura?.let { "bateria a ${formatarDecimal(it)} °C" }, "RAM livre ${formatarBytes(m.ramLivre)} de ${formatarBytes(m.ramTotal)}",
                    ).joinToString(", "))
                    val conselhos = conselhosParaJogar(m, sistema.jogos.economiaLigada(), sistema.jogos.espacoLivre())
                    if (conselhos.isEmpty()) Text("Nada nas medidas atrapalha agora.", Modifier.testTag("jogos-tudo-certo"), color = cores.sucesso, style = MaterialTheme.typography.bodyMedium)
                    conselhos.forEach { Text("• $it", color = cores.onSurface, style = MaterialTheme.typography.bodyMedium) }
                }
                Texto(if (controles.isEmpty()) "Nenhum controle conectado." else "Controle conectado: ${controles.joinToString()}")
                AcoesDeJogo(sistema) { explicando = true }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(if (todos) "Todos os aplicativos" else "Jogos no celular: ${lista.size}", color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
                BotaoPC(if (todos) "Só jogos" else "Falta algum?", "jogos-todos") { todos = !todos }
            }
            if (todos) Texto("Toque em Incluir nos jogos que o Android não identificou.")
            else if (lista.isEmpty()) {
                Texto("O Android não identificou nenhum jogo instalado. Se houver, toque em Falta algum?")
                BotaoPC("Abrir a Loja", "jogos-loja", principal = true) { sistema.abrir(Programa.LOJA) }
            }
        }
        items(lista, key = { it.chave }) { LinhaDeJogo(it, todos, sistema) }
    }
    if (explicando) Mensagem(
        "Qual modalidade usar",
        "Jogo de Android: use sempre que existir, como o Free Fire MAX. Roda direto no celular.\n\n" +
            "Jogo de Windows no celular: só os leves ou antigos, por Emulação, e depois de testar.\n\n" +
            "Jogo pesado de PC: jogue em um computador e transmita a imagem para o celular com o Moonlight.\n\n" +
            "Emulador de Android: serve para computadores. Dentro do emulador do X-OS, no celular, não é solução.",
    ) { explicando = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AcoesDeJogo(sistema: Sistema, aoExplicar: () -> Unit) {
    fun tela(acao: String) = sistema.tentarAbrir(Intent(acao), "A tela do Android não abriu")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BotaoPC("Economia de energia", "jogos-economia") { tela(Settings.ACTION_BATTERY_SAVER_SETTINGS) }
        BotaoPC("Tela", "jogos-tela") { tela(Settings.ACTION_DISPLAY_SETTINGS) }
        BotaoPC("Controles e Bluetooth", "jogos-controle") { sistema.abrir(Programa.PERIFERICOS) }
        BotaoPC("Jogos de Windows", "jogos-windows") { sistema.abrir(Programa.WINDOWS) }
        BotaoPC("Qual modalidade usar", "jogos-modalidades", aoTocar = aoExplicar)
    }
}

@Composable
private fun LinhaDeJogo(app: AppInstalado, incluindo: Boolean, sistema: Sistema) {
    val cores = MaterialTheme.colorScheme
    val c = sistema.configuracoes
    var aberto by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf(false) }
    val versao = sistema.jogos.versao
    val perfil = remember(versao, app.pacote) { sistema.jogos.perfil(app.pacote) }
    Column(Modifier.fillMaxWidth().testTag("jogo-${app.pacote}"), Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            atalhoDe(app, sistema).figura(Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(app.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Texto("${perfil.resultado.titulo}. Partidas medidas: ${perfil.partidas.size}")
            }
            if (incluindo && !app.jogo) {
                val extra = app.pacote in c.jogosExtras
                BotaoPC(if (extra) "Tirar" else "Incluir", "incluir-${app.pacote}") { c.jogosExtras = if (extra) c.jogosExtras - app.pacote else c.jogosExtras + app.pacote }
            } else {
                BotaoPC("Perfil", "perfil-${app.pacote}") { aberto = !aberto }
                BotaoPC("Jogar", "jogar-${app.pacote}", principal = true) { sistema.jogar(app) }
            }
        }
        if (aberto) Box(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(8.dp)).padding(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Linha("Ajustes que funcionaram", perfil.ajustes.ifBlank { "Anote os gráficos, a sensibilidade e o FPS escolhidos dentro do jogo" }) {
                    BotaoPC("Anotar", "anotar-${app.pacote}") { editando = true }
                }
                Linha("Minimizar o X-OS antes", "Descarrega as páginas do navegador para sobrar RAM") {
                    BotaoPC(if (perfil.liberarMemoria) "Ligado" else "Desligado", "liberar-${app.pacote}") { sistema.jogos.guardar(app.pacote, perfil.copy(liberarMemoria = !perfil.liberarMemoria)) }
                }
                Texto("Como rodou")
                Escolha(Compatibilidade.entries, perfil.resultado, { it.titulo }, "resultado") { sistema.jogos.guardar(app.pacote, perfil.copy(resultado = it)) }
                if (perfil.partidas.isEmpty()) Texto("Toque em Jogar e volte ao X-OS depois de pelo menos 1 minuto para ver as medidas da partida.")
                perfil.partidas.take(3).forEach { p ->
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.antes.em)), color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
                    comparar(p.antes, p.depois).forEach { Texto(it) }
                }
                if (perfil.partidas.isNotEmpty()) Texto("São medidas do aparelho antes e depois. O Android não informa o FPS de outros aplicativos.")
            }
        }
    }
    if (editando) PedirNome("Ajustes de ${app.nome}", perfil.ajustes.ifBlank { "Gráficos: , FPS: , sensibilidade: " }, { editando = false; sistema.jogos.guardar(app.pacote, perfil.copy(ajustes = it.trim())) }, { editando = false })
}
