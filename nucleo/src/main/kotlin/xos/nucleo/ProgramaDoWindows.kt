package xos.nucleo

/** Resultado anotado pela pessoa depois de tentar. O X-OS nunca presume que um programa funciona. */
enum class Compatibilidade(val titulo: String) {
    NAO_TESTADO("Não testado"), FUNCIONA("Funciona"), COM_PROBLEMAS("Com problemas"), NAO_ABRE("Não abre")
}

/** Atalho exportado pelo Winlator ou pelo X_os.1. [ambiente] nulo impede abrir direto: o motor não saberia onde. */
data class AtalhoDoWindows(val arquivo: String, val nome: String, val ambiente: Int?, val programa: String?, val ajustes: Map<String, String>)

/** Lê um arquivo `.desktop` desses motores. Linhas desconhecidas são ignoradas. */
fun lerAtalhoDoWindows(arquivo: String, texto: String): AtalhoDoWindows {
    var secao = ""
    var ambiente: Int? = null
    var programa: String? = null
    val ajustes = LinkedHashMap<String, String>()
    texto.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { linha ->
        val chave = linha.substringBefore('=')
        when {
            linha.startsWith("[") -> secao = linha.substring(1).substringBefore(']')
            // Uns gravam "container_id:1", outros "container_id=1".
            linha.startsWith("container_id") -> ambiente = linha.drop("container_id".length).trimStart(':', '=', ' ').trim().toIntOrNull()?.takeIf { it > 0 } ?: ambiente
            '=' !in linha -> Unit
            secao == "Desktop Entry" && chave == "Exec" && "wine " in linha -> programa = linha.substringAfterLast("wine ").trim()
                .replace(Regex("""\\+"""), "\\\\").replace("\\ ", " ").trim('"').ifEmpty { null }
            secao == "Extra Data" -> ajustes[chave] = linha.substringAfter('=')
        }
    }
    return AtalhoDoWindows(arquivo, arquivo.substringAfterLast('/').removeSuffix(".desktop"), ambiente, programa, ajustes)
}
