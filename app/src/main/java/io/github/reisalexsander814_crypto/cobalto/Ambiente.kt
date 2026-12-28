package io.github.reisalexsander814_crypto.cobalto

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

enum class Tela(val titulo: String, val descricao: String, val situacao: String?) {
    INICIO("Área de trabalho", "", null),
    APARELHO("Aparelho", "Versões e recursos reais deste celular", null),
    TERMINAL("Terminal", "Shell real do Android", "Chega na etapa 3"),
    MONITOR("Monitor", "Memória, bateria e temperatura", "Chega na etapa 4"),
    PROCESSOS("Processos", "O que o Cobalto está executando", "Chega na etapa 2"),
}

@Composable
fun Ambiente(aoSair: () -> Unit) {
    var tela by rememberSaveable { mutableStateOf(Tela.INICIO) }
    BackHandler(enabled = tela != Tela.INICIO) { tela = Tela.INICIO }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        // A barra fica fora das telas: nenhuma delas consegue esconder o botão de saída.
        Barra(tela, aoVoltar = { tela = Tela.INICIO }, aoSair = aoSair)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        when (tela) {
            Tela.INICIO -> Inicio(aoAbrir = { tela = it })
            Tela.APARELHO -> Aparelho()
            else -> EmDesenvolvimento(tela)
        }
    }
}

@Composable
private fun Barra(tela: Tela, aoVoltar: () -> Unit, aoSair: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tela != Tela.INICIO) TextButton(onClick = aoVoltar) { Text("Voltar") }
        Text(
            if (tela == Tela.INICIO) "Cobalto" else tela.titulo,
            Modifier.weight(1f).padding(start = 8.dp),
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleLarge,
        )
        Button(
            onClick = aoSair,
            modifier = Modifier.heightIn(min = 48.dp).testTag("sair"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) { Text("Sair") }
    }
}

@Composable
private fun Inicio(aoAbrir: (Tela) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(Tela.entries.filter { it != Tela.INICIO }) { item ->
            Surface(
                onClick = { aoAbrir(item) },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    Modifier.heightIn(min = 132.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(item.titulo, style = MaterialTheme.typography.titleMedium)
                    Text(
                        item.descricao,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    item.situacao?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Aparelho() {
    val contexto = LocalContext.current
    val dados = remember { lerAparelho(contexto) }
    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(dados) { dado ->
            Column {
                Text(
                    dado.nome,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    dado.valor,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Origem: ${dado.origem}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun EmDesenvolvimento(tela: Tela) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Ainda não funciona",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            "${tela.titulo}: ${tela.situacao?.lowercase()}.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
