package xos.nucleo

/** Memória virtual do aparelho: arquivo de troca e zram. Usa o armazenamento ou compressão, nunca é RAM a mais. */
data class MemoriaVirtual(val total: Long, val livre: Long)

/** Lê `/proc/meminfo`. Nulo se o aparelho não informar ou não usar memória virtual. */
fun interpretarMemoriaVirtual(meminfo: String): MemoriaVirtual? {
    fun campo(nome: String) = meminfo.lineSequence().firstOrNull { it.startsWith("$nome:") }
        ?.substringAfter(':')?.trim()?.removeSuffix("kB")?.trim()?.toLongOrNull()?.times(1024)
    val total = campo("SwapTotal")?.takeIf { it > 0 } ?: return null
    return MemoriaVirtual(total, (campo("SwapFree") ?: return null).coerceIn(0, total))
}
