package xos.terminal

import android.graphics.Typeface
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.KeyHandler
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

private const val FUNDO = 0xFF0B0F16.toInt()

/** Mostra uma sessão e uma fileira com as teclas que o teclado do celular não tem. */
@Composable
fun TelaDoTerminal(sessao: SessaoDeTerminal, tamanhoDaFonte: Int, modifier: Modifier = Modifier) {
    var ctrl by remember { mutableStateOf(false) }
    val tamanhoPx = with(LocalDensity.current) { tamanhoDaFonte.sp.roundToPx() }
    val cliente = remember { ClienteDaTela(lerCtrl = { ctrl }, soltarCtrl = { ctrl = false }) }

    Column(modifier) {
        AndroidView(
            factory = { contexto ->
                TerminalView(contexto, null).apply {
                    cliente.tela = this
                    setTerminalViewClient(cliente)
                    setTextSize(tamanhoPx)
                    setTypeface(Typeface.MONOSPACE)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    // O emulador só pinta fundos que os programas pedem; o texto padrão é claro.
                    setBackgroundColor(FUNDO)
                    contentDescription = "Terminal"
                    attachSession(sessao.sessao)
                    sessao.aoMudar = { onScreenUpdated() }
                    tag = tamanhoPx
                }
            },
            update = {
                if (it.tag != tamanhoPx) {
                    it.setTextSize(tamanhoPx)
                    it.tag = tamanhoPx
                }
            },
            onRelease = { sessao.aoMudar = null },
            // O desenho do terminal não pode vazar para fora da janela.
            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(horizontal = 4.dp),
        )
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)
                .horizontalScroll(rememberScrollState()),
        ) {
            Tecla("Teclado") { cliente.abrirTeclado() }
            Tecla("ESC") { sessao.escrever("\u001b") }
            Tecla("TAB") { sessao.escrever("\t") }
            Tecla("CTRL", ligada = ctrl) { ctrl = !ctrl }
            Tecla("^C") { sessao.escrever("\u0003") }
            Tecla("←") { sessao.tecla(KeyEvent.KEYCODE_DPAD_LEFT) }
            Tecla("↑") { sessao.tecla(KeyEvent.KEYCODE_DPAD_UP) }
            Tecla("↓") { sessao.tecla(KeyEvent.KEYCODE_DPAD_DOWN) }
            Tecla("→") { sessao.tecla(KeyEvent.KEYCODE_DPAD_RIGHT) }
            listOf("/", "-", "|", "~").forEach { s -> Tecla(s) { sessao.escrever(s) } }
        }
    }
}

/** As setas mudam de código conforme o programa em execução; o emulador sabe qual usar. */
private fun SessaoDeTerminal.tecla(codigo: Int) {
    val e = sessao.emulator ?: return
    KeyHandler.getCode(codigo, 0, e.isCursorKeysApplicationMode, e.isKeypadApplicationMode)?.let(::escrever)
}

@Composable
private fun Tecla(rotulo: String, ligada: Boolean = false, aoTocar: () -> Unit) {
    Box(
        Modifier
            .background(if (ligada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = aoTocar)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            rotulo,
            color = if (ligada) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private class ClienteDaTela(
    private val lerCtrl: () -> Boolean,
    private val soltarCtrl: () -> Unit,
) : TerminalViewClient {
    var tela: TerminalView? = null

    fun abrirTeclado() {
        val t = tela ?: return
        t.requestFocus()
        t.context.getSystemService(InputMethodManager::class.java).showSoftInput(t, 0)
    }

    override fun onScale(scale: Float) = 1f
    override fun onSingleTapUp(e: MotionEvent?) = abrirTeclado()
    override fun shouldBackButtonBeMappedToEscape() = false
    override fun shouldEnforceCharBasedInput() = true
    override fun shouldUseCtrlSpaceWorkaround() = false
    override fun isTerminalViewSelected() = true
    override fun copyModeChanged(copyMode: Boolean) = Unit
    override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?) = false
    override fun onKeyUp(keyCode: Int, e: KeyEvent?) = false
    override fun onLongPress(event: MotionEvent?) = false
    override fun readControlKey() = lerCtrl()
    override fun readAltKey() = false
    override fun readShiftKey() = false
    override fun readFnKey() = false

    /** CTRL vale para a próxima letra só, como uma tecla de fixação. */
    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean {
        if (lerCtrl()) soltarCtrl()
        return false
    }

    override fun onEmulatorSet() = Unit
    override fun logError(tag: String?, message: String?) { Log.e(tag, message.orEmpty()) }
    override fun logWarn(tag: String?, message: String?) { Log.w(tag, message.orEmpty()) }
    override fun logInfo(tag: String?, message: String?) = Unit
    override fun logDebug(tag: String?, message: String?) = Unit
    override fun logVerbose(tag: String?, message: String?) = Unit
    override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) { Log.e(tag, message, e) }
    override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag, "", e) }
}
