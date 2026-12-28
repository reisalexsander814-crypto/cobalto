package io.github.reisalexsander814_crypto.cobalto

import android.widget.FrameLayout
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import xos.nucleo.enderecoOuPesquisa

@Composable
fun TelaDoNavegador(aba: AbaDoNavegador) {
    val atividade = LocalActivity.current ?: return
    val foco = LocalFocusManager.current
    var digitando by remember { mutableStateOf(false) }
    var endereco by remember { mutableStateOf(aba.url) }
    LaunchedEffect(aba.url, digitando) { if (!digitando) endereco = aba.url }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (aba.podeVoltar) BotaoDeIcone(R.drawable.ic_esquerda, "Voltar", "pagina-voltar", aoTocar = aba::voltar)
            if (aba.podeAvancar) BotaoDeIcone(R.drawable.ic_avancar, "Avançar", "pagina-avancar", aoTocar = aba::avancar)
            OutlinedTextField(
                endereco, { endereco = it },
                Modifier.weight(1f).padding(6.dp).onFocusChanged { digitando = it.isFocused }.testTag("endereco"),
                placeholder = { Text("Endereço ou pesquisa") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { aba.ir(enderecoOuPesquisa(endereco)); foco.clearFocus() }),
            )
            BotaoDeIcone(R.drawable.ic_recarregar, "Recarregar", "pagina-recarregar", aoTocar = aba::recarregar)
        }
        if (aba.progresso < 100) LinearProgressIndicator(progress = { aba.progresso / 100f }, Modifier.fillMaxWidth())
        aba.erro?.let { Aviso(it) }
        if (aba.caiu) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(aba::recarregar) { Text("Recarregar a página") }
            }
        } else {
            key(aba, aba.versao) {
                AndroidView(
                    factory = { FrameLayout(it).apply { addView(aba.visualizacao(atividade)) } },
                    onRelease = { it.removeAllViews() },
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds().testTag("pagina"),
                )
            }
        }
    }
}
