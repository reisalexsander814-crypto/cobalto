package io.github.reisalexsander814_crypto.cobalto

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

/** O que o Android responde ao pedido de instalação da versão nova do X-OS. */
class RespostaDaInstalacao : BroadcastReceiver() {
    override fun onReceive(contexto: Context, resposta: Intent) {
        when (resposta.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            // O Android quer a confirmação da pessoa: abre a tela dele, com o botão Atualizar.
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val tela = IntentCompat.getParcelableExtra(resposta, Intent.EXTRA_INTENT, Intent::class.java)
                if (tela == null || runCatching { contexto.startActivity(tela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                    aoResponder?.invoke("Não instalou. O Android não abriu a tela de confirmação.")
                } else aoResponder?.invoke("Confirme na tela do Android. Se ela sumiu, toque em Instalar.")
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> aoResponder?.invoke("Não instalou. A confirmação foi cancelada.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> aoResponder?.invoke("Não instalou. Falta espaço no celular.")
            PackageInstaller.STATUS_FAILURE_BLOCKED -> aoResponder?.invoke("Não instalou. O Android ou o Play Protect bloqueou.")
            PackageInstaller.STATUS_FAILURE_CONFLICT -> aoResponder?.invoke("Não instalou. A versão instalada tem outra assinatura.")
            else -> aoResponder?.invoke("Não instalou. " + (resposta.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.take(200) ?: "Motivo não informado."))
        }
    }

    companion object { var aoResponder: ((String) -> Unit)? = null }
}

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
        val abrir = PendingIntent.getActivity(contexto, 1, Intent(contexto, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        avisos.notify(
            2,
            NotificationCompat.Builder(contexto, CANAL).setSmallIcon(R.drawable.ic_terminal).setContentTitle("X-OS atualizado para $nome")
                .setContentText("Toque para abrir").setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(abrir).setAutoCancel(true).build(),
        )
    }

    private companion object { const val CANAL = "atualizacao" }
}
