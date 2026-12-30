package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.monitor.MonitorDeHardware
import xos.nucleo.Avaliacao
import xos.nucleo.FichaDoAparelho
import xos.nucleo.GrupoDeLeituras
import xos.nucleo.avaliar

data class Analise(val em: Long, val ficha: FichaDoAparelho, val notas: List<Avaliacao>, val leituras: List<GrupoDeLeituras>)

/** Análise do aparelho: roda sozinha na primeira abertura e depois só quando a pessoa pede. */
class Diagnostico(contexto: Context, private val escopo: CoroutineScope) {
    private val dados = contexto.getSharedPreferences("analise", Context.MODE_PRIVATE)
    private val monitor = MonitorDeHardware(contexto)
    var atual by mutableStateOf<Analise?>(null)
        private set
    var analisando by mutableStateOf(false)
        private set
    val jaFeito: Boolean get() = dados.contains("feita")

    fun analisar(aoTerminar: () -> Unit = {}) {
        if (analisando) return
        analisando = true
        escopo.launch {
            try {
                atual = withContext(Dispatchers.IO) { ler() }
                dados.edit().putLong("feita", System.currentTimeMillis()).apply()
                aoTerminar()
            } finally {
                analisando = false
            }
        }
    }

    private fun ler(): Analise = monitor.ficha().let { Analise(System.currentTimeMillis(), it, avaliar(it), monitor.lerTudo()) }

    /** Para o relatório. Chamar fora da linha principal. */
    fun resumo(): List<String> = listOf("\nCAPACIDADE (estimativa do X-OS)") + (atual ?: ler()).notas.map { "- ${it.uso.titulo}: ${it.nota.titulo}. ${it.motivos.joinToString("; ")}" }
}
