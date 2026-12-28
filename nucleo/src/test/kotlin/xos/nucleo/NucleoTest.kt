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
}
