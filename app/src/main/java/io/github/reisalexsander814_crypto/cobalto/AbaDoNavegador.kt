package io.github.reisalexsander814_crypto.cobalto

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Uma página do navegador. A visualização da web é pesada, por isso pode ser descartada quando a
 * janela está minimizada e a memória aperta; ao voltar, a página é recarregada.
 */
class AbaDoNavegador(inicial: String, private val aoNavegar: (AbaDoNavegador) -> Unit, private val aoBaixar: (PedidoDeDownload) -> Unit) {
    var url by mutableStateOf(inicial)
        private set
    var titulo by mutableStateOf("")
        private set
    var progresso by mutableIntStateOf(100)
        private set
    var podeVoltar by mutableStateOf(false)
        private set
    var podeAvancar by mutableStateOf(false)
        private set
    var erro by mutableStateOf<String?>(null)
        private set

    /** O processo da página caiu. Espera um toque para recarregar, para não cair em repetição. */
    var caiu by mutableStateOf(false)
        private set

    /** Muda quando a visualização precisa ser recriada. */
    var versao by mutableIntStateOf(0)
        private set

    private var web: WebView? = null
    val carregada: Boolean get() = web != null

    /** Quando apareceu na tela pela última vez. */
    var vistaEm = 0L
        private set
    private var guardado: Bundle? = null

    fun visualizacao(atividade: Activity): WebView {
        vistaEm = SystemClock.uptimeMillis()
        web?.let {
            (it.context as MutableContextWrapper).baseContext = atividade
            (it.parent as? ViewGroup)?.removeView(it)
            it.onResume()
            return it
        }
        return criar(atividade).also { nova ->
            web = nova
            val estado = guardado
            guardado = null
            if (estado == null || nova.restoreState(estado) == null) nova.loadUrl(url)
        }
    }

    fun ir(endereco: String) {
        erro = null
        caiu = false
        url = endereco
        web?.loadUrl(endereco)
    }

    fun voltar() { web?.goBack() }
    fun avancar() { web?.goForward() }
    fun recarregar() { erro = null; caiu = false; web?.reload() }

    /** A janela saiu da tela: para vídeos e animações da página. */
    fun esconder() {
        web?.let {
            it.onPause()
            (it.parent as? ViewGroup)?.removeView(it)
            (it.context as MutableContextWrapper).baseContext = it.context.applicationContext
        }
    }

    fun descartar() {
        val atual = web ?: return
        guardado = Bundle().also { atual.saveState(it) }
        destruir()
    }

    fun destruir() {
        val atual = web ?: return
        web = null
        (atual.parent as? ViewGroup)?.removeView(atual)
        atual.destroy()
        versao++
    }

    // Sem JavaScript quase nenhum site funciona. Nenhuma função do X-OS é exposta às páginas.
    @SuppressLint("SetJavaScriptEnabled")
    private fun criar(atividade: Activity) = WebView(MutableContextWrapper(atividade)).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webViewClient = Cliente()
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, p: Int) { progresso = p }
            override fun onReceivedTitle(view: WebView, nome: String?) {
                titulo = nome.orEmpty()
                aoNavegar(this@AbaDoNavegador)
            }
        }
        setDownloadListener { link, agente, disposicao, tipo, _ ->
            aoBaixar(
                PedidoDeDownload(
                    link, URLUtil.guessFileName(link, disposicao, tipo),
                    CookieManager.getInstance().getCookie(link), agente,
                ),
            )
        }
    }

    private inner class Cliente : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, pedido: WebResourceRequest): Boolean {
            val esquema = pedido.url.scheme?.lowercase()
            if (esquema == "https" || esquema == "http") return false
            // Telefone, e-mail e loja abrem no aplicativo próprio, e só depois de um toque da pessoa.
            if (esquema in ESQUEMAS_EXTERNOS && pedido.hasGesture()) {
                try {
                    view.context.startActivity(Intent(Intent.ACTION_VIEW, pedido.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: ActivityNotFoundException) {
                    erro = "Nenhum aplicativo do celular abre este link"
                }
            }
            return true
        }

        override fun onPageStarted(view: WebView, endereco: String, icone: Bitmap?) { erro = null; mudou(view, endereco) }
        override fun onPageFinished(view: WebView, endereco: String) = mudou(view, endereco)
        override fun doUpdateVisitedHistory(view: WebView, endereco: String, recarga: Boolean) = mudou(view, endereco)

        override fun onReceivedError(view: WebView, pedido: WebResourceRequest, e: WebResourceError) {
            if (!pedido.isForMainFrame) return
            erro = if ("CLEARTEXT" in e.description) "Este site não usa HTTPS, e o X-OS não abre páginas sem proteção"
            else "A página não abriu: ${e.description}"
        }

        /** Falta de memória pode matar o processo da página. Sem isto, o X-OS inteiro fecharia. */
        override fun onRenderProcessGone(view: WebView, detalhe: RenderProcessGoneDetail): Boolean {
            caiu = true
            destruir()
            erro = "A página parou de funcionar, talvez por falta de memória"
            return true
        }

        private fun mudou(view: WebView, endereco: String) {
            url = endereco
            podeVoltar = view.canGoBack()
            podeAvancar = view.canGoForward()
            titulo = view.title.orEmpty()
            aoNavegar(this@AbaDoNavegador)
        }
    }

    private companion object { val ESQUEMAS_EXTERNOS = setOf("tel", "mailto", "sms", "market", "geo") }
}
