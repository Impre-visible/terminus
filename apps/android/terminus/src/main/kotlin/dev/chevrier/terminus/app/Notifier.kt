package dev.chevrier.terminus.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    private const val CHANNEL = "stop_alerts"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Alertes d'arrêt", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Te prévient juste avant ton arrêt"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 200, 600)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun stopAlert(context: Context, stopName: String, lineName: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Descends au prochain arrêt")
            .setContentText("$stopName, ligne $lineName.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(1, notification) }
    }

    fun transferAlert(context: Context, stopName: String, nextLine: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Correspondance au prochain arrêt")
            .setContentText("Descends à $stopName pour la ligne $nextLine.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(2, notification) }
    }
}
