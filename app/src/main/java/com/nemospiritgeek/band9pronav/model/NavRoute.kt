package com.nemospiritgeek.band9pronav.model

data class NavRoute(
    val origin: GeoPointData,
    val destination: GeoPointData,
    val destinationLabel: String,
    val profile: String,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val geometry: List<GeoPointData>,
    val steps: List<NavStep>
)
