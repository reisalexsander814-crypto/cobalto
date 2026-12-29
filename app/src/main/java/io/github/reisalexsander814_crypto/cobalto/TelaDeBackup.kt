package io.github.reisalexsander814_crypto.cobalto

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import xos.nucleo.formatarBytes
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun quando(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustesDeBackup(sistema: Sistema) {
    val b = sistema.backup
    val ocupado = b.estado is EstadoDoBackup.Trabalhando
    val criar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) b.copiarPara(uri, sistema.textosNaoSalvos())
    }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) b.conferir(uri) }
    fun <T> pedir(l: ActivityResultLauncher<T>, com: T) = try {
        l.launch(com)
    } catch (e: ActivityNotFoundException) {
        sistema.avisar("Backup", "Este aparelho não tem o seletor de arquivos do Android")
    }

    Text(
        "Desinstalar o X-OS apaga a pasta dele. Guarde um backup fora daqui: na memória do celular, em um cartão ou na nuvem.",
        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium,
    )
    Par("Último backup", if (b.ultimo == 0L) "Nenhum" else quando(b.ultimo))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BotaoPC("Fazer backup", "fazer-backup", principal = true, ativo = !ocupado) {
            pedir(criar, "X-OS backup ${SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.ROOT).format(Date())}.zip")
        }
        BotaoPC("Restaurar um backup", "restaurar-backup", ativo = !ocupado) { pedir(escolher, arrayOf("application/zip", "application/octet-stream")) }
    }
    when (val e = b.estado) {
        EstadoDoBackup.Parado -> Unit
        is EstadoDoBackup.Trabalhando -> { Texto(e.texto); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        is EstadoDoBackup.Feito -> Text(e.texto, Modifier.testTag("backup-feito"), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
        is EstadoDoBackup.Falhou -> Aviso(e.texto)
        is EstadoDoBackup.Conferido -> Confirmacao(
            "Restaurar este backup?",
            "Feito em ${quando(e.resumo.criadaEm)}, com ${e.resumo.arquivos} arquivos (${formatarBytes(e.resumo.bytes)}). " +
                "Nenhum arquivo seu será apagado ou substituído. As configurações e os atalhos atuais serão trocados pelos do backup.",
            "Restaurar", aoConfirmar = { b.dispensar(); b.restaurarDe(e.origem) }, aoCancelar = b::dispensar,
        )
    }
    Texto(
        "Entram: arquivos da pasta do X-OS, configurações, atalhos, papel de parede, favoritos, histórico do navegador e textos ainda não salvos. " +
            "Não entram: a Lixeira, os arquivos da memória do celular, que não são apagados com o X-OS, os logins dos sites e os dados do Termux e do Winlator.",
    )
}
