package id.bandnav.pro

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MapsNavListenerService : NotificationListenerService() {

    private lateinit var bridge: WearableBridge

    override fun onCreate() {
        super.onCreate()
        bridge = WearableBridge(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != MAPS_PACKAGE) return
        val extras = sbn.notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()

        // Abaikan notifikasi promo atau riwayat Google Maps yang bukan sesi navigasi aktif.
        if (!isOngoingNavigation(sbn.notification, title, text, subText)) return

        val payload = NavParser.parseGoogleMaps(title, text, subText)
        val json = payload.toJsonString()
        NavStateStore.update(json, "Meneruskan via ${bridge.modeLabel()}", "MAPS")
        bridge.sendNavJson(json)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != MAPS_PACKAGE) return
        val idleJson = NavPayload.idle("Navigasi selesai").toJsonString()
        NavStateStore.update(idleJson, "Sesi selesai", "MAPS")
        bridge.sendNavJson(idleJson, force = true)
    }

    private fun isOngoingNavigation(
        notification: Notification,
        title: String,
        text: String,
        subText: String
    ): Boolean {
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (!isOngoing) return false
        return title.isNotBlank() || text.isNotBlank() || subText.isNotBlank()
    }

    companion object {
        private const val MAPS_PACKAGE = "com.google.android.apps.maps"
    }
}
