package xos.nucleo

/**
 * Retrato do aparelho em um instante, só com o que o Android informa. Campos nulos não foram informados.
 * [calor] vai de 0 (nenhuma limitação) a 6 (desligamento), como no PowerManager do Android.
 */
data class Medida(
    val em: Long, val bateria: Int?, val carregando: Boolean, val temperatura: Double?,
    val ramLivre: Long, val ramTotal: Long, val ramDoXos: Long, val calor: Int?,
) {
    fun gravar(): String = listOf(em, bateria, carregando, temperatura, ramLivre, ramTotal, ramDoXos, calor).joinToString(";") { it?.toString().orEmpty() }

    companion object {
        fun ler(texto: String): Medida? = runCatching {
            val p = texto.split(';')
            Medida(p[0].toLong(), p[1].toIntOrNull(), p[2].toBooleanStrict(), p[3].toDoubleOrNull(), p[4].toLong(), p[5].toLong(), p[6].toLong(), p[7].toIntOrNull())
        }.getOrNull()
    }
}

/** Diferença entre duas medidas, em frases. Não diz nada sobre FPS nem sobre causas: só o que foi medido. */
fun comparar(antes: Medida, depois: Medida): List<String> = buildList {
    add("Duração: ${formatarDuracao((depois.em - antes.em).coerceAtLeast(0) / 1000)}")
    val a = antes.bateria
    val d = depois.bateria
    if (a != null && d != null) add("Bateria: $a % para $d %" + if (antes.carregando || depois.carregando) " (no carregador)" else "")
    val ta = antes.temperatura
    val td = depois.temperatura
    if (ta != null && td != null) add("Temperatura da bateria: ${formatarDecimal(ta)} °C para ${formatarDecimal(td)} °C")
    add("RAM livre: ${formatarBytes(antes.ramLivre)} para ${formatarBytes(depois.ramLivre)}")
    depois.calor?.let { add("Limitação por calor no fim: ${descreverCalor(it)}") }
}

fun descreverCalor(nivel: Int): String = when (nivel) { 0 -> "nenhuma"; 1 -> "leve"; 2 -> "moderada"; 3 -> "severa"; else -> "crítica" }

/** Conselhos antes de jogar. Cada um mostra a medida que o causou; sem motivo, a lista vem vazia. */
fun conselhosParaJogar(m: Medida, economiaLigada: Boolean, espacoLivre: Long): List<String> = buildList {
    m.temperatura?.takeIf { it >= 39 }?.let { add("A bateria está a ${formatarDecimal(it)} °C. Espere esfriar: com calor, o Android reduz a velocidade.") }
    m.calor?.takeIf { it >= 1 }?.let { add("O Android já informa limitação por calor ${descreverCalor(it)}. Tire a capa e faça uma pausa.") }
    m.bateria?.takeIf { it <= 20 && !m.carregando }?.let { add("A carga está em $it %. Carregue antes: pouca bateria pode ligar a economia de energia.") }
    if (m.carregando) add("O celular está no carregador. Jogar carregando esquenta mais.")
    if (economiaLigada) add("A economia de energia está ligada e pode limitar o jogo.")
    if (m.ramLivre < m.ramTotal / 5) add("Só ${formatarBytes(m.ramLivre)} de RAM livre. Feche os aplicativos recentes que não estiver usando.")
    if (espacoLivre < 3L * 1024 * 1024 * 1024) add("Restam ${formatarBytes(espacoLivre)} de armazenamento. Jogos precisam de espaço para atualizar.")
}
