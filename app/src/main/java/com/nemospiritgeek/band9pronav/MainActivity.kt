package com.nemospiritgeek.band9pronav

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.nemospiritgeek.band9pronav.data.NavPrefs
import com.nemospiritgeek.band9pronav.data.NominatimClient
import com.nemospiritgeek.band9pronav.data.OsrmClient
import com.nemospiritgeek.band9pronav.data.RouteBus
import com.nemospiritgeek.band9pronav.databinding.ActivityMainBinding
import com.nemospiritgeek.band9pronav.databinding.DialogStepsBinding
import com.nemospiritgeek.band9pronav.model.GeoPointData
import com.nemospiritgeek.band9pronav.model.NavPhase
import com.nemospiritgeek.band9pronav.model.NavRoute
import com.nemospiritgeek.band9pronav.model.NavState
import com.nemospiritgeek.band9pronav.service.NavigationService
import com.nemospiritgeek.band9pronav.ui.PlaceAdapter
import com.nemospiritgeek.band9pronav.ui.StepAdapter
import com.nemospiritgeek.band9pronav.util.GeoMath
import com.nemospiritgeek.band9pronav.util.ManeuverIconMapper
import com.nemospiritgeek.band9pronav.util.TimeDistanceFormatter
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: NavPrefs
    private lateinit var nominatimClient: NominatimClient
    private lateinit var osrmClient: OsrmClient
    private lateinit var placeAdapter: PlaceAdapter

    private var userMarker: Marker? = null
    private var destMarker: Marker? = null
    private var routePolyline: Polyline? = null

    private var selectedOrigin: GeoPointData? = null
    private var selectedDest: GeoPointData? = null
    private var selectedDestLabel: String = ""
    private var pendingStartLocation = false

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            centerOnLastLocation(requestIfMissing = false)
            if (pendingStartLocation) {
                pendingStartLocation = false
                launchNavigationService(simulate = false)
            }
        } else {
            pendingStartLocation = false
            Toast.makeText(this, R.string.err_location_permission, Toast.LENGTH_SHORT).show()
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(this, R.string.err_notif_permission, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = NavPrefs(this)
        nominatimClient = NominatimClient("$packageName/1.0")
        osrmClient = OsrmClient("$packageName/1.0")

        applyEdgeToEdgeInsets()
        setupMap()
        setupSearch()
        setupControls()
        observeState()
        requestNotifPermissionIfNeeded()
        centerOnLastLocation(requestIfMissing = false)
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        applyMapThemeFilter()
    }

    override fun onPause() {
        binding.mapView.onPause()
        super.onPause()
    }

    // Android 15 enforces edge-to-edge; pad top and bottom overlays to clear status and gesture bars.
    private fun applyEdgeToEdgeInsets() {
        val basePad = resources.getDimensionPixelSize(R.dimen.space_md)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topContainer.updatePadding(
                left = basePad + bars.left,
                right = basePad + bars.right,
                top = basePad + bars.top
            )
            binding.bottomContainer.updatePadding(
                left = basePad + bars.left,
                right = basePad + bars.right,
                bottom = basePad + bars.bottom
            )
            insets
        }
    }

    private fun setupMap() {
        binding.mapView.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(14.5)
            controller.setCenter(GeoPoint(prefs.lastLat, prefs.lastLon))
        }
        applyMapThemeFilter()

        val tapReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                hideSearchPanel()
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p == null || RouteBus.state.value.isActive) return false
                val label = String.format(Locale.US, "Pin %.4f, %.4f", p.latitude, p.longitude)
                setDestinationAndRoute(GeoPointData(p.latitude, p.longitude), label)
                return true
            }
        }
        binding.mapView.overlays.add(MapEventsOverlay(tapReceiver))
    }

    private fun applyMapThemeFilter() {
        if (prefs.darkMapTiles) {
            val invert = ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 232f,
                    0f, -0.88f, 0f, 0f, 232f,
                    0f, 0f, -0.88f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            binding.mapView.overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(invert))
        } else {
            binding.mapView.overlayManager.tilesOverlay.setColorFilter(null)
        }
        binding.mapView.invalidate()
    }

    private fun setupSearch() {
        placeAdapter = PlaceAdapter { place ->
            hideSearchPanel()
            hideKeyboard()
            binding.etSearch.setText(place.title)
            setDestinationAndRoute(GeoPointData(place.lat, place.lon), place.title)
        }

        binding.rvPlaces.layoutManager = LinearLayoutManager(this)
        binding.rvPlaces.adapter = placeAdapter

        binding.btnSearch.setOnClickListener { triggerSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch()
                true
            } else {
                false
            }
        }
        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
            hideSearchPanel()
        }
    }

    private fun setupControls() {
        updateProfileButtons()

        binding.btnProfileDrive.setOnClickListener { switchProfile(NavPrefs.PROFILE_DRIVING) }
        binding.btnProfileCycle.setOnClickListener { switchProfile(NavPrefs.PROFILE_CYCLING) }
        binding.btnProfileWalk.setOnClickListener { switchProfile(NavPrefs.PROFILE_WALKING) }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnMyLocation.setOnClickListener {
            centerOnLastLocation(requestIfMissing = true)
        }
        binding.btnToggleTiles.setOnClickListener {
            prefs.darkMapTiles = !prefs.darkMapTiles
            applyMapThemeFilter()
        }

        binding.btnStartNav.setOnClickListener {
            if (!hasLocationPermission()) {
                pendingStartLocation = true
                locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            } else {
                launchNavigationService(simulate = false)
            }
        }
        binding.btnSimulateNav.setOnClickListener {
            launchNavigationService(simulate = true)
        }
        binding.btnSteps.setOnClickListener { showStepsDialog() }
        binding.btnClearRoute.setOnClickListener { clearRoute() }
        binding.btnStopNav.setOnClickListener {
            startService(Intent(this, NavigationService::class.java).apply {
                action = NavigationService.ACTION_STOP
            })
        }
    }

    private fun switchProfile(profile: String) {
        if (prefs.profile == profile) return
        prefs.profile = profile
        updateProfileButtons()
        val dest = selectedDest
        if (dest != null && !RouteBus.state.value.isActive) {
            setDestinationAndRoute(dest, selectedDestLabel)
        }
    }

    private fun updateProfileButtons() {
        val current = prefs.profile
        binding.btnProfileDrive.isSelected = current == NavPrefs.PROFILE_DRIVING
        binding.btnProfileCycle.isSelected = current == NavPrefs.PROFILE_CYCLING
        binding.btnProfileWalk.isSelected = current == NavPrefs.PROFILE_WALKING
    }

    private fun triggerSearch() {
        val query = binding.etSearch.text?.toString()?.trim().orEmpty()
        if (query.length < 2) {
            Toast.makeText(this, R.string.err_search_short, Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()

        GeoMath.parseCoordinates(query)?.let { coords ->
            hideSearchPanel()
            setDestinationAndRoute(coords, String.format(Locale.US, "%.4f, %.4f", coords.lat, coords.lon))
            return
        }

        showSearchLoading()
        lifecycleScope.launch {
            try {
                val results = nominatimClient.search(query)
                if (results.isEmpty()) {
                    showSearchMessage(getString(R.string.search_empty))
                } else {
                    binding.searchProgress.visibility = View.GONE
                    binding.tvSearchState.visibility = View.GONE
                    binding.rvPlaces.visibility = View.VISIBLE
                    placeAdapter.submit(results)
                    val density = resources.displayMetrics.density
                    val maxPx = (260 * density).toInt()
                    val desiredPx = (results.size * 68 * density).toInt().coerceAtMost(maxPx)
                    binding.rvPlaces.layoutParams = binding.rvPlaces.layoutParams.apply {
                        height = desiredPx
                    }
                }
            } catch (e: Exception) {
                showSearchMessage(e.message ?: getString(R.string.search_error))
            }
        }
    }

    private fun showSearchLoading() {
        binding.cardSearchResults.visibility = View.VISIBLE
        binding.searchProgress.visibility = View.VISIBLE
        binding.tvSearchState.visibility = View.GONE
        binding.rvPlaces.visibility = View.GONE
    }

    private fun showSearchMessage(message: String) {
        binding.cardSearchResults.visibility = View.VISIBLE
        binding.searchProgress.visibility = View.GONE
        binding.rvPlaces.visibility = View.GONE
        binding.tvSearchState.visibility = View.VISIBLE
        binding.tvSearchState.text = message
    }

    private fun hideSearchPanel() {
        binding.cardSearchResults.visibility = View.GONE
    }

    private fun setDestinationAndRoute(dest: GeoPointData, label: String) {
        selectedDest = dest
        selectedDestLabel = label
        val origin = selectedOrigin ?: getBestKnownLocation() ?: GeoPointData(prefs.lastLat, prefs.lastLon)
        selectedOrigin = origin

        updateDestMarker(dest, label)
        binding.panelIdleHint.visibility = View.GONE
        binding.panelRoutePreview.visibility = View.VISIBLE
        binding.panelActiveNav.visibility = View.GONE
        binding.tvDestTitle.text = label
        binding.tvRouteMeta.text = getString(R.string.route_loading)
        binding.routeLoadingBar.visibility = View.VISIBLE
        binding.btnStartNav.isEnabled = false
        binding.btnSimulateNav.isEnabled = false

        lifecycleScope.launch {
            try {
                val route = osrmClient.fetchRoute(origin, dest, label, prefs.profile)
                RouteBus.setRoute(route)
                drawRoute(route)
                binding.routeLoadingBar.visibility = View.GONE
                binding.btnStartNav.isEnabled = true
                binding.btnSimulateNav.isEnabled = true
                val dist = TimeDistanceFormatter.formatDistance(route.totalDistanceMeters)
                val dur = TimeDistanceFormatter.formatDuration(route.totalDurationSeconds)
                val eta = TimeDistanceFormatter.formatEtaClock(route.totalDurationSeconds)
                binding.tvRouteMeta.text = "$dist | $dur | ETA $eta"
            } catch (e: Exception) {
                binding.routeLoadingBar.visibility = View.GONE
                binding.tvRouteMeta.text = e.message ?: getString(R.string.route_error)
            }
        }
    }

    private fun launchNavigationService(simulate: Boolean) {
        if (RouteBus.route.value == null) return
        val action = if (simulate) NavigationService.ACTION_SIMULATE else NavigationService.ACTION_START
        val intent = Intent(this, NavigationService::class.java).apply { this.action = action }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun clearRoute() {
        selectedDest = null
        selectedDestLabel = ""
        RouteBus.setRoute(null)
        routePolyline?.let { binding.mapView.overlays.remove(it) }
        routePolyline = null
        destMarker?.let { binding.mapView.overlays.remove(it) }
        destMarker = null
        binding.mapView.invalidate()
        binding.panelRoutePreview.visibility = View.GONE
        binding.panelIdleHint.visibility = View.VISIBLE
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    RouteBus.route.collect { route ->
                        if (route != null && routePolyline == null) {
                            selectedDest = route.destination
                            selectedDestLabel = route.destinationLabel
                            updateDestMarker(route.destination, route.destinationLabel)
                            drawRoute(route)
                        }
                    }
                }
                launch {
                    RouteBus.state.collect { state -> renderNavState(state) }
                }
            }
        }
    }

    private fun renderNavState(state: NavState) {
        state.currentLocation?.let { loc ->
            updateUserMarker(loc)
            if (state.isActive) {
                binding.mapView.controller.animateTo(loc.toOsm())
            }
        }

        when (state.phase) {
            NavPhase.IDLE -> {
                binding.panelActiveNav.visibility = View.GONE
                if (RouteBus.route.value != null) {
                    binding.panelIdleHint.visibility = View.GONE
                    binding.panelRoutePreview.visibility = View.VISIBLE
                } else {
                    binding.panelRoutePreview.visibility = View.GONE
                    binding.panelIdleHint.visibility = View.VISIBLE
                }
            }
            NavPhase.NAVIGATING, NavPhase.SIMULATING, NavPhase.REROUTING, NavPhase.ARRIVED -> {
                binding.panelIdleHint.visibility = View.GONE
                binding.panelRoutePreview.visibility = View.GONE
                binding.panelActiveNav.visibility = View.VISIBLE

                binding.ivActiveManeuver.setImageResource(ManeuverIconMapper.drawableRes(state.maneuver))
                binding.tvActiveDistance.text = TimeDistanceFormatter.formatDistance(state.distanceToManeuverMeters)
                binding.tvActiveInstruction.text = state.instructionText.ifBlank { state.primaryTitle }

                val remDist = TimeDistanceFormatter.formatDistance(state.remainingDistanceMeters)
                val eta = TimeDistanceFormatter.formatEtaClock(state.remainingDurationSeconds)
                val modeTag = if (state.phase == NavPhase.SIMULATING) "SIMULASI | " else ""
                binding.tvActiveMeta.text = if (state.phase == NavPhase.ARRIVED) {
                    getString(R.string.status_arrived)
                } else {
                    "${modeTag}Sisa $remDist | ETA $eta | ${state.speedKmh.toInt()} km/j"
                }
            }
        }
    }

    private fun drawRoute(route: NavRoute) {
        routePolyline?.let { binding.mapView.overlays.remove(it) }
        val points = route.geometry.map { it.toOsm() }
        val poly = Polyline().apply {
            setPoints(points)
            outlinePaint.color = ContextCompat.getColor(this@MainActivity, R.color.accent_red)
            outlinePaint.strokeWidth = 12f
        }
        routePolyline = poly
        binding.mapView.overlays.add(poly)

        if (points.size >= 2) {
            val box = runCatching { BoundingBox.fromGeoPoints(points) }.getOrNull()
            if (box != null && (box.latNorth != box.latSouth || box.lonEast != box.lonWest)) {
                binding.mapView.post {
                    binding.mapView.zoomToBoundingBox(box, true, 120)
                }
            }
        }
        binding.mapView.invalidate()
    }

    private fun updateUserMarker(pos: GeoPointData) {
        val marker = userMarker ?: Marker(binding.mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_pin_user)
            title = getString(R.string.label_my_position)
            binding.mapView.overlays.add(this)
        }.also { userMarker = it }
        marker.position = pos.toOsm()
        binding.mapView.invalidate()
    }

    private fun updateDestMarker(pos: GeoPointData, label: String) {
        val marker = destMarker ?: Marker(binding.mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_pin_dest)
            binding.mapView.overlays.add(this)
        }.also { destMarker = it }
        marker.position = pos.toOsm()
        marker.title = label
        binding.mapView.invalidate()
    }

    private fun showStepsDialog() {
        val route = RouteBus.route.value ?: return
        val dBinding = DialogStepsBinding.inflate(layoutInflater)
        dBinding.rvSteps.layoutManager = LinearLayoutManager(this)
        dBinding.rvSteps.adapter = StepAdapter(route.steps, RouteBus.state.value.currentStepIndex)
        dBinding.tvStepsTitle.text = route.destinationLabel

        val dialog = AlertDialog.Builder(this)
            .setView(dBinding.root)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dBinding.btnCloseSteps.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun centerOnLastLocation(requestIfMissing: Boolean = true) {
        if (!hasLocationPermission()) {
            if (requestIfMissing) {
                locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
            return
        }
        val loc = getBestKnownLocation() ?: return
        selectedOrigin = loc
        prefs.lastLat = loc.lat
        prefs.lastLon = loc.lon
        updateUserMarker(loc)
        binding.mapView.controller.animateTo(loc.toOsm())
        binding.mapView.controller.setZoom(15.5)
    }

    @SuppressLint("MissingPermission")
    private fun getBestKnownLocation(): GeoPointData? {
        if (!hasLocationPermission()) return null
        val lm = getSystemService(LocationManager::class.java) ?: return null
        var best: Location? = null
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return best?.let { GeoPointData(it.latitude, it.longitude) }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java) ?: return
        imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
    }
}
