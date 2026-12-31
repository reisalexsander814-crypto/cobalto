package io.github.reisalexsander814_crypto.cobalto

import android.content.pm.PackageManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import xos.nucleo.AmbienteExterno
import xos.nucleo.AtalhoDoWindows
import xos.nucleo.Compatibilidade
import xos.nucleo.Situacao
import xos.nucleo.lerAtalhoDoWindows
import java.io.File

/** [execucao] nula significa que este motor não aceita que outro aplicativo escolha o programa. */
data class MotorDeWindows(val pacote: String, val nome: String, val execucao: ComponentName?)

data class ProgramaDoWindows(val atalho: AtalhoDoWindows, val compatibilidade: Compatibilidade, val ultimaVez: Long, val vezes: Int) {
    val chave: String get() = ProgramasDoWindows.CHAVE + atalho.arquivo
}

/**
 * Biblioteca dos programas do Windows: os arquivos .exe que a pessoa escolheu, os que ela instalou dentro do
 * Windows virtual e os atalhos exportados de outro Winlator. O X-OS não sabe se um programa funcionou.
 */
class ProgramasDoWindows(private val contexto: Context, private val celular: File, private val avisos: CentralDeAvisos, private val emulacao: Emulacao) : AmbienteExterno {
    private val dados = contexto.getSharedPreferences("windows", Context.MODE_PRIVATE)
    override val nome = "Programas do Windows"

    var motores by mutableStateOf<List<MotorDeWindows>>(emptyList())
        private set
    var programas by mutableStateOf<List<ProgramaDoWindows>>(emptyList())
        private set

    /** Motor escolhido pela pessoa, ou o primeiro que abre programas direto. */
    val motor: MotorDeWindows? get() = motores.find { it.pacote == preferido } ?: motores.find { it.execucao != null } ?: motores.firstOrNull()
    private var preferido by mutableStateOf(dados.getString(PREFERIDO, null))

    override fun situacao(): Situacao = when {
        motores.isEmpty() -> Situacao.NAO_INSTALADO
        !Environment.isExternalStorageManager() -> Situacao.FALTA_PERMISSAO
        else -> Situacao.PRONTO
    }

    fun reler() {
        preferido = dados.getString(PREFERIDO, null)
        programas = programas.map { comAnotacoes(it.atalho) }
    }

    fun preferir(m: MotorDeWindows) {
        preferido = m.pacote
        dados.edit().putString(PREFERIDO, m.pacote).apply()
    }

    /** Procura motores e atalhos. Chamar fora da linha principal. */
    fun procurar() {
        val pm = contexto.packageManager
        val achados = CONHECIDOS.mapNotNull { (pacote, classe) ->
            val app = runCatching { pm.getApplicationInfo(pacote, 0) }.getOrNull() ?: return@mapNotNull null
            // Pergunta ao Android em vez de presumir: cada versão do Winlator decide se aceita ser aberta de fora.
            val tela = ComponentName(pacote, "$classe.XServerDisplayActivity")
            val aberta = runCatching { pm.getActivityInfo(tela, 0) }.getOrNull()?.let { it.exported && (it.permission == null || contexto.checkSelfPermission(it.permission) == PackageManager.PERMISSION_GRANTED) } == true
            MotorDeWindows(pacote, app.loadLabel(pm).toString(), tela.takeIf { aberta })
        }
        val lidos = if (!Environment.isExternalStorageManager()) emptyList() else PASTAS.flatMap { p ->
            File(celular, p).listFiles { f -> f.isFile && f.name.endsWith(".desktop", true) && f.length() < 256 * 1024 }.orEmpty().toList()
        }.mapNotNull { f -> runCatching { lerAtalhoDoWindows(f.path, f.readText()) }.getOrNull() }
        val escolhidos = dados.getStringSet(ESCOLHIDOS, null).orEmpty().map(::File).filter { it.isFile }
            .map { AtalhoDoWindows(it.path, it.nameWithoutExtension, null, it.path, emptyMap()) }
        val dentro = emulacao.instalados().map { (nome, caminho, ambiente) -> AtalhoDoWindows(caminho, nome, ambiente, "Instalado no Windows virtual", emptyMap()) }
        motores = achados
        programas = (escolhidos + dentro + lidos).distinctBy { it.arquivo }.map(::comAnotacoes).sortedBy { it.atalho.nome.lowercase() }
    }

    fun abrirMotor(m: MotorDeWindows) = if (m.pacote == Emulacao.PACOTE) emulacao.abrirWinlator() else iniciar(contexto.packageManager.getLaunchIntentForPackage(m.pacote), "${m.nome} não abriu")

