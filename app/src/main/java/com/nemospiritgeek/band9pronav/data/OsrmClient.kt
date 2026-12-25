package com.nemospiritgeek.band9pronav.data

import com.nemospiritgeek.band9pronav.model.GeoPointData
import com.nemospiritgeek.band9pronav.model.NavRoute
import com.nemospiritgeek.band9pronav.model.NavStep
import com.nemospiritgeek.band9pronav.util.ManeuverFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

class OsrmClient(private val userAgent: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchRoute(
        origin: GeoPointData,
        destination: GeoPointData,
        destinationLabel: String,
        profile: String
    ): NavRoute = withContext(Dispatchers.IO) {
        val osrmProfile = when (profile) {
            NavPrefs.PROFILE_CYCLING -> "cycling"
            NavPrefs.PROFILE_WALKING -> "foot"
            else -> "driving"
        }

        val coords = String.format(
            Locale.US,
            "%.6f,%.6f;%.6f,%.6f",
            origin.lon, origin.lat,
            destination.lon, destination.lat
        )
        val url = "https://router.project-osrm.org/route/v1/$osrmProfile/$coords" +
            "?overview=full&geometries=geojson&steps=true"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Routing OSRM gagal (HTTP ${response.code})")
            }
            val body = response.body?.string().orEmpty()
            val root = JSONObject(body)
            if (root.optString("code") != "Ok") {
                throw IOException(root.optString("message").ifBlank { "Rute tidak ditemukan" })
            }

            val routes = root.getJSONArray("routes")
            if (routes.length() == 0) {
                throw IOException("Rute kosong dari OSRM")
            }

            val routeObj = routes.getJSONObject(0)
            val totalDist = routeObj.optDouble("distance", 0.0)
            val totalDur = routeObj.optDouble("duration", 0.0)

            val coordsArr = routeObj.getJSONObject("geometry").getJSONArray("coordinates")
            val geometry = ArrayList<GeoPointData>(coordsArr.length())
            for (i in 0 until coordsArr.length()) {
                val pair = coordsArr.getJSONArray(i)
                // GeoJSON stores coordinates in [lon, lat] order.
                geometry.add(GeoPointData(pair.getDouble(1), pair.getDouble(0)))
            }

            val legs = routeObj.getJSONArray("legs")
            val steps = ArrayList<NavStep>()
            var globalIdx = 0
            for (l in 0 until legs.length()) {
                val stepsArr = legs.getJSONObject(l).getJSONArray("steps")
                for (s in 0 until stepsArr.length()) {
                    val stepObj = stepsArr.getJSONObject(s)
                    val maneuverObj = stepObj.getJSONObject("maneuver")
                    val mTypeRaw = maneuverObj.optString("type", "continue")
                    val mModRaw = maneuverObj.optString("modifier", "").takeIf { it.isNotBlank() }
                    val exit = if (maneuverObj.has("exit")) maneuverObj.optInt("exit") else null
                    val locArr = maneuverObj.getJSONArray("location")
                    val point = GeoPointData(locArr.getDouble(1), locArr.getDouble(0))

                    val maneuver = ManeuverFormatter.resolveType(mTypeRaw, mModRaw)
                    val name = stepObj.optString("name").ifBlank { stepObj.optString("ref") }
                    val shortTitle = ManeuverFormatter.shortTitle(maneuver, exit)
                    val instruction = ManeuverFormatter.fullInstruction(maneuver, name, exit)

                    steps.add(
                        NavStep(
                            index = globalIdx++,
                            instruction = instruction,
                            shortTitle = shortTitle,
                            streetName = name,
                            distanceMeters = stepObj.optDouble("distance", 0.0),
                            durationSeconds = stepObj.optDouble("duration", 0.0),
                            maneuver = maneuver,
                            location = point,
                            exitNumber = exit
                        )
                    )
                }
            }

            NavRoute(
                origin = origin,
                destination = destination,
                destinationLabel = destinationLabel,
                profile = profile,
                totalDistanceMeters = totalDist,
                totalDurationSeconds = totalDur,
                geometry = geometry,
                steps = steps
            )
        }
    }
}
