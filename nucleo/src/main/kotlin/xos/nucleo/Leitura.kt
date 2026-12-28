package xos.nucleo

/**
 * Uma informação do aparelho. Ou é um valor real com a origem, ou é uma ausência com o motivo.
 * Não existe terceira opção: nenhum módulo pode mostrar um número sem dizer de onde veio.
 */
sealed interface Leitura {
    val nome: String
    val origem: String

    /**
     * [fracao] vai de 0 a 1 e só existe quando o valor tem um máximo conhecido.
     * [estimativa] marca cálculos do Android ou do X-OS que não são medidas diretas.
     */
    data class Disponivel(
        override val nome: String,
        val valor: String,
        override val origem: String,
        val fracao: Float? = null,
        val estimativa: Boolean = false,
    ) : Leitura

    data class Indisponivel(
        override val nome: String,
        val motivo: String,
        override val origem: String,
    ) : Leitura
}

data class GrupoDeLeituras(val titulo: String, val leituras: List<Leitura>)

/**
 * Lê um valor sem deixar a falha escapar. Retornar nulo ou lançar exceção vira
 * [Leitura.Indisponivel], assim uma leitura quebrada não derruba as outras.
 */
inline fun ler(
    nome: String,
    origem: String,
    semValor: String = "O aparelho não informou este dado",
    bloco: () -> Leitura.Disponivel?,
): Leitura = try {
    bloco() ?: Leitura.Indisponivel(nome, semValor, origem)
} catch (e: Exception) {
    Leitura.Indisponivel(nome, "Falha ao ler: ${e.message ?: e.javaClass.simpleName}", origem)
}
