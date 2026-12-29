package io.github.reisalexsander814_crypto.cobalto

import android.content.SharedPreferences
import org.json.JSONObject
import java.io.IOException

/** Preferências em JSON, com o tipo de cada valor, para o backup devolver exatamente o que havia. */
fun exportarPreferencias(p: SharedPreferences): String = JSONObject().apply {
    p.all.toSortedMap().forEach { (chave, v) ->
        val tipo = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"; else -> return@forEach }
        put(chave, JSONObject().put(tipo, if (v is Float) v.toDouble() else v))
    }
}.toString(1)

/**
 * Troca o conteúdo de [p] pelo de [json]. Se [conferir] falhar, por exemplo porque um valor veio com
 * o tipo errado, tudo volta a ser como era: um backup ruim não pode impedir o X-OS de abrir.
 */
fun importarPreferencias(p: SharedPreferences, json: String, conferir: () -> Unit) {
    val antes = exportarPreferencias(p)
    try {
        gravar(p, json)
        conferir()
    } catch (e: Exception) {
        gravar(p, antes)
        conferir()
        throw IOException("As configurações do backup não puderam ser lidas", e)
    }
}

private fun gravar(p: SharedPreferences, json: String) {
    val dados = JSONObject(json)
    val e = p.edit().clear()
    dados.keys().forEach { chave ->
        val o = dados.getJSONObject(chave)
        when (val tipo = o.keys().next()) {
            "b" -> e.putBoolean(chave, o.getBoolean(tipo))
            "i" -> e.putInt(chave, o.getInt(tipo))
            "l" -> e.putLong(chave, o.getLong(tipo))
            "f" -> e.putFloat(chave, o.getDouble(tipo).toFloat())
            "s" -> e.putString(chave, o.getString(tipo))
        }
    }
    e.commit()
}
