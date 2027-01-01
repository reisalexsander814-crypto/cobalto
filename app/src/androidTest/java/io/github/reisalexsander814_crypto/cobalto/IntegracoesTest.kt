package io.github.reisalexsander814_crypto.cobalto

import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /**
     * O caminho inteiro da pessoa que já tinha o motor antigo: um toque, as confirmações do Android, e no fim o
     * Windows virtual pronto. Depois confere que o programa abre por cima do X-OS e que remover não o afeta.
     */
    @Test fun umToquePreparaAEmulacaoInteira() {
        assumeTrue("Só no roteiro", InstrumentationRegistry.getArguments().getString("preparo") == "sim")
        shell("appops set ${contexto.packageName} REQUEST_INSTALL_PACKAGES allow")
        val cena = ActivityScenario.launch(MainActivity::class.java)
        lateinit var e: Emulacao
        cena.onActivity { e = it.sistema.emulacao }
        fun esperar(oQue: String, segundos: Int, pronto: () -> Boolean) {
            val fim = System.currentTimeMillis() + segundos * 1_000L
            var visto = ""
            while (!pronto()) {
                if (e.estado.toString().take(60) != visto) { visto = e.estado.toString().take(60); android.util.Log.i("XOS_INTEGRACAO", "$oQue: ${e.estado}") }
                assertTrue("$oQue: ${e.estado}", System.currentTimeMillis() < fim)
                confirmarNoAndroid()
                Thread.sleep(1_000)
            }
        }
        esperar("motor antigo reconhecido", 30) { (e.estado as? EstadoDaEmulacao.Falta)?.atualizar == true }
        assertTrue("só a diferença", e.aBaixar() < 100_000_000)
        cena.onActivity { e.preparar() }
        esperar("preparo", 1_200) { e.estado == EstadoDaEmulacao.Pronta }
        assertTrue(e.ambiente > 0)
        assertEquals("sem ícone próprio", null, contexto.packageManager.getLaunchIntentForPackage(Emulacao.PACOTE))

        cena.onActivity { assertTrue(e.abrirPrograma(null, "Windows")) }
        // Aqui o programa fecha logo: o processador do computador de teste não é ARM. Basta vê-lo por cima do X-OS.
        val naFrente = Regex("""topResumedActivity=ActivityRecord\{\S+ \S+ (\S+) t(\d+)""")
        var pilha = ""
        var tarefa: MatchResult? = null
        val limite = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < limite) {
            pilha = shell("dumpsys activity activities")
            tarefa = naFrente.find(pilha)
            if (tarefa != null && Emulacao.PACOTE in tarefa.groupValues[1]) break
            Thread.sleep(200)
        }
        android.util.Log.i("XOS_INTEGRACAO", "Na frente: ${tarefa?.value}")
        assertTrue("${tarefa?.value}", tarefa != null && Emulacao.PACOTE in tarefa.groupValues[1])
        assertFalse("tarefa própria, separada do X-OS", Regex("""ActivityRecord\{\S+ \S+ ${Regex.escape(contexto.packageName)}/\S+ t${tarefa!!.groupValues[2]}\b""").containsMatchIn(pilha))
        esperar("volta para o X-OS", 60) { naFrente.find(shell("dumpsys activity activities"))?.groupValues?.get(1).orEmpty().startsWith(contexto.packageName) }

        cena.onActivity { assertTrue(it.sistema.emulacao.abrirAjustes()) }
        esperar("tela do Winlator", 30) { "io.xos.pc/com.winlator.cmod.MainActivity" in naFrente.find(shell("dumpsys activity activities"))?.value.orEmpty() }
        // O primeiro Voltar fecha o pedido de acesso aos arquivos que o próprio Winlator faz; o seguinte sai dele.
        esperar("volta do Winlator", 30) { shell("input keyevent KEYCODE_BACK"); Thread.sleep(1_500); naFrente.find(shell("dumpsys activity activities"))?.groupValues?.get(1).orEmpty().startsWith(contexto.packageName) }

        cena.onActivity { it.sistema.emulacao.remover() }
        esperar("remoção", 60) { Emulacao.PACOTE !in shell("pm list packages ${Emulacao.PACOTE}") }
        cena.onActivity { it.sistema.emulacao.olhar() }
        esperar("X-OS sem emulador", 30) { (e.estado as? EstadoDaEmulacao.Falta)?.atualizar == false }
    }

    /** Toca nos botões das telas do próprio Android, como a pessoa faria. */
    private fun confirmarNoAndroid() {
        val raiz = inst.uiAutomation.rootInActiveWindow ?: return
        if (raiz.packageName?.toString().orEmpty().let { "packageinstaller" !in it && "permissioncontroller" !in it }) return
        listOf("Update", "Install", "Allow", "Allow all", "OK").firstNotNullOfOrNull { t ->
            raiz.findAccessibilityNodeInfosByText(t).firstOrNull { it.text?.toString().equals(t, true) && it.isClickable && it.isEnabled }
        }?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** Os endereços oficiais mudam com o tempo: aqui se vê se ainda entregam um programa do Windows. */
    @Test fun instaladoresDaLojaExistem() {
        assumeTrue("Só no roteiro de integrações", Emulacao.PACOTE in shell("pm list packages ${Emulacao.PACOTE}"))
        shell("appops set --uid ${contexto.packageName} MANAGE_EXTERNAL_STORAGE allow")
        ActivityScenario.launch(MainActivity::class.java).use { cena ->
            lateinit var loja: Loja
            cena.onActivity { loja = it.sistema.loja }
            Loja.ITENS.forEach { i ->
                val o = i.origem as? Origem.Computador ?: return@forEach
                val f = loja.trazer(o.endereco, o.arquivo)
                android.util.Log.i("XOS_INTEGRACAO", "Loja: ${i.nome}, ${f.length()} bytes")
                f.delete()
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
