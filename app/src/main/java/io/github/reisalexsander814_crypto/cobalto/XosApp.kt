package io.github.reisalexsander814_crypto.cobalto

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Process
import android.os.SystemClock
import xos.nucleo.Historico
import xos.nucleo.Nivel
import java.io.File

class XosApp : Application() {
    lateinit var historico: Historico
        private set

    private var aberturaMedida = false

    /** Só a primeira tela do processo conta: depois disso, o X-OS já estava na memória. */
    fun medirAbertura(): Long? {
        if (aberturaMedida) return null
        aberturaMedida = true
        return SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
    }

    override fun onCreate() {
        super.onCreate()
        historico = Historico(File(filesDir, "historico.log"))
        registrarFalhas()
        registrarEncerramentosAnteriores()
    }

    /** Anota a falha antes de o Android fechar o aplicativo. */
    private fun registrarFalhas() {
        val padrao = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { linha, erro ->
            val onde = erro.stackTrace.firstOrNull { it.className.startsWith(packageName) || it.className.startsWith("xos.") }
            historico.registrar(Nivel.ERRO, "Sistema", "Falha: $erro" + (onde?.let { " em $it" } ?: ""))
            padrao?.uncaughtException(linha, erro)
        }
    }

    /** O próprio Android guarda por que o X-OS foi encerrado; aqui só entram casos anormais e novos. */
    private fun registrarEncerramentosAnteriores() {
        val memoria = getSharedPreferences("diagnostico", MODE_PRIVATE)
        val ultimo = memoria.getLong("ultimoEncerramento", 0)
        val novos = runCatching {
            getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(packageName, 0, 10)
                .filter { it.timestamp > ultimo }
        }.getOrDefault(emptyList())
        if (novos.isEmpty()) return
        novos.sortedBy { it.timestamp }.forEach { saida ->
            descrever(saida.reason)?.let { historico.registrar(Nivel.AVISO, "Diagnóstico", it) }
        }
        memoria.edit().putLong("ultimoEncerramento", novos.maxOf { it.timestamp }).apply()
    }

    private fun descrever(motivo: Int): String? = when (motivo) {
        ApplicationExitInfo.REASON_LOW_MEMORY -> "Na vez anterior, o Android fechou o X-OS por falta de memória"
        ApplicationExitInfo.REASON_ANR -> "Na vez anterior, o X-OS parou de responder"
        ApplicationExitInfo.REASON_CRASH -> "Na vez anterior, o X-OS fechou por uma falha"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Na vez anterior, o X-OS fechou por uma falha em código nativo"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Na vez anterior, o Android fechou o X-OS por uso excessivo de recursos"
        else -> null
    }
}
