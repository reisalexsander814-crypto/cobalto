package io.github.reisalexsander814_crypto.cobalto

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Avisa o Android de que há trabalho da pessoa em andamento, para ele não fechar o X-OS quando
 * outro aplicativo está na frente. Só existe enquanto houver terminal ou download ativo.
 */
class ServicoDeSessao : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val canais = getSystemService(NotificationManager::class.java)
        canais.createNotificationChannel(
            NotificationChannel(CANAL, "Trabalho em andamento", NotificationManager.IMPORTANCE_LOW),
        )
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val aviso = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_terminal)
            .setContentTitle("X-OS em segundo plano")
            .setContentText(intent?.getStringExtra(TEXTO) ?: "Há trabalho em andamento")
            .setContentIntent(abrir)
            .setOngoing(true)
            .build()
        val tipo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        try {
            ServiceCompat.startForeground(this, 1, aviso, tipo)
            ativo = true
        } catch (e: IllegalStateException) {
            // O Android recusa quando o aplicativo já saiu da frente. O trabalho segue, sem a proteção.
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) = stopSelf()

    override fun onDestroy() {
        ativo = false
        super.onDestroy()
    }

    companion object {
        private const val CANAL = "sessao"
        private const val TEXTO = "texto"

        var ativo by mutableStateOf(false)
            private set

        /** Chamar com a tela do X-OS aberta: é quando o Android permite iniciar. */
        fun atualizar(contexto: Context, terminais: Int, downloads: Int) {
            val intencao = Intent(contexto, ServicoDeSessao::class.java)
            if (terminais == 0 && downloads == 0) {
                contexto.stopService(intencao)
                return
            }
            val texto = listOfNotNull(
                "Terminais: $terminais".takeIf { terminais > 0 },
                "Downloads: $downloads".takeIf { downloads > 0 },
            ).joinToString(", ")
            // startService, e não startForegroundService: este derruba o aplicativo se a pessoa sair logo em seguida.
            runCatching { contexto.startService(intencao.putExtra(TEXTO, texto)) }
        }
    }
}
