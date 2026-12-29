package xos.arquivos

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class CopiaDeSegurancaTest {
    @get:Rule val pasta = TemporaryFolder()
    private val casa get() = File(pasta.root, "casa")

    private fun montar() {
        File(casa, "Documentos/Área nova/vazia").mkdirs()
        File(casa, "Documentos/Área nova/relatório final.txt").writeText("ação\n")
        File(casa, "Documentos/grande.bin").writeBytes(Random(7).nextBytes(3_000_000))
        File(casa, "vazio.txt").createNewFile()
        File(casa, "roda.sh").apply { writeText("echo oi"); setExecutable(true); setLastModified(1_700_000_000_000) }
        File(casa, "nome\tcom\nquebra.txt").writeText("x")
        File(casa, "${Lixeira.NOME}/1/item").mkdirs()
        File(casa, "${Lixeira.NOME}/1/item/velho.txt").writeText("lixo")
    }

    private fun copiar(dados: Map<String, String> = mapOf("ajustes.json" to "{}")): Pair<ByteArray, ResumoDaCopia> {
        val saida = ByteArrayOutputStream()
        val r = CopiaDeSeguranca.criar(saida, casa, dados.mapValues { (_, t) -> { t.byteInputStream() } }, "0.5", 123)
        return saida.toByteArray() to r
    }

    private fun retrato(de: File) = de.walkTopDown().filter { it != de && !it.path.contains(Lixeira.NOME) }
        .associate { it.relativeTo(de).path to if (it.isDirectory) "pasta" else it.readBytes().contentHashCode().toString() }

    /** Copia, apaga tudo, restaura e compara arquivo por arquivo. */
    @Test fun idaEVoltaDepoisDeApagarTudo() {
        montar()
        val antes = retrato(casa)
        val (zip, r) = copiar()
        assertEquals(5, r.arquivos)
        assertEquals(r, CopiaDeSeguranca.conferir(zip.inputStream()))
        assertTrue(casa.deleteRecursively())

        val ex = Explorador(casa)
        val x = CopiaDeSeguranca.extrair(zip.inputStream(), File(pasta.root, "provisoria"))
        assertEquals("{}", File(x.dados, "ajustes.json").readText())
        assertEquals(Devolucao(5, 0, emptyList()), CopiaDeSeguranca.devolver(x.casa, ex))
        assertEquals(antes, retrato(casa))
        assertTrue(File(casa, "roda.sh").canExecute())
        assertFalse(File(casa, "vazio.txt").canExecute())
        assertEquals(1_700_000_000_000, File(casa, "roda.sh").lastModified())
        assertFalse("a Lixeira não entra", File(casa, Lixeira.NOME).exists())
    }

    @Test fun restaurarNuncaSubstituiOQueJaExiste() {
        montar()
        val (zip, _) = copiar()
        File(casa, "roda.sh").writeText("versão mais nova")
        File(casa, "vazio.txt").delete()
        File(casa, "vazio.txt").mkdir()
        val x = CopiaDeSeguranca.extrair(zip.inputStream(), File(pasta.root, "provisoria"))
        val d = CopiaDeSeguranca.devolver(x.casa, Explorador(casa))
        assertEquals(3, d.iguais)
        assertEquals(setOf("roda (2).sh", "vazio (2).txt"), d.aoLado.toSet())
        assertEquals("versão mais nova", File(casa, "roda.sh").readText())
        assertEquals("echo oi", File(casa, "roda (2).sh").readText())
    }

    @Test fun recusaBackupCortadoTrocadoOuDeOutraCoisa() {
        montar()
        val (zip, _) = copiar()
        val destino = File(pasta.root, "provisoria")
        fun recusa(bytes: ByteArray, motivo: String) {
            assertThrows(motivo, ErroDeArquivo::class.java) { CopiaDeSeguranca.conferir(bytes.inputStream()) }
            assertThrows(motivo, ErroDeArquivo::class.java) { CopiaDeSeguranca.extrair(bytes.inputStream(), destino) }
            assertFalse("não deixa sobras: $motivo", destino.exists())
        }
        listOf(10, 1000, zip.size / 2, zip.size * 9 / 10).forEach { recusa(zip.copyOf(it), "cortado em $it") }
        recusa("não sou um zip".toByteArray(), "texto")
        recusa(ByteArray(0), "vazio")
        recusa(refazer(zip) { nome, b -> if (nome.endsWith("roda.sh")) "rm -rf x".toByteArray() else b }, "conteúdo trocado")
        recusa(refazer(zip) { nome, b -> b.takeUnless { nome.endsWith("grande.bin") } }, "arquivo a menos")
        recusa(refazer(zip) { nome, b -> b.takeUnless { nome == "manifesto.txt" } }, "sem manifesto")
        recusa(refazer(zip, "arquivos/intruso.txt" to "oi") { _, b -> b }, "arquivo a mais")
        recusa(refazer(zip, "arquivos/../../fora.txt" to "oi") { _, b -> b }, "nome que sai da pasta")
        assertFalse(File(pasta.root, "fora.txt").exists())
    }

    /** Remonta o ZIP trocando o conteúdo; devolver nulo retira a entrada. O extra vai antes do resto. */
    private fun refazer(zip: ByteArray, extra: Pair<String, String>? = null, troca: (String, ByteArray) -> ByteArray?): ByteArray {
        val saida = ByteArrayOutputStream()
        ZipOutputStream(saida).use { novo ->
            extra?.let { (n, t) -> novo.putNextEntry(ZipEntry(n)); novo.write(t.toByteArray()); novo.closeEntry() }
            ZipInputStream(zip.inputStream()).use { velho ->
                while (true) {
                    val e = velho.nextEntry ?: break
                    val b = troca(e.name, velho.readBytes()) ?: continue
                    novo.putNextEntry(ZipEntry(e.name)); novo.write(b); novo.closeEntry()
                }
            }
        }
        return saida.toByteArray()
    }

    @Test fun atalhoSimbolicoFicaDeForaComAviso() {
        montar()
        val segredo = File(pasta.root, "segredo.txt").apply { writeText("fora") }
        Files.createSymbolicLink(File(casa, "atalho").toPath(), segredo.toPath())
        val (zip, r) = copiar()
        assertEquals(listOf("atalho"), r.ignorados)
        assertEquals(listOf("atalho"), CopiaDeSeguranca.conferir(zip.inputStream()).ignorados)
        // Restaurar por cima de um atalho não escreve no alvo dele.
        File(casa, "vazio.txt").delete()
        Files.createSymbolicLink(File(casa, "vazio.txt").toPath(), segredo.toPath())
        val x = CopiaDeSeguranca.extrair(zip.inputStream(), File(pasta.root, "provisoria"))
        CopiaDeSeguranca.devolver(x.casa, Explorador(casa))
        assertEquals("fora", segredo.readText())
    }

    @Test fun pastaVaziaTambemTemBackup() {
        casa.mkdirs()
        val (zip, r) = copiar(emptyMap())
        assertEquals(0, r.arquivos)
        assertArrayEquals(emptyArray(), CopiaDeSeguranca.extrair(zip.inputStream(), File(pasta.root, "p")).dados.list())
    }
}
