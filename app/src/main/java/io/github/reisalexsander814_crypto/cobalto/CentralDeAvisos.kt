package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue

/** Avisos do X-OS, do mais novo para o mais antigo. Não são as notificações do Android. */
class CentralDeAvisos {
    val lista = mutableStateListOf<Aviso>()
    var novos by mutableIntStateOf(0)
        private set
    private var proximo = 1

    fun avisar(titulo: String, texto: String, aoTocar: (() -> Unit)? = null) {
        lista.add(0, Aviso(proximo++, titulo, texto, System.currentTimeMillis(), aoTocar))
        if (lista.size > LIMITE) lista.removeAt(lista.lastIndex)
        novos++
    }

    fun marcarVistos() { novos = 0 }

    private companion object { const val LIMITE = 50 }
}
