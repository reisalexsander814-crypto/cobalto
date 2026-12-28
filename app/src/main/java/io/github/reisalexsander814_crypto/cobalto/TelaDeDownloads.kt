package io.github.reisalexsander814_crypto.cobalto

import android.webkit.URLUtil
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import xos.nucleo.formatarBytes

@Composable
fun TelaDeDownloads(sistema: Sistema) {
    val d = sistema.downloads
    val cores = MaterialTheme.colorScheme
    var link by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CampoPC(link, { link = it }, "Link do arquivo", "link-do-download", Modifier.weight(1f))
            BotaoPC("Baixar", "baixar", principal = true, ativo = link.isNotBlank()) {
                val limpo = link.trim()
                erro = if (URLUtil.isNetworkUrl(limpo)) null else "Digite um link que comece com https://"
                if (erro == null) {
                    d.iniciar(PedidoDeDownload(limpo, URLUtil.guessFileName(limpo, null, null)))
                    link = ""
                }
            }
        }
        erro?.let { Aviso(it) }
        if (d.lista.isEmpty()) {
            Text(
                "Nenhum download nesta sessão. Os arquivos ficam na pasta Downloads do X-OS.",
                Modifier.padding(16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Box(Modifier.align(Alignment.End).padding(end = 8.dp)) { BotaoPC("Tirar terminados da lista", "limpar-downloads", aoTocar = d::limparTerminados) }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (item.estado) {
                            EstadoDoDownload.BAIXANDO -> BotaoPC("Cancelar") { d.cancelar(item) }
                            EstadoDoDownload.CONCLUIDO -> item.arquivo?.let { f ->
                                BotaoPC("Abrir") { erro = runCatching { sistema.abrirArquivo(f) }.exceptionOrNull()?.message }
                                BotaoPC("Abrir com outro") { sistema.abrirComOutro(f) }
                            }
                            else -> BotaoPC("Tentar de novo") { d.tentarDeNovo(item) }
                        }
                    }
                }
            }
        }
    }
}
