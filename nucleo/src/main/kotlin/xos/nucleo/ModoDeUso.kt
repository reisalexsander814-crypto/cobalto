package xos.nucleo

/**
 * O que o X-OS faz com os próprios recursos. Nenhum modo muda CPU, GPU ou RAM do aparelho.
 * [paginasEmEspera] é quantas páginas escondidas do navegador continuam carregadas.
 */
enum class ModoDeUso(
    val titulo: String, val descricao: String,
    val animacoes: Boolean, val sombras: Boolean, val intervaloMs: Long, val paginasEmEspera: Int, val limitarTela: Boolean,
) {
    ECONOMICO("Econômico", "Sem animações nem sombras, tela a 60 Hz, leituras a cada 5 s e uma página do navegador em espera", false, false, 5_000, 1, true),
    EQUILIBRADO("Equilibrado", "Interface completa e até seis páginas do navegador em espera", true, true, 2_000, 6, false),
    DESEMPENHO("Desempenho", "Mantém todas as páginas carregadas até o Android pedir memória e pede ritmo constante, se o aparelho aceitar", true, true, 1_000, Int.MAX_VALUE, false),
}
