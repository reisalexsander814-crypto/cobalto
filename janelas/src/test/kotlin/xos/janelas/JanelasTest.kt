package xos.janelas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JanelasTest {
    private val celular = Area(400f, 800f)
    private fun tres() = EstadoDasJanelas()
        .abrir("a", "A", celular).abrir("b", "B", celular).abrir("c", "C", celular)

    @Test fun abrirColocaNaFrenteEDentroDaArea() {
        val e = tres()
        assertEquals("c", e.ativa?.programa)
        e.janelas.forEach {
            assertTrue(it.posicao.x >= 0 && it.posicao.x + it.posicao.largura <= 400f)
        }
        assertEquals(3, e.janelas.map { it.id }.toSet().size)
    }

    @Test fun focarMinimizarERestaurar() {
        var e = tres().focar(1)
        assertEquals(1, e.ativa?.id)
        e = e.alternarPelaBarra(1)
        assertTrue(e.janelas.first { it.id == 1 }.minimizada)
        assertEquals(3, e.ativa?.id)
        e = e.alternarPelaBarra(1)
        assertEquals(1, e.ativa?.id)
        assertFalse(e.ativa!!.minimizada)
    }

    @Test fun fecharAtivaDevolveOFocoParaADeBaixo() {
        val e = tres().fechar(3)
        assertEquals(2, e.ativa?.id)
        assertNull(e.fechar(1).fechar(2).ativa)
        assertEquals(4, e.abrir("d", "D", celular).ativa?.id)
    }

    @Test fun arrastarNuncaPerdeABarraDeTitulo() {
        var e = tres().mover(3, 9999f, 9999f, celular)
        var p = e.ativa!!.posicao
        assertTrue(p.x <= 400f - ALCA_VISIVEL && p.y <= 800f - ALTURA_DO_TITULO)
        e = e.mover(3, -9999f, -9999f, celular)
        p = e.ativa!!.posicao
        assertTrue(p.x + p.largura >= ALCA_VISIVEL && p.y == 0f)
    }

    @Test fun redimensionarRespeitaLimites() {
        val menor = tres().redimensionar(3, -9999f, -9999f, celular).ativa!!.posicao
        assertEquals(LARGURA_MINIMA, menor.largura)
        assertEquals(ALTURA_MINIMA, menor.altura)
        val maior = tres().redimensionar(3, 9999f, 9999f, celular).ativa!!.posicao
        assertTrue(maior.x + maior.largura <= 400f && maior.y + maior.altura <= 800f)
    }

    @Test fun maximizadaOcupaTudoENaoSeMove() {
        val e = tres().alternarMaximizada(2)
        assertEquals(Retangulo(0f, 0f, 400f, 800f), e.ativa!!.visivelEm(celular))
        assertEquals(e, e.mover(2, 50f, 50f, celular))
        assertFalse(e.alternarMaximizada(2).ativa!!.maximizada)
    }

    @Test fun tecladoAbertoNaoMudaAPosicaoGuardada() {
        val j = tres().mover(3, 0f, 500f, celular).ativa!!
        val comTeclado = j.visivelEm(Area(400f, 380f))
        assertTrue(comTeclado.y + comTeclado.altura <= 380f)
        assertEquals(j.posicao, tres().mover(3, 0f, 500f, celular).ativa!!.posicao)
    }

    @Test fun areaMinusculaNaoQuebra() {
        val mini = Area(100f, 60f)
        EstadoDasJanelas().abrir("a", "A", mini).mover(1, 5f, 5f, mini)
            .redimensionar(1, 5f, 5f, mini).ativa!!.visivelEm(mini)
    }

    @Test fun idInexistenteNaoMudaNada() {
        val e = tres()
        assertEquals(e, e.focar(99).fechar(99).minimizar(99).mover(99, 1f, 1f, celular))
    }
}
