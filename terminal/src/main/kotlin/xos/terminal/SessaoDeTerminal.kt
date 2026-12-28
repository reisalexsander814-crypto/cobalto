package xos.terminal

import android.system.Os
import android.system.OsConstants
import android.util.Log
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import java.io.File

/** O que o terminal precisa avisar a quem o abriu. Tudo chega na linha principal. */
interface OuvinteDoTerminal {
    fun aoTerminar(codigo: Int) {}
    fun aoCopiar(texto: String) {}
    fun aoPedirColagem(): String? = null
}

/**
 * Um shell real do Android ligado a um pseudoterminal. O shell é outro processo do sistema:
 * se ele travar ou morrer, o X-OS continua. Usar só na linha principal.
 */
class SessaoDeTerminal(
    casa: File,
    pastaInicial: File,
    pastaTemporaria: File,
    private val ouvinte: OuvinteDoTerminal,
) {

    /** Chamado quando há texto novo; a tela em exibição o define e o limpa ao sair. */
    internal var aoMudar: (() -> Unit)? = null

    internal val sessao = TerminalSession(
        SHELL,
        pastaInicial.path,
        arrayOf("-sh"),
        arrayOf(
            "HOME=${casa.path}",
            "ENV=${prepararInicio(pastaTemporaria).path}",
            "TMPDIR=${pastaTemporaria.path}",
            "PATH=${System.getenv("PATH") ?: "/system/bin"}",
            "TERM=xterm-256color",
            "COLORTERM=truecolor",
            "LANG=en_US.UTF-8",
            "ANDROID_ROOT=${System.getenv("ANDROID_ROOT") ?: "/system"}",
            "ANDROID_DATA=${System.getenv("ANDROID_DATA") ?: "/data"}",
        ),
        LINHAS_GUARDADAS,
        Cliente(),
    )

    /** Verdadeiro depois que o processo do shell começou e enquanto ele existir. */
    val executando: Boolean get() = sessao.pid > 0 && sessao.isRunning

    val pid: Int get() = sessao.pid

    /** Inicia sem depender de uma tela; o tamanho é ajustado quando ela aparecer. */
    fun iniciar(colunas: Int = 80, linhas: Int = 24) {
        if (sessao.emulator == null) sessao.updateSize(colunas, linhas, 1, 1)
    }

    fun escrever(texto: String) = sessao.write(texto)

    /** Respeita o modo de colagem do programa em execução. */
    fun colar(texto: String) { sessao.emulator?.paste(texto) }

    fun texto(): String = sessao.emulator?.screen?.transcriptText.orEmpty()

    /** Encerra o shell e o grupo dele. O fechamento do pseudoterminal avisa os demais filhos. */
    fun encerrar() {
        val pid = sessao.pid
        // Com pid 0 o kill atingiria o grupo do próprio aplicativo.
        if (pid <= 0 || !sessao.isRunning) return
        runCatching { Os.kill(-pid, OsConstants.SIGHUP) }
        runCatching { Os.kill(-pid, OsConstants.SIGKILL) }
        runCatching { Os.kill(pid, OsConstants.SIGKILL) }
    }

    private inner class Cliente : TerminalSessionClient {
        override fun onTextChanged(changedSession: TerminalSession) { aoMudar?.invoke() }
        override fun onTitleChanged(changedSession: TerminalSession) = Unit
        override fun onSessionFinished(finishedSession: TerminalSession) =
            ouvinte.aoTerminar(finishedSession.exitStatus)
        override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
            if (text != null) ouvinte.aoCopiar(text)
        }
        override fun onPasteTextFromClipboard(session: TerminalSession?) {
            ouvinte.aoPedirColagem()?.let { sessao.emulator?.paste(it) }
        }
        override fun onBell(session: TerminalSession) = Unit
        override fun onColorsChanged(session: TerminalSession) { aoMudar?.invoke() }
        override fun onTerminalCursorStateChange(state: Boolean) = Unit
        override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
        override fun getTerminalCursorStyle(): Int? = null
        override fun logError(tag: String?, message: String?) { Log.e(tag, message.orEmpty()) }
        override fun logWarn(tag: String?, message: String?) { Log.w(tag, message.orEmpty()) }
        override fun logInfo(tag: String?, message: String?) = Unit
        override fun logDebug(tag: String?, message: String?) = Unit
        override fun logVerbose(tag: String?, message: String?) = Unit
        override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) { Log.e(tag, message, e) }
        override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag, "", e) }
        override fun hasLogLevelDebug() = false
        override fun hasLogLevelVerbose() = false
    }

    companion object {
        const val SHELL = "/system/bin/sh"
        private const val LINHAS_GUARDADAS = 4000

        /** Mantém a configuração do Android e troca só o prompt, que mostraria o caminho inteiro. */
        private fun prepararInicio(pasta: File) = File(pasta, "inicio-do-shell").apply {
            writeText(
                """
                [ -r /system/etc/mkshrc ] && . /system/etc/mkshrc
                XOS_TIL='~'
                PS1='${'$'}{PWD/#${'$'}HOME/${'$'}XOS_TIL} ${'$'} '
                """.trimIndent() + "\n",
            )
        }
    }
}
