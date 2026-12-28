package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Fundo(val titulo: String) { MALHA("Malha"), ONDAS("Ondas"), LISO("Liso"), FOTO("Foto") }

/** Preferências guardadas no aparelho. Cada uma avisa a tela quando muda. */
class Configuracoes(contexto: Context) {
    private val dados = contexto.getSharedPreferences("configuracoes", Context.MODE_PRIVATE)

    var fonteDoTerminal: Int by Preferencia({ getInt("fonteDoTerminal", 12).coerceIn(FONTES) }) {
        putInt("fonteDoTerminal", it.coerceIn(FONTES))
    }
    var manterTelaLigada by Preferencia({ getBoolean("manterTelaLigada", false) }) { putBoolean("manterTelaLigada", it) }
    var mostrarPainel by Preferencia({ getBoolean("mostrarPainel", true) }) { putBoolean("mostrarPainel", it) }
    var modo by Preferencia({ enumDe(getString("modo", null), Modo.SISTEMA) }) { putString("modo", it.name) }
    var destaque by Preferencia({ enumDe(getString("destaque", null), Destaque.COBALTO) }) { putString("destaque", it.name) }
    var fundo by Preferencia({ enumDe(getString("fundo", null), Fundo.MALHA) }) { putString("fundo", it.name) }

    /** Muda quando a pessoa troca a foto, para a tela carregar a nova. */
    var versaoDaFoto by Preferencia({ getInt("versaoDaFoto", 0) }) { putInt("versaoDaFoto", it) }

    /** Ícones da área de trabalho, na ordem: programas do X-OS ou "pacote/atividade" do Android. */
    var favoritos: List<String> by Preferencia({
        getString("favoritos", null)?.split('\n')?.filter { it.isNotEmpty() } ?: FAVORITOS_INICIAIS
    }) { putString("favoritos", it.joinToString("\n")) }

    private inner class Preferencia<T>(
        ler: SharedPreferences.() -> T,
        private val gravar: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Any?, T> {
        private val estado: MutableState<T> = mutableStateOf(dados.ler())
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = estado.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            estado.value = value
            dados.edit().apply { gravar(value) }.apply()
        }
    }

    companion object {
        val FONTES = 8..24
        private val FAVORITOS_INICIAIS = listOf(
            Programa.TERMINAL, Programa.ARQUIVOS, Programa.NAVEGADOR, Programa.EDITOR,
            Programa.CALCULADORA, Programa.MONITOR, Programa.APLICATIVOS, Programa.CONFIGURACOES,
        ).map { it.name }

        private inline fun <reified E : Enum<E>> enumDe(nome: String?, padrao: E): E =
            enumValues<E>().find { it.name == nome } ?: padrao
    }
}
