package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.Item
import xos.nucleo.formatarBytes
import java.io.File
import java.io.IOException

private enum class Pedido { NOVA_PASTA, NOVO_ARQUIVO }

/** Item copiado ou recortado, comum a todas as janelas de arquivos. */
private data class Transferencia(val arquivo: File, val recortar: Boolean)

private var transferencia by mutableStateOf<Transferencia?>(null)

@Composable
fun TelaDeArquivos(sistema: Sistema) {
    val ex = sistema.explorador
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var caminho by rememberSaveable { mutableStateOf(ex.raiz.path) }
    val pasta = File(caminho)
    var itens by remember { mutableStateOf<List<Item>>(emptyList()) }
    var erro by remember { mutableStateOf<String?>(null) }
    var pedido by remember { mutableStateOf<Pedido?>(null) }
    var renomeando by remember { mutableStateOf<Item?>(null) }
    var excluindo by remember { mutableStateOf<Item?>(null) }
    var exportando by rememberSaveable { mutableStateOf<String?>(null) }

    /** Executa em segundo plano, mostra o erro se houver e atualiza as janelas de arquivos. */
    fun fazer(acao: () -> Unit) {
        escopo.launch {
            erro = try {
                withContext(Dispatchers.IO) { acao() }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "$e"
            }
            sistema.avisarMudancaNosArquivos()
        }
    }

    LaunchedEffect(caminho, sistema.versaoDosArquivos) {
        try {
            itens = withContext(Dispatchers.IO) { ex.listar(pasta) }
        } catch (e: IOException) {
            // A pasta aberta pode ter sido apagada em outra janela ou pelo terminal.
            if (caminho == ex.raiz.path) erro = e.message else caminho = ex.raiz.path
        }
    }

    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fazer {
            val destino = ex.criarArquivo(pasta, ex.nomeLivre(pasta, nomeDe(contexto, uri)))
            try {
                val entrada = contexto.contentResolver.openInputStream(uri) ?: throw IOException("Não foi possível ler o arquivo")
                entrada.use { e -> destino.outputStream().use(e::copyTo) }
            } catch (e: IOException) {
                destino.delete()
                throw e
            }
        }
    }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val origem = exportando?.let(::File)
        exportando = null
        if (uri != null && origem != null) fazer {
            val saida = contexto.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Não foi possível gravar o arquivo")
            saida.use { s -> origem.inputStream().use { it.copyTo(s) } }
        }
    }

    Column(Modifier.fillMaxSize().testTag("arquivos")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (caminho != ex.raiz.path) {
                BotaoDeIcone(R.drawable.ic_voltar, "Pasta acima", "pasta-acima") { caminho = pasta.parent ?: ex.raiz.path }
            }
            Text(
                "~" + caminho.removePrefix(ex.raiz.path),
                Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.StartEllipsis, style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            TextButton({ pedido = Pedido.NOVA_PASTA }, Modifier.testTag("nova-pasta")) { Text("Nova pasta") }
            TextButton({ pedido = Pedido.NOVO_ARQUIVO }) { Text("Novo arquivo") }
            TextButton({ importar.launch(arrayOf("*/*")) }) { Text("Importar") }
            TextButton({ sistema.abrirTerminal(pasta) }) { Text("Terminal aqui") }
            TextButton({ sistema.avisarMudancaNosArquivos() }) { Text("Atualizar") }
            transferencia?.let { t ->
                TextButton({
                    if (t.recortar) transferencia = null
                    fazer { if (t.recortar) ex.mover(t.arquivo, pasta) else ex.copiar(t.arquivo, pasta) }
                }) { Text("Colar ${t.arquivo.name}") }
            }
        }
        erro?.let { Aviso(it) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        if (itens.isEmpty()) {
            Text(
                "Pasta vazia. Crie um arquivo ou importe do celular.", Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(itens, key = { it.nome }) { item ->
                LinhaDeArquivo(
                    item,
                    aoAbrir = {
                        erro = null
                        if (item.pasta) caminho = item.arquivo.path
                        else erro = runCatching { sistema.abrirArquivoNoEditor(item.arquivo) }.exceptionOrNull()?.let { it.message ?: "$it" }
                    },
                    aoRenomear = { renomeando = item },
                    aoCopiar = { transferencia = Transferencia(item.arquivo, recortar = false) },
                    aoRecortar = { transferencia = Transferencia(item.arquivo, recortar = true) },
                    aoExportar = { exportando = item.arquivo.path; exportar.launch(item.nome) },
                    aoExcluir = { excluindo = item },
                )
            }
        }
    }

    pedido?.let { p ->
        val ehPasta = p == Pedido.NOVA_PASTA
        PedirNome(
            if (ehPasta) "Nova pasta" else "Novo arquivo", "",
            aoConfirmar = { nome ->
                pedido = null
                fazer { if (ehPasta) ex.criarPasta(pasta, nome) else ex.criarArquivo(pasta, nome) }
            },
            aoCancelar = { pedido = null },
        )
    }
    renomeando?.let { item ->
        PedirNome(
            "Renomear", item.nome,
            aoConfirmar = { nome -> renomeando = null; fazer { ex.renomear(item.arquivo, nome) } },
            aoCancelar = { renomeando = null },
        )
    }
    excluindo?.let { item ->
        Confirmacao(
            "Excluir ${item.nome}?",
            if (item.pasta) "A pasta e tudo que está nela serão apagados. Não dá para desfazer." else "Não dá para desfazer.",
            "Excluir",
            aoConfirmar = { excluindo = null; fazer { ex.excluir(item.arquivo) } },
            aoCancelar = { excluindo = null },
        )
    }
}

@Composable
private fun LinhaDeArquivo(
    item: Item,
    aoAbrir: () -> Unit,
    aoRenomear: () -> Unit,
    aoCopiar: () -> Unit,
    aoRecortar: () -> Unit,
    aoExportar: () -> Unit,
    aoExcluir: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = aoAbrir).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (item.pasta) R.drawable.ic_arquivos else R.drawable.ic_editor), null,
            Modifier.size(20.dp), tint = if (item.pasta) cores.primary else cores.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(item.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                (if (item.pasta) "Pasta" else formatarBytes(item.tamanho)) + (if (item.atalho) ", atalho" else ""),
                color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
        Box {
            BotaoDeIcone(R.drawable.ic_mais, "Ações para ${item.nome}", "acoes-${item.nome}") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                @Composable
                fun opcao(texto: String, acao: () -> Unit) =
                    DropdownMenuItem({ Text(texto) }, { menu = false; acao() })
                opcao("Renomear", aoRenomear)
                opcao("Copiar", aoCopiar)
                opcao("Recortar", aoRecortar)
                if (!item.pasta) opcao("Exportar para o celular", aoExportar)
                opcao("Excluir", aoExcluir)
            }
        }
    }
}

/** O nome vem de outro aplicativo: barras são trocadas para não virar caminho. */
private fun nomeDe(contexto: Context, uri: Uri): String {
    val nome = contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
    return nome?.replace('/', '_')?.trim()?.takeIf { it.isNotEmpty() && it != "." && it != ".." } ?: "importado"
}
