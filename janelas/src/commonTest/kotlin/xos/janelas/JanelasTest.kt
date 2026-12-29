package xos.janelas

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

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

    @Test fun proximaPassaPorTodasInclusiveMinimizadas() {
        var e = tres().minimizar(2)
        val vistas = (1..3).map { e = e.proxima(); e.ativa!!.id }
        assertEquals(setOf(1, 2, 3), vistas.toSet())
        assertEquals(EstadoDasJanelas(), EstadoDasJanelas().proxima())
        assertEquals(1, EstadoDasJanelas().abrir("a", "A", celular).minimizar(1).proxima().ativa?.id)
    }

    @Test fun organizarNaoSobrepoeENaoPassaDaArea() {
        listOf(celular, Area(800f, 360f)).forEach { area ->
            val v = tres().organizar(area).janelas.map { it.visivelEm(area) }
            v.forEach { assertTrue(it.x >= 0 && it.y >= 0 && it.x + it.largura <= area.largura + 1 && it.y + it.altura <= area.altura + 1, "$it") }
            v.forEachIndexed { i, a -> v.drop(i + 1).forEach { b ->
                assertTrue(a.x + a.largura <= b.x + 1 || b.x + b.largura <= a.x + 1 || a.y + a.altura <= b.y + 1 || b.y + b.altura <= a.y + 1, "$a $b")
            } }
        }
        val pequena = tres().organizar(Area(320f, 330f))
        assertEquals(2, pequena.janelas.count { !it.minimizada })
        assertEquals(3, pequena.ativa?.id)
    }

    @Test fun gravarELerDevolveOMesmoDesktop() {
        val e = tres().minimizar(1).alternarMaximizada(2).renomear(3, "nome\tcom\nquebra ção").mudarArgumento(3, "/a b/ç.txt")
        assertEquals(e, lerJanelas(e.gravar()))
        assertEquals(EstadoDasJanelas(), lerJanelas(""))
        assertEquals(1, lerJanelas("lixo\n1\t2\n" + EstadoDasJanelas().abrir("a", "A", celular).gravar() + "\n%%%").janelas.size)
    }

    @Test fun iconesNuncaSeSobrepoem() {
        val chaves = (1..12).map { "i$it" }
        val escolhidas = mapOf("i5" to Casa(0, 0), "i6" to Casa(0, 0), "i7" to Casa(9, 9), "i8" to Casa(1, 1))
        val g = distribuirIcones(chaves, escolhidas, 3, 5)
        assertEquals(12, g.values.toSet().size)
        assertEquals(Casa(0, 0), g["i5"])
        assertEquals(Casa(1, 1), g["i8"])
        assertEquals(Casa(0, 1), g["i1"])
        assertEquals(20, distribuirIcones((1..20).map { "$it" }, emptyMap(), 1, 3).values.toSet().size)
        assertEquals(1, distribuirIcones(listOf("a"), emptyMap(), 0, 0).size)
    }

    @Test fun encaixeNasBordas() {
        val deitada = Area(800f, 360f)
        assertEquals(Encaixe.PRIMEIRA_METADE, Encaixe.aoSoltarEm(5f, 200f, deitada))
        assertEquals(Encaixe.SEGUNDA_METADE, Encaixe.aoSoltarEm(790f, 200f, deitada))
        assertEquals(Encaixe.INTEIRA, Encaixe.aoSoltarEm(400f, 3f, deitada))
        assertNull(Encaixe.aoSoltarEm(400f, 200f, deitada))
        val e = tres().encaixar(1, Encaixe.PRIMEIRA_METADE, deitada).encaixar(2, Encaixe.SEGUNDA_METADE, deitada)
        val a = e.janelas.first { it.id == 1 }.visivelEm(deitada)
        val b = e.janelas.first { it.id == 2 }.visivelEm(deitada)
        assertEquals(b.x, a.x + a.largura)
        assertEquals(800f, a.largura + b.largura)
        assertEquals(2, e.ativa?.id)
        assertTrue(e.encaixar(1, Encaixe.INTEIRA, celular).ativa!!.maximizada)
        assertEquals(400f, Encaixe.SEGUNDA_METADE.em(celular).y)
    }

    @Test fun codigoIgualAoDaVersaoAnterior() {
        // Valores produzidos por java.net.URLEncoder na versão 0.4.
        assertEquals("%C3%81rea+de+Trabalho%2Fa%2Bb%09%25*-_.", codificar("Área de Trabalho/a+b\t%*-_."))
        assertEquals("Área de Trabalho/a+b\t%*-_.", decodificar("%C3%81rea+de+Trabalho%2Fa%2Bb%09%25*-_."))
        assertEquals("日本 😀", decodificar(codificar("日本 😀")))
        listOf("%", "%4", "%zz", "%-1", "é").forEach { ruim -> assertTrue(runCatching { decodificar(ruim) }.isFailure, ruim) }
    }

    @Test fun sessaoVaiEVoltaEIgnoraLinhaEstragada() {
        val area = Area(400f, 800f)
        val e = EstadoDasJanelas().abrir("EDITOR", "Relatório\tfinal", area, "/casa/a b.txt").abrir("MONITOR", "Desempenho", area)
        assertEquals(e.janelas, lerJanelas(e.gravar()).janelas)
        assertEquals(e.janelas, lerJanelas("lixo\n" + e.gravar() + "\n1\t2").janelas)
    }

    @Test fun areasDeTrabalhoSaoSeparadas() {
        val area = Area(800f, 400f)
        var e = EstadoDasJanelas().abrir("A", "a", area).abrir("B", "b", area).irPara(1)
        assertNull(e.ativa)
        e = e.abrir("C", "c", area)
        assertEquals(listOf(3), e.daMesa.map { it.id })
        // Mostrar a área de trabalho, organizar e percorrer não mexem nas outras.
        assertEquals(listOf(false, false, true), e.minimizarTodas().janelas.sortedBy { it.id }.map { it.minimizada })
        assertEquals(e.janelas.first { it.id == 1 }, e.organizar(area).janelas.first { it.id == 1 })
        assertEquals(3, e.proxima().ativa?.id)
        // Escolher uma janela leva até a área dela.
        assertEquals(0, e.focar(1).mesa)
        assertEquals(1, e.focar(1).ativa?.id)
        e = e.levar(3, 2)
        assertNull(e.ativa)
        assertEquals(3, e.irPara(9).ativa?.id)
        assertEquals(e.janelas, lerJanelas(e.gravar()).janelas)
        assertEquals(2, lerJanelas(e.gravar()).mesa)
    }

    @Test fun sessaoDaVersaoAnteriorVaiParaAPrimeiraArea() {
        val lida = lerJanelas("4\tMONITOR\tDesempenho\t1.0\t2.0\t300.0\t200.0\tfalse\tfalse\t").janelas.single()
        assertEquals(0, lida.mesa)
        assertEquals(4, lida.id)
    }
}
