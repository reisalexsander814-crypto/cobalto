package xos.nucleo

import java.net.URLEncoder

private val DOMINIO = Regex("""^[\p{L}\d]([\p{L}\d-]*[\p{L}\d])?(\.[\p{L}\d]([\p{L}\d-]*[\p{L}\d])?)+(:\d{1,5})?([/?#].*)?$""")
private val LOCAL = Regex("""^(localhost|127\.0\.0\.1)(:\d{1,5})?([/?#].*)?$""")

/** Transforma o que foi digitado na barra do navegador em endereço ou pesquisa. */
fun enderecoOuPesquisa(digitado: String): String {
    val t = digitado.trim()
    return when {
        t.isEmpty() -> PAGINA_INICIAL
        t.startsWith("https://", true) || t.startsWith("http://", true) -> t
        LOCAL.matches(t) -> "http://$t"
        !t.contains(' ') && DOMINIO.matches(t) -> "https://$t"
        else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(t, "UTF-8")
    }
}

const val PAGINA_INICIAL = "https://duckduckgo.com/"
