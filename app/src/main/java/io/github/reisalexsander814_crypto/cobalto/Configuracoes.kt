package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import xos.janelas.Casa
import xos.nucleo.ModoDeUso
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Fundo(val titulo: String) { CORELINE("Coreline"), COBALTO("Cobalto"), MALHA("Malha"), LISO("Liso"), FOTO("Imagem") }

enum class Preenchimento(val titulo: String) { PREENCHER("Preencher"), AJUSTAR("Ajustar"), ESTICAR("Esticar") }

/** Que parte da imagem fica visível quando ela é maior que a tela. */
enum class Enquadramento(val titulo: String, val fracao: Float) { INICIO("Início", 0f), CENTRO("Centro", 0.5f), FIM("Fim", 1f) }

enum class Orientacao(val titulo: String) { AUTOMATICA("Automática"), DEITADA("Deitada"), EM_PE("Em pé") }

/** Preferências guardadas no aparelho. Cada uma avisa a tela quando muda. */
class Configuracoes(contexto: Context) {
    private val dados = contexto.getSharedPreferences("configuracoes", Context.MODE_PRIVATE)
    private val todas = mutableListOf<Preferencia<*>>()

    /** Lê de novo o que está guardado, depois de restaurar um backup. Lança exceção se houver um tipo errado. */
    fun reler() = todas.forEach { it.reler() }

    var fonteDoTerminal: Int by Preferencia({ getInt("fonteDoTerminal", 12).coerceIn(FONTES) }) {
        putInt("fonteDoTerminal", it.coerceIn(FONTES))
    }
    var manterTelaLigada by Preferencia({ getBoolean("manterTelaLigada", false) }) { putBoolean("manterTelaLigada", it) }
    var preenchimento by Preferencia({ enumDe(getString("preenchimento", null), Preenchimento.PREENCHER) }) { putString("preenchimento", it.name) }
    var enquadramento by Preferencia({ enumDe(getString("enquadramento", null), Enquadramento.CENTRO) }) { putString("enquadramento", it.name) }
    var orientacao by Preferencia({ enumDe(getString("orientacao", null), Orientacao.AUTOMATICA) }) { putString("orientacao", it.name) }

    /** Em porcentagem do tamanho padrão do Android. */
    var escala: Int by Preferencia({ getInt("escala", 85).coerceIn(ESCALAS) }) { putInt("escala", it.coerceIn(ESCALAS)) }

    /** Brilho só do X-OS, de 0 a 1; negativo segue o do Android. */
    var brilho by Preferencia({ getFloat("brilho", -1f) }) { putFloat("brilho", it) }
    var abrirComUmToque by Preferencia({ getBoolean("abrirComUmToque", false) }) { putBoolean("abrirComUmToque", it) }
    var animacoes by Preferencia({ getBoolean("animacoes", true) }) { putBoolean("animacoes", it) }
    var modoDeUso by Preferencia({ enumDe(getString("modoDeUso", null), ModoDeUso.EQUILIBRADO) }) { putString("modoDeUso", it.name) }

    /** A escolha da pessoa vale, mas o modo econômico sempre desliga. */
    val animar: Boolean get() = animacoes && modoDeUso.animacoes
    var perfil: String by Preferencia({ getString("perfil", null) ?: "Usuário local" }) { putString("perfil", it) }

    var avisarAtualizacao by Preferencia({ getBoolean("avisarAtualizacao", true) }) { putBoolean("avisarAtualizacao", it) }

    /** Pacotes que a pessoa incluiu como jogo porque o Android não identificou. */
    var jogosExtras: List<String> by Lista("jogosExtras", emptyList())

    /** Programas presos à barra de tarefas. */
    var fixados: List<String> by Lista("fixados", NA_BARRA)

    /** Programas que a pessoa não quer ver. Continuam no aplicativo e voltam quando ela quiser. */
    var escondidos: List<String> by Lista("escondidos", emptyList())
    var instalacaoLeve by Preferencia({ getBoolean("instalacaoLeve", false) }) { putBoolean("instalacaoLeve", it) }
    fun mostra(p: Programa) = p in ESSENCIAIS || (!instalacaoLeve && p.name !in escondidos)

