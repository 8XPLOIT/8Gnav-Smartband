package com.nemospiritgeek.band9pronav.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object TimeDistanceFormatter {

    fun formatDistance(meters: Double): String {
        val safe = meters.coerceAtLeast(0.0)
        return when {
            safe < 1000.0 -> {
                val rounded = ((safe / 10.0).roundToInt() * 10).coerceAtLeast(0)
                if (safe < 25.0) "${safe.roundToInt()} m" else "$rounded m"
            }
            safe < 10_000.0 -> String.format(Locale.US, "%.1f km", safe / 1000.0)
            else -> "${(safe / 1000.0).roundToInt()} km"
        }
    }

    fun formatDuration(seconds: Double): String {
        val mins = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        return if (mins < 60) {
            "$mins mnt"
        } else {
            val h = mins / 60
            val m = mins % 60
            if (m == 0) "$h jam" else "$h j $m m"
        }
    }

    fun formatEtaClock(secondsFromNow: Double): String {
        val arrivalMs = System.currentTimeMillis() + (secondsFromNow.coerceAtLeast(0.0) * 1000.0).toLong()
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(arrivalMs))
    }
}
