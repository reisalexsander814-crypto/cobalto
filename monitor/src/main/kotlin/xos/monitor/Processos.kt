package xos.monitor

import android.os.Process
import android.system.Os
import android.system.OsConstants
import xos.nucleo.descreverEstado
import xos.nucleo.interpretarStat
import java.io.File

data class Processo(
    val pid: Int,
    val nome: String,
    val estado: String,
    val memoria: Long,
    val segundosDeCpu: Long,
    val principal: Boolean,
)

/**
 * Processos do próprio X-OS, lidos de /proc. O Android esconde os de outros aplicativos, e o X-OS
 * não tenta contornar isso.
 */
class GerenciadorDeProcessos {
    private val pagina = Os.sysconf(OsConstants._SC_PAGESIZE)
    private val ticks = Os.sysconf(OsConstants._SC_CLK_TCK).coerceAtLeast(1)

    fun listar(): List<Processo> = File("/proc").listFiles().orEmpty()
        .filter { it.name.all(Char::isDigit) }
        .mapNotNull { pasta ->
            runCatching {
                if (Os.stat(pasta.path).st_uid != Process.myUid()) return@runCatching null
                val s = interpretarStat(File(pasta, "stat").readText()) ?: return@runCatching null
                val comando = File(pasta, "cmdline").readText().split('\u0000')
                    .filter { it.isNotEmpty() }.joinToString(" ")
                Processo(
                    pid = s.pid,
                    nome = comando.ifEmpty { s.nome },
                    estado = descreverEstado(s.estado),
                    memoria = s.paginasResidentes * pagina,
                    segundosDeCpu = s.ticksDeCpu / ticks,
                    principal = s.pid == Process.myPid(),
                )
            }.getOrNull()
        }
        .sortedWith(compareByDescending<Processo> { it.principal }.thenBy { it.pid })

    /** Só encerra processos que o X-OS abriu, nunca o próprio aplicativo. */
    fun encerrar(pid: Int): Boolean {
        val alvo = listar().find { it.pid == pid } ?: return false
        if (alvo.principal) return false
        Process.killProcess(pid)
        return true
    }
}
