package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import xos.monitor.MonitorDeHardware
import xos.nucleo.Leitura
import xos.nucleo.Medida
import xos.nucleo.comparar
import java.text.DateFormat
import java.util.Date

enum class TesteDoAparelho(val titulo: String, val como: String) {
    ABERTURA("Abrir e sair", "Toque em Sair e abra de novo, 5 vezes. Deve sair em até 2 segundos."),
    JANELAS("Janelas", "Abra cinco programas, arraste, redimensione e encaixe na borda."),
    AREAS("Áreas de trabalho", "Mude de área pelo botão numerado da barra e volte. As janelas continuam lá."),
    ROTACAO("Girar a tela", "Gire o celular com janelas abertas. Nenhuma pode sumir."),
    TECLADO("Teclado na tela", "Digite no Editor e no Terminal, em pé e deitado."),
    ARQUIVOS("Arquivos", "Crie uma pasta, mova um arquivo, apague e restaure pela Lixeira."),
    NAVEGADOR("Navegador", "Abra três abas e entre em um site com a sua conta."),
    MIDIA("Música e vídeo", "Toque uma música e um vídeo do celular."),
    TROCA("Trocar de aplicativo", "Vá ao WhatsApp, volte e confira se as janelas continuam."),
    LIGACAO("Ligação", "Receba uma ligação com o X-OS aberto e volte."),
    QUEDA("Encerramento forçado", "Force a parada nas configurações do Android e abra de novo. As janelas devem voltar."),
    BACKUP("Backup", "Faça um backup, crie um arquivo novo e restaure. Os dois devem existir."),
    ANALISE("Análise do aparelho", "Abra Análise do aparelho e confira se o modelo, a RAM e a GPU estão certos."),
    TECLADO_FISICO("Teclado Bluetooth ou USB", "Conecte, abra Periféricos, toque em Testar e aperte várias teclas."),
    MOUSE("Mouse Bluetooth ou USB", "Conecte, abra Periféricos, toque em Testar, mova, clique e role."),
    CONTROLE("Controle de videogame", "Conecte, abra Periféricos, toque em Testar e use botões, analógicos e gatilhos."),
    USB("Adaptador USB OTG", "Ligue algo pelo adaptador e veja se aparece em Periféricos."),
    WINDOWS("Programa do Windows", "Abra Emulação, siga os quatro passos e tente abrir o instalador do 7-Zip."),
}

enum class ResultadoDoTeste(val titulo: String) { PENDENTE("Pendente"), PASSOU("Passou"), FALHOU("Falhou") }

/** Roteiro de testes no celular real. Nada é marcado sozinho: quem confere é a pessoa. */
class Testes(private val contexto: Context) {
    private val dados = contexto.getSharedPreferences("testes", Context.MODE_PRIVATE)
    private val monitor = MonitorDeHardware(contexto)
    var versao by mutableStateOf(0)
        private set
    var inicioDoUso by mutableStateOf(dados.getString("inicio", null)?.let(Medida::ler))
        private set
    var ultimoUso by mutableStateOf(dados.getString("uso", null))
        private set

    fun resultado(t: TesteDoAparelho) = ResultadoDoTeste.entries.find { it.name == dados.getString(t.name, null) } ?: ResultadoDoTeste.PENDENTE
    fun nota(t: TesteDoAparelho): String = dados.getString("nota-${t.name}", null).orEmpty()
    fun marcar(t: TesteDoAparelho, r: ResultadoDoTeste) { dados.edit().putString(t.name, r.name).apply(); versao++ }
    fun anotar(t: TesteDoAparelho, nota: String) { dados.edit().putString("nota-${t.name}", nota).apply(); versao++ }

    fun reler() {
        inicioDoUso = dados.getString("inicio", null)?.let(Medida::ler)
        ultimoUso = dados.getString("uso", null)
        versao++
    }

    /** Medida longa: começa agora e termina quando a pessoa mandar, mesmo que o X-OS seja fechado no meio. */
    fun comecarUso() {
        inicioDoUso = monitor.medir().also { dados.edit().putString("inicio", it.gravar()).apply() }
    }

    fun terminarUso() {
        val antes = inicioDoUso ?: return
        ultimoUso = comparar(antes, monitor.medir()).joinToString("\n")
        inicioDoUso = null
        dados.edit().remove("inicio").putString("uso", ultimoUso).apply()
    }

    /** Texto para compartilhar. Não inclui nomes de arquivos, sites, contas nem aplicativos. */
    fun relatorio(modo: String, abertura: Long?, saidas: List<String>, extras: List<String> = emptyList()): String = buildString {
        val info = contexto.packageManager.getPackageInfo(contexto.packageName, 0)
        appendLine("Relatório do X-OS")
        appendLine("Data: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date())}")
        appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.DISPLAY}")
        appendLine("X-OS: ${info.versionName}, assinatura ${contexto.getString(R.string.assinatura).lowercase()}")
        appendLine("Modo de uso: $modo")
        appendLine("Tempo de abertura: ${abertura?.let { "$it ms" } ?: "não medido nesta abertura"}")
        appendLine("Últimas saídas: ${saidas.joinToString().ifEmpty { "nenhuma registrada" }}")
        appendLine("\nTESTES")
        TesteDoAparelho.entries.forEach { t ->
            appendLine("- ${t.titulo}: ${resultado(t).titulo}" + nota(t).let { if (it.isBlank()) "" else ". $it" })
        }
        appendLine("\nUSO PROLONGADO")
        appendLine(ultimoUso ?: "Não medido")
        extras.forEach(::appendLine)
        appendLine("\nLEITURAS")
        monitor.lerTudo().forEach { g ->
            appendLine(g.titulo)
            g.leituras.forEach { l -> appendLine("  ${l.nome}: ${if (l is Leitura.Disponivel) l.valor else "indisponível"}") }
        }
    }
}
