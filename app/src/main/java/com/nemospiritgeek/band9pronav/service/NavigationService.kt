package com.nemospiritgeek.band9pronav.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import com.nemospiritgeek.band9pronav.data.NavPrefs
import com.nemospiritgeek.band9pronav.data.OsrmClient
import com.nemospiritgeek.band9pronav.data.RouteBus
import com.nemospiritgeek.band9pronav.model.GeoPointData
import com.nemospiritgeek.band9pronav.model.ManeuverType
import com.nemospiritgeek.band9pronav.model.NavPhase
import com.nemospiritgeek.band9pronav.model.NavRoute
import com.nemospiritgeek.band9pronav.model.NavState
import com.nemospiritgeek.band9pronav.util.GeoMath
import com.nemospiritgeek.band9pronav.util.TimeDistanceFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NavigationService : Service(), LocationListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notifier: BandNotifier
    private lateinit var prefs: NavPrefs
    private lateinit var osrmClient: OsrmClient
    private var locationManager: LocationManager? = null

    private var simJob: Job? = null
    private var rerouteJob: Job? = null

    private var activeRoute: NavRoute? = null
    private var currentStepIndex = 0
    private var isSimulating = false

    private var lastAlertStepIndex = -1
    private var lastAlertBucket = -1
    private var lastOngoingPushMs = 0L
    private var lastRerouteMs = 0L

    override fun onCreate() {
        super.onCreate()
        notifier = BandNotifier(this)
        prefs = NavPrefs(this)
        osrmClient = OsrmClient("$packageName/1.0")
        locationManager = getSystemService(LocationManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopNavigation()
                return START_NOT_STICKY
            }
            ACTION_SIMULATE -> startSession(simulate = true)
            ACTION_START -> startSession(simulate = false)
            else -> {
                if (RouteBus.route.value != null) {
                    startSession(simulate = false)
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startSession(simulate: Boolean) {
        val route = RouteBus.route.value
        if (route == null || route.steps.isEmpty()) {
            stopSelf()
            return
        }

        stopTrackingOnly()
        activeRoute = route
        isSimulating = simulate
        currentStepIndex = if (route.steps.size > 1) 1 else 0
        lastAlertStepIndex = -1
        lastAlertBucket = -1
        lastOngoingPushMs = 0L

        val initialStep = route.steps[currentStepIndex]
        val initialState = NavState(
            phase = if (simulate) NavPhase.SIMULATING else NavPhase.NAVIGATING,
            currentLocation = route.origin,
            currentStepIndex = currentStepIndex,
            totalSteps = route.steps.size,
            maneuver = initialStep.maneuver,
            primaryTitle = initialStep.shortTitle,
            instructionText = initialStep.instruction,
            streetName = initialStep.streetName,
            distanceToManeuverMeters = initialStep.distanceMeters,
            remainingDistanceMeters = route.totalDistanceMeters,
            remainingDurationSeconds = route.totalDurationSeconds
        )

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(this, BandNotifier.ID_ONGOING, notifier.buildOngoing(initialState), fgType)
        RouteBus.updateState(initialState)
        maybePulseBand(initialState, force = true)

        if (simulate) {
            startSimulation(route)
        } else {
            startGpsUpdates()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGpsUpdates() {
        val lm = locationManager ?: return
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    2f,
                    this,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    3000L,
                    10f,
                    this,
                    Looper.getMainLooper()
                )
            }
        } catch (_: SecurityException) {
            stopNavigation()
        }
    }

    private fun startSimulation(route: NavRoute) {
        val pts = route.geometry
        if (pts.size < 2) return
        val speedMps = when (route.profile) {
            NavPrefs.PROFILE_CYCLING -> 6.0
            NavPrefs.PROFILE_WALKING -> 1.8
            else -> 14.0
        }

        simJob = scope.launch {
            var segIdx = 0
            var carriedMeters = 0.0
            while (isActive && segIdx < pts.lastIndex) {
                val p = pts[segIdx]
                onCoordinateUpdate(p, (speedMps * 3.6).toFloat())

                if (RouteBus.state.value.phase == NavPhase.ARRIVED) break

                delay(1000L)
                var advance = speedMps + carriedMeters
                while (segIdx < pts.lastIndex) {
                    val segLen = GeoMath.distanceMeters(pts[segIdx], pts[segIdx + 1])
                    if (advance >= segLen) {
                        advance -= segLen
                        segIdx++
                    } else {
                        break
                    }
                }
                carriedMeters = advance
            }
            if (isActive && RouteBus.state.value.phase != NavPhase.ARRIVED) {
                onCoordinateUpdate(pts.last(), 0f)
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        if (isSimulating) return
        val coord = GeoPointData(location.latitude, location.longitude)
        prefs.lastLat = coord.lat
        prefs.lastLon = coord.lon
        onCoordinateUpdate(coord, location.speed * 3.6f)
    }

    @Deprecated("Deprecated in Android API")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onProviderEnabled(provider: String) = Unit

    override fun onProviderDisabled(provider: String) = Unit

    private fun onCoordinateUpdate(pos: GeoPointData, speedKmh: Float) {
        val route = activeRoute ?: return
        val steps = route.steps
        if (steps.isEmpty()) return

        var step = steps[currentStepIndex]
        var distToNext = GeoMath.distanceMeters(pos, step.location)

        while (distToNext < STEP_ADVANCE_RADIUS_M && currentStepIndex < steps.lastIndex) {
            currentStepIndex++
            step = steps[currentStepIndex]
            distToNext = GeoMath.distanceMeters(pos, step.location)
        }

        val distToDest = GeoMath.distanceMeters(pos, route.destination)
        val arrived = distToDest < ARRIVE_RADIUS_M ||
            (currentStepIndex == steps.lastIndex && distToNext < ARRIVE_RADIUS_M)

        if (arrived) {
            val arrivedState = NavState(
                phase = NavPhase.ARRIVED,
                currentLocation = pos,
                currentStepIndex = steps.lastIndex,
                totalSteps = steps.size,
                maneuver = ManeuverType.ARRIVE,
                primaryTitle = "Tiba di tujuan",
                instructionText = route.destinationLabel,
                streetName = route.destinationLabel,
                distanceToManeuverMeters = 0.0,
                remainingDistanceMeters = 0.0,
                remainingDurationSeconds = 0.0,
                speedKmh = 0f
            )
            RouteBus.updateState(arrivedState)
            notifier.updateOngoing(arrivedState)
            maybePulseBand(arrivedState, force = true)
            simJob?.cancel()
            return
        }

        var remDist = distToNext
        var remDur = if (step.distanceMeters > 1.0) {
            step.durationSeconds * (distToNext / step.distanceMeters).coerceIn(0.0, 1.5)
        } else {
            step.durationSeconds
        }
        for (i in (currentStepIndex + 1) until steps.size) {
            remDist += steps[i].distanceMeters
            remDur += steps[i].durationSeconds
        }

        if (!isSimulating && rerouteJob?.isActive != true) {
            val offRouteDist = GeoMath.distanceToPolylineMeters(pos, route.geometry)
            if (offRouteDist > OFF_ROUTE_THRESHOLD_M &&
                System.currentTimeMillis() - lastRerouteMs > REROUTE_COOLDOWN_MS
            ) {
                triggerReroute(pos, route)
                return
            }
        }

        val state = NavState(
            phase = if (isSimulating) NavPhase.SIMULATING else NavPhase.NAVIGATING,
            currentLocation = pos,
            currentStepIndex = currentStepIndex,
            totalSteps = steps.size,
            maneuver = step.maneuver,
            primaryTitle = step.shortTitle,
            instructionText = step.instruction,
            streetName = step.streetName.ifBlank { route.destinationLabel },
            distanceToManeuverMeters = distToNext,
            remainingDistanceMeters = remDist,
            remainingDurationSeconds = remDur,
            speedKmh = speedKmh.coerceAtLeast(0f)
        )

        RouteBus.updateState(state)

        val now = System.currentTimeMillis()
        if (now - lastOngoingPushMs >= ONGOING_PUSH_INTERVAL_MS || step.index != lastAlertStepIndex) {
            lastOngoingPushMs = now
            notifier.updateOngoing(state)
        }
        maybePulseBand(state, force = false)
    }

    private fun triggerReroute(origin: GeoPointData, oldRoute: NavRoute) {
        lastRerouteMs = System.currentTimeMillis()
        val reroutingState = RouteBus.state.value.copy(
            phase = NavPhase.REROUTING,
            maneuver = ManeuverType.OFF_ROUTE,
            primaryTitle = "Hitung ulang rute",
            instructionText = "Keluar jalur, mencari rute baru..."
        )
        RouteBus.updateState(reroutingState)
        notifier.updateOngoing(reroutingState)
        maybePulseBand(reroutingState, force = true)

        rerouteJob = scope.launch {
            try {
                val newRoute = osrmClient.fetchRoute(
                    origin = origin,
                    destination = oldRoute.destination,
                    destinationLabel = oldRoute.destinationLabel,
                    profile = oldRoute.profile
                )
                activeRoute = newRoute
                currentStepIndex = if (newRoute.steps.size > 1) 1 else 0
                lastAlertStepIndex = -1
                lastAlertBucket = -1
                RouteBus.setRoute(newRoute)
                onCoordinateUpdate(origin, RouteBus.state.value.speedKmh)
            } catch (_: Exception) {
                val fallback = RouteBus.state.value.copy(
                    phase = NavPhase.NAVIGATING,
                    statusNote = "Reroute gagal, cek koneksi"
                )
                RouteBus.updateState(fallback)
            }
        }
    }

    private fun maybePulseBand(state: NavState, force: Boolean) {
        if (!prefs.alertPulseEnabled && !force) return
        val dist = state.distanceToManeuverMeters
        val bucket = when {
            state.maneuver == ManeuverType.ARRIVE -> 0
            dist <= 40.0 -> 1
            dist <= 120.0 -> 2
            dist <= 300.0 -> 3
            else -> 4
        }

        val stepChanged = state.currentStepIndex != lastAlertStepIndex
        val enteredCloserBucket = bucket < lastAlertBucket && bucket <= 2
        if (force || stepChanged || enteredCloserBucket) {
            lastAlertStepIndex = state.currentStepIndex
            lastAlertBucket = bucket
            val eta = TimeDistanceFormatter.formatEtaClock(state.remainingDurationSeconds)
            notifier.postTurnPulse(
                maneuver = state.maneuver,
                distanceMeters = dist,
                titleText = state.primaryTitle,
                streetOrDetail = state.streetName.ifBlank { state.instructionText },
                etaClock = eta
            )
        }
    }

    private fun stopTrackingOnly() {
        simJob?.cancel()
        simJob = null
        rerouteJob?.cancel()
        rerouteJob = null
        try {
            locationManager?.removeUpdates(this)
        } catch (_: SecurityException) {
            // Permission may already be revoked before service shutdown.
        }
    }

    private fun stopNavigation() {
        stopTrackingOnly()
        notifier.cancelAlerts()
        RouteBus.resetState()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopTrackingOnly()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.nemospiritgeek.band9pronav.ACTION_START"
        const val ACTION_SIMULATE = "com.nemospiritgeek.band9pronav.ACTION_SIMULATE"
        const val ACTION_STOP = "com.nemospiritgeek.band9pronav.ACTION_STOP"

        private const val STEP_ADVANCE_RADIUS_M = 25.0
        private const val ARRIVE_RADIUS_M = 28.0
        private const val OFF_ROUTE_THRESHOLD_M = 65.0
        private const val REROUTE_COOLDOWN_MS = 12_000L
        private const val ONGOING_PUSH_INTERVAL_MS = 4_000L
    }
}
