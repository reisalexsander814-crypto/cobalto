package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Atualiza o X-OS por ele mesmo, com uma versão maior servida pelo computador do teste. Quando dá certo, o Android
 * encerra este processo no meio: quem confere a versão instalada é o .github/testar.sh.
 */
@RunWith(AndroidJUnit4::class)
class AtualizacaoRealTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun soNoRoteiro() = assumeTrue("Só no roteiro", InstrumentationRegistry.getArguments().getString("atualizacaoReal") == "sim")

    @Test fun umToqueTrocaAVersao() {
        contexto.getSharedPreferences("novidades", 0).edit().putInt("vista", Int.MAX_VALUE).commit()
        contexto.getSharedPreferences("configuracoes", 0).edit().putBoolean("avisarAtualizacao", false).commit()
        val cena = ActivityScenario.launch(MainActivity::class.java)
        cena.onActivity {
            it.sistema.atualizador.endereco = "http://127.0.0.1:8099/versao.json"
            it.sistema.atualizador.procurar(silencioso = true)
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("atualizar-agora").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("atualizar-agora").performClick()
        Thread.sleep(90_000)
        var estado = ""
        cena.onActivity { estado = it.sistema.atualizador.estado.toString() }
        fail("O X-OS não foi trocado: $estado")
    }
}
