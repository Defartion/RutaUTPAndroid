package com.example.rutautpnative.data.tracking

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.rutautpnative.MainActivity
import com.example.rutautpnative.R
import com.example.rutautpnative.ui.idioma.L

/** Acompaña únicamente un viaje activo consentido; no reinicia tras cerrar el proceso. */
class SeguimientoSegundoPlanoService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_TERMINAR) {
            PassiveTrackingCoordinator.terminarViajeDeclarado()
            stopSelf()
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CANAL,
            L.t("Seguimiento de viaje", "Trip tracking"), NotificationManager.IMPORTANCE_LOW))
        val abrir = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val finalizar = PendingIntent.getService(this, 2, Intent(this, javaClass).setAction(ACCION_TERMINAR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            startForeground(ID, NotificationCompat.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(L.t("Seguimiento de viaje", "Trip tracking"))
                .setContentText(L.t("También en segundo plano durante viajes", "Also in the background during trips"))
                .setContentIntent(abrir).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(0, L.t("Finalizar viaje", "End trip"), finalizar).build())
            if (!PassiveTrackingCoordinator.activarServicioSegundoPlano()) stopSelf()
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        PassiveTrackingCoordinator.servicioSegundoPlanoFinalizado()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CANAL = "rutautp.trip.tracking"
        private const val ID = 72
        private const val ACCION_TERMINAR = "rutautp.TRIP_STOP"
    }
}
