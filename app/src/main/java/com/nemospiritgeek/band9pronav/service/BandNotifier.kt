package com.nemospiritgeek.band9pronav.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nemospiritgeek.band9pronav.BandNavApp
import com.nemospiritgeek.band9pronav.MainActivity
import com.nemospiritgeek.band9pronav.R
import com.nemospiritgeek.band9pronav.data.NavPrefs
import com.nemospiritgeek.band9pronav.model.ManeuverType
import com.nemospiritgeek.band9pronav.model.NavState
import com.nemospiritgeek.band9pronav.util.ManeuverIconMapper
import com.nemospiritgeek.band9pronav.util.TimeDistanceFormatter

class BandNotifier(private val context: Context) {

    private val nm = context.getSystemService(NotificationManager::class.java)
    private val prefs = NavPrefs(context)
    private val iconCache = HashMap<String, Bitmap>()

    fun buildOngoing(state: NavState): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            context,
            11,
            Intent(context, NavigationService::class.java).apply {
                action = NavigationService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distStr = TimeDistanceFormatter.formatDistance(state.distanceToManeuverMeters)
        val remDistStr = TimeDistanceFormatter.formatDistance(state.remainingDistanceMeters)
        val etaStr = TimeDistanceFormatter.formatEtaClock(state.remainingDurationSeconds)
        val remTimeStr = TimeDistanceFormatter.formatDuration(state.remainingDurationSeconds)
        val urgent = state.distanceToManeuverMeters in 1.0..120.0 ||
            state.maneuver == ManeuverType.ARRIVE ||
            state.maneuver == ManeuverType.OFF_ROUTE

        val title = if (prefs.bandCompactMode) {
            "$distStr - ${state.primaryTitle.ifBlank { context.getString(R.string.app_name) }}"
        } else {
            "${state.primaryTitle.ifBlank { context.getString(R.string.app_name) }} ($distStr)"
        }

        val body = if (prefs.bandCompactMode) {
            val street = state.streetName.ifBlank { state.instructionText }
            "$street | ETA $etaStr ($remDistStr)"
        } else {
            "${state.instructionText}, sisa $remDistStr ($remTimeStr, tiba $etaStr)"
        }

        return NotificationCompat.Builder(context, BandNavApp.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_nav)
            .setLargeIcon(renderBandIcon(state.maneuver, urgent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(ContextCompat.getColor(context, R.color.accent_red))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_stop, context.getString(R.string.action_stop), stopIntent)
            .build()
    }

    fun updateOngoing(state: NavState) {
        nm?.notify(ID_ONGOING, buildOngoing(state))
    }

    // Mi Fitness skips silent ongoing updates; post a short high-priority pulse on turn transitions.
    fun postTurnPulse(
        maneuver: ManeuverType,
        distanceMeters: Double,
        titleText: String,
        streetOrDetail: String,
        etaClock: String?
    ) {
        val distStr = TimeDistanceFormatter.formatDistance(distanceMeters)
        val urgent = distanceMeters <= 120.0 || maneuver == ManeuverType.ARRIVE
        val title = "$distStr - $titleText"
        val body = buildString {
            append(streetOrDetail.ifBlank { titleText })
            if (!etaClock.isNullOrBlank()) {
                append(" | ETA $etaClock")
            }
        }

        val notif = NotificationCompat.Builder(context, BandNavApp.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_nav)
            .setLargeIcon(renderBandIcon(maneuver, urgent))
            .setContentTitle(title)
            .setContentText(body)
            .setColor(ContextCompat.getColor(context, R.color.accent_red))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(8000)
            .build()

        nm?.notify(ID_ALERT, notif)
    }

    fun postBridgeAlert(maneuver: ManeuverType, title: String, detail: String) {
        val notif = NotificationCompat.Builder(context, BandNavApp.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_nav)
            .setLargeIcon(renderBandIcon(maneuver, maneuver == ManeuverType.ARRIVE))
            .setContentTitle(title)
            .setContentText(detail)
            .setColor(ContextCompat.getColor(context, R.color.accent_red))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(9000)
            .build()

        nm?.notify(ID_BRIDGE, notif)
    }

    fun postTestAlert() {
        val eta = TimeDistanceFormatter.formatEtaClock(840.0)
        postTurnPulse(
            maneuver = ManeuverType.TURN_RIGHT,
            distanceMeters = 120.0,
            titleText = "Belok kanan",
            streetOrDetail = "Jl. Raya Praya (Tes Band 9 Pro)",
            etaClock = eta
        )
    }

    fun cancelAlerts() {
        nm?.cancel(ID_ALERT)
        nm?.cancel(ID_BRIDGE)
    }

    private fun renderBandIcon(type: ManeuverType, urgent: Boolean): Bitmap {
        val key = "${type.name}_$urgent"
        iconCache[key]?.let { return it }

        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(6f, 6f, size - 6f, size - 6f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (urgent) Color.parseColor("#E11D2A") else Color.parseColor("#3F3F46")
            style = Paint.Style.STROKE
            strokeWidth = 7f
        }
        canvas.drawRoundRect(rect, 34f, 34f, bgPaint)
        canvas.drawRoundRect(rect, 34f, 34f, borderPaint)

        val drawable = ContextCompat.getDrawable(context, ManeuverIconMapper.drawableRes(type))?.mutate()
        val pad = 30
        drawable?.setBounds(pad, pad, size - pad, size - pad)
        drawable?.draw(canvas)

        iconCache[key] = bmp
        return bmp
    }

    companion object {
        const val ID_ONGOING = 9001
        const val ID_ALERT = 9002
        const val ID_BRIDGE = 9003
    }
}
