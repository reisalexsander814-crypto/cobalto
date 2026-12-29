package xos.janelas

/** Medidas em dp. A área é o espaço do desktop, já sem a barra de tarefas. */
data class Area(val largura: Float, val altura: Float)

data class Retangulo(val x: Float, val y: Float, val largura: Float, val altura: Float)

data class Janela(
    val id: Int,
    val programa: String,
    val titulo: String,
    val posicao: Retangulo,
    val minimizada: Boolean = false,
    val maximizada: Boolean = false,
    /** Dado que o programa recebeu ao abrir, como o caminho de um arquivo. */
    val argumento: String? = null,
)

const val LARGURA_MINIMA = 220f
const val ALTURA_MINIMA = 160f

/** Parte da barra de título que sempre fica alcançável para arrastar a janela de volta. */
const val ALCA_VISIVEL = 96f
const val ALTURA_DO_TITULO = 38f

/**
 * Estado imutável do gerenciador de janelas. A ordem da lista é a ordem de empilhamento:
 * a última está na frente. Não depende de Android nem de Compose.
 */
data class EstadoDasJanelas(
    val janelas: List<Janela> = emptyList(),
    val proximoId: Int = 1,
) {
    val ativa: Janela? get() = janelas.lastOrNull { !it.minimizada }

    fun abrir(programa: String, titulo: String, area: Area, argumento: String? = null): EstadoDasJanelas {
        val deitada = area.largura > area.altura
        val largura = (area.largura * if (deitada) 0.7f else 0.94f).coerceAtMost(860f)
        val altura = (area.altura * if (deitada) 0.86f else 0.62f).coerceAtMost(640f)
        val passo = (janelas.size % 5) * 26f
        val folgaX = (area.largura - largura).coerceAtLeast(0f)
        val folgaY = (area.altura - altura).coerceAtLeast(0f)
        val posicao = Retangulo(
            (folgaX / 2 + passo).coerceAtMost(folgaX), (8f + passo).coerceAtMost(folgaY.coerceAtLeast(8f)), largura, altura,
        )
        val nova = Janela(proximoId, programa, titulo, limitar(posicao, area), argumento = argumento)
        return copy(janelas = janelas + nova, proximoId = proximoId + 1)
    }

    fun focar(id: Int): EstadoDasJanelas {
        val alvo = janelas.find { it.id == id } ?: return this
        if (alvo == ativa) return this
        return copy(janelas = janelas - alvo + alvo.copy(minimizada = false))
    }

    fun fechar(id: Int) = copy(janelas = janelas.filterNot { it.id == id })

    fun minimizar(id: Int) = alterar(id) { it.copy(minimizada = true) }

    fun alternarMaximizada(id: Int) = alterar(id) { it.copy(maximizada = !it.maximizada) }.focar(id)

    /** Toque na barra de tarefas: traz para a frente ou, se já estiver na frente, minimiza. */
    fun alternarPelaBarra(id: Int) = if (ativa?.id == id) minimizar(id) else focar(id)

    fun mover(id: Int, dx: Float, dy: Float, area: Area) = alterar(id) {
        if (it.maximizada) it
        else it.copy(posicao = limitar(it.posicao.copy(x = it.posicao.x + dx, y = it.posicao.y + dy), area))
    }

    fun redimensionar(id: Int, dLargura: Float, dAltura: Float, area: Area) = alterar(id) {
        if (it.maximizada) it
        else {
            val p = it.posicao
            it.copy(
                posicao = p.copy(
                    largura = (p.largura + dLargura).entre(LARGURA_MINIMA, area.largura - p.x),
                    altura = (p.altura + dAltura).entre(ALTURA_MINIMA, area.altura - p.y),
                ),
            )
        }
    }

    /** Ocupa a parte da tela indicada. Metades ficam lado a lado na tela deitada e empilhadas na em pé. */
    fun encaixar(id: Int, onde: Encaixe, area: Area): EstadoDasJanelas {
        if (onde == Encaixe.INTEIRA) return alterar(id) { it.copy(maximizada = true) }.focar(id)
        return alterar(id) { it.copy(maximizada = false, posicao = onde.em(area)) }.focar(id)
    }

    fun renomear(id: Int, titulo: String) = alterar(id) { it.copy(titulo = titulo) }

    fun mudarArgumento(id: Int, argumento: String?) = alterar(id) { it.copy(argumento = argumento) }

    fun minimizarTodas() = copy(janelas = janelas.map { it.copy(minimizada = true) })

    /** Percorre todas as janelas, inclusive as minimizadas, sempre trazendo a de trás. */
    fun proxima(): EstadoDasJanelas = janelas.firstOrNull()?.let { if (janelas.size == 1) focar(it.id) else trazer(it) } ?: this

    /** Divide a área entre as janelas visíveis, em faixas na tela em pé e em colunas na deitada. */
    fun organizar(area: Area): EstadoDasJanelas {
        val visiveis = janelas.filter { !it.minimizada }
        if (visiveis.isEmpty()) return this
        val emPe = area.altura >= area.largura
        val extensao = if (emPe) area.altura else area.largura
        val minimo = if (emPe) ALTURA_MINIMA else LARGURA_MINIMA
        // Em tela pequena, só as da frente cabem; as outras ficam minimizadas.
        val cabem = visiveis.takeLast((extensao / minimo).toInt().coerceIn(1, 4))
        val fatia = extensao / cabem.size
        val ids = cabem.map { it.id }.sorted()
        return copy(janelas = janelas.map { j ->
            val n = ids.indexOf(j.id)
            when {
                j.minimizada -> j
                n < 0 -> j.copy(minimizada = true)
                else -> j.copy(
                    maximizada = false,
                    posicao = if (emPe) Retangulo(0f, n * fatia, area.largura, fatia) else Retangulo(n * fatia, 0f, fatia, area.altura),
                )
            }
        })
    }

    private fun trazer(j: Janela) = copy(janelas = janelas - j + j.copy(minimizada = false))

    private fun alterar(id: Int, mudanca: (Janela) -> Janela) =
        copy(janelas = janelas.map { if (it.id == id) mudanca(it) else it })
}

