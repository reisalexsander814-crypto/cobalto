package io.github.reisalexsander814_crypto.cobalto

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import xos.nucleo.Comando
import xos.nucleo.ResultadoDoComando
import xos.nucleo.Situacao
import xos.nucleo.formatarBytes

private enum class Ferramenta(val titulo: String, val pacote: String, val uso: String) {
    PYTHON("Python", "python", "Programas e automações"), GIT("Git", "git", "Versões de projetos"),
    NODE("Node.js", "nodejs", "JavaScript e servidores locais"), NANO("Nano", "nano", "Editor de texto no terminal"),
}

private val CONSULTA = Comando("${Termux.PROGRAMAS}/dpkg-query", listOf("-W", "-f=\${Package}\\t\${Version}\\t\${Installed-Size}\\t\${db:Status-Status}\\n") + Ferramenta.entries.map { it.pacote })

@Composable
fun TelaDoLinux(sistema: Sistema) {
    val t = sistema.termux
    val contexto = LocalContext.current
    var volta by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { volta++ }
    val situacao = remember(volta) { t.situacao() }
    var consulta by remember { mutableStateOf<ResultadoDoComando?>(null) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { volta++ }
    LaunchedEffect(volta, situacao) {
        consulta = if (situacao == Situacao.PRONTO) t.executar(CONSULTA) else null
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("linux"), Arrangement.spacedBy(10.dp)) {
        Texto("Experimental. As ferramentas rodam no Termux, que é outro aplicativo. O Terminal do X-OS continua só com os comandos do Android.")
        when (situacao) {
            Situacao.NAO_INSTALADO -> Text(
                "O Termux não está instalado. Baixe pela F-Droid ou pelo GitHub oficial (termux/termux-app). A versão da Play Store é diferente e pode não aceitar comandos.",
                Modifier.testTag("linux-sem-termux"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium,
            )
            Situacao.FALTA_PERMISSAO -> Linha("Permissão", "Executar comandos no Termux") {
                BotaoPC("Permitir", "linux-permitir", principal = true) { pedir.launch(Termux.PERMISSAO) }
            }
            Situacao.PRONTO -> {
                val c = consulta
                when {
                    c == null -> Texto("Consultando o Termux…")
                    c.falha != null -> Liberar(c.falha!!, sistema, { volta++ }) {
                        contexto.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Termux", Termux.LIBERAR))
                    }
                    else -> Ferramentas(c.saida, sistema)
                }
            }
        }
    }
}

@Composable
private fun Liberar(motivo: String, sistema: Sistema, aoTentar: () -> Unit, aoCopiar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Aviso("O Termux não aceitou o comando")
    Texto("Na primeira vez, é preciso abrir o Termux e colar esta linha nele:")
    Text(
        Termux.LIBERAR, Modifier.fillMaxWidth().background(cores.surfaceVariant, RoundedCornerShape(6.dp)).padding(10.dp),
        color = cores.onSurface, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
    )
    Linha("Depois, volte aqui", "") {
        BotaoPC("Copiar", "linux-copiar", aoTocar = aoCopiar)
        BotaoPC("Abrir o Termux", "linux-abrir") { sistema.termux.abrirAplicativo() }
        BotaoPC("Tentar de novo", "linux-tentar", principal = true, aoTocar = aoTentar)
    }
    Texto("Resposta recebida: ${motivo.take(400)}")
}

@Composable
private fun Ferramentas(saida: String, sistema: Sistema) {
    val instaladas = saida.lines().map { it.split('\t') }.filter { it.size >= 4 && it[3] == "installed" }.associateBy { it[0] }
    Text("Termux conectado", Modifier.testTag("linux-pronto"), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleSmall)
    Ferramenta.entries.forEach { f ->
        val i = instaladas[f.pacote]
        // O tamanho é só o do pacote: as dependências são compartilhadas entre as ferramentas.
        val detalhe = if (i == null) "${f.uso}. Não instalado" else "${f.uso}. Versão ${i[1]}, ${formatarBytes((i[2].toLongOrNull() ?: 0) * 1024)}"
        Linha(f.titulo, detalhe) {
            BotaoPC(if (i == null) "Instalar" else "Remover", "linux-${f.pacote}") {
                // Sem "-y": o Termux mostra o espaço e espera a pessoa confirmar.
                val ok = sistema.termux.abrirSessao(Comando("${Termux.PROGRAMAS}/pkg", listOf(if (i == null) "install" else "uninstall", f.pacote)))
                if (!ok) sistema.avisar("Termux", "O Termux não abriu")
            }
        }
    }
    Texto("Instalar abre o Termux, que mostra o espaço necessário e pede a sua confirmação antes de baixar.")
}
