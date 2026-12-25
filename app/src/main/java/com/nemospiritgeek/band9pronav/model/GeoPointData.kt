package com.nemospiritgeek.band9pronav.model

import org.osmdroid.util.GeoPoint

data class GeoPointData(
    val lat: Double,
    val lon: Double
) {
    fun toOsm(): GeoPoint = GeoPoint(lat, lon)
}
