package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
        compose.onNodeWithTag("lista-do-menu").performScrollToNode(hasTestTag("menu-${p.name}"))
        compose.onNodeWithTag("menu-${p.name}").performClick()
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

    /** Servidor mínimo no próprio aparelho: o teste não depende da internet. */
    private class Servidor(private val corpo: ByteArray, private val tipo: String, private val anunciar: Int = corpo.size) : AutoCloseable {
        private val s = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${s.localPort}/arquivo.txt"
        init {
            kotlin.concurrent.thread(isDaemon = true) {
                while (!s.isClosed) runCatching {
                    s.accept().use { c ->
                        val e = c.getInputStream().bufferedReader()
                        while (!e.readLine().isNullOrEmpty()) Unit
                        c.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Type: $tipo\r\nContent-Length: $anunciar\r\nConnection: close\r\n\r\n".toByteArray())
                            write(corpo); flush()
                        }
                    }
                }
            }
        }
        override fun close() = s.close()
    }

    @Test fun navegadorAbrePaginaDeVerdadeEPreservaAoMinimizar() {
        Servidor("<title>Titulo Real</title><h1>oi</h1><script>document.title += ' com JS'</script>".toByteArray(), "text/html").use { srv ->
            val id = abrirPeloMenu(Programa.NAVEGADOR)
            compose.onNodeWithTag("endereco").performTextReplacement(srv.url)
            compose.onNodeWithTag("endereco").performImeAction()
            esperar("título da página") { noSistema { s -> s.janelas.janelas.single().titulo == "Titulo Real com JS" } }
            compose.onNodeWithTag("minimizar-$id").performClick()
            noSistema { it.liberarMemoria() }
            compose.onNodeWithTag("barra-$id").performClick()
            compose.onNodeWithTag("pagina").assertIsDisplayed()
            esperar("página de volta") { noSistema { s -> s.abas[id]!!.let { it.url == srv.url && it.erro == null && it.progresso == 100 } } }
        }
    }

    @Test fun downloadChegaInteiroEFalhaNaoDeixaLixo() {
        val dados = ByteArray(3_000_000) { (it * 31).toByte() }
        Servidor(dados, "application/octet-stream").use { srv ->
            val id = abrirPeloMenu(Programa.DOWNLOADS)
            compose.onNodeWithTag("link-do-download").performTextInput(srv.url)
            compose.onNodeWithTag("baixar").performClick()
            esperar("download") { noSistema { s -> s.downloads.lista.single().estado == EstadoDoDownload.CONCLUIDO } }
            assertTrue(dados.contentEquals(File(home, "Downloads/arquivo.txt").readBytes()))
            compose.onNodeWithTag("fechar-$id").performClick()
        }
        Servidor(dados, "text/plain", anunciar = dados.size + 10).use { srv ->
            noSistema { it.downloads.iniciar(PedidoDeDownload(srv.url, "../../fora.txt")) }
            esperar("falha percebida") { noSistema { s -> s.downloads.lista.first().estado == EstadoDoDownload.FALHOU } }
        }
        assertEquals(listOf("arquivo.txt"), File(home, "Downloads").list()!!.toList())
    }

    @Test fun visualizadorAbreImagemEPdfERecusaArquivoRuim() {
        home.mkdirs()
        val foto = File(home, "foto.png")
        android.graphics.Bitmap.createBitmap(3000, 2000, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
            foto.outputStream().use { compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        val pdf = File(home, "doc.pdf")
        android.graphics.pdf.PdfDocument().apply {
            repeat(3) { n ->
                val p = startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(300, 400, n + 1).create())
                p.canvas.drawText("Pagina ${n + 1}", 50f, 50f, android.graphics.Paint())
                finishPage(p)
            }
            pdf.outputStream().use(::writeTo)
            close()
        }
        val ruim = File(home, "ruim.jpg").apply { writeText("isto não é uma imagem") }
        noSistema { it.abrirArquivo(foto) }
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("imagem").fetchSemanticsNodes().isNotEmpty() }
        noSistema { it.mostrarAreaDeTrabalho(); it.abrirArquivo(pdf) }
        compose.waitUntil(8_000) { compose.onAllNodesWithContentDescription("Página 1 de 3").fetchSemanticsNodes().isNotEmpty() }
        noSistema { it.mostrarAreaDeTrabalho(); it.abrirArquivo(ruim) }
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("aviso").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun midiaTocaPausaEFecha() {
        home.mkdirs()
        // Dois segundos de tom em WAV, montados aqui para não depender de arquivo externo.
        val amostras = 16_000
        val som = File(home, "tom.wav")
        java.nio.ByteBuffer.allocate(44 + amostras * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + amostras * 2); put("WAVEfmt ".toByteArray()); putInt(16)
            putShort(1); putShort(1); putInt(8000); putInt(16_000); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(amostras * 2)
            repeat(amostras) { putShort((Math.sin(it * 0.3) * 8000).toInt().toShort()) }
            som.writeBytes(array())
        }
        noSistema { it.abrirArquivo(som) }
        val id = noSistema { it.janelas.ativa!!.id }
        esperar("tocar") { noSistema { s -> s.reprodutores[id]!!.let { it.tocando && it.posicao > 0 } } }
        assertEquals(2000, noSistema { it.reprodutores[id]!!.duracao })
        compose.onNodeWithTag("tocar").performClick()
        assertFalse(noSistema { it.reprodutores[id]!!.tocando })
        compose.onNodeWithTag("fechar-$id").performClick()
        assertTrue(noSistema { it.reprodutores.isEmpty() })
    }

    @Test fun calculadoraPelasTeclas() {
        abrirPeloMenu(Programa.CALCULADORA)
        listOf("1", "2", "×", "(", "3", "+", "0", ",", "5", ")", "=").forEach { compose.onNodeWithTag("tecla-$it").performScrollTo().performClick() }
        compose.onNodeWithTag("conta").assertTextContains("42")
        listOf("÷", "0", "=").forEach { compose.onNodeWithTag("tecla-$it").performScrollTo().performClick() }
        compose.onNodeWithTag("resultado").assertTextContains("Não dá para dividir por zero")
    }

    @Test fun menuListaAplicativosDoCelularEAbreDeVerdade() {
        compose.onNodeWithTag("menu").performClick()
        esperar("lista de aplicativos") { noSistema { it.aplicativos.isNotEmpty() } }
        val app = noSistema { s -> s.aplicativos.first { "settings" in it.pacote } }
        compose.onNodeWithTag("lista-do-menu").performScrollToNode(hasTestTag("app-${app.pacote}"))
        compose.onNodeWithTag("app-${app.pacote}").performClick()
        esperar("X-OS sair da frente") { cena.state == Lifecycle.State.CREATED || cena.state == Lifecycle.State.STARTED }
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
    }

    @Test fun sessaoVoltaDepoisDeEncerramentoInesperado() {
        home.mkdirs()
        val nota = File(home, "nota.txt").apply { writeText("original") }
        val app = contexto.applicationContext as android.app.Application
        noSistema { s ->
            s.abrirNoEditor(nota)
            s.documentos.values.single().texto = "mudança não salva"
            s.abrir(Programa.TERMINAL)
            s.abrir(Programa.MONITOR)
            s.guardarSessao()
            // Um segundo Sistema lê o que o primeiro deixou no disco, como após uma queda.
            val outro = Sistema(app)
            assertEquals(listOf("EDITOR", "TERMINAL", "MONITOR"), outro.janelas.janelas.map { it.programa })
            assertEquals("mudança não salva", outro.documentos.values.single().texto)
            assertTrue(outro.documentos.values.single().alterado)
            assertTrue(outro.terminais.values.single().getOrThrow().executando)
            // Se cair de novo durante a recuperação, não insiste, mas guarda o texto.
            val terceiro = Sistema(app)
            assertTrue(terceiro.janelas.janelas.isEmpty())
            assertEquals("mudança não salva", File(home, "Rascunhos/Recuperado.txt").readText())
            outro.encerrarTudo()
        }
        assertEquals("original", nota.readText())
        cena.close()
        assertFalse("sair deve apagar a sessão", File(contexto.filesDir, "sessao/janelas").exists())
        cena = ActivityScenario.launch(MainActivity::class.java)
        assertTrue(noSistema { it.janelas.janelas.isEmpty() })
    }

    @Test fun servicoSoExisteComTrabalhoEMantemOTerminalVivo() {
        assertFalse(ServicoDeSessao.ativo)
        val id = abrirPeloMenu(Programa.TERMINAL)
        esperar("serviço iniciar") { ServicoDeSessao.ativo }
        escrever(id, "for i in 1 2 3 4 5 6; do sleep 1; echo passo-\$i; done\r")
        cena.moveToState(Lifecycle.State.CREATED)
        Thread.sleep(8_000)
        cena.moveToState(Lifecycle.State.RESUMED)
        assertTrue("passo-6" in textoDoTerminal(id))
        compose.onNodeWithTag("fechar-$id").performClick()
        esperar("serviço parar") { !ServicoDeSessao.ativo }
    }

    @Test fun arquivosDoCelularComPermissao() {
        val pacote = contexto.packageName
        fun permissao(valor: String) = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("appops set --uid $pacote MANAGE_EXTERNAL_STORAGE $valor").let {
                android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { e -> e.readBytes() }
            }
        permissao("allow")
        esperar("permissão") { android.os.Environment.isExternalStorageManager() }
        abrirPeloMenu(Programa.ARQUIVOS)
        compose.onNodeWithTag("local-celular").performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Android").fetchSemanticsNodes().isNotEmpty() }
        // Ida e volta entre a pasta do X-OS e a memória do celular, que são discos diferentes.
        noSistema { s ->
            val ex = s.explorador
            val pasta = ex.criarPasta(ex.raiz, "viagem")
            ex.salvarTexto(ex.criarArquivo(pasta, "a.txt"), "conteúdo")
            val destino = File(s.memoriaDoCelular, "Download")
            val la = ex.mover(pasta, destino)
            assertFalse(pasta.exists())
            assertEquals("conteúdo", File(la, "a.txt").readText())
            assertEquals(1, ex.pesquisar(destino, "viagem").size)
            ex.excluir(la)
            assertFalse(la.exists())
        }
    }

    @Test fun organizarEAtalhosDeTeclado() {
        abrirPeloMenu(Programa.MONITOR)
        abrirPeloMenu(Programa.CALCULADORA)
        fun atalho(tecla: Int) {
            val agora = android.os.SystemClock.uptimeMillis()
            val meta = android.view.KeyEvent.META_CTRL_ON or android.view.KeyEvent.META_ALT_ON
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach {
                InstrumentationRegistry.getInstrumentation().sendKeySync(android.view.KeyEvent(agora, agora, it, tecla, 0, meta))
            }
            compose.waitForIdle()
        }
        atalho(android.view.KeyEvent.KEYCODE_O)
        val p = noSistema { s -> s.janelas.janelas.map { it.posicao }.sortedBy { it.y } }
        assertTrue("$p", p[0].y + p[0].altura <= p[1].y + 1)
        val antes = noSistema { it.janelas.ativa!!.id }
        atalho(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(antes != noSistema { it.janelas.ativa!!.id })
        atalho(android.view.KeyEvent.KEYCODE_D)
        assertTrue(noSistema { it.janelas.ativa } == null)
        atalho(android.view.KeyEvent.KEYCODE_T)
        assertEquals("TERMINAL", noSistema { it.janelas.ativa!!.programa })
    }

    @Test fun fecharTextoNaoSalvoPerguntaAntes() {
        val id = abrirPeloMenu(Programa.EDITOR)
        compose.onNodeWithTag("texto-$id").performTextInput("importante")
        compose.onNodeWithTag("fechar-$id").performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
        compose.onNodeWithTag("fechar-$id").performClick()
        compose.onNodeWithTag("confirmar").performClick()
        compose.onNodeWithTag("janela-$id").assertDoesNotExist()
    }

    @Test fun temaClaroMudaEFicaGuardado() {
        abrirPeloMenu(Programa.CONFIGURACOES)
        compose.onNodeWithTag("modo-CLARO").performClick()
        assertEquals(Modo.CLARO, Configuracoes(contexto).modo)
        compose.onNodeWithTag("modo-SISTEMA").performClick()
        assertEquals(Modo.SISTEMA, Configuracoes(contexto).modo)
    }
}
