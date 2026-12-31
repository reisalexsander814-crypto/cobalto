package xos.nucleo

/** Dados do aparelho que entram nas notas. Nulo quer dizer que o Android não informou. */
data class FichaDoAparelho(
    val ramTotal: Long, val espacoLivre: Long, val nucleos: Int, val maiorFrequenciaMhz: Int?,
    val bits64: Boolean, val gpu: String?, val vulkan: VersaoGrafica?, val texturasDePc: Boolean?,
)

data class VersaoGrafica(val maior: Int, val menor: Int) : Comparable<VersaoGrafica> {
    override fun compareTo(other: VersaoGrafica) = compareValuesBy(this, other, { it.maior }, { it.menor })
    override fun toString() = "$maior.$menor"

    companion object {
        /** O Android guarda a versão do Vulkan em um número só: 10 bits para a maior e 10 para a menor. */
        fun doVulkan(numero: Int): VersaoGrafica? = if (numero <= 0) null else VersaoGrafica(numero ushr 22 and 0x7F, numero ushr 12 and 0x3FF)
    }
}

/** Faixa aproximada da GPU pelo nome. É uma tabela do X-OS, não uma medida. */
enum class FaixaDaGpu(val titulo: String) { SIMPLES("simples"), MEDIA("intermediária"), FORTE("forte") }

fun faixaDaGpu(nome: String?): FaixaDaGpu? {
    val n = nome?.uppercase() ?: return null
    fun numero(padrao: String) = Regex(padrao).find(n)?.groupValues?.get(1)?.toIntOrNull()
    if ("IMMORTALIS" in n) return FaixaDaGpu.FORTE
    if ("MALI" in n) {
        if (Regex("""MALI-T\d+|MALI-4\d\d""").containsMatchIn(n)) return FaixaDaGpu.SIMPLES
        return when (numero("""MALI-G(\d+)""") ?: return null) {
            31, 51, 52, 57 -> FaixaDaGpu.SIMPLES
            68, 71, 72, 76, 77, 78, 310, 510, 610, 615, 710 -> FaixaDaGpu.MEDIA
            715, 720, 725, 925 -> FaixaDaGpu.FORTE
            else -> null
        }
    }
    if ("ADRENO" in n) return numero("""(\d{3})""")?.let {
        when { it < 640 -> FaixaDaGpu.SIMPLES; it < 730 -> FaixaDaGpu.MEDIA; else -> FaixaDaGpu.FORTE }
    }
    if ("POWERVR" in n) return FaixaDaGpu.SIMPLES
    if ("XCLIPSE" in n) return numero("""(\d{3})""")?.let { if (it >= 900) FaixaDaGpu.FORTE else FaixaDaGpu.MEDIA }
    return null
}

enum class UsoDoAparelho(val titulo: String) {
    ANDROID("Aplicativos Android"), LINUX("Ambientes Linux"), WINDOWS("Programas do Windows"), JOGOS_LEVES("Jogos leves"),
    JOGOS_MEDIOS("Jogos intermediários"), JOGOS_PESADOS("Jogos exigentes"), PROGRAMAR("Desenvolvimento"), DESKTOP("Multitarefa e desktop"),
}

enum class Nota(val titulo: String) { BOA("Boa"), LIMITADA("Limitada"), DIFICIL("Difícil"), SEM_DADOS("Sem dados") }

/** [motivos] sempre cita as leituras usadas. */
data class Avaliacao(val uso: UsoDoAparelho, val nota: Nota, val motivos: List<String>, val conselho: String)

private const val GB = 1024L * 1024 * 1024
private fun gb(x: Double) = (x * GB).toLong()

/**
 * Estimativa por regras fixas, a partir do que foi lido. Não substitui o teste: um jogo ou programa pode ir
 * melhor ou pior. O Android informa um pouco menos RAM que a da caixa, por isso 8 GB contam a partir de 6,8.
 */
