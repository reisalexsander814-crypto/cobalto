package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import xos.monitor.GerenciadorDeProcessos
import xos.monitor.MonitorDeHardware
import xos.nucleo.Leitura
import java.io.File

@RunWith(AndroidJUnit4::class)
class DesktopTest {
    @get:Rule val compose = createEmptyComposeRule()

    private lateinit var cena: ActivityScenario<MainActivity>
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val home = File(contexto.filesDir, "home")

    @Before fun abrir() {
        home.deleteRecursively()
        cena = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun fechar() = cena.close()

    private fun <T> noSistema(acao: (Sistema) -> T): T {
        var r: Result<T>? = null
        cena.onActivity { a -> r = runCatching { acao(a.sistema) } }
        return r!!.getOrThrow()
    }

    /** Abre pelo menu, como uma pessoa faria, e devolve o número da janela. */
    private fun abrirPeloMenu(p: Programa): Int {
        compose.onNodeWithTag("menu").performClick()
        compose.onNodeWithTag("menu-${p.name}").performScrollTo().performClick()
        val id = noSistema { it.janelas.ativa!!.id }
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
        return id
    }

    private fun esperar(oQue: String, condicao: () -> Boolean) {
        val limite = System.currentTimeMillis() + 10_000
        while (!condicao()) {
            assertTrue("Tempo esgotado: $oQue", System.currentTimeMillis() < limite)
            Thread.sleep(50)
        }
    }

    private fun textoDoTerminal(id: Int) = noSistema { it.terminais[id]!!.getOrThrow().texto() }
    private fun escrever(id: Int, texto: String) = noSistema { it.terminais[id]!!.getOrThrow().escrever(texto) }

    @Test fun umToqueSaiVinteVezesSeguidasMesmoComTerminalAberto() {
        repeat(20) { vez ->
            if (vez > 0) cena = ActivityScenario.launch(MainActivity::class.java)
            abrirPeloMenu(Programa.TERMINAL)
            compose.onNodeWithTag("sair").performClick()
            esperar("sair na vez ${vez + 1}") { cena.state == Lifecycle.State.DESTROYED }
        }
    }

    @Test fun sairEncerraOProcessoDoShell() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val pid = noSistema { it.terminais[id]!!.getOrThrow().pid }
        assertTrue(File("/proc/$pid").exists())
        compose.onNodeWithTag("sair").performClick()
        esperar("shell $pid terminar") { !File("/proc/$pid").exists() }
    }

    @Test fun todoProgramaAbreMaximizaRestauraEFechaComSairSempreVisivel() {
        Programa.entries.forEach { p ->
            val id = abrirPeloMenu(p)
            compose.onNodeWithTag("maximizar-$id").performClick()
            compose.onNodeWithTag("sair").assertIsDisplayed()
            compose.onNodeWithTag("maximizar-$id").performClick()
            compose.onNodeWithTag("sair").assertIsDisplayed()
            compose.onNodeWithTag("fechar-$id").performClick()
            compose.onNodeWithTag("janela-$id").assertDoesNotExist()
        }
        assertTrue(noSistema { it.janelas.janelas.isEmpty() && it.terminais.isEmpty() && it.documentos.isEmpty() })
    }

    @Test fun variasJanelasMinimizarEVoltarPelaBarra() {
        val monitor = abrirPeloMenu(Programa.MONITOR)
        val terminal = abrirPeloMenu(Programa.TERMINAL)
        escrever(terminal, "X=ficou\r")
        compose.onNodeWithTag("minimizar-$terminal").performClick()
        compose.onNodeWithTag("janela-$terminal").assertDoesNotExist()
        compose.onNodeWithTag("janela-$monitor").assertIsDisplayed()
        compose.onNodeWithTag("barra-$terminal").performClick()
        compose.onNodeWithTag("janela-$terminal").assertIsDisplayed()
        // É a mesma sessão, com o mesmo estado, não um terminal novo.
        escrever(terminal, "echo a-\$X-b\r")
        esperar("variável preservada") { "a-ficou-b" in textoDoTerminal(terminal) }
    }

    @Test fun arrastarERedimensionarMudamAJanela() {
        val id = abrirPeloMenu(Programa.MONITOR)
        val antes = noSistema { it.janelas.ativa!!.posicao }
        compose.onNodeWithTag("titulo-$id").performTouchInput {
            swipe(center.copy(x = width * 0.3f), center.copy(x = width * 0.3f, y = centerY + 300f), 300)
        }
        compose.onNodeWithTag("redimensionar-$id").performTouchInput {
            swipe(center, center.copy(x = centerX - 200f, y = centerY - 200f), 300)
        }
        compose.waitForIdle()
        val depois = noSistema { it.janelas.ativa!!.posicao }
        assertTrue("não moveu: $antes $depois", depois.y > antes.y)
        assertTrue("não redimensionou: $antes $depois", depois.largura < antes.largura && depois.altura < antes.altura)
    }

