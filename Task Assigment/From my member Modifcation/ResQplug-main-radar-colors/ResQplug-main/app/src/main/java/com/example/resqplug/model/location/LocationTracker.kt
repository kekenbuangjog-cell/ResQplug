package com.example.resqplug.model.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.BatteryManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Keeps the phone's most recent GPS fix.
 *
 * Coordinates come ONLY from the phone's own GPS satellite receiver (the "gps" provider):
 * - no cell-tower / Wi-Fi ("network") location, which needs signal and can be hundreds of metres off,
 * - no "passive" positions borrowed from other apps,
 * - mock / fake locations are rejected.
 * Uses the platform [LocationManager] only (no Google Play Services), so it needs no internet.
 *
 * BATTERY: GPS is the biggest drain, so it is never run faster than needed. Every user of
 * location registers as an "owner" with the rate it needs; the tracker runs at the SLOWEST rate
 * that still satisfies all owners, switches GPS off completely when there are no owners, and
 * slows down further when the battery is low.
 */
object LocationTracker : LocationListener {

    private const val TAG = "LocationTracker"

    /** A fix older than this is not trusted for an SOS pin. */
    private const val MAX_FIX_AGE_MS = 30 * 60_000L

    data class Fix(
        val latitude: Double,
        val longitude: Double,
        val accuracyM: Float,
        val timeMs: Long,
        /** GPS height in metres (WGS84), or null if the phone did not report one. */
        val altitudeM: Double? = null,
        /** How far off the altitude may be, if the phone reports it (Android 8+). */
        val verticalAccM: Float? = null
    )

    @Volatile
    private var lastFix: Fix? = null

    /** How often an owner needs a new fix. Slower = less battery. */
    enum class Rate(val intervalMs: Long) {
        /** Someone is actively looking at live distance / direction. */
        LIVE(5_000L),
        /** An SOS is being sent, or a rescuer is walking to a victim. */
        ACTIVE(10_000L),
        /** A screen is open but nothing urgent: just keep a recent fix ready for an SOS. */
        IDLE(20_000L),
        /** Help already knows where you are: only a slow refresh. */
        SLOW(60_000L)
    }

    private const val LOW_BATTERY_PCT = 15
    private const val LOW_BATTERY_MIN_INTERVAL_MS = 30_000L

    private var manager: LocationManager? = null
    private var appContext: Context? = null
    private val owners = HashMap<Any, Rate>()
    private var requestedIntervalMs = 0L
    private val listeners = CopyOnWriteArrayList<(Fix) -> Unit>()

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    /** True if the phone's Location (GPS) switch is on. Without it no coordinates are possible. */
    fun isGpsEnabled(context: Context): Boolean {
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return try { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) } catch (e: Exception) { false }
    }

    /** Latest usable fix, or null if there is none / it is too old. */
    fun currentFix(maxAgeMs: Long = MAX_FIX_AGE_MS): Fix? {
        val fix = lastFix ?: return null
        return if (System.currentTimeMillis() - fix.timeMs <= maxAgeMs) fix else null
    }

    fun addListener(listener: (Fix) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: (Fix) -> Unit) {
        listeners.remove(listener)
    }

    /**
     * Registers [owner] (an activity, SosSession, RescuerShare...) as needing location at [rate].
     * Calling again with the same owner just changes its rate.
     */
    @Synchronized
    fun start(context: Context, owner: Any, rate: Rate = Rate.IDLE) {
        if (!hasPermission(context)) return
        appContext = context.applicationContext
        owners[owner] = rate
        applyRequest()
    }

    /** Changes how often [owner] needs a fix (e.g. SOS got confirmed, so it can slow down). */
    @Synchronized
    fun setRate(owner: Any, rate: Rate) {
        if (owners.containsKey(owner)) {
            owners[owner] = rate
            applyRequest()
        }
    }

    /** [owner] no longer needs location. GPS is switched off when the last owner leaves. */
    @Synchronized
    fun stop(owner: Any) {
        if (owners.remove(owner) != null) applyRequest()
    }

    private fun batteryIsLow(ctx: Context): Boolean {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return false
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return !plugged && level * 100 / scale <= LOW_BATTERY_PCT
    }

    /** (Re)issues the GPS request with the slowest interval that still satisfies every owner. */
    @SuppressLint("MissingPermission")
    private fun applyRequest() {
        val ctx = appContext
        if (owners.isEmpty() || ctx == null) {
            try { manager?.removeUpdates(this) } catch (e: Exception) { Log.w(TAG, "removeUpdates failed: ${e.message}") }
            manager = null
            requestedIntervalMs = 0L
            return
        }

        var interval = owners.values.minOf { it.intervalMs }
        if (batteryIsLow(ctx)) interval = maxOf(interval, LOW_BATTERY_MIN_INTERVAL_MS) // battery saver
        if (manager != null && interval == requestedIntervalMs) return                  // nothing to change

        val lm = manager ?: (ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager) ?: return
        manager = lm
        try {
            lm.removeUpdates(this)
            // Seed with the last GPS fix so the first SOS has a pin immediately (GPS only).
            runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()?.let { accept(it) }

            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, interval, 0f, this, Looper.getMainLooper())
                requestedIntervalMs = interval
            } else {
                requestedIntervalMs = 0L
                Log.w(TAG, "GPS is switched off: no coordinates until the user turns Location on")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not start location updates: ${e.message}")
        }
    }

    private fun isTrustworthy(loc: Location): Boolean {
        // Only the phone's real GPS receiver.
        if (loc.provider != LocationManager.GPS_PROVIDER) return false
        // Reject fake positions from "mock location" apps.
        val mock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) loc.isMock
        else @Suppress("DEPRECATION") loc.isFromMockProvider
        if (mock) return false
        // Reject garbage: out of range, not a number, or the (0, 0) "no fix" placeholder.
        if (loc.latitude.isNaN() || loc.longitude.isNaN()) return false
        if (loc.latitude !in -90.0..90.0 || loc.longitude !in -180.0..180.0) return false
        if (loc.latitude == 0.0 && loc.longitude == 0.0) return false
        return true
    }

    private fun accept(loc: Location) {
        if (!isTrustworthy(loc)) return
        val old = lastFix
        val alt = if (loc.hasAltitude()) loc.altitude else null
        val vAcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && loc.hasVerticalAccuracy()) loc.verticalAccuracyMeters else null
        val now = Fix(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 9999f, loc.time, alt, vAcc)
        // Keep the better fix unless the old one has gone stale (20 s).
        if (old != null && now.accuracyM > old.accuracyM && now.timeMs - old.timeMs < 20_000L) return
        lastFix = now
        for (l in listeners) {
            try { l(now) } catch (e: Exception) { Log.e(TAG, "listener failed", e) }
        }
    }

    override fun onLocationChanged(location: Location) = accept(location)

    // Required explicitly: these have no default implementation below API 30 (minSdk is 24).
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
}
