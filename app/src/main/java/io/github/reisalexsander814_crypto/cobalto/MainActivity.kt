package io.github.reisalexsander814_crypto.cobalto

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xos.nucleo.ModoDeUso
import xos.nucleo.Nivel

class MainActivity : ComponentActivity() {

    val sistema: Sistema by viewModels()
    private var saindoDesde = 0L
    private val ritmoConstante by lazy { getSystemService(PowerManager::class.java).isSustainedPerformanceModeSupported }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ocultarBarras()
        setContent {
            val c = sistema.configuracoes
            val manterLigada = c.manterTelaLigada
            SideEffect {
                if (manterLigada) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val brilho = c.brilho
            val orientacao = c.orientacao
            SideEffect {
                // Vale só para esta janela: ao sair, o Android volta ao brilho e à rotação da pessoa.
                window.attributes = window.attributes.apply {
                    screenBrightness = if (brilho < 0) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brilho.coerceIn(0.02f, 1f)
                }
                requestedOrientation = when (orientacao) {
                    Orientacao.AUTOMATICA -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    Orientacao.DEITADA -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    Orientacao.EM_PE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
            }
            val modoDeUso = c.modoDeUso
            LaunchedEffect(modoDeUso) {
                window.attributes = window.attributes.apply { preferredRefreshRate = if (modoDeUso.limitarTela) 60f else 0f }
                if (ritmoConstante) window.setSustainedPerformanceMode(modoDeUso == ModoDeUso.DESEMPENHO)
                sistema.limitarPaginas()
            }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                (application as XosApp).medirAbertura()?.let { sistema.tempoDeAberturaMs = it }
            }
            CobaltoTheme(c.modo, c.destaque) { Desktop(sistema, aoSair = ::sair) }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var voltas = 0
                while (true) {
                    delay(3_000)
                    sistema.guardarSessaoAosPoucos()
                    // Desde o Android 14, o sistema não avisa mais o aplicativo que está na tela: é preciso perguntar.
                    if (++voltas % VOLTAS_ENTRE_CONSULTAS == 0 && memoriaApertada()) sistema.liberarMemoria()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        sistema.emulacao.tela = this
        sistema.aoVoltarParaAFrente()
    }

    override fun onDestroy() {
        if (sistema.emulacao.tela === this) sistema.emulacao.tela = null
        // Mede a saída de verdade, no celular da pessoa: houve um caso de demora sem causa conhecida.
        if (saindoDesde > 0) sistema.historico.registrar(Nivel.INFO, "Saída", "${SystemClock.uptimeMillis() - saindoDesde} ms")
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        sistema.pausarMidia()
        sistema.perifericos.pararTeste()
        sistema.guardarSessao()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ocultarBarras()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // UI_HIDDEN só avisa que a pessoa trocou de aplicativo; não é falta de memória.
        if (level != ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && level >= NIVEL_DE_APERTO) sistema.liberarMemoria()
    }

    private fun memoriaApertada(): Boolean =
        ActivityManager.MemoryInfo().also { getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.lowMemory

    /** Atalhos com Ctrl+Alt, que não brigam com os do Android nem com os do terminal. */
    @SuppressLint("RestrictedApi") // O método é público no Android; só a versão intermediária da biblioteca é restrita.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.isCtrlPressed && event.isAltPressed) {
            val atalho = Atalho.entries.find { it.tecla == event.keyCode }
            if (atalho != null) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) atalho.acao(sistema)
                return true
            }
        }
        if (sistema.testandoEntrada && sistema.perifericos.receberTecla(event)) return true
        return super.dispatchKeyEvent(event)
    }

    /** Analógicos, gatilhos, movimento e rolagem do mouse, só durante o teste de Periféricos. */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean =
        (sistema.testandoEntrada && sistema.perifericos.receberMovimento(ev)) || super.dispatchGenericMotionEvent(ev)

    /** Com o botão apertado, o mouse chega como toque. O teste só observa: o clique continua valendo. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (sistema.testandoEntrada) sistema.perifericos.receberMovimento(ev)
        return super.dispatchTouchEvent(ev)
    }

    /** Tela cheia. Deslizar da borda sempre revela as barras do Android. */
    private fun ocultarBarras() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Encerra os shells, guarda o que não foi salvo e devolve o Android. */
    private fun sair() {
        saindoDesde = SystemClock.uptimeMillis()
        sistema.encerrarTudo()
        finishAndRemoveTask()
    }

    private companion object {
        const val NIVEL_DE_APERTO = 10
        /** Uma consulta por minuto. */
        const val VOLTAS_ENTRE_CONSULTAS = 20
    }
}

enum class Atalho(val teclas: String, val descricao: String, val tecla: Int, val acao: (Sistema) -> Unit) {
    MENU("Ctrl+Alt+M", "Abrir o menu", KeyEvent.KEYCODE_M, { it.alternarPainel(Painel.MENU) }),
    TERMINAL("Ctrl+Alt+T", "Novo terminal", KeyEvent.KEYCODE_T, { it.abrir(Programa.TERMINAL) }),
    PROXIMA("Ctrl+Alt+→", "Próxima janela", KeyEvent.KEYCODE_DPAD_RIGHT, { it.proximaJanela() }),
    MAXIMIZAR("Ctrl+Alt+↑", "Maximizar ou restaurar", KeyEvent.KEYCODE_DPAD_UP, { s -> s.janelas.ativa?.let { s.alternarMaximizada(it.id) } }),
    MINIMIZAR("Ctrl+Alt+↓", "Minimizar", KeyEvent.KEYCODE_DPAD_DOWN, { s -> s.janelas.ativa?.let { s.minimizar(it.id) } }),
    VISAO("Ctrl+Alt+V", "Visão geral das janelas", KeyEvent.KEYCODE_V, { it.alternarVisaoGeral() }),
    EXPLORADOR("Ctrl+Alt+E", "Abrir o Explorador", KeyEvent.KEYCODE_E, { it.abrir(Programa.ARQUIVOS) }),
    ORGANIZAR("Ctrl+Alt+O", "Organizar as janelas", KeyEvent.KEYCODE_O, { it.organizar() }),
    AREA_1("Ctrl+Alt+1", "Ir para a área 1", KeyEvent.KEYCODE_1, { it.irParaMesa(0) }),
    AREA_2("Ctrl+Alt+2", "Ir para a área 2", KeyEvent.KEYCODE_2, { it.irParaMesa(1) }),
    AREA_3("Ctrl+Alt+3", "Ir para a área 3", KeyEvent.KEYCODE_3, { it.irParaMesa(2) }),
    AREA("Ctrl+Alt+D", "Mostrar a área de trabalho", KeyEvent.KEYCODE_D, { it.mostrarAreaDeTrabalho() }),
    FECHAR("Ctrl+Alt+W", "Fechar a janela", KeyEvent.KEYCODE_W, { s -> s.janelas.ativa?.let { s.pedirFechar(it.id) } }),
}
