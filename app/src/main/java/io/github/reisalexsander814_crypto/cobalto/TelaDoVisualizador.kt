package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as CorAndroid
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xos.janelas.Janela
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

@Composable
fun TelaDoVisualizador(janela: Janela, sistema: Sistema) {
    val origem = janela.argumento
    if (origem == null) {
        EscolherArquivo("Abra uma imagem ou um PDF do celular, ou toque em um arquivo no programa Arquivos.", arrayOf("image/*", "application/pdf")) { uri, nome ->
            sistema.abrirNoVisualizador(uri.toString(), nome, janela.id)
        }
        return
    }
    val contexto = LocalContext.current.applicationContext
    // Resultado de abrir: a imagem pronta, o PDF pronto para desenhar páginas, ou o erro.
    val aberto by produceState<Result<Any>?>(null, origem) {
        value = withContext(Dispatchers.IO) { runCatching { abrirDocumento(contexto, origem) } }
    }
    val conteudo = aberto
    DisposableEffect(conteudo) { onDispose { (conteudo?.getOrNull() as? DocumentoPdf)?.fechar() } }
    when (val c = conteudo?.getOrNull()) {
        is ImageBitmap -> Imagem(c)
        is DocumentoPdf -> Pdf(c)
        else -> {
            val erro = conteudo?.exceptionOrNull()
            if (erro == null) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            else Aviso(if (erro is SecurityException) "Este PDF tem senha, ou o acesso ao arquivo acabou" else "O arquivo não abriu. Ele pode estar danificado ou em um formato que o Android não lê")
        }
    }
}

private fun abrirDocumento(contexto: Context, origem: String): Any {
    val uri = Sistema.enderecoDe(origem)
    val tipo = contexto.contentResolver.getType(uri) ?: Sistema.tipoDe(origem)
    if (tipo != "application/pdf") {
        val fonte = if (uri.scheme == "file") ImageDecoder.createSource(File(origem)) else ImageDecoder.createSource(contexto.contentResolver, uri)
        return abrirImagem(fonte, 1440)
    }
    val descritor = if (uri.scheme == "file") ParcelFileDescriptor.open(File(origem), ParcelFileDescriptor.MODE_READ_ONLY)
    else contexto.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("sem acesso")
    return try {
        DocumentoPdf(PdfRenderer(descritor))
    } catch (e: Exception) {
        descritor.close()
        throw e
    }
}

/** O leitor de PDF do Android só aceita uma página aberta por vez, daí a fila única. */
class DocumentoPdf(private val leitor: PdfRenderer) {
    val paginas = leitor.pageCount
    private var fechado = false

    /** Nulo se o documento já foi fechado ou se faltar memória para a página. */
    @Synchronized
    fun desenhar(numero: Int, largura: Int): ImageBitmap? {
        if (fechado) return null
        return try {
            leitor.openPage(numero).use { p ->
                val altura = (largura.toLong() * p.height / p.width.coerceAtLeast(1)).toInt().coerceIn(1, 4096)
                val b = Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888)
                b.eraseColor(CorAndroid.WHITE)
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                b.asImageBitmap()
            }
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /** Pode ter de esperar uma página terminar, por isso não roda na linha principal. */
    fun fechar() = FILA.execute {
        synchronized(this) {
            if (!fechado) {
                fechado = true
                leitor.close()
            }
        }
    }

    private companion object { val FILA = Executors.newSingleThreadExecutor() }
}

@Composable
private fun Pdf(documento: DocumentoPdf) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant).testTag("pdf")) {
        val largura = constraints.maxWidth.coerceIn(1, 1600)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(documento.paginas) { n ->
                val pagina by produceState<ImageBitmap?>(null, documento, n, largura) {
                    value = withContext(Dispatchers.IO) { documento.desenhar(n, largura) }
                }
                val p = pagina
                if (p == null) Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White))
                else Image(p, "Página ${n + 1} de ${documento.paginas}", Modifier.fillMaxWidth().aspectRatio(p.width.toFloat() / p.height))
            }
        }
    }
}

@Composable
private fun Imagem(imagem: ImageBitmap) {
    var zoom by remember(imagem) { mutableFloatStateOf(1f) }
    var desvio by remember(imagem) { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().clipToBounds()
            .pointerInput(imagem) {
                detectTransformGestures { _, arrasto, escala, _ ->
                    zoom = (zoom * escala).coerceIn(1f, 8f)
                    val limite = Offset(size.width * (zoom - 1) / 2, size.height * (zoom - 1) / 2)
                    val d = desvio + arrasto
                    desvio = Offset(d.x.coerceIn(-limite.x, limite.x), d.y.coerceIn(-limite.y, limite.y))
                }
            }
            .pointerInput(imagem) {
                detectTapGestures(onDoubleTap = { zoom = if (zoom > 1f) 1f else 2.5f; desvio = Offset.Zero })
            },
    ) {
        Image(
            imagem, "Imagem aberta",
            Modifier.fillMaxSize().testTag("imagem").graphicsLayer {
                scaleX = zoom; scaleY = zoom; translationX = desvio.x; translationY = desvio.y
            },
        )
    }
}

/** Tela inicial de programas que abrem arquivos do celular, pelo seletor do próprio Android. */
@Composable
internal fun EscolherArquivo(texto: String, tipos: Array<String>, aoEscolher: (Uri, String) -> Unit) {
    val contexto = LocalContext.current
    val seletor = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Sem isto, o acesso acabaria quando o X-OS fosse fechado.
            runCatching { contexto.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            aoEscolher(uri, nomeDe(contexto, uri))
        }
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        Button({ seletor.launch(tipos) }) { Text("Escolher arquivo") }
    }
}

/** O nome vem de outro aplicativo: barras são trocadas para não virar caminho. */
internal fun nomeDe(contexto: Context, uri: Uri): String {
    val nome = runCatching {
        contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
    return nome?.replace('/', '_')?.trim()?.takeIf { it.isNotEmpty() && it != "." && it != ".." } ?: "importado"
}
