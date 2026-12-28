package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.webkit.URLUtil
import xos.nucleo.formatarBytes

@Composable
fun TelaDeDownloads(sistema: Sistema) {
    val d = sistema.downloads
    val cores = MaterialTheme.colorScheme
    var link by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                link, { link = it }, Modifier.weight(1f).testTag("link-do-download"),
                label = { Text("Link do arquivo") }, singleLine = true,
            )
            TextButton({
                val limpo = link.trim()
                erro = if (URLUtil.isNetworkUrl(limpo)) null else "Digite um link que comece com https://"
                if (erro == null) {
                    d.iniciar(PedidoDeDownload(limpo, URLUtil.guessFileName(limpo, null, null)))
                    link = ""
                }
            }, Modifier.testTag("baixar"), enabled = link.isNotBlank()) { Text("Baixar") }
        }
        erro?.let { Aviso(it) }
        if (d.lista.isEmpty()) {
            Text(
                "Nenhum download nesta sessão. Os arquivos ficam na pasta Downloads do X-OS.",
                Modifier.padding(16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            TextButton(d::limparTerminados, Modifier.align(Alignment.End)) { Text("Tirar terminados da lista") }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(d.lista, key = { it.id }) { item ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        item.arquivo?.name ?: item.pedido.nome, color = cores.onSurface,
                        maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.titleSmall,
                    )
                    val situacao = when (item.estado) {
                        EstadoDoDownload.BAIXANDO -> formatarBytes(item.recebido) + if (item.total > 0) " de ${formatarBytes(item.total)}" else ""
                        EstadoDoDownload.CONCLUIDO -> "Concluído, ${formatarBytes(item.recebido)}"
                        EstadoDoDownload.CANCELADO -> "Cancelado"
                        EstadoDoDownload.FALHOU -> "Falhou. ${item.erro}"
                    }
                    Text(situacao, color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (item.estado == EstadoDoDownload.BAIXANDO) {
                        if (item.total > 0) LinearProgressIndicator({ item.recebido.toFloat() / item.total }, Modifier.fillMaxWidth())
                        else LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Row {
                        when (item.estado) {
                            EstadoDoDownload.BAIXANDO -> TextButton({ d.cancelar(item) }) { Text("Cancelar") }
                            EstadoDoDownload.CONCLUIDO -> item.arquivo?.let { f ->
                                TextButton({ erro = runCatching { sistema.abrirArquivo(f) }.exceptionOrNull()?.message }) { Text("Abrir") }
                                TextButton({ sistema.abrirComOutro(f) }) { Text("Abrir com outro aplicativo") }
                            }
                            else -> TextButton({ d.tentarDeNovo(item) }) { Text("Tentar de novo") }
                        }
                    }
                }
            }
        }
    }
}