enum class Encaixe {
    INTEIRA, PRIMEIRA_METADE, SEGUNDA_METADE;

    fun em(area: Area): Retangulo {
        val deitada = area.largura > area.altura
        val l = if (deitada) area.largura / 2 else area.largura
        val a = if (deitada) area.altura else area.altura / 2
        return when (this) {
            INTEIRA -> Retangulo(0f, 0f, area.largura, area.altura)
            PRIMEIRA_METADE -> Retangulo(0f, 0f, l, a)
            SEGUNDA_METADE -> if (deitada) Retangulo(l, 0f, l, a) else Retangulo(0f, a, l, a)
        }
    }

    companion object {
        /** O encaixe pedido quando a janela é solta com o ponteiro neste ponto, ou nulo no meio da tela. */
        fun aoSoltarEm(x: Float, y: Float, area: Area): Encaixe? = when {
            area.largura > area.altura -> when {
                x <= BORDA -> PRIMEIRA_METADE
                x >= area.largura - BORDA -> SEGUNDA_METADE
                y <= BORDA / 2 -> INTEIRA
                else -> null
            }
            y <= BORDA / 2 -> INTEIRA
            x <= BORDA -> PRIMEIRA_METADE
            x >= area.largura - BORDA -> SEGUNDA_METADE
            else -> null
        }

        private const val BORDA = 24f
    }
}

/**
 * Onde desenhar a janela nesta área. Não altera a posição guardada: quando o teclado fecha ou a
 * tela volta à orientação anterior, a janela volta ao lugar em que estava.
 */
fun Janela.visivelEm(area: Area): Retangulo =
    if (maximizada) Retangulo(0f, 0f, area.largura, area.altura)
    else {
        val largura = posicao.largura.entre(LARGURA_MINIMA, area.largura)
        val altura = posicao.altura.entre(ALTURA_MINIMA, area.altura)
        val p = limitar(posicao.copy(largura = largura, altura = altura), area)
        // Com o teclado aberto, sobe a janela para o conteúdo não ficar escondido embaixo.
        p.copy(y = p.y.coerceAtMost((area.altura - altura).coerceAtLeast(0f)).coerceAtLeast(0f))
    }

private fun limitar(p: Retangulo, area: Area) = p.copy(
    x = p.x.entre(ALCA_VISIVEL - p.largura, area.largura - ALCA_VISIVEL),
    y = p.y.entre(0f, area.altura - ALTURA_DO_TITULO),
)

/** Como coerceIn, mas aceita um máximo menor que o mínimo, o que ocorre em telas muito pequenas. */
private fun Float.entre(minimo: Float, maximo: Float) = coerceAtMost(maximo).coerceAtLeast(minimo)
