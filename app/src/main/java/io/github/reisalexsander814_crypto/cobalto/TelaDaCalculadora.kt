package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import xos.nucleo.ErroDeCalculo
import xos.nucleo.calcular
import xos.nucleo.formatarResultado

private val TECLAS = listOf(
    listOf("C", "(", ")", "⌫"),
    listOf("√", "^", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "-"),
    listOf("1", "2", "3", "+"),
    listOf("0", ",", "="),
)

@Composable
fun TelaDaCalculadora() {
    var conta by rememberSaveable { mutableStateOf("") }
    var mensagem by rememberSaveable { mutableStateOf<String?>(null) }
    val previa = runCatching { formatarResultado(calcular(conta)) }.getOrNull()
    val cores = MaterialTheme.colorScheme

    fun tocar(t: String) {
        mensagem = null
        when (t) {
            "C" -> conta = ""
            "⌫" -> conta = conta.dropLast(1)
            "=" -> try {
                conta = formatarResultado(calcular(conta))
            } catch (e: ErroDeCalculo) {
                mensagem = e.message
            }
            else -> if (conta.length < 200) conta += t
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // As teclas crescem com a janela, mas nunca ficam pequenas demais para o dedo: aí a tela rola.
        val altura = ((maxHeight - 134.dp) / TECLAS.size).coerceAtLeast(44.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                conta.ifEmpty { "0" },
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), reverseScrolling = true).testTag("conta"),
                color = cores.onSurface, maxLines = 1, style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                mensagem ?: previa?.takeIf { it != conta }?.let { "= $it" } ?: "",
                Modifier.fillMaxWidth().testTag("resultado"),
                color = if (mensagem != null) cores.error else cores.onSurfaceVariant,
                maxLines = 1, style = MaterialTheme.typography.titleMedium,
            )
            TECLAS.forEach { linha ->
                Row(Modifier.height(altura).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    linha.forEach { t ->
                        val igual = t == "="
                        val numero = t[0].isDigit() || t == ","
                        Box(
                            Modifier.weight(if (igual) 2.12f else 1f).fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (igual) cores.primary else if (numero) cores.surfaceVariant else cores.secondaryContainer)
                                .clickable { tocar(t) }
                                .testTag("tecla-$t"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                t, color = if (igual) cores.onPrimary else if (numero) cores.onSurface else cores.onSecondaryContainer,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
