package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class Endereco(val titulo: String, val url: String)

/** Favoritos e histórico do navegador, só neste aparelho. */
class DadosDoNavegador(contexto: Context) {
    private val dados = contexto.getSharedPreferences("navegador", Context.MODE_PRIVATE)
    var favoritos by mutableStateOf(ler("favoritos"))
        private set

    /** Do mais novo para o mais antigo, sem repetir endereços. */
    var historico by mutableStateOf(ler("historico"))
        private set

    fun reler() {
        favoritos = ler("favoritos")
        historico = ler("historico")
    }

    fun alternarFavorito(e: Endereco) {
        favoritos = if (favoritos.any { it.url == e.url }) favoritos.filterNot { it.url == e.url } else favoritos + e
        gravar("favoritos", favoritos)
    }

    fun visitar(titulo: String, url: String) {
        if (!url.startsWith("http")) return
        val e = Endereco(titulo.ifBlank { url }, url)
        if (historico.firstOrNull() == e) return
        historico = (listOf(e) + historico.filterNot { it.url == url }).take(100)
        gravar("historico", historico)
    }

    fun limparHistorico() {
        historico = emptyList()
        dados.edit().remove("historico").apply()
    }

    private fun ler(chave: String): List<Endereco> = runCatching {
        val lista = JSONArray(dados.getString(chave, "[]"))
        List(lista.length()) { lista.getJSONObject(it).let { o -> Endereco(o.getString("t"), o.getString("u")) } }
    }.getOrDefault(emptyList())

    private fun gravar(chave: String, lista: List<Endereco>) {
        val json = JSONArray(lista.map { JSONObject().put("t", it.titulo).put("u", it.url) })
        dados.edit().putString(chave, json.toString()).apply()
    }
}
