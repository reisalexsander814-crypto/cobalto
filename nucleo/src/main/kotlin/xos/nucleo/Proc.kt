package xos.nucleo

/** Campos de /proc/[pid]/stat que o X-OS usa. */
data class EstadoDeProcesso(
    val pid: Int,
    val nome: String,
    val estado: Char,
    val pai: Int,
    val ticksDeCpu: Long,
    val paginasResidentes: Long,
)

/**
 * Interpreta uma linha de /proc/[pid]/stat. O nome fica entre parênteses e pode conter espaços e
 * parênteses, por isso a divisão começa depois do último ')'.
 */
fun interpretarStat(linha: String): EstadoDeProcesso? {
    val abre = linha.indexOf('(')
    val fecha = linha.lastIndexOf(')')
    if (abre < 0 || fecha < abre) return null
    val pid = linha.substring(0, abre).trim().toIntOrNull() ?: return null
    val campos = linha.substring(fecha + 1).trim().split(' ')
    if (campos.size < 22) return null
    return EstadoDeProcesso(
        pid = pid,
        nome = linha.substring(abre + 1, fecha),
        estado = campos[0].firstOrNull() ?: return null,
        pai = campos[1].toIntOrNull() ?: return null,
        ticksDeCpu = (campos[11].toLongOrNull() ?: return null) + (campos[12].toLongOrNull() ?: return null),
        paginasResidentes = campos[21].toLongOrNull() ?: return null,
    )
}

fun descreverEstado(estado: Char): String = when (estado) {
    'R' -> "executando"
    'S' -> "em espera"
    'D' -> "aguardando disco"
    'T', 't' -> "parado"
    'Z' -> "encerrado, aguardando limpeza"
    else -> "estado $estado"
}

/** Tempo acumulado de todos os núcleos, da primeira linha de /proc/stat. */
data class TempoDeCpu(val total: Long, val ocioso: Long) {
    /** Fração em uso entre duas amostras, ou nulo se ainda não há intervalo para medir. */
    fun usoDesde(antes: TempoDeCpu?): Float? {
        if (antes == null || total <= antes.total) return null
        return (1f - (ocioso - antes.ocioso).toFloat() / (total - antes.total)).coerceIn(0f, 1f)
    }
}

fun interpretarTempoDeCpu(linha: String): TempoDeCpu? {
    val p = linha.trim().split(Regex("\\s+"))
    if (p.firstOrNull() != "cpu" || p.size < 6) return null
    // guest e guest_nice (a partir do 9º valor) já estão somados em user e nice.
    val v = p.drop(1).take(8).map { it.toLongOrNull() ?: return null }
    return TempoDeCpu(v.sum(), v[3] + v[4])
}
