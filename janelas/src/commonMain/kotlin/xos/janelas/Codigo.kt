package xos.janelas

private const val LIVRES = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789.-*_"
private const val HEXA = "0123456789ABCDEF"

/** O mesmo formato de `URLEncoder` do Java, para continuar lendo sessões gravadas pela versão 0.4. */
internal fun codificar(texto: String): String = buildString {
    texto.encodeToByteArray().forEach { b ->
        val n = b.toInt() and 0xFF
        when {
            n.toChar() in LIVRES -> append(n.toChar())
            n == 0x20 -> append('+')
            else -> append('%').append(HEXA[n shr 4]).append(HEXA[n and 15])
        }
    }
}

/** Lança [IllegalArgumentException] se o texto não estiver nesse formato. */
internal fun decodificar(texto: String): String {
    val saida = ArrayList<Byte>(texto.length)
    var i = 0
    while (i < texto.length) {
        when (val c = texto[i]) {
            '%' -> {
                require(i + 2 < texto.length) { "Código incompleto" }
                saida += requireNotNull(texto.substring(i + 1, i + 3).toIntOrNull(16)?.takeIf { it >= 0 }) { "Código inválido" }.toByte()
                i += 2
            }
            '+' -> saida += 0x20.toByte()
            else -> {
                require(c in LIVRES) { "Caractere inesperado" }
                saida += c.code.toByte()
            }
        }
        i++
    }
    return saida.toByteArray().decodeToString()
}