fun avaliar(f: FichaDoAparelho): List<Avaliacao> {
    val ram = "RAM física de ${formatarBytes(f.ramTotal)}"
    val espaco = "${formatarBytes(f.espacoLivre)} livres"
    val faixa = faixaDaGpu(f.gpu)
    val gpu = when {
        f.gpu == null -> "GPU não informada"
        faixa == null -> "GPU ${f.gpu}, fora da tabela do X-OS"
        else -> "GPU ${f.gpu}, faixa ${faixa.titulo}"
    }
    val vulkan = f.vulkan?.let { "Vulkan $it" } ?: "sem Vulkan informado"
    val bits = if (f.bits64) "processador de 64 bits" else "sistema só de 32 bits"
    fun porRam(boa: Double, limitada: Double) = when { f.ramTotal >= gb(boa) -> Nota.BOA; f.ramTotal >= gb(limitada) -> Nota.LIMITADA; else -> Nota.DIFICIL }
    fun pior(a: Nota, b: Nota) = if (a == Nota.SEM_DADOS || b == Nota.SEM_DADOS) Nota.SEM_DADOS else maxOf(a, b)
    fun porGpu(simples: Nota, media: Nota, forte: Nota) = when (faixa) {
        null -> Nota.SEM_DADOS; FaixaDaGpu.SIMPLES -> simples; FaixaDaGpu.MEDIA -> media; FaixaDaGpu.FORTE -> forte
    }
    fun item(uso: UsoDoAparelho, nota: Nota, vararg motivos: String, conselho: String) = Avaliacao(uso, nota, motivos.toList(), conselho)

    val linux = when { !f.bits64 -> Nota.DIFICIL; f.espacoLivre < 4 * GB -> pior(Nota.LIMITADA, porRam(5.3, 2.6)); else -> porRam(5.3, 2.6) }
    val windows = when {
        !f.bits64 || f.vulkan == null || f.vulkan < VersaoGrafica(1, 1) -> Nota.DIFICIL
        else -> pior(porGpu(Nota.LIMITADA, Nota.LIMITADA, Nota.BOA), porRam(6.8, 3.5))
    }
    val programar = if (f.espacoLivre < 5 * GB || !f.bits64) pior(Nota.LIMITADA, porRam(5.3, 2.6)) else porRam(5.3, 2.6)
    return listOf(
        item(UsoDoAparelho.ANDROID, porRam(5.3, 2.6), ram, conselho = "Uso normal pela área de trabalho do X-OS."),
        item(UsoDoAparelho.LINUX, linux, bits, ram, espaco, conselho = "Comece pelo terminal, com o Termux. Ambiente gráfico pesa mais."),
        item(
            UsoDoAparelho.WINDOWS, windows, gpu, vulkan, bits, ram,
            when (f.texturasDePc) { true -> "aceita texturas de PC"; false -> "não aceita texturas de PC, que precisam ser convertidas"; null -> "texturas de PC não informadas" },
            conselho = when (windows) {
                Nota.BOA -> "Comece com 1280x720 e aumente só depois de medir."
                Nota.LIMITADA -> "Programas simples e jogos leves ou antigos. Comece com 854x480 e 30 quadros por segundo."
                Nota.SEM_DADOS -> "Faltam dados para estimar. Comece por um programa pequeno e veja como vai."
                else -> "O motor do Windows deve ter problemas sem estes recursos."
            },
        ),
        item(UsoDoAparelho.JOGOS_LEVES, pior(porGpu(Nota.BOA, Nota.BOA, Nota.BOA), porRam(2.6, 1.7)), gpu, ram, conselho = "Gráficos no padrão do jogo."),
        item(UsoDoAparelho.JOGOS_MEDIOS, pior(porGpu(Nota.LIMITADA, Nota.BOA, Nota.BOA), porRam(5.3, 3.5)), gpu, ram, conselho = "Comece com gráficos baixos ou médios e observe a temperatura."),
        item(UsoDoAparelho.JOGOS_PESADOS, pior(porGpu(Nota.DIFICIL, Nota.LIMITADA, Nota.BOA), porRam(6.8, 5.3)), gpu, ram, conselho = "Se não rodar bem, a saída é transmitir de um computador."),
        item(UsoDoAparelho.PROGRAMAR, programar, ram, espaco, bits, conselho = "Python, Git e Node.js pelo Termux. Projetos Android grandes pedem um computador."),
        item(UsoDoAparelho.DESKTOP, porRam(6.8, 3.5), ram, "${f.nucleos} núcleos", conselho = "A memória virtual ajuda a manter janelas abertas, mas é mais lenta e não conta nesta nota."),
    )
}

/** Modo de uso inicial, com o motivo. */
fun modoRecomendado(f: FichaDoAparelho): Pair<ModoDeUso, String> = when {
    f.ramTotal < gb(3.5) -> ModoDeUso.ECONOMICO to "Com ${formatarBytes(f.ramTotal)} de RAM, convém poupar memória."
    f.ramTotal >= gb(6.8) && faixaDaGpu(f.gpu) == FaixaDaGpu.FORTE -> ModoDeUso.DESEMPENHO to "RAM e GPU permitem manter tudo carregado."
    else -> ModoDeUso.EQUILIBRADO to "É o melhor ponto de partida para esta RAM e esta GPU, sem esquentar à toa."
}
