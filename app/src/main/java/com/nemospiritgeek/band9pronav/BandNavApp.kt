package com.nemospiritgeek.band9pronav

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import org.osmdroid.config.Configuration
import java.io.File

class BandNavApp : Application() {

    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
        createNotificationChannels()
    }

    private fun configureOsmdroid() {
        // App-private paths avoid external storage permission on Android 10+.
        val config = Configuration.getInstance()
        config.userAgentValue = "$packageName/1.0"
        val baseDir = File(filesDir, "osmdroid")
        val tileCache = File(cacheDir, "osmdroid/tiles")
        if (!baseDir.exists()) baseDir.mkdirs()
        if (!tileCache.exists()) tileCache.mkdirs()
        config.osmdroidBasePath = baseDir
        config.osmdroidTileCache = tileCache
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return

        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            getString(R.string.channel_ongoing_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_ongoing_desc)
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
            setSound(null, null)
        }

        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            getString(R.string.channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_alerts_desc)
            setShowBadge(false)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 120)
            setSound(null, null)
        }

        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(alerts)
    }

    companion object {
        const val CHANNEL_ONGOING = "band9pro_nav_ongoing"
        const val CHANNEL_ALERTS = "band9pro_nav_alerts"
    }
}
