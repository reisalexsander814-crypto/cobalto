package xos.nucleo

enum class Situacao { NAO_INSTALADO, FALTA_PERMISSAO, PRONTO }

/**
 * Outro programa que o X-OS sabe usar, como o Termux ou o X_os.1. Cada sistema terá os seus:
 * o núcleo só conhece este contrato, e quem fala com o Android fica no aplicativo.
 */
interface AmbienteExterno {
    val nome: String
    fun situacao(): Situacao
}

data class Comando(val programa: String, val argumentos: List<String> = emptyList(), val entrada: String? = null)

/** [falha] existe quando o comando nem chegou a rodar. [cortada] avisa que a saída não veio inteira. */
data class ResultadoDoComando(val saida: String, val erro: String, val codigo: Int?, val falha: String? = null, val cortada: Boolean = false)

interface AmbienteDeComandos : AmbienteExterno {
    /** Nunca lança exceção por causa do comando: qualquer problema volta no resultado. */
    suspend fun executar(comando: Comando): ResultadoDoComando
}
