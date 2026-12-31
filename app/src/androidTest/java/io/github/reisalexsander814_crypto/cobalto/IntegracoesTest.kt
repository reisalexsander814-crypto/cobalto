package io.github.reisalexsander814_crypto.cobalto

import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import xos.nucleo.Comando
import xos.nucleo.Compatibilidade
import xos.nucleo.Situacao
import java.io.File

/** Conversa com os aplicativos de verdade. Só roda onde eles estão instalados: ver .github/testar-integracoes.sh. */
@RunWith(AndroidJUnit4::class)
class IntegracoesTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val contexto = inst.targetContext

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).use { it.readBytes().decodeToString() }

    @Test fun termuxExecutaEDevolveSaidaErroECodigo() {
        val t = Termux(contexto)
        assumeTrue("Termux não instalado", t.situacao() != Situacao.NAO_INSTALADO)
        inst.uiAutomation.grantRuntimePermission(contexto.packageName, Termux.PERMISSAO)
        assertEquals(Situacao.PRONTO, t.situacao())
        ActivityScenario.launch(MainActivity::class.java).use {
            runBlocking {
                val r = t.executar(Comando("${Termux.PROGRAMAS}/sh", listOf("-c", "cat; uname -o; echo ruim >&2; exit 3"), "entrada\n"))
                android.util.Log.i("XOS_INTEGRACAO", "Termux: $r")
                assertEquals("$r", null, r.falha)
                // O Termux acrescenta uma quebra de linha à entrada.
                assertEquals(listOf("entrada", "Android"), r.saida.lines().filter { it.isNotBlank() })
                assertEquals("ruim", r.erro.trim())
                assertEquals(3, r.codigo)
                val inexistente = t.executar(Comando("${Termux.PROGRAMAS}/nao-existe"))
                android.util.Log.i("XOS_INTEGRACAO", "Termux, programa inexistente: $inexistente")
                assertNotNull("$inexistente", inexistente.falha)
            }
        }
    }

    /** Baixa os 410 MB do endereço real, como no celular: prova que os pedaços existem e formam o arquivo certo. */
    @Test fun motorBaixaInteiroDoEnderecoReal() {
        assumeTrue("Só no roteiro de integrações", "io.xos.pc" in shell("pm list packages io.xos.pc"))
        ActivityScenario.launch(MainActivity::class.java).use { cena ->
            var motor: InstaladorDoMotor? = null
            cena.onActivity { motor = it.sistema.motor }
            motor!!.fonte = InstaladorDoMotor.ORIGINAL.copy(folga = 0)
            val f = kotlinx.coroutines.runBlocking { motor!!.trazer() }
            val info = contexto.packageManager.getPackageArchiveInfo(f.path, 0)
            android.util.Log.i("XOS_INTEGRACAO", "Motor baixado: ${f.length()} bytes, ${info?.packageName} ${info?.versionName}")
            assertEquals("io.xos.pc", info?.packageName)
            f.parentFile!!.deleteRecursively()
        }
    }

    /** Prova só a comunicação: o ambiente 99 não existe, então o motor recebe o pedido, recusa e fecha. */
    @Test fun motorDoWindowsRecebeOProgramaEscolhido() {
        assumeTrue("X_os.1 não instalado", "io.xos.pc" in shell("pm list packages io.xos.pc"))
        shell("appops set --uid ${contexto.packageName} MANAGE_EXTERNAL_STORAGE allow")
        val pasta = File("/sdcard/Winlator/Shortcuts").apply { mkdirs() }
        val atalho = File(pasta, "Teste.desktop").apply { writeText("[Desktop Entry]\nExec=wine C:\\\\\\\\teste.exe\ncontainer_id:99\n") }
        shell("logcat -c")
        val cena = ActivityScenario.launch(MainActivity::class.java)
        cena.onActivity { a ->
            val w = a.sistema.windows
            w.procurar()
            assertEquals(Situacao.PRONTO, w.situacao())
            assertNotNull("o motor precisa aceitar pedidos", w.motor!!.execucao)
            val p = w.programas.single { it.atalho.nome == "Teste" }
            assertEquals(99, p.atalho.ambiente)
            assertEquals(Compatibilidade.NAO_TESTADO, p.compatibilidade)
            assertTrue(w.abrir(p))
            assertEquals(1, w.programas.single { it.atalho.nome == "Teste" }.vezes)
        }
        var registro = ""
        repeat(30) {
            if ("Final Container ID" !in registro) { Thread.sleep(1_000); registro = shell("logcat -d -s XServerDisplayActivity:D") }
        }
        android.util.Log.i("XOS_INTEGRACAO", "Motor do Windows: $registro")
        assertTrue(registro, "Shortcut Path: /sdcard/Winlator/Shortcuts/Teste.desktop" in registro || "Shortcuts/Teste.desktop" in registro)
        assertTrue(registro, "Final Container ID: 99" in registro)
        atalho.delete()
    }
}
