package io.github.reisalexsander814_crypto.cobalto

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import xos.janelas.Janela

@Composable
fun TelaDeMidia(janela: Janela, sistema: Sistema) {
    val r = sistema.reprodutores[janela.id]
    if (r == null) {
        EscolherArquivo("Abra um áudio ou vídeo do celular, ou toque em um arquivo no programa Arquivos.", arrayOf("audio/*", "video/*")) { uri, nome ->
            sistema.abrirMidia(uri.toString(), nome, janela.id)
        }
        return
    }
    r.erro?.let { return Aviso(it) }
    // Enquanto o dedo está na barra, a posição mostrada é a escolhida, não a da reprodução.
    var arrastando by remember(r) { mutableStateOf<Float?>(null) }
    var posicao by remember(r) { mutableStateOf(r.posicao) }
    LaunchedEffect(r, r.tocando) {
        do {
            posicao = r.posicao
            delay(500)
        } while (r.tocando)
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
            if (r.proporcao > 0f) {
                AndroidView(
                    factory = { TextureView(it).apply { surfaceTextureListener = Superficie(r) } },
                    modifier = Modifier.aspectRatio(r.proporcao).testTag("video"),
                )
            } else {
                Icon(painterResource(R.drawable.ic_midia), null, Modifier.size(64.dp), tint = Color(0xFF8A97A8))
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoDeIcone(
                if (r.tocando) R.drawable.ic_pausar else R.drawable.ic_tocar, if (r.tocando) "Pausar" else "Tocar", "tocar",
            ) { if (r.tocando) r.pausar() else r.tocar() }
            Slider(
                value = arrastando ?: posicao.toFloat(),
                onValueChange = { arrastando = it },
                onValueChangeFinished = { arrastando?.let { r.irPara(it.toInt()); posicao = it.toInt() }; arrastando = null },
                valueRange = 0f..r.duracao.coerceAtLeast(1).toFloat(),
                enabled = r.duracao > 0,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${tempo((arrastando ?: posicao.toFloat()).toInt())} / ${tempo(r.duracao)}", Modifier.padding(start = 12.dp),
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

private fun tempo(ms: Int) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

private class Superficie(private val r: Reprodutor) : TextureView.SurfaceTextureListener {
    private var atual: Surface? = null
    override fun onSurfaceTextureAvailable(t: SurfaceTexture, l: Int, a: Int) { atual = Surface(t).also(r::mostrarEm) }
    override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean {
        r.mostrarEm(null)
        atual?.release()
        return true
    }
    override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, l: Int, a: Int) = Unit
    override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
}