    /** Fixados no menu iniciar: programas do X-OS ou aplicativos do celular. */
    var noMenu: List<String> by Lista(
        "noMenu",
        NO_MENU,
    )

    /** Últimos programas e arquivos abertos, do mais novo para o mais antigo. Arquivos começam com "/". */
    var recentes: List<String> by Lista("recentes", emptyList())

    /** Casas escolhidas para os ícones, no formato chave, coluna e linha. */
    var casas: Map<String, Casa> by Preferencia({
        getString("casas", null).orEmpty().lines().mapNotNull { l ->
            val p = l.split('\t')
            val coluna = p.getOrNull(1)?.toIntOrNull()
            val linha = p.getOrNull(2)?.toIntOrNull()
            if (coluna == null || linha == null) null else p[0] to Casa(coluna, linha)
        }.toMap()
    }) { putString("casas", it.entries.joinToString("\n") { (k, c) -> "$k\t${c.coluna}\t${c.linha}" }) }
    var modo by Preferencia({ enumDe(getString("modo", null), Modo.ESCURO) }) { putString("modo", it.name) }
    var destaque by Preferencia({ enumDe(getString("destaque", null), Destaque.CORELINE) }) { putString("destaque", it.name) }
    var fundo by Preferencia({ enumDe(getString("fundo", null), Fundo.CORELINE) }) { putString("fundo", it.name) }

    /** Muda quando a pessoa troca a foto, para a tela carregar a nova. */
    var versaoDaFoto by Preferencia({ getInt("versaoDaFoto", 0) }) { putInt("versaoDaFoto", it) }

    /** Atalhos da área de trabalho: locais com "@", programas do X-OS ou "pacote/atividade" do Android. */
    var atalhos: List<String> by Lista(
        "atalhos",
        NA_MESA,
    )

    private fun Lista(chave: String, inicial: List<String>) = Preferencia<List<String>>({
        getString(chave, null)?.split('\n')?.filter { it.isNotEmpty() }?.map { UNIDOS[it] ?: it }?.distinct() ?: inicial
    }) { putString(chave, it.joinToString("\n")) }

    private inner class Preferencia<T>(
        private val ler: SharedPreferences.() -> T,
        private val gravar: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Any?, T> {
        private val estado: MutableState<T> = mutableStateOf(dados.ler())
        init { todas += this }
        fun reler() { estado.value = dados.ler() }
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = estado.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            estado.value = value
            dados.edit().apply { gravar(value) }.apply()
        }
    }

    companion object {
        val FONTES = 8..24
        val ESCALAS = 70..120

        /** Cada programa nasce em um lugar só. Depois, a pessoa põe onde quiser. */
        val NA_BARRA = listOf(Programa.ARQUIVOS, Programa.NAVEGADOR, Programa.LOJA).map { it.name }
        val NA_MESA = listOf(Local.COMPUTADOR.chave, Local.LIXEIRA.chave, Programa.JOGOS.name, Programa.WINDOWS.name)
        val NO_MENU = listOf(
            Programa.EDITOR, Programa.CONFIGURACOES, Programa.CALCULADORA, Programa.TERMINAL, Programa.MIDIA,
            Programa.APLICATIVOS, Programa.DIAGNOSTICO, Programa.PERIFERICOS, Programa.MONITOR,
        ).map { it.name }
        val ESSENCIAIS = setOf(Programa.ARQUIVOS, Programa.NAVEGADOR, Programa.LOJA, Programa.EDITOR, Programa.CONFIGURACOES)
        /** Programas que viraram parte de outro. Vale também para backups antigos: o atalho leva ao novo lugar. */
        private val UNIDOS = mapOf("PROCESSOS" to Programa.MONITOR.name, "TESTES" to Programa.DIAGNOSTICO.name)

        private inline fun <reified E : Enum<E>> enumDe(nome: String?, padrao: E): E =
            enumValues<E>().find { it.name == nome } ?: padrao
    }
}
