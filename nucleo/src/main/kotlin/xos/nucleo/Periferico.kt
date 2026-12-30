package xos.nucleo

enum class TipoDePeriferico(val titulo: String) {
    TECLADO("Teclado"), MOUSE("Mouse"), TOUCHPAD("Touchpad"), CONTROLE("Controle de jogo"), CANETA("Caneta"), USB("Dispositivo USB"),
}

/** Aparelho que já foi usado com o X-OS. [chave] identifica o modelo, nunca o número de série. */
data class RegistroDePeriferico(val chave: String, val nome: String, val tipos: String, val primeira: Long, val ultima: Long, val vezes: Int) {
    fun gravar(): String = listOf(chave, nome, tipos, primeira, ultima, vezes).joinToString("\t") { "$it".replace('\t', ' ').replace('\n', ' ') }

    companion object {
        fun ler(linha: String): RegistroDePeriferico? = runCatching {
            val p = linha.split('\t')
            RegistroDePeriferico(p[0], p[1], p[2], p[3].toLong(), p[4].toLong(), p[5].toInt()).takeIf { it.chave.isNotBlank() }
        }.getOrNull()
    }
}

/** Anota uma conexão e devolve a lista do uso mais recente para o mais antigo. */
fun List<RegistroDePeriferico>.anotar(chave: String, nome: String, tipos: String, agora: Long, limite: Int = 40): List<RegistroDePeriferico> {
    val antigo = find { it.chave == chave }
    val novo = RegistroDePeriferico(chave, nome, tipos, antigo?.primeira ?: agora, agora, (antigo?.vezes ?: 0) + 1)
    return (listOf(novo) + filter { it.chave != chave }).take(limite)
}

/** Nome de uma classe USB, pela tabela pública do USB-IF. */
fun nomeDaClasseUsb(classe: Int): String = when (classe) {
    1 -> "Áudio"; 2, 10 -> "Comunicação"; 3 -> "Teclado, mouse ou controle"; 6 -> "Câmera ou celular"; 7 -> "Impressora"
    8 -> "Armazenamento"; 9 -> "Hub"; 11 -> "Leitor de cartão inteligente"; 14 -> "Vídeo"; 224 -> "Sem fio"; 255 -> "Próprio do fabricante"
    else -> "Outra (classe $classe)"
}

/** O que esperar de um dispositivo USB, só pela classe. */
fun orientacaoUsb(classes: Collection<Int>): String = when {
    classes.isEmpty() -> "O dispositivo não informou o que faz."
    3 in classes -> "O Android costuma reconhecer sozinho. Se for teclado, mouse ou controle, ele aparece também na lista acima."
    8 in classes -> "Pen drive ou HD. Abra pelo aplicativo Arquivos do Android."
    9 in classes -> "Hub. Os aparelhos ligados nele aparecem separados. Se algum falhar, pode faltar energia."
    1 in classes -> "Áudio USB. O Android troca a saída de som sozinho."
    255 in classes && classes.size == 1 -> "Usa um protocolo próprio. Só funciona se o fabricante tiver um aplicativo para Android."
    else -> "O Android pode reconhecer, conforme o modelo."
}

/** Valor de um eixo entre o mínimo e o máximo, de 0 a 1, para desenhar a barra. */
fun posicaoDoEixo(valor: Float, minimo: Float, maximo: Float): Float =
    if (maximo <= minimo || valor.isNaN()) 0f else ((valor - minimo) / (maximo - minimo)).coerceIn(0f, 1f)
