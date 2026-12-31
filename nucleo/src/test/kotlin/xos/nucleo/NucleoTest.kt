package xos.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NucleoTest {
    @get:Rule val pasta = TemporaryFolder()

    @Test fun falhaDeLeituraViraIndisponivelComMotivo() {
        val r = ler("Temperatura", "/sys/x") { throw java.io.IOException("Permission denied") }
        assertEquals(Leitura.Indisponivel("Temperatura", "Falha ao ler: Permission denied", "/sys/x"), r)
        assertTrue(ler("GPU", "nenhuma") { null } is Leitura.Indisponivel)
    }

    @Test fun formatos() {
        assertEquals("512 B", formatarBytes(512))
        assertEquals("1,5 KB", formatarBytes(1536))
        assertEquals("8,0 GB", formatarBytes(8L * 1024 * 1024 * 1024))
        assertEquals("1 h 5 min", formatarDuracao(3900))
        assertEquals("42 s", formatarDuracao(42))
    }

    @Test fun taxaIgnoraContadorReiniciado() {
        assertEquals(2000L, taxaPorSegundo(1000, 2000, 500))
        assertNull(taxaPorSegundo(2000, 10, 500))
        assertNull(taxaPorSegundo(1, 2, 0))
    }

    @Test fun statAceitaNomeComEspacosEParenteses() {
        val linha = "321 (sh (x) y) S 100 321 321 0 -1 0 1 2 3 4 70 30 0 0 20 0 1 0 555 1000 250 0"
        assertEquals(EstadoDeProcesso(321, "sh (x) y", 'S', 100, 100, 250), interpretarStat(linha))
        assertNull(interpretarStat("lixo"))
        assertNull(interpretarStat("1 (a) S 2"))
    }

    @Test fun historicoSobreviveAReabertura() {
        val f = File(pasta.root, "sub/h.log")
        var t = 0L
        Historico(f) { ++t }.apply {
            registrar(Nivel.INFO, "Terminal", "aberto")
            registrar(Nivel.ERRO, "Monitor", "linha 1\nlinha\t2 \\n fim")
        }
        val lidos = Historico(f).listar()
        assertEquals(listOf("linha 1\nlinha\t2 \\n fim", "aberto"), lidos.map { it.mensagem })
        assertEquals(Nivel.ERRO, lidos.first().nivel)
    }

    @Test fun historicoRespeitaOLimiteEIgnoraLinhaCorrompida() {
        val f = File(pasta.root, "h.log").apply { writeText("lixo\n") }
        val h = Historico(f, limite = 3)
        repeat(10) { h.registrar(Nivel.INFO, "m", "$it") }
        assertEquals(listOf("9", "8", "7"), Historico(f, limite = 3).listar().map { it.mensagem })
        h.limpar()
        assertTrue(Historico(f).listar().isEmpty())
    }

    @Test fun historicoNaoLancaQuandoNaoConsegueGravar() {
        val bloqueio = pasta.newFile("arquivo")
        val h = Historico(File(bloqueio, "h.log"))
        h.registrar(Nivel.INFO, "m", "x")
        assertEquals(1, h.listar().size)
    }

    @Test fun usoDeCpuEntreAmostras() {
        val a = interpretarTempoDeCpu("cpu  100 0 100 700 100 0 0 0 50 0")!!
        assertEquals(TempoDeCpu(1000, 800), a)
        val b = interpretarTempoDeCpu("cpu  200 0 150 740 110 0 0 0 50 0")!!
        assertEquals(0.75f, b.usoDesde(a)!!, 0.001f)
        assertNull(a.usoDesde(null))
        assertNull(a.usoDesde(a))
        assertNull(interpretarTempoDeCpu("cpu0 1 2 3 4 5 6 7 8"))
    }

    @Test fun aspasProtegemQualquerNomeNoShell() {
        listOf("a b", "it's", "\$(id)", "`x`; rm -rf /", "-n\n\"").forEach { nome ->
            val p = ProcessBuilder("sh", "-c", "printf %s " + entreAspas(nome)).start()
            assertEquals(nome, p.inputStream.bufferedReader().readText())
        }
    }

    @Test fun calculadoraAcertaContas() {
        mapOf(
            "2+3×4" to "14", "(2+3)*4" to "20", "0,1+0,2" to "0,3", "-2^2" to "-4", "2^-1" to "0,5",
            "2^3^2" to "512", "50%" to "0,5", "200×10%" to "20", "√(9)+√16" to "7", "2(3+4)" to "14",
            "10÷4" to "2,5", "1/3" to "0,333333333333333", "--5" to "5", "7-−2" to "9", " 1 000 + 1 " to "1001",
            "1/3×3" to "1", "9999999999×9999999999" to "9,999999998E+19", "2√9" to "6", "2^0,5^2" to "1,18920711500272",
        ).forEach { (conta, certo) -> assertEquals(conta, certo, formatarResultado(calcular(conta))) }
    }

    @Test fun calculadoraExplicaErrosSemQuebrar() {
        listOf(
            "", "2+", "1/0", "0^-1", "(2", "2)", "1,2,3", "√-1", "abc", "9^999999", "(".repeat(400), "-".repeat(400) + "1",
            "999^999^2", "5 5 x",
        ).forEach { conta ->
            val e = runCatching { calcular(conta) }.exceptionOrNull()
            assertTrue("$conta -> $e", e is ErroDeCalculo && !e.message.isNullOrBlank())
        }
    }

    @Test fun barraDoNavegador() {
        assertEquals("https://exemplo.com.br/a?b=1", enderecoOuPesquisa(" exemplo.com.br/a?b=1 "))
        assertEquals("http://localhost:8000/x", enderecoOuPesquisa("localhost:8000/x"))
        assertEquals("https://a.com", enderecoOuPesquisa("https://a.com"))
        assertEquals("https://duckduckgo.com/?q=pre%C3%A7o+do+p%C3%A3o", enderecoOuPesquisa("preço do pão"))
        assertEquals("https://duckduckgo.com/?q=kotlin", enderecoOuPesquisa("kotlin"))
        assertEquals("https://duckduckgo.com/?q=javascript%3Aalert%281%29", enderecoOuPesquisa("javascript:alert(1)"))
        assertEquals("https://duckduckgo.com/?q=file%3A%2F%2F%2Fdata", enderecoOuPesquisa("file:///data"))
    }

    @Test fun memoriaVirtualSeparadaDaRam() {
        val texto = "MemTotal:        7890000 kB\nSwapCached:       10 kB\nSwapTotal:       8388604 kB\nSwapFree:        8000000 kB\n"
        assertEquals(MemoriaVirtual(8388604L * 1024, 8000000L * 1024), interpretarMemoriaVirtual(texto))
        assertNull("sem troca não é zero", interpretarMemoriaVirtual("SwapTotal: 0 kB\nSwapFree: 0 kB"))
        assertNull(interpretarMemoriaVirtual("MemTotal: 1 kB"))
    }

    @Test fun atalhoExportadoPeloMotorDoWindows() {
        val a = lerAtalhoDoWindows(
            "/sdcard/Winlator/Shortcuts/Bloco de Notas.desktop",
            """
            [Desktop Entry]
            Name=Bloco de Notas
            Exec=env WINEPREFIX="/home/xuser/.wine" wine C:\\\\Program\ Files\\\\Notas\\\\notas.exe
            Icon=1234_notas.0
            container_id:3

            [Extra Data]
            screenSize=1280x720
            """.trimIndent(),
        )
        assertEquals("Bloco de Notas", a.nome)
        assertEquals(3, a.ambiente)
        assertEquals("C:\\Program Files\\Notas\\notas.exe", a.programa)
        assertEquals(mapOf("screenSize" to "1280x720"), a.ajustes)
        assertNull(lerAtalhoDoWindows("x.desktop", "[Desktop Entry]\nExec=wine a.exe\ncontainer_id:abc").ambiente)
        assertEquals(2, lerAtalhoDoWindows("x.desktop", "container_id=2").ambiente)
        assertNull(lerAtalhoDoWindows("x.desktop", "lixo\u0000").programa)
    }

    @Test fun medidasVaoEVoltamESaoComparadas() {
        val gb = 1024L * 1024 * 1024
        val a = Medida(1_000, 80, false, 31.5, 3 * gb, 8 * gb, 100, 0)
        assertEquals(a, Medida.ler(a.gravar()))
        val semDados = a.copy(bateria = null, temperatura = null, calor = null)
        assertEquals(semDados, Medida.ler(semDados.gravar()))
        assertNull(Medida.ler("lixo"))
        val b = a.copy(em = 1_801_000, bateria = 71, temperatura = 38.0, ramLivre = 2 * gb, calor = 1)
        assertEquals(
            listOf("Duração: 30 min", "Bateria: 80 % para 71 %", "Temperatura da bateria: 31,5 °C para 38,0 °C", "RAM livre: 3,0 GB para 2,0 GB", "Limitação por calor no fim: leve"),
            comparar(a, b),
        )
        assertEquals(listOf("Duração: 0 s", "RAM livre: 3,0 GB para 3,0 GB"), comparar(semDados, semDados))
    }

    @Test fun conselhosSoAparecemComMotivoMedido() {
        val gb = 1024L * 1024 * 1024
        val bom = Medida(0, 90, false, 30.0, 4 * gb, 8 * gb, 1, 0)
        assertEquals(emptyList<String>(), conselhosParaJogar(bom, false, 50 * gb))
        val ruim = Medida(0, 15, false, 41.0, gb, 8 * gb, 1, 2)
        assertEquals(6, conselhosParaJogar(ruim, true, gb).size)
        assertTrue(conselhosParaJogar(bom.copy(carregando = true, bateria = 10), false, 50 * gb).single().contains("carregador"))
    }

    @Test fun remendoMontaOArquivoNovoERecusaOEstragado() {
        val velho = java.io.File.createTempFile("velho", null).apply { writeBytes("0123456789".toByteArray()) }
        fun montar(r: String, limite: Long = 100) = java.io.RandomAccessFile(velho, "r").use { a ->
            java.io.ByteArrayOutputStream().also { aplicarRemendo(a, r.byteInputStream(), it, limite) }.toString()
        }
        assertEquals("novo234fim", montar("3\nL 4\nC 2 3\nL 3\nnovofim"))
        listOf("3\nL 4\nC 2 3\nL 3\nnovo", "1\nC 8 5\n", "1\nC -1 5\n", "1\nX 1\n", "99999999\n", "abc").forEach {
            assertTrue(it, runCatching { montar(it) }.isFailure)
        }
        assertTrue(runCatching { montar("1\nC 0 10\n", limite = 5) }.isFailure)
        velho.delete()
    }

    @Test fun planoDeEmulacaoExplicaOQueImpede() {
        val gb = 1024L * 1024 * 1024
        val f = FichaDoAparelho(8 * gb, 40 * gb, 8, 2200, true, "Mali-G57 MC2", VersaoGrafica(1, 3), false)
        assertNull(planejarEmulacao(f, true, 4 * gb).impedimento)
        assertEquals(Nota.LIMITADA, planejarEmulacao(f, true, 4 * gb).nota)
        assertTrue("ARM" in planejarEmulacao(f, false, 4 * gb).impedimento!!)
        assertTrue("Vulkan" in planejarEmulacao(f.copy(vulkan = null), true, 4 * gb).impedimento!!)
        assertTrue("espaço" in planejarEmulacao(f.copy(espacoLivre = gb), true, 4 * gb).impedimento!!)
    }

    @Test fun lojaNaoOfereceOQueNaoRoda() {
        val gb = 1024L * 1024 * 1024
        val infinix = FichaDoAparelho(8 * gb, 40 * gb, 8, 2200, true, "Mali-G57 MC2", VersaoGrafica(1, 3), false)
        fun s(e: Exigencia, f: FichaDoAparelho = infinix, arm: Boolean = true) = selar(e, f, arm).first
        assertEquals(Selo.COMPATIVEL, s(Exigencia.JOGO_DE_CELULAR))
        assertEquals(Selo.NAO_RODA, s(Exigencia.FORTNITE))
        assertEquals(Selo.COMPATIVEL, s(Exigencia.FORTNITE, infinix.copy(gpu = "Adreno (TM) 740")))
        assertEquals(Selo.COMPATIVEL, s(Exigencia.FORTNITE, infinix.copy(gpu = "Adreno 530")))
        assertEquals(Selo.NAO_RODA, s(Exigencia.FORTNITE, infinix.copy(gpu = "Mali-G72 MP3")))
        assertEquals(Selo.LIMITADO, s(Exigencia.FORTNITE, infinix.copy(gpu = null)))
        assertEquals(Selo.LIMITADO, s(Exigencia.EMULADOR))
        assertEquals(Selo.NAO_RODA, s(Exigencia.EMULADOR, arm = false))
        assertEquals(Selo.TRANSMISSAO, s(Exigencia.TRANSMISSAO))
        assertEquals(Selo.NAO_RODA, s(Exigencia.WINDOWS_DE_VERDADE))
        assertTrue(Exigencia.entries.all { e -> selar(e, infinix, true).let { it.first == Selo.COMPATIVEL || it.second != null } })
    }
}
