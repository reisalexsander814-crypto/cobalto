package xos.arquivos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class ExploradorTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var e: Explorador
    private lateinit var fora: File

    @Before fun preparar() {
        fora = tmp.newFolder("fora").also { File(it, "importante.txt").writeText("não apagar") }
        e = Explorador(File(tmp.root, "casa"))
    }

    private fun falha(bloco: () -> Unit) { assertThrows(ErroDeArquivo::class.java) { bloco() } }

    @Test fun criarListarRenomearExcluir() {
        e.criarArquivo(e.raiz, "b.txt")
        val p = e.criarPasta(e.raiz, "Zeta")
        e.criarArquivo(p, "dentro.txt")
        assertEquals(listOf("Zeta", "b.txt"), e.listar(e.raiz).map { it.nome })
        val novo = e.renomear(p, "Alfa")
        assertTrue(File(novo, "dentro.txt").exists())
        e.excluir(novo)
        assertEquals(listOf("b.txt"), e.listar(e.raiz).map { it.nome })
    }

    @Test fun recusaNomesInvalidosERepetidos() {
        e.criarArquivo(e.raiz, "a")
        listOf("a", "", "  ", "..", "x/y").forEach { nome -> falha { e.criarArquivo(e.raiz, nome) } }
    }

    @Test fun naoSaiDaRaiz() {
        falha { e.listar(fora) }
        falha { e.listar(File(e.raiz, "../fora")) }
        falha { e.lerTexto(File(e.raiz, "../fora/importante.txt")) }
        falha { e.excluir(File(fora, "importante.txt")) }
        falha { e.excluir(e.raiz) }
        val irma = tmp.newFolder("casa2")
        falha { e.listar(irma) }
    }

    @Test fun atalhoNaoDaAcessoNemApagaOAlvo() {
        val pasta = e.criarPasta(e.raiz, "p")
        Files.createSymbolicLink(File(pasta, "atalho").toPath(), fora.toPath())
        falha { e.listar(File(pasta, "atalho")) }
        falha { e.salvarTexto(File(pasta, "atalho/importante.txt"), "x") }
        e.excluir(pasta)
        assertFalse(pasta.exists())
        assertEquals("não apagar", File(fora, "importante.txt").readText())
    }

    @Test fun copiarEMover() {
        val p = e.criarPasta(e.raiz, "p")
        val q = e.criarPasta(e.raiz, "q")
        e.salvarTexto(e.criarArquivo(p, "a.txt"), "oi")
        e.copiar(p, q)
        assertEquals("oi", File(q, "p/a.txt").readText())
        assertEquals("p (2)", e.copiar(p, e.raiz).name)
        e.mover(File(p, "a.txt"), q)
        assertFalse(File(p, "a.txt").exists())
        assertTrue(File(q, "a.txt").exists())
        falha { e.mover(q, File(q, "p")) }
        falha { e.copiar(q, q) }
        assertTrue(q.exists())
    }

    @Test fun textoVaiEVoltaEBinarioERecusado() {
        val f = e.criarArquivo(e.raiz, "t.sh")
        f.setExecutable(true)
        e.salvarTexto(f, "olá çã 🚀\n")
        assertEquals("olá çã 🚀\n", e.lerTexto(f))
        assertTrue("perdeu a permissão de execução", f.canExecute())
        assertEquals("sobrou arquivo temporário", 1, e.raiz.list()!!.size)
        f.writeBytes(byteArrayOf(1, 0, 2)); falha { e.lerTexto(f) }
        f.writeBytes(byteArrayOf(0xE9.toByte(), 0x20)); falha { e.lerTexto(f) }
        f.writeText("x".repeat(50)); falha { e.lerTexto(f, limite = 10) }
    }

    @Test fun nomeLivre() {
        e.criarArquivo(e.raiz, "n.txt"); e.criarArquivo(e.raiz, "n (2).txt"); e.criarArquivo(e.raiz, ".conf")
        assertEquals("n (3).txt", e.nomeLivre(e.raiz, "n.txt"))
        assertEquals("novo", e.nomeLivre(e.raiz, "novo"))
        assertEquals(".conf (2)", e.nomeLivre(e.raiz, ".conf"))
    }

    @Test fun pesquisaIgnoraAcentoEMaiusculaENaoSegueAtalho() {
        val p = e.criarPasta(e.raiz, "Relatórios")
        e.criarArquivo(p, "RELAÇÃO final.txt")
        e.criarArquivo(p, "outro.txt")
        Files.createSymbolicLink(File(p, "x").toPath(), fora.toPath())
        assertEquals(listOf("Relatórios"), e.pesquisar(e.raiz, "relatorio").map { it.nome })
        assertEquals(setOf("Relatórios", "RELAÇÃO final.txt"), e.pesquisar(e.raiz, "RELA").map { it.nome }.toSet())
        assertTrue(e.pesquisar(e.raiz, "importante").isEmpty())
        assertTrue(e.pesquisar(e.raiz, " ").isEmpty())
        assertEquals(1, e.pesquisar(e.raiz, "txt", limite = 1).size)
        assertTrue(e.pesquisar(e.raiz, "txt") { false }.isEmpty())
        falha { e.pesquisar(fora, "a") }
    }

    @Test fun duasRaizes() {
        val celular = tmp.newFolder("celular")
        val x = Explorador(e.raiz, listOf(celular))
        val f = x.criarArquivo(x.raiz, "a.txt")
        x.mover(f, celular)
        assertTrue(File(celular, "a.txt").exists())
        assertEquals(celular.canonicalFile, x.raizDe(File(celular, "a.txt")))
        falha { x.listar(fora) }
        falha { x.excluir(celular) }
    }

    @Test fun moverEntreDiscosDiferentes() {
        val memoria = File("/dev/shm")
        org.junit.Assume.assumeTrue(memoria.canWrite() && Files.getFileStore(memoria.toPath()) != Files.getFileStore(e.raiz.toPath()))
        val outro = Files.createTempDirectory(memoria.toPath(), "xos").toFile()
        try {
            val x = Explorador(e.raiz, listOf(outro))
            val p = x.criarPasta(x.raiz, "pasta")
            x.salvarTexto(x.criarArquivo(p, "a.txt"), "oi")
            x.mover(p, outro)
            assertFalse(p.exists())
            assertEquals("oi", File(outro, "pasta/a.txt").readText())
        } finally {
            outro.deleteRecursively()
        }
    }

    @Test fun lixeiraGuardaERestaura() {
        val l = Lixeira(e, e.raiz) { 7L }
        val p = e.criarPasta(e.raiz, "docs")
        e.salvarTexto(e.criarArquivo(p, "a ção.txt"), "oi")
        l.descartar(File(p, "a ção.txt"))
        l.descartar(p)
        assertFalse(p.exists())
        assertEquals(setOf("docs", "a ção.txt"), l.listar().map { it.nome }.toSet())
        // A pasta de origem foi para a lixeira; restaurar o arquivo a recria.
        val volta = l.restaurar(l.listar().first { it.nome == "a ção.txt" })
        assertEquals("oi", volta.readText())
        assertEquals(p.canonicalFile, volta.parentFile.canonicalFile)
        // O nome foi ocupado enquanto isso: não sobrescreve.
        assertEquals("docs (2)", l.restaurar(l.listar().single()).name)
        assertTrue(l.listar().isEmpty())
        l.descartar(volta)
        falha { l.descartar(l.listar().single().local) }
        l.esvaziar()
        assertTrue(l.listar().isEmpty())
        assertFalse(File(e.raiz, Lixeira.NOME).exists())
        falha { l.descartar(File(fora, "importante.txt")) }
        assertTrue(File(fora, "importante.txt").exists())
    }
}
