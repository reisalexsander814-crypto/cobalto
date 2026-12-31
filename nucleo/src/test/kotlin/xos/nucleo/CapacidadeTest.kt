package xos.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CapacidadeTest {
    private fun gb(x: Double) = (x * 1024 * 1024 * 1024).toLong()
    /** Valores de ficha técnica pública do Infinix Hot 60 Pro. O Vulkan é suposição só para o teste. */
    private val infinix = FichaDoAparelho(gb(7.4), gb(100.0), 8, 2200, true, "Mali-G57 MC2", VersaoGrafica(1, 3), false)
    private fun notas(f: FichaDoAparelho) = avaliar(f).associate { it.uso to it.nota }

    @Test fun faixasPeloNome() {
        assertEquals(FaixaDaGpu.SIMPLES, faixaDaGpu("Mali-G57 MC2"))
        assertEquals(FaixaDaGpu.SIMPLES, faixaDaGpu("Mali-T830"))
        assertEquals(FaixaDaGpu.MEDIA, faixaDaGpu("Mali-G615 MC2"))
        assertEquals(FaixaDaGpu.FORTE, faixaDaGpu("Immortalis-G720"))
        assertEquals(FaixaDaGpu.SIMPLES, faixaDaGpu("Adreno (TM) 619"))
        assertEquals(FaixaDaGpu.FORTE, faixaDaGpu("Adreno (TM) 740"))
        assertNull(faixaDaGpu("Android Emulator OpenGL ES Translator"))
        assertNull(faixaDaGpu("Mali-G999"))
        assertNull(faixaDaGpu(null))
    }

    @Test fun notasDeUmAparelhoComoOInfinix() {
        val n = notas(infinix)
        assertEquals(UsoDoAparelho.entries.toSet(), n.keys)
        assertEquals(Nota.BOA, n[UsoDoAparelho.DESKTOP])
        assertEquals(Nota.BOA, n[UsoDoAparelho.JOGOS_LEVES])
        assertEquals(Nota.LIMITADA, n[UsoDoAparelho.WINDOWS])
        assertEquals(Nota.LIMITADA, n[UsoDoAparelho.JOGOS_MEDIOS])
        assertEquals(Nota.DIFICIL, n[UsoDoAparelho.JOGOS_PESADOS])
        assertEquals(ModoDeUso.EQUILIBRADO, modoRecomendado(infinix).first)
    }

    @Test fun semGpuConhecidaNaoInventaNotaDeJogo() {
        val n = notas(infinix.copy(gpu = null))
        listOf(UsoDoAparelho.WINDOWS, UsoDoAparelho.JOGOS_LEVES, UsoDoAparelho.JOGOS_MEDIOS, UsoDoAparelho.JOGOS_PESADOS).forEach { assertEquals(Nota.SEM_DADOS, n[it]) }
        assertEquals(Nota.BOA, n[UsoDoAparelho.ANDROID])
    }

    @Test fun poucaMemoriaPioraAsNotas() {
        val f = infinix.copy(ramTotal = gb(2.8), espacoLivre = gb(2.0), vulkan = null)
        val n = notas(f)
        assertEquals(Nota.DIFICIL, n[UsoDoAparelho.DESKTOP])
        assertEquals(Nota.DIFICIL, n[UsoDoAparelho.WINDOWS])
        assertEquals(Nota.LIMITADA, n[UsoDoAparelho.LINUX])
        assertEquals(ModoDeUso.ECONOMICO, modoRecomendado(f).first)
        assertTrue(avaliar(f).all { it.motivos.isNotEmpty() && it.conselho.isNotBlank() })
    }

    @Test fun atualizacaoSoDeQuemAssinouAInstalada() {
        assertTrue(mesmaOrigem(setOf("a"), setOf("a")))
        assertTrue("troca de chave declarada", mesmaOrigem(setOf("a"), setOf("a", "b")))
        assertTrue("chave nova sem a antiga", !mesmaOrigem(setOf("a"), setOf("b")))
        assertTrue("sem dados, não confia", !mesmaOrigem(emptySet(), setOf("a")) && !mesmaOrigem(setOf("a"), emptySet()))
    }

    @Test fun versaoDoVulkan() {
        assertEquals("1.3", VersaoGrafica.doVulkan(0x403000).toString())
        assertEquals("1.1", VersaoGrafica.doVulkan(4198400).toString())
        assertNull(VersaoGrafica.doVulkan(0))
        assertTrue(VersaoGrafica(1, 0) < VersaoGrafica(1, 1))
    }

    @Test fun historicoDePerifericosContaEVoltaIgual() {
        val l = emptyList<RegistroDePeriferico>().anotar("1:2", "Mouse\tA", "Mouse", 10).anotar("3:4", "Controle", "Controle de jogo", 20).anotar("1:2", "Mouse A", "Mouse", 30)
        assertEquals(listOf("1:2", "3:4"), l.map { it.chave })
        assertEquals(RegistroDePeriferico("1:2", "Mouse A", "Mouse", 10, 30, 2), l.first())
        assertEquals(l, l.map { RegistroDePeriferico.ler(it.gravar()) })
        assertNull(RegistroDePeriferico.ler("lixo"))
        assertEquals(2, (1..5).fold(emptyList<RegistroDePeriferico>()) { a, i -> a.anotar("$i", "x", "y", i.toLong(), limite = 2) }.size)
    }

    @Test fun usbEEixos() {
        assertEquals("Armazenamento", nomeDaClasseUsb(8))
        assertTrue("fabricante" in orientacaoUsb(listOf(255)))
        assertEquals(0.5f, posicaoDoEixo(0f, -1f, 1f))
        assertEquals(1f, posicaoDoEixo(5f, 0f, 1f))
        assertEquals(0f, posicaoDoEixo(Float.NaN, -1f, 1f))
    }
}
