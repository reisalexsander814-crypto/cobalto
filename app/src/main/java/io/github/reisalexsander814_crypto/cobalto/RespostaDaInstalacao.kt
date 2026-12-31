package io.github.reisalexsander814_crypto.cobalto

import android.os.Build
import java.io.File
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.IntentCompat

/**
 * Entrega um APK ao instalador do Android. A resposta chega em [RespostaDaInstalacao.ouvintes], na chave [pacote].
 * Chamar fora da linha principal.
 */
fun instalarPacote(contexto: Context, arquivo: File, pacote: String) {
    val instalador = contexto.packageManager.packageInstaller
    // Sobras de tentativas interrompidas.
    instalador.mySessions.filter { it.appPackageName == pacote }.forEach { runCatching { instalador.abandonSession(it.sessionId) } }
    val pedido = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(pacote)
        setSize(arquivo.length())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
    }
    val numero = instalador.createSession(pedido)
    instalador.openSession(numero).use { sessao ->
        sessao.openWrite("base.apk", 0, arquivo.length()).use { saida ->
            arquivo.inputStream().use { it.copyTo(saida, 256 * 1024) }
            sessao.fsync(saida)
        }
        // O Android precisa preencher a resposta, por isso MUTABLE. O destino é fixo e não é exportado.
        val mutavel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val intencao = Intent(contexto, RespostaDaInstalacao::class.java).setAction(pacote)
        sessao.commit(PendingIntent.getBroadcast(contexto, numero, intencao, PendingIntent.FLAG_UPDATE_CURRENT or mutavel).intentSender)
    }
}

enum class FimDaInstalacao { INSTALOU, ESPERANDO, FALHOU }

/** O que o Android responde a [instalarPacote]. */
class RespostaDaInstalacao : BroadcastReceiver() {
    override fun onReceive(contexto: Context, resposta: Intent) {
        fun responder(fim: FimDaInstalacao, texto: String) { ouvintes[resposta.action]?.invoke(fim, texto) }
        when (resposta.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> responder(FimDaInstalacao.INSTALOU, "")
            // O Android quer a confirmação da pessoa: abre a tela dele, com o botão Atualizar.
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val tela = IntentCompat.getParcelableExtra(resposta, Intent.EXTRA_INTENT, Intent::class.java)
                if (tela == null || runCatching { contexto.startActivity(tela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                    responder(FimDaInstalacao.FALHOU, "Não instalou. O Android não abriu a tela de confirmação.")
                } else responder(FimDaInstalacao.ESPERANDO, "Confirme na tela do Android. Se ela sumiu, toque em Instalar.")
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> responder(FimDaInstalacao.FALHOU, "Não instalou. A confirmação foi cancelada.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> responder(FimDaInstalacao.FALHOU, "Não instalou. Falta espaço no celular.")
            PackageInstaller.STATUS_FAILURE_BLOCKED -> responder(FimDaInstalacao.FALHOU, "Não instalou. O Android ou o Play Protect bloqueou.")
            PackageInstaller.STATUS_FAILURE_CONFLICT -> responder(FimDaInstalacao.FALHOU, "Não instalou. A versão instalada tem outra assinatura.")
            else -> responder(FimDaInstalacao.FALHOU, "Não instalou. " + (resposta.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.take(200) ?: "Motivo não informado."))
        }
    }

    companion object { val ouvintes = mutableMapOf<String, (FimDaInstalacao, String) -> Unit>() }
}

/** O mesmo pedido do ícone: traz o X-OS de volta como estava, com o programa do Windows que estiver aberto por cima. */
fun abrirXos(contexto: Context): Intent = Intent(contexto, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** O Android fecha o X-OS para trocar a versão e não deixa um aplicativo se reabrir sozinho: o aviso traz de volta com um toque. */
class VersaoTrocada : BroadcastReceiver() {
    @SuppressLint("MissingPermission") // Sem a permissão, areNotificationsEnabled responde não.
    override fun onReceive(contexto: Context, intencao: Intent) {
        if (intencao.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val avisos = NotificationManagerCompat.from(contexto)
        if (!avisos.areNotificationsEnabled()) return
        contexto.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CANAL, "Atualizações do X-OS", NotificationManager.IMPORTANCE_HIGH))
        val nome = contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName
        val abrir = PendingIntent.getActivity(contexto, 1, abrirXos(contexto), PendingIntent.FLAG_IMMUTABLE)
        avisos.notify(
            2,
            NotificationCompat.Builder(contexto, CANAL).setSmallIcon(R.drawable.ic_terminal).setContentTitle("X-OS atualizado para $nome")
                .setContentText("Toque para abrir").setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(abrir).setAutoCancel(true).build(),
        )
    }

    private companion object { const val CANAL = "atualizacao" }
}
