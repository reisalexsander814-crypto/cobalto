package xos.nucleo

import java.math.BigDecimal
import java.math.MathContext

/** Mensagem pronta para mostrar à pessoa. */
class ErroDeCalculo(mensagem: String) : Exception(mensagem)

/**
 * Calcula uma expressão com + - × ÷ ^ √ % e parênteses. Aceita vírgula ou ponto decimal.
 * Usa decimais exatos, então 0,1 + 0,2 dá 0,3. "50 %" vale 0,5.
 */
fun calcular(expressao: String): BigDecimal {
    if (expressao.length > 500) throw ErroDeCalculo("Conta grande demais")
    val leitor = LeitorDeExpressao(expressao.filterNot(Char::isWhitespace))
    return leitor.tudo()
}

fun formatarResultado(valor: BigDecimal): String {
    val v = valor.round(MathContext(15)).stripTrailingZeros()
    val grande = v.signum() != 0 && (v.precision() - v.scale() > 15 || v.precision() - v.scale() < -8)
    return (if (grande) v.toString() else v.toPlainString()).replace('.', ',')
}

private class LeitorDeExpressao(private val t: String) {
    private var i = 0
    private var profundidade = 0

    fun tudo(): BigDecimal {
        if (t.isEmpty()) throw ErroDeCalculo("Digite uma conta")
        val r = soma()
        if (i < t.length) throw ErroDeCalculo(if (t[i] == ')') "Falta abrir um parêntese" else "Não entendi \"${t[i]}\"")
        return r
    }

    private fun soma(): BigDecimal {
        var a = produto()
        while (true) {
            a = when {
                pegar('+') -> a.add(produto(), PRECISAO)
                pegar('-', '−') -> a.subtract(produto(), PRECISAO)
                else -> return a
            }
        }
    }

    private fun produto(): BigDecimal {
        var a = sinal()
        while (true) {
            a = when {
                pegar('×', '*') -> a.multiply(sinal(), PRECISAO)
                pegar('÷', '/') -> {
                    val b = sinal()
                    if (b.signum() == 0) throw ErroDeCalculo("Não dá para dividir por zero")
                    a.divide(b, PRECISAO)
                }
                // 2(3+4) e 2√9 são multiplicações.
                i < t.length && (t[i] == '(' || t[i] == '√') -> a.multiply(potencia(), PRECISAO)
                else -> return a
            }
        }
    }

    private fun sinal(): BigDecimal = when {
        pegar('-', '−') -> aninhar { sinal() }.negate()
        pegar('+') -> aninhar { sinal() }
        else -> potencia()
    }

    /** A potência vem antes do sinal: -2^2 é -4. */
    private fun potencia(): BigDecimal {
        val base = sufixo()
        if (!pegar('^')) return base
        val expoente = aninhar { sinal() }
        val inteiro = runCatching { expoente.intValueExact() }.getOrNull()
        return try {
            if (inteiro != null && inteiro in -999..999) {
                if (base.signum() == 0 && inteiro < 0) throw ErroDeCalculo("Não dá para dividir por zero")
                base.pow(inteiro, PRECISAO)
            } else decimal(Math.pow(base.toDouble(), expoente.toDouble()))
        } catch (e: ArithmeticException) {
            throw ErroDeCalculo("Resultado grande demais")
        }
    }

    private fun sufixo(): BigDecimal {
        var v = atomo()
        while (pegar('%')) v = v.divide(BigDecimal(100), PRECISAO)
        return v
    }

    private fun atomo(): BigDecimal {
        if (pegar('√')) {
            val v = aninhar { atomo() }
            if (v.signum() < 0) throw ErroDeCalculo("Não existe raiz real de número negativo")
            return decimal(Math.sqrt(v.toDouble()))
        }
        if (pegar('(')) {
            val v = aninhar { soma() }
            if (!pegar(')')) throw ErroDeCalculo("Falta fechar um parêntese")
            return v
        }
        val inicio = i
        while (i < t.length && (t[i].isDigit() || t[i] == ',' || t[i] == '.')) i++
        if (inicio == i) throw ErroDeCalculo(if (i < t.length) "Não entendi \"${t[i]}\"" else "A conta está incompleta")
        return t.substring(inicio, i).replace(',', '.').toBigDecimalOrNull()
            ?: throw ErroDeCalculo("Número inválido: ${t.substring(inicio, i)}")
    }

    private fun decimal(d: Double) =
        if (d.isNaN() || d.isInfinite()) throw ErroDeCalculo("Resultado fora do alcance") else BigDecimal(d).round(MathContext(15))

    /** Impede que milhares de parênteses estourem a pilha. */
    private fun aninhar(bloco: () -> BigDecimal): BigDecimal {
        if (++profundidade > 100) throw ErroDeCalculo("Conta com níveis demais")
        return bloco().also { profundidade-- }
    }

    private fun pegar(vararg c: Char): Boolean = (i < t.length && t[i] in c).also { if (it) i++ }

    private companion object { val PRECISAO: MathContext = MathContext.DECIMAL64 }
}
