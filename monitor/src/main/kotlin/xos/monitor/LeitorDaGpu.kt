package xos.monitor

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

/** O que o próprio driver declara sobre a GPU. */
data class DadosDaGpu(val nome: String, val fabricante: String, val versao: String, val maiorTextura: Int, val extensoes: Set<String>) {
    /** S3TC (BC1 a BC3) é o formato de textura da maioria dos jogos de PC. */
    val texturasDePc: Boolean get() = "GL_EXT_texture_compression_s3tc" in extensoes
}

/**
 * Pergunta ao driver por uma superfície invisível de 1 ponto. Os dados não mudam com o aplicativo aberto,
 * por isso a pergunta é feita uma vez só. Chamar fora da linha principal.
 */
object LeitorDaGpu {
    val dados: Result<DadosDaGpu> by lazy { runCatching(::perguntar) }

    private fun perguntar(): DadosDaGpu {
        val tela = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(tela != EGL14.EGL_NO_DISPLAY) { "sem acesso ao driver" }
        val versao = IntArray(2)
        check(EGL14.eglInitialize(tela, versao, 0, versao, 1)) { "o driver não iniciou" }
        val configs = arrayOfNulls<EGLConfig>(1)
        val quantas = IntArray(1)
        val pedido = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE)
        check(EGL14.eglChooseConfig(tela, pedido, 0, configs, 0, 1, quantas, 0) && quantas[0] > 0) { "nenhum formato aceito" }
        val contexto = EGL14.eglCreateContext(tela, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        check(contexto != EGL14.EGL_NO_CONTEXT) { "o driver recusou o contexto" }
        val superficie = EGL14.eglCreatePbufferSurface(tela, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        try {
            check(EGL14.eglMakeCurrent(tela, superficie, superficie, contexto)) { "o driver recusou a superfície" }
            val textura = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, it, 0) }[0]
            return DadosDaGpu(
                checkNotNull(GLES20.glGetString(GLES20.GL_RENDERER)) { "o driver não informou o nome" },
                GLES20.glGetString(GLES20.GL_VENDOR).orEmpty(), GLES20.glGetString(GLES20.GL_VERSION).orEmpty(), textura,
                GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty().split(' ').filterTo(mutableSetOf()) { it.isNotBlank() },
            )
        } finally {
            // Não chama eglTerminate: a conexão é a mesma que desenha a interface do X-OS.
            EGL14.eglMakeCurrent(tela, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (superficie != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(tela, superficie)
            EGL14.eglDestroyContext(tela, contexto)
            EGL14.eglReleaseThread()
        }
    }
}
