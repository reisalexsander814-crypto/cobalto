package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Toca um áudio ou vídeo. Para sozinho em ligações ou quando outro aplicativo começa a tocar. */
class Reprodutor(contexto: Context, origem: Uri) {
    var pronto by mutableStateOf(false)
        private set
    var tocando by mutableStateOf(false)
        private set
    var duracao by mutableIntStateOf(0)
        private set
    /** Largura dividida pela altura; zero quando é só áudio. */
    var proporcao by mutableFloatStateOf(0f)
        private set
    var erro by mutableStateOf<String?>(null)
        private set

    private val audio = contexto.getSystemService(AudioManager::class.java)
    private val atributos = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
    private val foco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(atributos)
        .setOnAudioFocusChangeListener { if (it < 0) pausar() }
        .build()
    private var tocador: MediaPlayer? = MediaPlayer()

    init {
        try {
            tocador?.apply {
                setAudioAttributes(atributos)
                setOnPreparedListener { duracao = it.duration.coerceAtLeast(0); pronto = true; tocar() }
                setOnVideoSizeChangedListener { _, l, a -> proporcao = if (a > 0) l.toFloat() / a else 0f }
                setOnCompletionListener { tocando = false; audio.abandonAudioFocusRequest(foco) }
                setOnErrorListener { _, _, _ -> falhar(); true }
                setDataSource(contexto, origem)
                prepareAsync()
            }
        } catch (e: Exception) {
            falhar()
        }
    }

    val posicao: Int get() = if (pronto) tocador?.currentPosition ?: 0 else 0

    fun tocar() {
        if (!pronto || audio.requestAudioFocus(foco) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        tocador?.start()
        tocando = tocador != null
    }

    fun pausar() {
        if (!pronto || !tocando) return
        tocador?.pause()
        tocando = false
        audio.abandonAudioFocusRequest(foco)
    }

    fun irPara(ms: Int) { if (pronto) tocador?.seekTo(ms.coerceIn(0, duracao)) }

    fun mostrarEm(superficie: Surface?) { tocador?.setSurface(superficie) }

    fun fechar() {
        audio.abandonAudioFocusRequest(foco)
        tocando = false
        pronto = false
        tocador?.release()
        tocador = null
    }

    private fun falhar() {
        fechar()
        erro = "O Android não conseguiu tocar este arquivo"
    }
}
