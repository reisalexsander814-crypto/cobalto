package io.github.reisalexsander814_crypto.cobalto

import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.arquivos.Item
import xos.nucleo.formatarBytes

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
    var detalhes by remember { mutableStateOf<Item?>(null) }
    var busca by rememberSaveable { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf(false) }
    var acesso by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { acesso = Environment.isExternalStorageManager() }
    val raiz = if (File(caminho).startsWith(sistema.memoriaDoCelular)) sistema.memoriaDoCelular else ex.raiz
    val semAcesso = raiz != ex.raiz && !acesso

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

    LaunchedEffect(caminho, sistema.versaoDosArquivos, busca, acesso) {
        if (semAcesso) {
            itens = emptyList()
            return@LaunchedEffect
        }
        val termo = busca.orEmpty()
        try {
            if (termo.isBlank()) {
                itens = withContext(Dispatchers.IO) { ex.listar(pasta) }
                return@LaunchedEffect
            }
            // Espera a pessoa parar de digitar antes de percorrer as pastas.
            delay(300)
            buscando = true
            itens = withContext(Dispatchers.IO) { ex.pesquisar(pasta, termo) { isActive } }
        } catch (e: IOException) {
            // A pasta aberta pode ter sido apagada em outra janela ou pelo terminal.
            if (caminho == raiz.path) erro = e.message else caminho = raiz.path
        } finally {
            buscando = false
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
        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(raiz == ex.raiz, { caminho = ex.raiz.path; erro = null }, { Text("X-OS") }, Modifier.testTag("local-xos"))
            FilterChip(
                raiz != ex.raiz, { caminho = sistema.memoriaDoCelular.path; erro = null }, { Text("Celular") },
                Modifier.padding(start = 8.dp).testTag("local-celular"),
            )
            Espaco(raiz, sistema.versaoDosArquivos, Modifier.weight(1f).padding(horizontal = 10.dp))
            BotaoDeIcone(R.drawable.ic_pesquisar, if (busca == null) "Pesquisar" else "Fechar pesquisa", "pesquisar") {
                busca = if (busca == null) "" else null
            }
        }
        if (semAcesso) {
            SemAcesso { pedirAcessoAosArquivos(sistema, contexto.packageName) }
            return@Column
        }
        busca?.let { termo ->
            OutlinedTextField(
                termo, { busca = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("busca-de-arquivos"),
                label = { Text("Pesquisar nesta pasta e nas de dentro") }, singleLine = true,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (caminho != raiz.path) {
                BotaoDeIcone(R.drawable.ic_voltar, "Pasta acima", "pasta-acima") { caminho = pasta.parent ?: raiz.path }
            }
            Text(
                (if (raiz == ex.raiz) "~" else "Celular") + caminho.removePrefix(raiz.path),
                Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp),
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
        if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (itens.isEmpty() && !buscando) {
            Text(
                if (busca.isNullOrBlank()) "Pasta vazia. Crie um arquivo ou importe do celular." else "Nada encontrado.", Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(itens, key = { it.arquivo.path }) { item ->
                LinhaDeArquivo(
                    item,
                    local = if (busca.isNullOrBlank()) null else item.arquivo.parent?.removePrefix(caminho)?.trim('/')?.ifEmpty { null },
                    aoAbrir = {
                        erro = null
                        if (item.pasta) { caminho = item.arquivo.path; busca = null }
                        else erro = runCatching { sistema.abrirArquivo(item.arquivo) }.exceptionOrNull()?.let { it.message ?: "$it" }
                    },
                    aoAbrirComOutro = { sistema.abrirComOutro(item.arquivo) },
                    aoVerDetalhes = { detalhes = item },
                    aoRenomear = { renomeando = item },
                    aoCopiar = { transferencia = Transferencia(item.arquivo, recortar = false) },
                    aoRecortar = { transferencia = Transferencia(item.arquivo, recortar = true) },
                    aoExportar = { exportando = item.arquivo.path; exportar.launch(item.nome) },
                    aoExcluir = { excluindo = item },
                )
            }
        }
    }

    detalhes?.let { item -> Detalhes(item) { detalhes = null } }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinhaDeArquivo(
    item: Item,
    local: String?,
    aoAbrir: () -> Unit,
    aoAbrirComOutro: () -> Unit,
    aoVerDetalhes: () -> Unit,
    aoRenomear: () -> Unit,
    aoCopiar: () -> Unit,
    aoRecortar: () -> Unit,
    aoExportar: () -> Unit,
    aoExcluir: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onLongClick = { menu = true }, onLongClickLabel = "Ações", onClick = aoAbrir)
            .botaoDireito { menu = true }
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(iconeDe(item)), null,
            Modifier.size(20.dp), tint = if (item.pasta) cores.primary else cores.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(item.nome, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                (if (item.pasta) "Pasta" else formatarBytes(item.tamanho)) + (if (item.atalho) ", atalho" else "") + (local?.let { ", em $it" } ?: ""),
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
                if (!item.pasta) {
                    opcao("Abrir com outro aplicativo", aoAbrirComOutro)
                    opcao("Exportar para o celular", aoExportar)
                }
                opcao("Detalhes", aoVerDetalhes)
                opcao("Excluir", aoExcluir)
            }
        }
    }
}

private fun iconeDe(item: Item) = when {
    item.pasta -> R.drawable.ic_arquivos
    else -> when (Sistema.tipoDe(item.nome).substringBefore('/')) {
        "image" -> R.drawable.ic_visualizador
        "audio", "video" -> R.drawable.ic_midia
        else -> R.drawable.ic_editor
    }
}

@Composable
private fun Espaco(raiz: File, versao: Int, modifier: Modifier) {
    val texto by produceState("", raiz, versao) {
        value = withContext(Dispatchers.IO) { formatarBytes(raiz.usableSpace) + " livres" }
    }
    Text(texto, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SemAcesso(aoPedir: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Para mostrar seus arquivos, o X-OS precisa do acesso a todos os arquivos do celular.",
            color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Com ele, este programa e o Terminal podem ler, mudar e apagar qualquer arquivo seu. Sem ele, " +
                "use Importar e Exportar, um arquivo por vez. Dá para retirar o acesso em Configurações.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        Button(aoPedir) { Text("Abrir a permissão no Android") }
    }
}

@Composable
private fun Detalhes(item: Item, aoFechar: () -> Unit) {
    val f = item.arquivo
    val linhas = remember(item) {
        val data = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.modificadoEm))
        val pode = listOfNotNull("ler".takeIf { f.canRead() }, "alterar".takeIf { f.canWrite() }, "executar".takeIf { f.canExecute() })
        listOfNotNull(
            "Tipo: " + if (item.pasta) "pasta" else Sistema.tipoDe(item.nome),
            if (item.pasta) null else "Tamanho: ${formatarBytes(item.tamanho)}",
            "Modificado: $data",
            "O X-OS pode: ${pode.joinToString().ifEmpty { "nada" }}",
            "Local: ${f.parent}",
        ).joinToString("\n")
    }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(item.nome) },
        text = { Text(linhas) },
        confirmButton = { TextButton(aoFechar) { Text("Fechar") } },
    )
}
