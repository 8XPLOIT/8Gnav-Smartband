package com.nemospiritgeek.band9pronav.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nemospiritgeek.band9pronav.data.NavPrefs
import com.nemospiritgeek.band9pronav.util.ManeuverFormatter

class MapsBridgeListenerService : NotificationListenerService() {

    private lateinit var prefs: NavPrefs
    private lateinit var notifier: BandNotifier
    private var lastSignature = ""
    private var lastPostMs = 0L

    override fun onCreate() {
        super.onCreate()
        prefs = NavPrefs(this)
        notifier = BandNotifier(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !prefs.mapsBridgeEnabled) return
        if (sbn.packageName == packageName) return
        if (sbn.packageName !in SUPPORTED_PACKAGES) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        val combined = listOf(title, text, sub).filter { it.isNotBlank() }.joinToString(" | ")
        if (combined.isBlank()) return

        val signature = "$title|$text"
        val now = System.currentTimeMillis()
        if (signature == lastSignature && now - lastPostMs < MIN_REPEAT_MS) return

        lastSignature = signature
        lastPostMs = now

        val maneuver = ManeuverFormatter.parseFromNotificationText(combined)
        val outTitle = title.ifBlank { ManeuverFormatter.shortTitle(maneuver) }
        val outDetail = text.ifBlank { sub }
        notifier.postBridgeAlert(maneuver, outTitle, outDetail)
    }

    companion object {
        private const val MIN_REPEAT_MS = 4_000L
        private val SUPPORTED_PACKAGES = setOf(
            "com.google.android.apps.maps",
            "net.osmand",
            "net.osmand.plus",
            "com.waze"
        )
    }
}
