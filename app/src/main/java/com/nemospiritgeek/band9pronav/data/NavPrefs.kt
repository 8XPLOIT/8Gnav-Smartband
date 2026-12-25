package com.nemospiritgeek.band9pronav.data

import android.content.Context

class NavPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var darkMapTiles: Boolean
        get() = prefs.getBoolean(KEY_DARK_MAP, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MAP, value).apply()

    var profile: String
        get() = prefs.getString(KEY_PROFILE, PROFILE_DRIVING) ?: PROFILE_DRIVING
        set(value) = prefs.edit().putString(KEY_PROFILE, value).apply()

    var alertPulseEnabled: Boolean
        get() = prefs.getBoolean(KEY_ALERT_PULSE, true)
        set(value) = prefs.edit().putBoolean(KEY_ALERT_PULSE, value).apply()

    var bandCompactMode: Boolean
        get() = prefs.getBoolean(KEY_COMPACT_BAND, true)
        set(value) = prefs.edit().putBoolean(KEY_COMPACT_BAND, value).apply()

    var mapsBridgeEnabled: Boolean
        get() = prefs.getBoolean(KEY_MAPS_BRIDGE, false)
        set(value) = prefs.edit().putBoolean(KEY_MAPS_BRIDGE, value).apply()

    var lastLat: Double
        get() = Double.fromBits(prefs.getLong(KEY_LAST_LAT, (-8.7050).toRawBits()))
        set(value) = prefs.edit().putLong(KEY_LAST_LAT, value.toRawBits()).apply()

    var lastLon: Double
        get() = Double.fromBits(prefs.getLong(KEY_LAST_LON, (116.2704).toRawBits()))
        set(value) = prefs.edit().putLong(KEY_LAST_LON, value.toRawBits()).apply()

    companion object {
        private const val PREF_NAME = "band9pro_nav_prefs"
        private const val KEY_DARK_MAP = "dark_map_tiles"
        private const val KEY_PROFILE = "routing_profile"
        private const val KEY_ALERT_PULSE = "alert_pulse_enabled"
        private const val KEY_COMPACT_BAND = "band_compact_mode"
        private const val KEY_MAPS_BRIDGE = "maps_bridge_enabled"
        private const val KEY_LAST_LAT = "last_lat"
        private const val KEY_LAST_LON = "last_lon"

        const val PROFILE_DRIVING = "driving"
        const val PROFILE_CYCLING = "cycling"
        const val PROFILE_WALKING = "walking"
    }
}
