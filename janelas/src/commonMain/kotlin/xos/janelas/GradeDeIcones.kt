package xos.janelas

/** Casa da área de trabalho. As colunas crescem para a direita e as linhas para baixo. */
data class Casa(val coluna: Int, val linha: Int)

/**
 * Coloca cada ícone em uma casa livre, de cima para baixo e da esquerda para a direita, como em um
 * computador. Quem tem posição escolhida fica nela, se ela existir nesta tela e estiver livre.
 */
fun distribuirIcones(chaves: List<String>, escolhidas: Map<String, Casa>, colunas: Int, linhas: Int): Map<String, Casa> {
    val c = colunas.coerceAtLeast(1)
    val l = linhas.coerceAtLeast(1)
    val ocupadas = mutableSetOf<Casa>()
    val saida = LinkedHashMap<String, Casa>()
    for (chave in chaves) {
        val casa = escolhidas[chave] ?: continue
        if (casa.coluna in 0 until c && casa.linha in 0 until l && ocupadas.add(casa)) saida[chave] = casa
    }
    // Se faltar espaço, continua em colunas além da tela; a área de trabalho rola.
    val livres = generateSequence(0) { it + 1 }.map { Casa(it / l, it % l) }.filter { it !in ocupadas }.iterator()
    for (chave in chaves) if (chave !in saida) saida[chave] = livres.next()
    return saida
}
