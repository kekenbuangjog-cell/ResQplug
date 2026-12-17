package com.example.resqplug.model.location

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure geometry helpers (no Android dependencies, so they are easy to unit test). */
object GeoMath {

    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Great-circle distance in metres (haversine). */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dLat = p2 - p1
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(p1) * cos(p2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    /** Initial compass bearing from point 1 to point 2, 0..360 (0 = north). */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun compass8(bearing: Double): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return dirs[((bearing + 22.5) / 45.0).toInt() % 8]
    }

    fun formatDistance(meters: Double): String =
        if (meters < 1000.0) "${meters.toInt()} M" else String.format(java.util.Locale.US, "%.1f KM", meters / 1000.0)

    /** "just now", "4 min ago", "2 h ago". */
    fun formatAge(ageMs: Long): String {
        val s = ageMs / 1000
        return when {
            s < 60 -> "just now"
            s < 3600 -> "${s / 60} min ago"
            else -> "${s / 3600} h ago"
        }
    }
    /** Distance with decimals when close: "3.2 m", "45 m", "1.2 km". */
    fun formatDistancePrecise(meters: Double): String = when {
        meters < 10.0 -> String.format(java.util.Locale.US, "%.1f m", meters)
        meters < 1000.0 -> "${meters.roundToInt()} m"
        else -> String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
    }

    /**
     * A deliberately rough distance for people who are not rescuers (community alerts):
     * "less than 100 m", "about 450 m", "about 1.2 km". It never reveals an exact position.
     */
    fun formatApprox(meters: Double): String = when {
        meters < 100.0 -> "less than 100 m"
        meters < 950.0 -> "about ${((meters / 50.0).roundToInt() * 50)} m"
        else -> "about " + String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
    }

    /**
     * How far off a GPS height difference can be. GPS height is much worse than GPS position:
     * typically 10-30 m, so the result is never smaller than 10 m.
     */
    fun verticalUncertainty(myVerticalAccM: Double?): Double =
        max(10.0, sqrt((myVerticalAccM ?: 10.0).pow(2) + 10.0.pow(2)))

    /**
     * [deltaM] = other person's altitude minus mine. Says "above" / "below" only when the
     * difference is larger than the uncertainty; otherwise it says it can't tell.
     */
    fun describeVertical(deltaM: Double, uncertaintyM: Double): String {
        val u = uncertaintyM.roundToInt()
        val a = abs(deltaM)
        return if (a <= uncertaintyM) {
            "Same height, as far as GPS can tell (altitude is only accurate to ±$u m)"
        } else {
            "About ${a.roundToInt()} m ${if (deltaM > 0) "above" else "below"} you (±$u m)"
        }
    }

    /** One coordinate as degrees-minutes-seconds, e.g. 10°18'56.5"N. */
    fun toDms(value: Double, positive: Char, negative: Char): String {
        val hemi = if (value >= 0) positive else negative
        // Work in whole tenths of an arc-second so rounding can never produce "59'60.0".
        val tenths = Math.round(abs(value) * 36_000.0)
        val deg = tenths / 36_000
        val rem = tenths % 36_000
        val min = rem / 600
        val sec = (rem % 600) / 10.0
        return String.format(java.util.Locale.US, "%d°%02d'%04.1f\"%c", deg, min, sec, hemi)
    }

    /** "10°18'56.5"N 123°53'07.4"E" - easy to read out over a voice radio. */
    fun formatDms(lat: Double, lon: Double): String =
        toDms(lat, 'N', 'S') + " " + toDms(lon, 'E', 'W')

    /** "10.315700, 123.885400" */
    fun formatDecimal(lat: Double, lon: Double): String =
        String.format(java.util.Locale.US, "%.6f, %.6f", lat, lon)
}
