package id.bandnav

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NavListener : NotificationListenerService() {
    private var lastKey = ""
    private var lastTime = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isMaps(sbn)) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""

        // Kirim hanya saat instruksi berubah atau jarak melewati ambang, agar jam tidak terus bergetar
        val key = "${bucket(title)}|${title.replace(Regex("[0-9.,]+\\s*(m|km)\\b"), "")}|$text"
        val now = System.currentTimeMillis()
        if (key == lastKey || now - lastTime < 3000) return
        lastKey = key
        lastTime = now
        BandSender.send(this, title, text)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isMaps(sbn)) return
        lastKey = ""
        getSystemService(NotificationManager::class.java).cancel(1)
    }

    private fun isMaps(sbn: StatusBarNotification) =
        sbn.packageName == "com.google.android.apps.maps" && sbn.isOngoing

    private fun bucket(s: String): Int {
        val match = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*(km|m)\\b").find(s) ?: return -1
        var meters = match.groupValues[1].replace(',', '.').toDouble()
        if (match.groupValues[2] == "km") meters *= 1000
        return when {
            meters <= 50 -> 0
            meters <= 200 -> 1
            meters <= 500 -> 2
            else -> 3
        }
    }
}
