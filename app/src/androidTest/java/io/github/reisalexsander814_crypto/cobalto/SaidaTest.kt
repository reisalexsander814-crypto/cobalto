package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SaidaTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun umToqueSaiVinteVezesSeguidas() {
        repeat(20) { vez ->
            ActivityScenario.launch(MainActivity::class.java).use { cena ->
                compose.onNodeWithTag("sair").performClick()
                val limite = System.currentTimeMillis() + 5_000
                while (cena.state != Lifecycle.State.DESTROYED &&
                    System.currentTimeMillis() < limite
                ) Thread.sleep(50)
                assertTrue("falhou na vez ${vez + 1}", cena.state == Lifecycle.State.DESTROYED)
            }
        }
    }

    @Test
    fun botaoDeSaidaApareceEmTodasAsTelas() {
        ActivityScenario.launch(MainActivity::class.java).use {
            Tela.entries.filter { it != Tela.INICIO }.forEach { tela ->
                compose.onNodeWithText(tela.titulo).performClick()
                compose.onNodeWithTag("sair").assertIsDisplayed()
                compose.onNodeWithText("Voltar").performClick()
            }
        }
    }
}
