package io.github.reisalexsander814_crypto.cobalto

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.text.format.Formatter

/** Valor lido do aparelho, sempre com a origem do dado. */
data class Dado(val nome: String, val valor: String, val origem: String)

fun lerAparelho(contexto: Context): List<Dado> {
    val memoria = ActivityManager.MemoryInfo()
    contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(memoria)
    return listOf(
        Dado("Aparelho", "${Build.MANUFACTURER} ${Build.MODEL}", "Build.MODEL"),
        Dado("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", "Build.VERSION"),
        Dado("Versão do sistema", Build.DISPLAY, "Build.DISPLAY"),
        Dado("Correção de segurança", Build.VERSION.SECURITY_PATCH, "Build.VERSION.SECURITY_PATCH"),
        Dado("Arquitetura", Build.SUPPORTED_ABIS.joinToString(), "Build.SUPPORTED_ABIS"),
        Dado("Núcleos disponíveis", Runtime.getRuntime().availableProcessors().toString(), "Runtime"),
        Dado("Memória total", Formatter.formatFileSize(contexto, memoria.totalMem), "ActivityManager"),
    )
}
