package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.longClick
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
        contexto.getSharedPreferences("configuracoes", 0).edit().clear().putBoolean("avisarAtualizacao", false).commit()
        contexto.getSharedPreferences("novidades", 0).edit().putInt("vista", Int.MAX_VALUE).commit()
        // Os testes não consultam a internet sozinhos.
        contexto.getSharedPreferences("atualizacao", 0).edit().clear().commit()
        contexto.getSharedPreferences("analise", 0).edit().putLong("feita", 1).commit()
        contexto.getSharedPreferences("perifericos", 0).edit().clear().commit()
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
        compose.onNodeWithTag("secao-TODOS").performClick()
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

    /** Toca em Sair e mede até o Android destruir a tela. */
    private fun sairEsperando(oQue: String) {
        val antes = android.os.SystemClock.uptimeMillis()
        compose.onNodeWithTag("sair").performClick()
        val tocou = android.os.SystemClock.uptimeMillis()
        try {
            esperar(oQue) { cena.state == Lifecycle.State.DESTROYED }
        } finally {
            android.util.Log.i("XOS_SAIDA", "$oQue: toque ${tocou - antes} ms, fim ${android.os.SystemClock.uptimeMillis() - tocou} ms, ${cena.state}")
        }
    }

    private fun textoDoTerminal(id: Int) = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().texto() }
    private fun escrever(id: Int, texto: String) = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().escrever(texto) }

    @Test fun umToqueSaiVinteVezesSeguidasMesmoComTerminalAberto() {
        repeat(20) { vez ->
            if (vez > 0) cena = ActivityScenario.launch(MainActivity::class.java)
            abrirPeloMenu(Programa.TERMINAL)
            sairEsperando("sair na vez ${vez + 1}")
        }
    }

    @Test fun sairEncerraOProcessoDoShell() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val pid = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid }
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
        compose.onNodeWithTag("barra-TERMINAL").performClick()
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
        compose.onNodeWithTag("local-DOCUMENTOS").performClick()
        compose.onNodeWithTag("novo").performClick()
        compose.onNodeWithTag("opcao-Nova pasta").performClick()
        compose.onNodeWithTag("nome").performTextReplacement("projetos")
        compose.onNodeWithTag("confirmar").performClick()
        esperar("pasta no disco") { File(home, "Documentos/projetos").isDirectory }
        esperarNaTela("item-projetos")
        compose.onNodeWithTag("item-projetos").performTouchInput { doubleClick() }
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithTag("endereco-da-pasta").assertTextContains("~/Documentos/projetos") }.isSuccess }
        compose.onNodeWithTag("explorador-voltar").performClick()
        esperarNaTela("item-projetos")
    }

    private fun esperarNaTela(etiqueta: String) =
        compose.waitUntil(8_000) { compose.onAllNodesWithTag(etiqueta).fetchSemanticsNodes().isNotEmpty() }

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
        val pid = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid }
        cena.recreate()
        compose.onNodeWithTag("janela-$id").assertIsDisplayed()
        assertEquals(pid, noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid })
        escrever(id, "echo ok-$((1+1))\r")
        esperar("terminal vivo depois de recriar") { "ok-2" in textoDoTerminal(id) }
    }

    @Test fun processosMostramEEncerramSoOsDoXos() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val pid = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid }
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
        val gpu = grupos.single { it.titulo == "GPU" }.leituras
        assertTrue("$gpu", gpu.any { it.nome == "Nome" && it is Leitura.Disponivel })
        assertTrue("uso da GPU nunca pode ser inventado", gpu.single { it.nome.startsWith("Uso") } is Leitura.Indisponivel)
        assertTrue("$grupos", grupos.single { it.titulo == "Tela" }.leituras.first() is Leitura.Disponivel)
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
            compose.onNodeWithTag("barra-NAVEGADOR").performClick()
            compose.onNodeWithTag("pagina").assertIsDisplayed()
            esperar("página de volta") { noSistema { s -> s.paginas[id]!!.pagina!!.let { it.url == srv.url && it.erro == null && it.progresso == 100 } } }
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
        compose.onNodeWithTag("secao-TODOS").performClick()
        compose.onNodeWithTag("secao-CELULAR").performScrollTo().performClick()
        esperar("lista de aplicativos") { noSistema { it.aplicativos.isNotEmpty() } }
        compose.waitForIdle()
        val app = noSistema { s -> s.aplicativos.first { "settings" in it.pacote } }
        compose.onNodeWithTag("lista-do-menu").performScrollToNode(hasTestTag("menu-${app.chave}"))
        compose.onNodeWithTag("menu-${app.chave}").performClick()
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
            assertTrue(outro.terminais.values.single().sessao!!.getOrThrow().executando)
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
        esperarNaTela("item-Android")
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
        compose.onNodeWithTag("categoria-PERSONALIZACAO").performClick()
        compose.onNodeWithTag("modo-CLARO").performClick()
        assertEquals(Modo.CLARO, Configuracoes(contexto).modo)
        compose.onNodeWithTag("modo-ESCURO").performClick()
        assertEquals(Modo.ESCURO, Configuracoes(contexto).modo)
    }

    @Test fun iconesSelecionamAbremMovemETemMenu() {
        noSistema { it.configuracoes.atalhos += "TERMINAL" }
        compose.waitForIdle()
        val icone = compose.onNodeWithTag("icone-TERMINAL")
        icone.performClick()
        compose.waitUntil(3_000) { runCatching { icone.assertIsSelected() }.isSuccess }
        assertTrue("um toque só seleciona", noSistema { it.janelas.janelas.isEmpty() })
        icone.performTouchInput { swipe(center, center.copy(x = centerX + width * 2f, y = centerY + height * 1f), 300) }
        compose.waitForIdle()
        val casa = noSistema { it.configuracoes.casas["TERMINAL"] }
        assertTrue("$casa", casa != null && casa.coluna >= 2)
        icone.performTouchInput { doubleClick() }
        esperar("abrir com duplo toque") { noSistema { s -> s.janelas.ativa?.programa == "TERMINAL" } }
        noSistema { it.mostrarAreaDeTrabalho() }
        icone.performTouchInput { longClick() }
        compose.onNodeWithTag("opcao-Remover atalho").performClick()
        compose.onNodeWithTag("icone-TERMINAL").assertDoesNotExist()
    }

    @Test fun arquivoNaAreaDeTrabalhoVaiParaALixeiraEVolta() {
        val nota = File(home, "Área de Trabalho/nota.txt")
        noSistema { it.explorador.salvarTexto(it.explorador.criarArquivo(nota.parentFile!!, nota.name), "guardar"); it.avisarMudancaNosArquivos() }
        val etiqueta = "icone-${noSistema { File(it.pastaDe(Local.MESA), "nota.txt").path }}"
        esperarNaTela(etiqueta)
        compose.onNodeWithTag(etiqueta).performTouchInput { longClick() }
        compose.onNodeWithTag("opcao-Mover para a Lixeira").performClick()
        esperar("sair da mesa") { !nota.exists() }
        compose.onNodeWithTag("icone-@lixeira").performTouchInput { doubleClick() }
        esperarNaTela("restaurar-nota.txt")
        compose.onNodeWithTag("restaurar-nota.txt").performClick()
        esperar("voltar") { nota.exists() && nota.readText() == "guardar" }
    }

    @Test fun visaoGeralMostraTodasEVoltaParaAEscolhida() {
        val a = abrirPeloMenu(Programa.MONITOR)
        val b = abrirPeloMenu(Programa.CALCULADORA)
        val c = abrirPeloMenu(Programa.TERMINAL)
        escrever(c, "X=vivo\r")
        compose.onNodeWithTag("minimizar-$c").performClick()
        compose.onNodeWithTag("visao-geral").performClick()
        listOf(a, b, c).forEach { compose.onNodeWithTag("miniatura-$it").assertIsDisplayed() }
        compose.onNodeWithTag("fechar-miniatura-$b").performClick()
        compose.onNodeWithTag("miniatura-$b").assertDoesNotExist()
        compose.onNodeWithTag("miniatura-$c").performClick()
        compose.waitForIdle()
        assertEquals(c, noSistema { it.janelas.ativa!!.id })
        assertFalse(noSistema { it.visaoGeral })
        escrever(c, "echo a-\$X\r")
        esperar("mesma sessão") { "a-vivo" in textoDoTerminal(c) }
    }

    @Test fun arrastarAteABordaEncaixaAJanela() {
        val id = abrirPeloMenu(Programa.MONITOR)
        compose.onNodeWithTag("titulo-$id").performTouchInput {
            down(center.copy(x = width * 0.3f)); repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(0f, 30f)) }
            repeat(25) { moveBy(androidx.compose.ui.geometry.Offset(0f, -30f)) }; up()
        }
        compose.waitForIdle()
        assertTrue("topo maximiza", noSistema { it.janelas.ativa!!.maximizada })
        compose.onNodeWithTag("sair").assertIsDisplayed()
        noSistema { it.encaixar(id, xos.janelas.Encaixe.SEGUNDA_METADE) }
        assertFalse(noSistema { it.janelas.ativa!!.maximizada })
    }

    @Test fun abasDoTerminalSaoShellsSeparados() {
        val id = abrirPeloMenu(Programa.TERMINAL)
        val primeiro = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid }
        compose.onNodeWithTag("nova-aba").performClick()
        val segundo = noSistema { it.terminais[id]!!.sessao!!.getOrThrow().pid }
        assertTrue(primeiro != segundo && File("/proc/$primeiro").exists())
        escrever(id, "echo aba-$((1+1))\r")
        esperar("segunda aba") { "aba-2" in textoDoTerminal(id) }
        compose.onNodeWithTag("fechar-aba-1").performClick()
        esperar("segundo shell terminar") { !File("/proc/$segundo").exists() }
        compose.onNodeWithTag("aba-0").performClick()
        assertFalse("aba-2" in textoDoTerminal(id))
        assertTrue(File("/proc/$primeiro").exists())
    }

    @Test fun abasEFavoritosDoNavegador() {
        Servidor("<title>Pagina</title>oi".toByteArray(), "text/html").use { srv ->
            val id = abrirPeloMenu(Programa.NAVEGADOR)
            noSistema { it.novaPagina(id, srv.url) }
            compose.waitForIdle()
            esperar("página na segunda aba") { noSistema { s -> s.paginas[id]!!.let { it.atual == 1 && it.pagina!!.titulo == "Pagina" } } }
            compose.onNodeWithTag("favoritar").performClick()
            assertTrue(noSistema { s -> s.web.favoritos.any { it.url == srv.url } })
            assertTrue(DadosDoNavegador(contexto).historico.any { it.url == srv.url })
            compose.onNodeWithTag("fechar-aba-0").performClick()
            assertEquals(srv.url, noSistema { it.paginas[id]!!.pagina!!.url })
            compose.onNodeWithTag("favoritar").performClick()
            noSistema { it.web.limparHistorico() }
        }
    }

    @Test fun escalaDaInterfaceMudaDeVerdade() {
        val antes = noSistema { it.area.largura }
        noSistema { it.configuracoes.escala = 70 }
        compose.waitForIdle()
        val depois = noSistema { it.area.largura }
        assertEquals(antes * 85 / 70, depois, 2f)
        compose.onNodeWithTag("sair").assertIsDisplayed()
    }

    @Test fun telaDeitadaPeloProprioXosMostraJanelasLadoALado() {
        abrirPeloMenu(Programa.MONITOR)
        abrirPeloMenu(Programa.CALCULADORA)
        noSistema { it.configuracoes.orientacao = Orientacao.DEITADA }
        compose.waitForIdle()
        esperar("girar") { compose.waitForIdle(); noSistema { it.area.largura > it.area.altura } }
        noSistema { it.organizar() }
        compose.waitForIdle()
        val p = noSistema { s -> s.janelas.janelas.map { it.posicao }.sortedBy { it.x } }
        assertTrue("$p", p[0].x + p[0].largura <= p[1].x + 1)
        compose.onNodeWithTag("sair").assertIsDisplayed()
        noSistema { it.configuracoes.orientacao = Orientacao.AUTOMATICA }
    }

    @Test fun digitarNoTerminalComOCelularDeitado() {
        noSistema { it.configuracoes.orientacao = Orientacao.DEITADA }
        esperar("girar") { compose.waitForIdle(); noSistema { it.area.largura > it.area.altura } }
        val id = abrirPeloMenu(Programa.TERMINAL)
        compose.onNodeWithTag("terminal-$id").performClick()
        Thread.sleep(1_500)
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().sendStringSync("echo deitado-ok")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_ENTER)
        esperar("comando digitado pelo teclado") { "\ndeitado-ok" in textoDoTerminal(id) }
        noSistema { it.configuracoes.orientacao = Orientacao.AUTOMATICA }
    }

    @Test fun tecladoFisicoCopiaEColaNoExploradorSemAbrirOVirtual() {
        home.mkdirs()
        noSistema { s ->
            s.explorador.salvarTexto(s.explorador.criarArquivo(s.pastaDe(Local.DOCUMENTOS), "a.txt"), "copiar")
            s.abrirLocal(Local.DOCUMENTOS)
        }
        esperarNaTela("item-a.txt")
        compose.onNodeWithTag("item-a.txt").performClick()
        compose.waitUntil(3_000) { runCatching { compose.onNodeWithTag("item-a.txt").assertIsSelected() }.isSuccess }
        fun ctrl(tecla: Int) {
            val t = android.os.SystemClock.uptimeMillis()
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach {
                InstrumentationRegistry.getInstrumentation().sendKeySync(android.view.KeyEvent(t, t, it, tecla, 0, android.view.KeyEvent.META_CTRL_ON))
            }
            compose.waitForIdle()
        }
        ctrl(android.view.KeyEvent.KEYCODE_C)
        ctrl(android.view.KeyEvent.KEYCODE_V)
        esperar("cópia pelo teclado") { File(home, "Documentos/a (2).txt").let { it.exists() && it.readText() == "copiar" } }
        var virtual = true
        cena.onActivity { virtual = it.window.decorView.rootWindowInsets.isVisible(android.view.WindowInsets.Type.ime()) }
        assertFalse("o teclado virtual não deve abrir", virtual)
    }

    @Test fun paineisDaBandejaAbrem() {
        compose.onNodeWithTag("rapido").performClick()
        compose.onNodeWithTag("ajustes-rapidos").assertIsDisplayed()
        compose.onNodeWithTag("volume").assertIsDisplayed()
        compose.onNodeWithTag("relogio").performClick()
        compose.onNodeWithTag("agenda").assertIsDisplayed()
        compose.onNodeWithTag("mes-seguinte").performClick()
        compose.onNodeWithTag("relogio").performClick()
        compose.onNodeWithTag("agenda").assertDoesNotExist()
    }

    @Test fun todasAsCategoriasDeConfiguracaoAbrem() {
        abrirPeloMenu(Programa.CONFIGURACOES)
        CategoriaDeAjuste.entries.forEach {
            noSistema { s -> s.categoria = it.name }
            compose.onAllNodesWithText(it.titulo).fetchSemanticsNodes().let { n -> assertTrue(it.name, n.isNotEmpty()) }
        }
    }

    /** Faz o backup de verdade, apaga os dados, restaura e confere arquivos e configurações. */
    @Test fun backupDevolveArquivosEConfiguracoesDepoisDeApagarTudo() {
        val zip = File(contexto.cacheDir, "teste.zip").apply { delete() }
        val destino = android.net.Uri.fromFile(zip)
        val dados = ByteArray(2_000_000) { (it * 17).toByte() }
        fun esperarBackup() = esperar("backup terminar") { noSistema { it.backup.estado !is EstadoDoBackup.Trabalhando } }
        val editor = abrirPeloMenu(Programa.EDITOR)
        compose.onNodeWithTag("texto-$editor").performTextInput("rascunho aberto")
        noSistema { s ->
            File(home, "Documentos/Projeto").mkdirs()
            File(home, "Documentos/Projeto/dados.bin").writeBytes(dados)
            File(home, "Documentos/ação.txt").writeText("olá")
            s.configuracoes.modo = Modo.CLARO
            s.configuracoes.escala = 95
            s.configuracoes.atalhos = listOf("TERMINAL")
            s.configuracoes.modoDeUso = xos.nucleo.ModoDeUso.ECONOMICO
            s.web.alternarFavorito(Endereco("Exemplo", "https://example.com/"))
            s.backup.copiarPara(destino, s.textosNaoSalvos())
        }
        esperarBackup()
        noSistema { s -> assertTrue("${s.backup.estado}", s.backup.estado is EstadoDoBackup.Feito); assertTrue(s.backup.ultimo > 0) }

        sairEsperando("sair")
        assertTrue(home.deleteRecursively())
        listOf("configuracoes", "navegador").forEach { contexto.getSharedPreferences(it, 0).edit().clear().commit() }
        cena = ActivityScenario.launch(MainActivity::class.java)
        assertEquals(Modo.ESCURO, noSistema { it.configuracoes.modo })

        // Pela tela, como a pessoa faria depois de escolher o arquivo.
        abrirPeloMenu(Programa.CONFIGURACOES)
        noSistema { it.categoria = "BACKUP"; it.backup.conferir(destino) }
        esperarBackup()
        compose.onNodeWithTag("confirmar").performClick()
        esperarNaTela("backup-feito")
        assertTrue(dados.contentEquals(File(home, "Documentos/Projeto/dados.bin").readBytes()))
        assertEquals("olá", File(home, "Documentos/ação.txt").readText())
        assertEquals("rascunho aberto", File(home, "Rascunhos/Sem título.txt").readText())
        noSistema { s ->
            assertEquals(Modo.CLARO, s.configuracoes.modo)
            assertEquals(95, s.configuracoes.escala)
            assertEquals(listOf("TERMINAL"), s.configuracoes.atalhos)
            assertFalse(s.configuracoes.animar)
            assertEquals("https://example.com/", s.web.favoritos.single().url)
        }
        assertFalse(File(contexto.filesDir, "restaurando").exists())

        // Um backup estragado é recusado e não muda nada.
        zip.writeBytes(zip.readBytes().copyOf(zip.length().toInt() / 2))
        noSistema { it.backup.restaurarDe(destino) }
        esperarBackup()
        noSistema { s ->
            assertTrue("${s.backup.estado}", s.backup.estado is EstadoDoBackup.Falhou)
            assertEquals(Modo.CLARO, s.configuracoes.modo)
            s.web.alternarFavorito(s.web.favoritos.single())
        }
        zip.delete()
    }

    @Test fun configuracaoComTipoErradoNaoEntraNemImpedeDeAbrir() {
        val p = contexto.getSharedPreferences("configuracoes", 0)
        noSistema { s ->
            s.configuracoes.escala = 90
            val r = runCatching { importarPreferencias(p, """{"escala":{"s":"grande"}}""") { s.configuracoes.reler() } }
            assertTrue(r.exceptionOrNull() is java.io.IOException)
            assertEquals(90, s.configuracoes.escala)
        }
        assertEquals(90, Configuracoes(contexto).escala)
    }

    @Test fun modoDeUsoLimitaPaginasEAnimacoes() {
        Servidor("<title>P</title>oi".toByteArray(), "text/html").use { srv ->
            val id = abrirPeloMenu(Programa.NAVEGADOR)
            fun carregadas() = noSistema { s -> s.paginas[id]!!.abas.count { it.carregada } }
            repeat(3) { noSistema { s -> s.novaPagina(id, srv.url) }; compose.waitForIdle(); esperar("página abrir") { noSistema { s -> s.paginas[id]!!.pagina!!.carregada } } }
            assertEquals(4, carregadas())
            noSistema { it.configuracoes.modoDeUso = xos.nucleo.ModoDeUso.ECONOMICO }
            compose.waitForIdle()
            esperar("uma na tela e uma em espera") { carregadas() == 2 }
            assertTrue("a da tela continua", noSistema { it.paginas[id]!!.pagina!!.carregada })
            assertFalse(noSistema { it.configuracoes.animar })
            noSistema { it.configuracoes.modoDeUso = xos.nucleo.ModoDeUso.EQUILIBRADO }
            assertTrue(noSistema { it.configuracoes.animar })
        }
    }

    @Test fun semMotorNemTermuxExplicaEmVezDeFingir() {
        org.junit.Assume.assumeTrue(noSistema { it.termux.situacao() } == xos.nucleo.Situacao.NAO_INSTALADO)
        abrirPeloMenu(Programa.WINDOWS)
        esperarNaTela("windows-sem-motor")
        abrirPeloMenu(Programa.LINUX)
        compose.onNodeWithTag("linux-sem-termux").assertIsDisplayed()
        val r = kotlinx.coroutines.runBlocking { noSistema { it.termux }.executar(xos.nucleo.Comando("/x")) }
        assertEquals("O Termux não está instalado", r.falha)
    }

    @Test fun encerrarSessoesApagaCookiesDosSites() {
        val c = android.webkit.CookieManager.getInstance()
        noSistema { c.setCookie("http://127.0.0.1/", "conta=aberta") }
        esperar("cookie") { noSistema { c.getCookie("http://127.0.0.1/") } == "conta=aberta" }
        abrirPeloMenu(Programa.CONFIGURACOES)
        noSistema { it.categoria = "PRIVACIDADE" }
        compose.onNodeWithTag("encerrar-sites").performScrollTo().performClick()
        esperar("cookies apagados") { noSistema { c.getCookie("http://127.0.0.1/") } == null }
    }

    /** Abre e fecha janelas muitas vezes. A memória pode oscilar, mas não pode crescer sem parar. */
    @Test fun usoRepetidoNaoAcumulaMemoria() {
        val programas = listOf(Programa.TERMINAL, Programa.EDITOR, Programa.ARQUIVOS, Programa.MONITOR, Programa.NAVEGADOR)
        fun rodada(vezes: Int): Long {
            repeat(vezes) {
                programas.forEach { p -> noSistema { it.abrir(p) }; compose.waitForIdle() }
                noSistema { s -> s.janelas.janelas.map { it.id }.forEach(s::fechar) }
                compose.waitForIdle()
            }
            Runtime.getRuntime().gc(); Thread.sleep(1_500)
            return android.os.Debug.getPss() / 1024
        }
        val medidas = listOf(rodada(5), rodada(10), rodada(10), rodada(10))
        android.util.Log.i("XOS_SAIDA", "memória depois de 5, 15, 25 e 35 rodadas: $medidas MB")
        assertTrue(noSistema { it.terminais.isEmpty() && it.paginas.isEmpty() && it.documentos.isEmpty() })
        assertTrue("cresceu demais: $medidas", medidas.last() - medidas[1] < 30)
    }

    @Test fun areasDeTrabalhoPelaBarra() {
        val a = abrirPeloMenu(Programa.TERMINAL)
        escrever(a, "X=viva\r")
        compose.onNodeWithTag("areas").performClick()
        compose.onNodeWithTag("opcao-Área 2").performClick()
        compose.onNodeWithTag("janela-$a").assertDoesNotExist()
        val b = abrirPeloMenu(Programa.CALCULADORA)
        noSistema { it.mostrarAreaDeTrabalho() }
        noSistema { it.irParaMesa(0) }
        compose.onNodeWithTag("janela-$a").assertIsDisplayed()
        compose.onNodeWithTag("janela-$b").assertDoesNotExist()
        escrever(a, "echo a-\$X\r")
        esperar("mesma sessão") { "a-viva" in textoDoTerminal(a) }
        // Tocar na barra leva à área em que o programa está.
        compose.onNodeWithTag("barra-CALCULADORA").performScrollTo().performClick()
        compose.onNodeWithTag("janela-$b").assertIsDisplayed()
        assertEquals(1, noSistema { it.janelas.mesa })
        noSistema { it.levarParaMesa(b, 0) }
        assertTrue(noSistema { it.janelas.ativa } == null)
    }

    @Test fun jogosMedemAntesEDepoisSemInventar() {
        abrirPeloMenu(Programa.JOGOS)
        compose.onNodeWithTag("jogos").assertIsDisplayed()
        noSistema { s ->
            val pacote = "exemplo.de.jogo"
            s.jogos.aoAbrir(pacote)
            assertTrue("menos de um minuto não é partida", s.jogos.aoVoltar() == null)
            val m = s.jogos.medir()
            assertTrue("$m", m.ramTotal > 0 && m.ramLivre in 1..m.ramTotal && m.bateria in 0..100)
            s.jogos.guardar(pacote, PerfilDeJogo("Gráficos: Suave", xos.nucleo.Compatibilidade.FUNCIONA, false, listOf(Partida(m, m.copy(em = m.em + 600_000)))))
            val lido = s.jogos.perfil(pacote)
            assertEquals("Gráficos: Suave", lido.ajustes)
            assertEquals(m, lido.partidas.single().antes)
            contexto.getSharedPreferences("jogos", 0).edit().clear().commit()
        }
    }

    @Test fun analiseRodaSozinhaNaPrimeiraAberturaEMostraAsNotas() {
        cena.close()
        contexto.getSharedPreferences("analise", 0).edit().clear().commit()
        cena = ActivityScenario.launch(MainActivity::class.java)
        esperar("análise automática") { noSistema { s -> s.diagnostico.jaFeito && s.avisos.any { "Análise" in it.titulo } } }
        val a = noSistema { it.diagnostico.atual!! }
        assertTrue("${a.ficha}", a.ficha.ramTotal > 0 && a.ficha.espacoLivre > 0 && !a.ficha.gpu.isNullOrBlank())
        android.util.Log.i("XOS_LEITURA", "${a.ficha} ${a.notas.map { "${it.uso}=${it.nota}" }}")
        abrirPeloMenu(Programa.DIAGNOSTICO)
        xos.nucleo.UsoDoAparelho.entries.forEach {
            compose.onNodeWithTag("diagnostico").performScrollToNode(hasTestTag("nota-${it.name}"))
            compose.onNodeWithTag("nota-${it.name}").assertIsDisplayed()
        }
        val modo = xos.nucleo.modoRecomendado(a.ficha).first
        noSistema { s -> s.configuracoes.modoDeUso = xos.nucleo.ModoDeUso.entries.first { it != modo } }
        compose.onNodeWithTag("diagnostico").performScrollToNode(hasTestTag("aplicar-modo"))
        compose.onNodeWithTag("aplicar-modo").performClick()
        assertEquals(modo, noSistema { it.configuracoes.modoDeUso })
    }

    /** Eventos montados aqui: provam o caminho do teste, não a compatibilidade com um aparelho real. */
    @Test fun testeDeEntradaMostraTeclasMouseEParaAoFechar() {
        val id = abrirPeloMenu(Programa.PERIFERICOS)
        assertFalse(noSistema { it.testandoEntrada })
        compose.onNodeWithTag("testar-entrada").performClick()
        compose.onNodeWithTag("painel-de-teste").assertIsDisplayed()
        assertTrue(noSistema { it.testandoEntrada })
        fun tecla(acao: Int, codigo: Int) = noSistema { it.perifericos.anotarTecla(android.view.KeyEvent(acao, codigo)) }
        tecla(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(listOf("BUTTON A"), noSistema { it.perifericos.pressionadas.values.toList() })
        tecla(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BUTTON_A)
        assertTrue(noSistema { it.perifericos.pressionadas.isEmpty() && it.perifericos.totalDeTeclas == 1 })
        compose.onNodeWithTag("ultimas-teclas").assertTextContains("BUTTON A")
        val t = android.os.SystemClock.uptimeMillis()
        val rolar = android.view.MotionEvent.obtain(
            t, t, android.view.MotionEvent.ACTION_SCROLL, 1,
            arrayOf(android.view.MotionEvent.PointerProperties().apply { toolType = android.view.MotionEvent.TOOL_TYPE_MOUSE }),
            arrayOf(android.view.MotionEvent.PointerCoords().apply { x = 30f; y = 40f; setAxisValue(android.view.MotionEvent.AXIS_VSCROLL, 2f) }),
            0, android.view.MotionEvent.BUTTON_SECONDARY, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_MOUSE, 0,
        )
        cena.onActivity { it.dispatchGenericMotionEvent(rolar) }
        noSistema { s ->
            assertEquals("30 x 40", s.perifericos.mouse)
            assertEquals("direito", s.perifericos.botoesDoMouse)
            assertEquals(2f, s.perifericos.rolagem)
        }
        // A tecla do próprio celular não é tomada pelo teste.
        assertFalse(noSistema { it.perifericos.receberTecla(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_UP)) })
        compose.onNodeWithTag("fechar-$id").performClick()
        compose.waitForIdle()
        assertFalse(noSistema { it.perifericos.testando })
    }

    @Test fun cadaProgramaNasceEmUmLugarSoEDaParaEsconder() {
        val todos = Configuracoes.NA_BARRA + Configuracoes.NA_MESA + Configuracoes.NO_MENU
        assertEquals(todos.size, todos.toSet().size)
        noSistema { it.configuracoes.escondidos = listOf("JOGOS", "EDITOR") }
        compose.onNodeWithTag("icone-JOGOS").assertDoesNotExist()
        compose.onNodeWithTag("icone-WINDOWS").assertIsDisplayed()
        assertTrue("essencial não some", noSistema { it.configuracoes.mostra(Programa.EDITOR) })
        noSistema { it.configuracoes.instalacaoLeve = true }
        compose.onNodeWithTag("icone-WINDOWS").assertDoesNotExist()
        compose.onNodeWithTag("menu").performClick()
        compose.onNodeWithTag("menu-EDITOR").assertIsDisplayed()
        compose.onNodeWithTag("menu-TERMINAL").assertDoesNotExist()
    }

    @Test fun lojaSeparaPorSecaoPesquisaENaoPrometeSemEmulador() {
        abrirPeloMenu(Programa.LOJA)
        compose.onNodeWithTag("loja-JOGOS").performClick()
        compose.onNodeWithTag("loja").performScrollToNode(hasTestTag("loja-item-Roblox"))
        compose.onNodeWithTag("loja-PC").performClick()
        esperar("ler o aparelho") { noSistema { it.diagnostico.atual != null } }
        compose.waitForIdle()
        compose.onNodeWithTag("loja").performScrollToNode(hasTestTag("loja-item-Valorant"))
        compose.onNodeWithTag("loja-instalar-Valorant").assertDoesNotExist()
        compose.onNodeWithTag("loja").performScrollToNode(hasTestTag("loja-instalar-Steam"))
        compose.onNodeWithTag("loja-instalar-Steam").performClick()
        assertEquals("sem emulador, leva a preparar", "WINDOWS", noSistema { it.janelas.ativa?.programa })
        // Procurar um emulador leva à Emulação, e não à loja do Android nem a um site.
        abrirPeloMenu(Programa.LOJA)
        // A janela volta como estava, com a lista rolada.
        compose.onNodeWithTag("loja").performScrollToNode(hasTestTag("loja-busca"))
        compose.onNodeWithTag("loja-busca").performTextReplacement("winlator")
        compose.onNodeWithTag("loja-procurar-fora").assertDoesNotExist()
        compose.onNodeWithTag("loja").performScrollToNode(hasTestTag("loja-busca-emulador"))
        compose.onNodeWithTag("loja-busca-emulador").performClick()
        assertEquals("WINDOWS", noSistema { it.janelas.ativa?.programa })
        assertEquals("nomes únicos", Loja.ITENS.size, Loja.ITENS.map { it.nome }.toSet().size)
        assertTrue(Loja.ITENS.mapNotNull { (it.origem as? Origem.Computador)?.endereco ?: (it.origem as? Origem.Site)?.endereco }.all { it.startsWith("https://") })
    }

    @Test fun motorSoFicaProntoSeOArquivoConferir() {
        val dados = ByteArray(300_000) { (it % 251).toByte() }
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(dados).joinToString("") { "%02x".format(it) }
        Servidor(dados, "application/octet-stream").use { srv ->
            val m = noSistema { it.motor }
            val certa = FonteDoMotor(listOf(srv.url), dados.size.toLong(), dados.size.toLong(), sha, 0)
            fun trazer(f: FonteDoMotor) = kotlinx.coroutines.runBlocking { m.fonte = f; runCatching { m.trazer() } }
            assertTrue("arquivo trocado", trazer(certa.copy(sha256 = "0".repeat(64))).isFailure)
            assertFalse(m.pronto.exists())
            assertTrue("maior que o anunciado", trazer(certa.copy(tamanho = 10, parte = 10)).isFailure)
            File(contexto.filesDir, "motor").deleteRecursively()
            assertTrue("sem espaço", trazer(certa.copy(folga = Long.MAX_VALUE / 2)).isFailure)
            assertTrue(trazer(certa).getOrThrow().readBytes().contentEquals(dados))
            assertFalse("preparar só com um toque", noSistema { it.emulacao.estado } is EstadoDaEmulacao.Preparando)
            // Quem já tem o motor anterior baixa só a diferença, e um remendo errado não vira motor.
            val antigo = File(contexto.cacheDir, "antigo").apply { writeBytes(dados.copyOf(200_000)) }
            val receita = "2\nC 0 200000\nL 100000\n".toByteArray() + dados.copyOfRange(200_000, 300_000)
            val gz = java.io.ByteArrayOutputStream().also { s -> java.util.zip.GZIPOutputStream(s).use { it.write(receita) } }.toByteArray()
            Servidor(gz, "application/gzip").use { outro ->
                fun remendar(f: FonteDoMotor) = kotlinx.coroutines.runBlocking { m.fonte = f; m.pronto.delete(); runCatching { m.remendar(antigo, Remendo(outro.url, 200_000, gz.size.toLong())) } }
                assertTrue(remendar(certa).getOrThrow().readBytes().contentEquals(dados))
                assertTrue(remendar(certa.copy(sha256 = "0".repeat(64))).isFailure)
                assertFalse(m.pronto.exists())
            }
            antigo.delete()
            File(contexto.filesDir, "motor").deleteRecursively()
        }
    }

    @Test fun redeEmConfiguracoesPassaAMostrarVelocidade() {
        abrirPeloMenu(Programa.CONFIGURACOES)
        noSistema { it.categoria = "REDE" }
        // A primeira leitura não tem com o que comparar; a segunda já traz bytes por segundo.
        esperar("velocidade da rede") {
            // O relógio da tela é simulado nos testes: a espera entre leituras só passa se for avançada.
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            compose.onAllNodesWithText("/s", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun bluetoothTemUmaCentralSo() {
        compose.onNodeWithTag("rapido").performClick()
        compose.onNodeWithTag("quadro-Bluetooth").performClick()
        assertEquals("PERIFERICOS", noSistema { it.janelas.ativa?.programa })
        noSistema { it.abrirConfiguracoes("BLUETOOTH") }
        compose.onNodeWithTag("abrir-perifericos").performClick()
        assertEquals("PERIFERICOS", noSistema { it.janelas.ativa?.programa })
        assertEquals("uma janela só", 1, noSistema { s -> s.janelas.janelas.count { it.programa == "PERIFERICOS" } })
    }

    @Test fun processosViraramAbaEAtalhosAntigosContinuamValendo() {
        abrirPeloMenu(Programa.MONITOR)
        compose.onNodeWithTag("aba-do-monitor-PROCESSOS").performClick()
        compose.onNodeWithTag("processos").assertIsDisplayed()
        compose.onNodeWithTag("aba-do-monitor-DESEMPENHO").performClick()
        esperarNaTela("monitor")
        contexto.getSharedPreferences("configuracoes", 0).edit().putString("fixados", "PROCESSOS\nTERMINAL\nMONITOR\nTESTES\nDIAGNOSTICO").commit()
        noSistema { it.configuracoes.reler() }
        assertEquals(listOf("MONITOR", "TERMINAL", "DIAGNOSTICO"), noSistema { it.configuracoes.fixados })
        assertFalse("ícone repetido", noSistema { Programa.ARQUIVOS.name in it.configuracoes.atalhos })
    }

    @Test fun roteiroDeTestesGeraRelatorioSemDadosPessoais() {
        contexto.getSharedPreferences("testes", 0).edit().clear().commit()
        File(home, "segredo-da-pessoa.txt").writeText("x")
        abrirPeloMenu(Programa.DIAGNOSTICO)
        compose.onNodeWithTag("enviar-relatorio").assertIsDisplayed()
        compose.onNodeWithTag("aba-da-analise-TESTES").performClick()
        compose.onNodeWithTag("medir-uso").performClick()
        compose.onNodeWithTag("medir-uso").performClick()
        compose.onNodeWithTag("uso-medido").assertIsDisplayed()
        compose.onNodeWithTag("testes").performScrollToNode(hasTestTag("teste-ABERTURA-PASSOU"))
        compose.onNodeWithTag("teste-ABERTURA-PASSOU").performClick()
        val texto = noSistema { it.testes.relatorio("Equilibrado", 900, listOf("400 ms")) }
        assertTrue(texto, "Abrir e sair: Passou" in texto && "Janelas: Pendente" in texto && android.os.Build.MODEL in texto && "RAM em uso" in texto)
        val completo = noSistema { it.diagnostico }.resumo() + noSistema { it.perifericos.resumo() }
        assertTrue("$completo", completo.any { "Jogos leves" in it } && completo.any { "PERIFÉRICOS" in it })
        assertFalse(texto, "segredo-da-pessoa" in texto)
    }

    /** Usa o próprio APK instalado como se fosse a versão anunciada. */
    @Test fun atualizacaoConfereOArquivoAntesDeInstalar() {
        val apk = File(contexto.applicationInfo.sourceDir).readBytes()
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        Servidor(apk, "application/octet-stream").use { srv ->
            val a = noSistema { it.atualizador }
            a.endereco = srv.url
            val certa = VersaoNova(a.codigoAtual, "x", srv.url, sha, apk.size.toLong(), emptyList())
            assertTrue(a.trazer(certa).exists())
            // Continua do arquivo já baixado, mesmo sem o servidor certo.
            assertTrue(a.trazer(certa.copy(apk = "http://127.0.0.1:1/x.apk")).exists())
            fun recusa(v: VersaoNova) = assertTrue("$v", runCatching { a.trazer(v) }.exceptionOrNull() is java.io.IOException)
            recusa(certa.copy(sha256 = "0".repeat(64)))
            recusa(certa.copy(codigo = a.codigoAtual + 1))
            recusa(certa.copy(tamanho = apk.size - 1L))
            recusa(certa.copy(apk = "https://example.com/a.apk"))
            assertTrue(File(contexto.cacheDir, "atualizacao").list().orEmpty().isEmpty())
        }
        val anuncio = """{"codigo":999,"versao":"9.9","apk":"cobalto.apk","sha256":"aa","tamanho":10,"novidades":["Teste"]}"""
        Servidor(anuncio.toByteArray(), "application/json").use { srv ->
            noSistema { it.atualizador.endereco = srv.url; it.atualizador.procurar(silencioso = true) }
            esperarNaTela("atualizar-depois")
            compose.onNodeWithTag("atualizar-depois").performClick()
            compose.onNodeWithTag("atualizar-depois").assertDoesNotExist()
            noSistema { it.atualizador.procurar(silencioso = true) }
            esperar("segunda procura") { noSistema { it.atualizador.estado } is EstadoDaAtualizacao.Disponivel }
            assertTrue("não insiste depois de Agora não", noSistema { it.atualizador.oferta } == null)
        }
    }

    @Test fun permissoesDoAplicativoVemDoAndroid() {
        noSistema { it.carregarAplicativos() }
        esperar("aplicativos") { noSistema { it.aplicativos.isNotEmpty() } }
        abrirPeloMenu(Programa.APLICATIVOS)
        val app = noSistema { s -> s.aplicativos.first { "settings" in it.pacote } }
        compose.onNodeWithTag("busca-de-aplicativos").performTextInput(app.pacote)
        compose.onNodeWithTag("acoes-${app.pacote}").performClick()
        compose.onNodeWithTag("opcao-Ver permissões").performClick()
        compose.onNodeWithTag("permissoes-do-app").assertIsDisplayed()
        compose.onNodeWithTag("fechar-permissoes").performClick()
    }
}
