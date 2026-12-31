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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fundo do desktop. O desenho fica guardado: parado, não custa bateria. */
@Composable
fun Modifier.papelDeParede(c: Configuracoes): Modifier {
    val cores = MaterialTheme.colorScheme
    val base = if (c.fundo == Fundo.LISO || c.fundo == Fundo.MALHA) cores.surfaceVariant.copy(alpha = 0.6f).compositeOver(Color(0xFF090D14)) else Color(0xFF090D14)
    val fundo = c.fundo
    if (fundo == Fundo.LISO) return background(base)
    val contexto = LocalContext.current.applicationContext
    val imagem by produceState<ImageBitmap?>(null, fundo, c.versaoDaFoto) {
        value = withContext(Dispatchers.IO) {
            when (fundo) {
                Fundo.FOTO -> lerFotoDeFundo(contexto)
                Fundo.CORELINE, Fundo.COBALTO -> {
                    val desenho = if (fundo == Fundo.CORELINE) R.drawable.papel_coreline else R.drawable.papel_cobalto
                    runCatching { abrirImagem(ImageDecoder.createSource(contexto.resources, desenho), 1440) }.getOrNull()
                }
                else -> null
            }
        }
    }
    val tom = cores.primary
    // O papel que vem com o X-OS foi feito para preencher; os ajustes valem para a imagem da pessoa.
    val modo = if (fundo == Fundo.FOTO) c.preenchimento else Preenchimento.PREENCHER
    val fracao = if (fundo == Fundo.FOTO) c.enquadramento.fracao else 0.62f
    return drawWithCache {
        val traco = Stroke(1.dp.toPx())
        val desenho = if (fundo == Fundo.MALHA) malha(size, 34.dp.toPx()) else null
        onDrawBehind {
            drawRect(base)
            desenho?.let { drawPath(it, tom.copy(alpha = 0.13f), style = traco) }
            imagem?.let { f ->
                val ex = size.width / f.width
                val ey = size.height / f.height
                val (fx, fy) = when (modo) {
                    Preenchimento.PREENCHER -> max(ex, ey).let { it to it }
                    Preenchimento.AJUSTAR -> min(ex, ey).let { it to it }
                    Preenchimento.ESTICAR -> ex to ey
                }
                val l = (f.width * fx).roundToInt()
                val a = (f.height * fy).roundToInt()
                drawImage(
                    f, dstOffset = IntOffset(((size.width - l) * fracao).roundToInt(), ((size.height - a) * fracao).roundToInt()),
                    dstSize = IntSize(l, a), filterQuality = FilterQuality.Medium,
                )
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

internal fun arquivoDaFoto(contexto: Context) = File(contexto.filesDir, "fundo.img")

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
