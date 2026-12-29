package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.os.PowerManager
import android.view.InputDevice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import xos.monitor.MonitorDeHardware
import xos.nucleo.Compatibilidade
import xos.nucleo.Medida

data class Partida(val antes: Medida, val depois: Medida)

/** O que a pessoa anotou sobre um jogo e as últimas partidas medidas. */
data class PerfilDeJogo(val ajustes: String = "", val resultado: Compatibilidade = Compatibilidade.NAO_TESTADO, val liberarMemoria: Boolean = true, val partidas: List<Partida> = emptyList())

/**
 * Biblioteca de jogos do celular. O X-OS só abre o jogo e mede o aparelho antes e depois: não lê, não
 * modifica e não toca em nada dentro do jogo, porque isso pode banir a conta da pessoa.
 */
class Jogos(private val contexto: Context) {
    private val dados = contexto.getSharedPreferences("jogos", Context.MODE_PRIVATE)
    private val monitor = MonitorDeHardware(contexto)

    /** Pacote do jogo aberto por aqui, esperando a volta para medir de novo. */
    private var aberto: Pair<String, Medida>? = null

    /** Muda a cada anotação ou partida, para as telas relerem. */
    var versao by mutableStateOf(0)
        private set

    fun perfil(pacote: String): PerfilDeJogo {
        val o = runCatching { JSONObject(dados.getString(pacote, null) ?: "{}") }.getOrDefault(JSONObject())
        val partidas = o.optJSONArray("partidas") ?: JSONArray()
        return PerfilDeJogo(
            o.optString("ajustes"), Compatibilidade.entries.find { it.name == o.optString("resultado") } ?: Compatibilidade.NAO_TESTADO,
            o.optBoolean("liberar", true),
            (0 until partidas.length()).mapNotNull { i ->
                val p = partidas.optJSONObject(i) ?: return@mapNotNull null
                Partida(Medida.ler(p.optString("a")) ?: return@mapNotNull null, Medida.ler(p.optString("d")) ?: return@mapNotNull null)
            },
        )
    }

    fun guardar(pacote: String, p: PerfilDeJogo) {
        val partidas = JSONArray(p.partidas.take(LIMITE_DE_PARTIDAS).map { JSONObject().put("a", it.antes.gravar()).put("d", it.depois.gravar()) })
        dados.edit().putString(
            pacote, JSONObject().put("ajustes", p.ajustes).put("resultado", p.resultado.name).put("liberar", p.liberarMemoria).put("partidas", partidas).toString(),
        ).apply()
        versao++
    }

    fun reler() { versao++ }

    fun aoAbrir(pacote: String) { aberto = pacote to monitor.medir() }

    /** Chamado quando o X-OS volta à frente. Devolve o pacote se havia uma partida para fechar. */
    fun aoVoltar(): String? {
        val (pacote, antes) = aberto ?: return null
        aberto = null
        val depois = monitor.medir()
        if (depois.em - antes.em < MENOR_PARTIDA_MS) return null
        guardar(pacote, perfil(pacote).let { it.copy(partidas = listOf(Partida(antes, depois)) + it.partidas) })
        return pacote
    }

    fun medir(): Medida = monitor.medir()
    fun economiaLigada(): Boolean = contexto.getSystemService(PowerManager::class.java).isPowerSaveMode
    fun espacoLivre(): Long = contexto.filesDir.usableSpace

    /** Controles ligados agora, por Bluetooth ou cabo. */
    fun controles(): List<String> = InputDevice.getDeviceIds().toList().mapNotNull(InputDevice::getDevice).filter {
        !it.isVirtual && (it.supportsSource(InputDevice.SOURCE_GAMEPAD) || it.supportsSource(InputDevice.SOURCE_JOYSTICK))
    }.map { it.name }.distinct()

    private companion object {
        const val LIMITE_DE_PARTIDAS = 10
        /** Menos que isto é abrir e desistir, não uma partida. */
        const val MENOR_PARTIDA_MS = 60_000L
    }
}
