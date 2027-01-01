package id.bandnav

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object BandSender {
    private const val CHANNEL = "nav"

    fun send(context: Context, title: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Navigasi", NotificationManager.IMPORTANCE_HIGH)
        )
        // Hapus dulu supaya dianggap notifikasi baru oleh Mi Fitness
        manager.cancel(1)
        manager.notify(
            1,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_map)
                .setContentTitle(title)
                .setContentText(text)
                .build()
        )
    }
}
