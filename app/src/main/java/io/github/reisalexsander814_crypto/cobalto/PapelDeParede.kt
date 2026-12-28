package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Fundo do desktop. É desenhado uma vez e guardado: não custa bateria parado. */
@Composable
fun Modifier.papelDeParede(c: Configuracoes): Modifier {
    val cores = MaterialTheme.colorScheme
    val base = cores.background
    val fundo = c.fundo
    if (fundo == Fundo.LISO) return background(base)
    val contexto = LocalContext.current.applicationContext
    val foto by produceState<ImageBitmap?>(null, fundo, c.versaoDaFoto) {
        value = if (fundo != Fundo.FOTO) null else withContext(Dispatchers.IO) { lerFotoDeFundo(contexto) }
    }
    val tom = cores.primary
    return drawWithCache {
        val brilho = Brush.linearGradient(
            listOf(tom.copy(alpha = 0.20f).compositeOver(base), base, base),
            start = Offset(size.width, 0f), end = Offset(0f, size.height * 0.75f),
        )
        val traco = Stroke(1.dp.toPx())
        val desenho = when (fundo) {
            Fundo.MALHA -> malha(size, 34.dp.toPx())
            Fundo.ONDAS -> ondas(size)
            else -> null
        }
        onDrawBehind {
            drawRect(brilho)
            desenho?.let { drawPath(it, tom.copy(alpha = 0.13f), style = traco) }
            foto?.let { f ->
                val escala = max(size.width / f.width, size.height / f.height)
                val l = (f.width * escala).roundToInt()
                val a = (f.height * escala).roundToInt()
                drawImage(
                    f, dstOffset = IntOffset(((size.width - l) / 2).roundToInt(), ((size.height - a) / 2).roundToInt()),
                    dstSize = IntSize(l, a),
                )
                // Os nomes dos ícones precisam continuar legíveis sobre qualquer foto.
                drawRect(base.copy(alpha = 0.45f))
            }
        }
    }
}

/** Hexágonos, a forma do ícone do X-OS. */
private fun malha(area: Size, raio: Float) = Path().apply {
    val passoX = raio * sqrt(3f)
    var linha = 0
    var y = 0f
    while (y < area.height + raio) {
        var x = if (linha % 2 == 0) 0f else passoX / 2
        while (x < area.width + passoX) {
            // Três lados por hexágono bastam: os vizinhos completam os outros.
            moveTo(x - passoX / 2, y - raio / 2)
            lineTo(x, y - raio)
            lineTo(x + passoX / 2, y - raio / 2)
            lineTo(x + passoX / 2, y + raio / 2)
            x += passoX
        }
        y += raio * 1.5f
        linha++
    }
}

private fun ondas(area: Size) = Path().apply {
    repeat(14) { n ->
        val y = area.height * (0.15f + n * 0.07f)
        moveTo(0f, y)
        cubicTo(area.width * 0.35f, y - area.height * 0.16f, area.width * 0.6f, y + area.height * 0.14f, area.width, y - area.height * 0.05f)
    }
}

private fun arquivoDaFoto(contexto: Context) = File(contexto.filesDir, "fundo.img")

/** Guarda uma cópia: o acesso à foto original pode acabar a qualquer momento. */
fun guardarFotoDeFundo(contexto: Context, uri: Uri) {
    val novo = File(contexto.filesDir, "fundo.novo")
    try {
        val entrada = contexto.contentResolver.openInputStream(uri) ?: throw IOException("Não foi possível ler a foto")
        entrada.use { e -> novo.outputStream().use(e::copyTo) }
        abrirImagem(ImageDecoder.createSource(novo), 1080)
        if (!novo.renameTo(arquivoDaFoto(contexto))) throw IOException("Não foi possível guardar a foto")
    } finally {
        novo.delete()
    }
}

private fun lerFotoDeFundo(contexto: Context): ImageBitmap? = runCatching {
    abrirImagem(ImageDecoder.createSource(arquivoDaFoto(contexto)), 1080)
}.getOrNull()

/** Reduz já na leitura: uma foto de 32 MP inteira ocuparia mais de 100 MB de memória. */
fun abrirImagem(origem: ImageDecoder.Source, ladoMenor: Int): ImageBitmap =
    ImageDecoder.decodeBitmap(origem) { leitor, info, _ ->
        leitor.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        leitor.setTargetSampleSize((minOf(info.size.width, info.size.height) / ladoMenor).coerceAtLeast(1))
    }.asImageBitmap()
