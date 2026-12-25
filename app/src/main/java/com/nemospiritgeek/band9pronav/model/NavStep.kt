package com.nemospiritgeek.band9pronav.model

data class NavStep(
    val index: Int,
    val instruction: String,
    val shortTitle: String,
    val streetName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuver: ManeuverType,
    val location: GeoPointData,
    val exitNumber: Int? = null
)