    @Test fun terminalExecutaComandosReais() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        escrever(id, "echo r=$((6*7)); id -u; pwd; [ -t 0 ] && echo eh-tty\r")
        esperar("resultado do comando") { "eh-tty\n" in textoDoTerminal(id).substringAfter("r=42", "") }
        val texto = textoDoTerminal(id)
        assertTrue(texto, "${android.os.Process.myUid()}" in texto && "/files/home" in texto)
        escrever(id, "echo \$TERM > termo.txt\r")
        esperar("arquivo criado pelo shell") { File(home, "termo.txt").let { it.exists() && it.readText() == "xterm-256color\n" } }
    }

    @Test fun promptCurtoMostraAPasta() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        escrever(id, "mkdir sub; cd sub\r")
        esperar("prompt curto") { "~/sub $" in textoDoTerminal(id) }
        assertTrue(textoDoTerminal(id).trimStart().startsWith("~ $"))
    }

    @Test fun tecladoFechaAoTrocarParaJanelaSemTexto() {
        fun aberto(): Boolean {
            var r = false
            cena.onActivity { a ->
                r = a.window.decorView.rootWindowInsets.isVisible(android.view.WindowInsets.Type.ime())
            }
            return r
        }
        val id = abrirPeloMenu(Programa.TERMINAL)
        compose.onNodeWithTag("terminal-$id").performClick()
        esperar("teclado abrir") { aberto() }
        abrirPeloMenu(Programa.MONITOR)
        esperar("teclado fechar") { !aberto() }
    }

    @Test fun shellQueTerminaNaoDerrubaODesktop() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        escrever(id, "exit 3\r")
        esperar("registro no histórico") { noSistema { s -> s.historico.listar().any { "código 3" in it.mensagem } } }
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
        compose.onNodeWithTag("fechar-$id").performClick()
        abrirPeloMenu(Programa.TERMINAL)
    }

    @Test fun criarPastaPelaInterfaceApareceNoDisco() {
        abrirPeloMenu(Programa.ARQUIVOS)
        compose.onNodeWithTag("nova-pasta").performClick()
        compose.onNodeWithTag("nome").performTextInput("projetos")
        compose.onNodeWithTag("confirmar").performClick()
        esperar("pasta no disco") { File(home, "projetos").isDirectory }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("projetos").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("projetos").performClick()
        compose.onNodeWithText("~/projetos").assertIsDisplayed()
    }

    @Test fun editorSalvaScriptEOTerminalExecuta() {
        val id = abrirPeloMenu(Programa.EDITOR)
        compose.onNodeWithTag("texto-$id").performTextInput("echo soma-$((20+22))\n")
        compose.onNodeWithTag("salvar-$id").performClick()
        compose.onNodeWithTag("nome").performTextReplacement("meu script.sh")
        compose.onNodeWithTag("confirmar").performClick()
        esperar("arquivo salvo") { File(home, "meu script.sh").exists() }
        assertEquals("echo soma-$((20+22))\n", File(home, "meu script.sh").readText())
        compose.onNodeWithText("Salvar e executar").performClick()
        val terminal = noSistema { it.janelas.ativa!!.id }
        esperar("saída do script") { "soma-42" in textoDoTerminal(terminal) }
    }

    @Test fun sairGuardaTextoNaoSalvoComoRascunho() {
        val id = abrirPeloMenu(Programa.EDITOR)
        compose.onNodeWithTag("texto-$id").performTextInput("não perder")
        compose.onNodeWithTag("sair").performClick()
        esperar("rascunho") { File(home, "Rascunhos/Sem título.txt").let { it.exists() && it.readText() == "não perder" } }
    }

    @Test fun janelasETerminalSobrevivemARecriacaoDaTela() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val pid = noSistema { it.terminais[id]!!.getOrThrow().pid }
        cena.recreate()
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
        assertEquals(pid, noSistema { it.terminais[id]!!.getOrThrow().pid })
        escrever(id, "echo ok-$((1+1))\r")
        esperar("terminal vivo depois de recriar") { "ok-2" in textoDoTerminal(id) }
    }

    @Test fun processosMostramEEncerramSoOsDoXos() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val pid = noSistema { it.terminais[id]!!.getOrThrow().pid }
        val g = GerenciadorDeProcessos()
        val lista = g.listar()
        assertEquals(android.os.Process.myPid(), lista.single { it.principal }.pid)
        assertTrue("$lista", lista.any { it.pid == pid })
        assertFalse(g.encerrar(android.os.Process.myPid()))
        assertFalse(g.encerrar(1))
        assertTrue(g.encerrar(pid))
        esperar("processo encerrado") { !File("/proc/$pid").exists() }
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
    }

    @Test fun monitorTrazLeiturasReaisComOrigem() {
        val grupos = MonitorDeHardware(contexto).run { lerTudo(); Thread.sleep(1_000); lerTudo() }
        val todas = grupos.flatMap { it.leituras }
        todas.forEach { android.util.Log.i("XOS_LEITURA", "$it") }
        assertTrue(todas.all { it.origem.isNotBlank() })
        val nomes = todas.filterIsInstance<Leitura.Disponivel>().map { it.nome }
        assertTrue("$todas", nomes.containsAll(listOf("RAM em uso", "Espaço interno em uso", "Carga", "Conexão", "Uso pelo X-OS")))
        assertTrue(todas.filterIsInstance<Leitura.Disponivel>().all { it.fracao == null || it.fracao!! in 0f..1f })
        assertFalse("$todas", todas.any { it is Leitura.Disponivel && it.valor.startsWith("0 MHz") })
        assertTrue(grupos.single { it.titulo == "GPU" }.leituras.all { it is Leitura.Indisponivel })
    }
}
