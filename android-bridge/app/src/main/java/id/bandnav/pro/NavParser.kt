package id.bandnav.pro

import java.util.Locale

data class NavPayload(
    val status: String,
    val turn: String,
    val distText: String,
    val distM: Int?,
    val road: String,
    val eta: String,
    val remain: String
) {
    fun toJsonString(): String {
        val distMPart = if (distM != null) "\"distM\":$distM," else ""
        return "{" +
            "\"status\":\"${escape(status)}\"," +
            "\"turn\":\"${escape(turn)}\"," +
            "\"distText\":\"${escape(distText)}\"," +
            distMPart +
            "\"road\":\"${escape(road)}\"," +
            "\"eta\":\"${escape(eta)}\"," +
            "\"remain\":\"${escape(remain)}\"" +
            "}"
    }

    private fun escape(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", " ")
            .replace("\r", " ")
    }

    companion object {
        fun idle(message: String = "Navigasi selesai"): NavPayload {
            return NavPayload(
                status = "idle",
                turn = "IDLE",
                distText = "--",
                distM = null,
                road = message,
                eta = "--:--",
                remain = "--"
            )
        }
    }
}

object NavParser {
    private val DIST_REGEX = Regex("\\d+(?:[.,]\\d+)?\\s*(?:km|m)\\b", RegexOption.IGNORE_CASE)
    private val DIST_NUM_REGEX = Regex("(\\d+(?:[.,]\\d+)?)\\s*(km|m)")
    private val ETA_REGEX = Regex("\\b(\\d{1,2}[:.]\\d{2})\\b")
    private val SEPARATOR_REGEX = Regex("[\\u00B7\\u2022|]")

    fun parseGoogleMaps(title: String, text: String, subText: String): NavPayload {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        val cleanSub = subText.trim()
        val combined = "$cleanTitle $cleanText".lowercase(Locale.ROOT)

        val distText = extractDistance(cleanTitle) ?: extractDistance(cleanText) ?: "--"
        val distM = parseDistanceMeters(distText)
        val turn = detectTurn(combined)
        val road = cleanRoadName(cleanTitle, cleanText)
        val (remain, eta) = parseSubText(cleanSub)

        return NavPayload(
            status = "navigating",
            turn = turn,
            distText = distText,
            distM = distM,
            road = road.ifEmpty { cleanText.ifEmpty { "Ikuti rute" } },
            eta = eta,
            remain = remain
        )
    }

    fun extractDistance(input: String): String? {
        val match = DIST_REGEX.find(input) ?: return null
        return match.value.replace(Regex("\\s+"), " ").trim()
    }

    fun parseDistanceMeters(distText: String): Int? {
        val match = DIST_NUM_REGEX.find(distText.lowercase(Locale.ROOT)) ?: return null
        val num = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        return when (match.groupValues[2]) {
            "km" -> (num * 1000).toInt()
            "m" -> num.toInt()
            else -> null
        }
    }

    fun detectTurn(lowerCombined: String): String = when {
        lowerCombined.contains("tiba") || lowerCombined.contains("sampai") ||
            lowerCombined.contains("arrive") || lowerCombined.contains("destination") -> "ARRIVE"
        lowerCombined.contains("putar balik") || lowerCombined.contains("balik arah") ||
            lowerCombined.contains("u-turn") || lowerCombined.contains("u turn") -> "UTURN"
        lowerCombined.contains("bundaran") || lowerCombined.contains("roundabout") -> "ROUNDABOUT"
        lowerCombined.contains("agak kiri") || lowerCombined.contains("tetap di kiri") ||
            lowerCombined.contains("slight left") || lowerCombined.contains("keep left") -> "SLIGHT_LEFT"
        lowerCombined.contains("agak kanan") || lowerCombined.contains("tetap di kanan") ||
            lowerCombined.contains("slight right") || lowerCombined.contains("keep right") -> "SLIGHT_RIGHT"
        lowerCombined.contains("kiri") || lowerCombined.contains("left") -> "LEFT"
        lowerCombined.contains("kanan") || lowerCombined.contains("right") -> "RIGHT"
        else -> "STRAIGHT"
    }

    fun cleanRoadName(title: String, text: String): String {
        val stripped = title
            .replace(DIST_REGEX, "")
            .replace(Regex("^[\\-\\u00B7\\u2022\\s]+|[\\-\\u00B7\\u2022\\s]+$"), "")
            .trim()
        return if (stripped.length >= 3) stripped else text.trim()
    }

    fun parseSubText(subText: String): Pair<String, String> {
        if (subText.isEmpty()) return "--" to "--:--"
        val parts = subText.split(SEPARATOR_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        val remain = parts.firstOrNull {
            val low = it.lowercase(Locale.ROOT)
            low.contains("km") || low.contains(" m") || low.contains("mnt") || low.contains("min") || low.contains("jam")
        } ?: "--"

        // Lokalisasi Indonesia pada Google Maps sering memformat jam ETA dengan titik (contoh 14.35).
        val etaCandidate = parts.lastOrNull { part ->
            val low = part.lowercase(Locale.ROOT)
            !low.contains("km") && ETA_REGEX.containsMatchIn(part)
        }
        val eta = etaCandidate?.let { ETA_REGEX.find(it)?.groupValues?.get(1)?.replace('.', ':') } ?: "--:--"
        return remain to eta
    }
}
