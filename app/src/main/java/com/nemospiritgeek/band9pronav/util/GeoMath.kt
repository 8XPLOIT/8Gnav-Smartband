package com.nemospiritgeek.band9pronav.util

import com.nemospiritgeek.band9pronav.model.GeoPointData
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_M = 6371000.0
    private val COORD_REGEX = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*[,\s]\s*(-?\d+(?:\.\d+)?)\s*$""")

    fun distanceMeters(a: GeoPointData, b: GeoPointData): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2.0 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    fun distanceToPolylineMeters(point: GeoPointData, line: List<GeoPointData>): Double {
        if (line.isEmpty()) return Double.MAX_VALUE
        if (line.size == 1) return distanceMeters(point, line.first())
        var best = Double.MAX_VALUE
        for (i in 0 until line.lastIndex) {
            val d = pointToSegmentMeters(point, line[i], line[i + 1])
            if (d < best) best = d
        }
        return best
    }

    // Equirectangular projection keeps segment checks fast and accurate at city scale.
    private fun pointToSegmentMeters(p: GeoPointData, a: GeoPointData, b: GeoPointData): Double {
        val refLat = (a.lat + b.lat) * 0.5 * (PI / 180.0)
        val cosLat = cos(refLat)
        val degToRad = PI / 180.0

        val ax = (a.lon - p.lon) * degToRad * cosLat * EARTH_RADIUS_M
        val ay = (a.lat - p.lat) * degToRad * EARTH_RADIUS_M
        val bx = (b.lon - p.lon) * degToRad * cosLat * EARTH_RADIUS_M
        val by = (b.lat - p.lat) * degToRad * EARTH_RADIUS_M

        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6) return hypot(ax, ay)

        val t = max(0.0, min(1.0, -(ax * dx + ay * dy) / lenSq))
        val projX = ax + t * dx
        val projY = ay + t * dy
        return hypot(projX, projY)
    }

    fun parseCoordinates(input: String): GeoPointData? {
        val match = COORD_REGEX.matchEntire(input) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return GeoPointData(lat, lon)
    }
}
