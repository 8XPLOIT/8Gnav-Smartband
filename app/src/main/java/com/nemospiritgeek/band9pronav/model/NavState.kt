package com.nemospiritgeek.band9pronav.model

enum class NavPhase {
    IDLE,
    NAVIGATING,
    SIMULATING,
    REROUTING,
    ARRIVED
}

data class NavState(
    val phase: NavPhase = NavPhase.IDLE,
    val currentLocation: GeoPointData? = null,
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val maneuver: ManeuverType = ManeuverType.STRAIGHT,
    val primaryTitle: String = "",
    val instructionText: String = "",
    val streetName: String = "",
    val distanceToManeuverMeters: Double = 0.0,
    val remainingDistanceMeters: Double = 0.0,
    val remainingDurationSeconds: Double = 0.0,
    val speedKmh: Float = 0f,
    val statusNote: String = ""
) {
    val isActive: Boolean
        get() = phase == NavPhase.NAVIGATING || phase == NavPhase.SIMULATING || phase == NavPhase.REROUTING
}