    /** Guarda o programa na lista e abre. O arquivo precisa estar onde o emulador alcança: a memória do celular. */
    fun abrirArquivo(f: File): Boolean {
        val a = AtalhoDoWindows(f.path, f.nameWithoutExtension, null, f.path, emptyMap())
        dados.edit().putStringSet(ESCOLHIDOS, dados.getStringSet(ESCOLHIDOS, null).orEmpty() + f.path).apply()
        if (programas.none { it.atalho.arquivo == f.path }) programas = (programas + comAnotacoes(a)).sortedBy { it.atalho.nome.lowercase() }
        return abrir(programas.first { it.atalho.arquivo == f.path })
    }

    fun ehEscolhido(p: ProgramaDoWindows) = p.atalho.arquivo.endsWith(".exe", true)

    fun tirarDaLista(p: ProgramaDoWindows) {
        dados.edit().putStringSet(ESCOLHIDOS, dados.getStringSet(ESCOLHIDOS, null).orEmpty() - p.atalho.arquivo).apply()
        programas = programas - p
    }

    fun abrir(p: ProgramaDoWindows): Boolean {
        val nosso = ehEscolhido(p) || motor?.pacote == Emulacao.PACOTE
        if (nosso) {
            val onde = p.atalho.ambiente ?: emulacao.ambiente
            val abriu = emulacao.abrirPrograma(p.atalho.arquivo, p.atalho.nome, onde)
            if (abriu) contar(p) else avisos.avisar(p.atalho.nome, "Prepare a emulação primeiro, em Emulação")
            return abriu
        }
        val m = motor ?: return false.also { avisos.avisar(nome, "Prepare a emulação para abrir programas do Windows") }
        val ambiente = p.atalho.ambiente
        if (m.execucao == null || ambiente == null) {
            avisos.avisar(p.atalho.nome, if (ambiente == null) "O atalho não diz em qual ambiente abrir. Exporte de novo pelo ${m.nome}" else "O ${m.nome} não aceita abrir um programa de fora. Escolha o programa lá dentro")
            return abrirMotor(m)
        }
        val intencao = Intent(Intent.ACTION_MAIN).setComponent(m.execucao)
            .putExtra("container_id", ambiente).putExtra("shortcut_path", p.atalho.arquivo).putExtra("shortcut_name", p.atalho.nome)
        return iniciar(intencao, "${m.nome} não abriu este programa").also { if (it) contar(p) }
    }

    private fun contar(p: ProgramaDoWindows) = anotar(p) { put("vezes", p.vezes + 1).put("ultima", System.currentTimeMillis()) }

    fun classificar(p: ProgramaDoWindows, c: Compatibilidade) = anotar(p) { put("compat", c.name) }

    private fun iniciar(i: Intent?, seFalhar: String): Boolean = try {
        contexto.startActivity(requireNotNull(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) { // Desinstalado, sem tela de abertura ou recusado pelo Android.
        avisos.avisar(nome, seFalhar)
        false
    }

    private fun ficha(arquivo: String) = runCatching { JSONObject(dados.getString(arquivo, null) ?: "{}") }.getOrDefault(JSONObject())

    private fun comAnotacoes(a: AtalhoDoWindows) = ficha(a.arquivo).let { f ->
        ProgramaDoWindows(a, Compatibilidade.entries.find { it.name == f.optString("compat") } ?: Compatibilidade.NAO_TESTADO, f.optLong("ultima"), f.optInt("vezes"))
    }

    private fun anotar(p: ProgramaDoWindows, mudar: JSONObject.() -> Unit) {
        dados.edit().putString(p.atalho.arquivo, ficha(p.atalho.arquivo).apply(mudar).toString()).apply()
        programas = programas.map { if (it.chave == p.chave) comAnotacoes(it.atalho) else it }
    }

    companion object {
        /** Prefixo dos ícones de programas do Windows na área de trabalho. */
        const val CHAVE = "win:"
        private const val PREFERIDO = "motor"
        private const val ESCOLHIDOS = "@escolhidos"
        /** Onde o motor e as versões "cmod" do Winlator gravam ao tocar em Exportar. */
        private val PASTAS = listOf("Winlator/Shortcuts", "Download/Winlator/Frontend")
        private val CONHECIDOS = listOf(
            "io.xos.pc" to "com.winlator.cmod", "com.winlator.mali" to "com.winlator.cmod",
            "com.winlator.cmod" to "com.winlator.cmod", "com.winlator" to "com.winlator",
        )
    }
}
