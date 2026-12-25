package com.nemospiritgeek.band9pronav.util

import com.nemospiritgeek.band9pronav.model.ManeuverType
import java.util.Locale

object ManeuverFormatter {

    fun resolveType(type: String, modifier: String?): ManeuverType {
        val t = type.lowercase(Locale.ROOT)
        val m = modifier?.lowercase(Locale.ROOT).orEmpty()

        return when (t) {
            "depart" -> ManeuverType.DEPART
            "arrive" -> ManeuverType.ARRIVE
            "roundabout", "rotary" -> {
                if (m.contains("exit")) ManeuverType.ROUNDABOUT_EXIT else ManeuverType.ROUNDABOUT
            }
            "exit roundabout", "exit rotary" -> ManeuverType.ROUNDABOUT_EXIT
            "fork" -> if (m.contains("left")) ManeuverType.FORK_LEFT else ManeuverType.FORK_RIGHT
            "merge" -> if (m.contains("left")) ManeuverType.MERGE_LEFT else ManeuverType.MERGE_RIGHT
            "on ramp", "off ramp" -> if (m.contains("left")) ManeuverType.RAMP_LEFT else ManeuverType.RAMP_RIGHT
            "roundabout turn", "turn", "end of road", "continue", "new name", "notification" -> {
                when (m) {
                    "left" -> ManeuverType.TURN_LEFT
                    "right" -> ManeuverType.TURN_RIGHT
                    "slight left" -> ManeuverType.SLIGHT_LEFT
                    "slight right" -> ManeuverType.SLIGHT_RIGHT
                    "sharp left" -> ManeuverType.SHARP_LEFT
                    "sharp right" -> ManeuverType.SHARP_RIGHT
                    "uturn" -> ManeuverType.UTURN_LEFT
                    else -> ManeuverType.STRAIGHT
                }
            }
            else -> ManeuverType.STRAIGHT
        }
    }

    fun shortTitle(maneuver: ManeuverType, exitNumber: Int? = null): String {
        return when (maneuver) {
            ManeuverType.STRAIGHT -> "Lurus terus"
            ManeuverType.TURN_LEFT -> "Belok kiri"
            ManeuverType.TURN_RIGHT -> "Belok kanan"
            ManeuverType.SLIGHT_LEFT -> "Agak kiri"
            ManeuverType.SLIGHT_RIGHT -> "Agak kanan"
            ManeuverType.SHARP_LEFT -> "Tajam kiri"
            ManeuverType.SHARP_RIGHT -> "Tajam kanan"
            ManeuverType.UTURN_LEFT -> "Putar balik kiri"
            ManeuverType.UTURN_RIGHT -> "Putar balik kanan"
            ManeuverType.ROUNDABOUT -> if (exitNumber != null) "Bundaran keluar $exitNumber" else "Masuk bundaran"
            ManeuverType.ROUNDABOUT_EXIT -> if (exitNumber != null) "Keluar ke-$exitNumber" else "Keluar bundaran"
            ManeuverType.FORK_LEFT -> "Ambil kiri"
            ManeuverType.FORK_RIGHT -> "Ambil kanan"
            ManeuverType.MERGE_LEFT -> "Gabung kiri"
            ManeuverType.MERGE_RIGHT -> "Gabung kanan"
            ManeuverType.RAMP_LEFT -> "Jalur keluar kiri"
            ManeuverType.RAMP_RIGHT -> "Jalur keluar kanan"
            ManeuverType.DEPART -> "Mulai jalan"
            ManeuverType.ARRIVE -> "Tiba di tujuan"
            ManeuverType.OFF_ROUTE -> "Hitung ulang rute"
        }
    }

    fun fullInstruction(maneuver: ManeuverType, streetName: String, exitNumber: Int? = null): String {
        val base = shortTitle(maneuver, exitNumber)
        val cleanStreet = streetName.trim()
        return when {
            maneuver == ManeuverType.ARRIVE -> if (cleanStreet.isEmpty()) base else "Tujuan di $cleanStreet"
            cleanStreet.isEmpty() -> base
            maneuver == ManeuverType.STRAIGHT -> "Lurus di $cleanStreet"
            maneuver == ManeuverType.DEPART -> "Berangkat ke $cleanStreet"
            else -> "$base ke $cleanStreet"
        }
    }

    fun parseFromNotificationText(raw: String): ManeuverType {
        val s = raw.lowercase(Locale.ROOT)
        return when {
            s.contains("tiba") || s.contains("arrived") || s.contains("tujuan") -> ManeuverType.ARRIVE
            s.contains("putar balik") || s.contains("u-turn") || s.contains("uturn") -> ManeuverType.UTURN_LEFT
            s.contains("bundaran") || s.contains("roundabout") -> ManeuverType.ROUNDABOUT
            s.contains("tajam kiri") || s.contains("sharp left") -> ManeuverType.SHARP_LEFT
            s.contains("tajam kanan") || s.contains("sharp right") -> ManeuverType.SHARP_RIGHT
            s.contains("agak kiri") || s.contains("slight left") || s.contains("keep left") -> ManeuverType.SLIGHT_LEFT
            s.contains("agak kanan") || s.contains("slight right") || s.contains("keep right") -> ManeuverType.SLIGHT_RIGHT
            s.contains("belok kiri") || s.contains("turn left") || s.contains("ke kiri") -> ManeuverType.TURN_LEFT
            s.contains("belok kanan") || s.contains("turn right") || s.contains("ke kanan") -> ManeuverType.TURN_RIGHT
            s.contains("gabung kiri") || s.contains("merge left") -> ManeuverType.MERGE_LEFT
            s.contains("gabung kanan") || s.contains("merge right") -> ManeuverType.MERGE_RIGHT
            s.contains("keluar kiri") || s.contains("exit left") -> ManeuverType.RAMP_LEFT
            s.contains("keluar kanan") || s.contains("exit right") -> ManeuverType.RAMP_RIGHT
            else -> ManeuverType.STRAIGHT
        }
    }
}
