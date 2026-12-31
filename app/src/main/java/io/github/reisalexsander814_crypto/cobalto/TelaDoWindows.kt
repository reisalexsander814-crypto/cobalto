package io.github.reisalexsander814_crypto.cobalto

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
import androidx.compose.runtime.produceState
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
import xos.nucleo.Situacao
import java.text.DateFormat
import java.util.Date

@Composable
fun TelaDoWindows(sistema: Sistema) {
    val w = sistema.windows
    val contexto = LocalContext.current
    // Relê ao voltar: a pessoa pode ter instalado o motor ou exportado um atalho.
    var volta by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++ }
    val situacao by produceState<Situacao?>(null, volta) {
        value = withContext(Dispatchers.IO) { w.procurar(); w.situacao() }
        if (w.motores.any { it.pacote == "io.xos.pc" }) sistema.motor.limpar()
    }

    LazyColumn(Modifier.fillMaxSize().testTag("windows"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            val instalado = w.motores.isNotEmpty()
            val abertos = w.programas.count { it.vezes > 0 }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto("Rode programas do Windows neste celular. Quem executa é o motor X_os.1, um segundo aplicativo que abre em tela cheia. É experimental: comece por programas pequenos e jogos antigos.")
                Passo(1, "Instalar o motor", instalado) { if (instalado) Texto("${w.motores.first().nome} instalado.") else Motor(sistema) }
                Passo(2, "Criar o Windows virtual", w.programas.any { it.atalho.ambiente != null }) {
                    Texto("No motor, abra Ambientes Windows e toque em +. Na primeira vez, ele baixa o Wine ou Proton: toque em Get na primeira opção da lista e depois em OK.")
                    if (instalado) BotaoPC("Abrir o motor", "windows-abrir-motor") { w.motor?.let(w::abrirMotor) }
                }
                Passo(3, "Trazer um programa para o X-OS", w.programas.isNotEmpty()) {
                    if (situacao == Situacao.FALTA_PERMISSAO) Linha("Arquivos do celular", "Necessário para ler os atalhos que o motor exporta") {
                        BotaoPC("Permitir", "windows-permitir") { pedirAcessoAosArquivos(sistema, contexto.packageName) }
                    }
                    Texto("No motor, adicione o programa em Jogos e atalhos, toque nos três pontos dele e escolha exportar. Ele aparece aqui embaixo.")
                }
                Passo(4, "Abrir e anotar o resultado", abertos > 0) { Texto("Toque em Abrir. Depois, marque nos três pontos se funcionou: o X-OS não consegue saber sozinho.") }
                if (w.motores.size > 1) w.motores.forEach { m ->
                    Linha(m.nome + if (m == w.motor) " (em uso)" else "", if (m.execucao != null) "Abre programas direto pelo X-OS" else "Não aceita ser comandado: só dá para abrir o aplicativo") {
                        if (m != w.motor) BotaoPC("Usar este", "usar-${m.pacote}") { w.preferir(m) }
                        BotaoPC("Abrir", "motor-${m.pacote}") { w.abrirMotor(m) }
                    }
                }
                TituloDeSecao("Seus programas")
                if (w.programas.isEmpty()) Texto("Nenhum programa ainda.")
            }
        }
        items(w.programas, key = { it.chave }) { p -> LinhaDePrograma(p, sistema) }
    }
}

@Composable
private fun Passo(numero: Int, titulo: String, feito: Boolean, conteudo: @Composable () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(12.dp)).padding(12.dp), Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(26.dp).background(if (feito) cores.sucesso else cores.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
            Text(if (feito) "✓" else "$numero", color = if (feito) cores.background else cores.onSurface, style = MaterialTheme.typography.labelMedium)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(7.dp)) {
            Text(titulo, color = cores.onSurface, style = MaterialTheme.typography.titleSmall)
            conteudo()
        }
    }
}

/** Baixar é sempre uma escolha: o arquivo é grande e pode gastar os dados do celular. */
@Composable
private fun Motor(sistema: Sistema) {
    val m = sistema.motor
    val contexto = LocalContext.current
    var confirmando by remember { mutableStateOf(false) }
    when (val e = m.estado) {
        EstadoDoMotor.Parado, is EstadoDoMotor.Falhou -> {
            Text("O motor ainda não está neste celular. São ${m.tamanho} para baixar.", Modifier.testTag("windows-sem-motor"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
            if (e is EstadoDoMotor.Falhou) Texto(e.motivo)
            BotaoPC("Baixar e instalar", "baixar-motor", principal = true) { confirmando = true }
        }
        is EstadoDoMotor.Baixando -> {
            Texto("Baixando o motor: ${(e.fracao * 100).toInt()} % de ${m.tamanho}")
            LinearProgressIndicator({ e.fracao }, Modifier.fillMaxWidth())
            BotaoPC("Parar", "parar-motor") { m.cancelar() }
        }
        EstadoDoMotor.Conferindo -> { Texto("Conferindo o arquivo…"); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        EstadoDoMotor.Pronto -> {
            Texto("Baixado e conferido. Se o Android pedir, permita que o X-OS instale aplicativos e toque em Instalar de novo.")
            BotaoPC("Instalar", "instalar-motor", principal = true) { m.instalar() }
        }
    }
    if (confirmando) {
        val limitada = remember { contexto.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }
        Confirmacao(
            "Baixar o motor?",
            (if (limitada) "Você parece estar nos dados móveis. O ideal é esperar uma rede Wi-Fi. " else "") +
                "São ${m.tamanho}, e o celular precisa de cerca de 3 GB livres. Depois, o Android pede a sua confirmação para instalar.",
            "Baixar", aoConfirmar = { confirmando = false; m.baixar() }, aoCancelar = { confirmando = false },
        )
    }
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
            Texto("${p.compatibilidade.titulo}. Ambiente ${p.atalho.ambiente ?: "não informado"}, $historico")
        }
        BotaoPC("Abrir", "abrir-programa-${p.atalho.nome}", principal = true) { sistema.windows.abrir(p) }
        Box {
            BotaoDeIcone(R.drawable.ic_mais, "Mais opções de ${p.atalho.nome}", "mais-${p.atalho.nome}") { menu = true }
            MenuPC(menu, { menu = false }, listOf(
                ItemDeMenu("Atalho na área de trabalho", marcado = p.chave in c.atalhos) { c.atalhos = if (p.chave in c.atalhos) c.atalhos - p.chave else c.atalhos + p.chave },
                null,
            ) + Compatibilidade.entries.map { k -> ItemDeMenu(k.titulo, marcado = k == p.compatibilidade) { sistema.windows.classificar(p, k) } })
        }
    }
}
