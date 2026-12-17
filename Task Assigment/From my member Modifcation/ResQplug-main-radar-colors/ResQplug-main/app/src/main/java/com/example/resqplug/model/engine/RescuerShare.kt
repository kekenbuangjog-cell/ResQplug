package com.example.resqplug.model.engine

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.model.repository.SosRepository
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.transport.RadioLink
import com.example.resqplug.service.SosKeepAliveService
import com.google.firebase.firestore.FieldValue
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Rescuer side: while this device is dispatched to one or more incidents, it shares its live
 * position with each citizen. Process-wide and screen-independent; [SosKeepAliveService]
 * keeps it running when the app is in the background.
 */
object RescuerShare {

    private const val TAG = "RescuerShare"
    private const val PREFS = "resqplug_rescuer_share"
    private const val INTERVAL_MS = 20_000L
    private const val MAX_FIX_AGE_MS = 90_000L
    /** Standing still? Then a position every minute is plenty (saves radio airtime and battery). */
    private const val STILL_RADIUS_M = 5.0
    private const val STILL_INTERVAL_MS = 60_000L

    private var appContext: Context? = null
    private val targets = ConcurrentHashMap<String, String>() // incidentId -> my display name
    @Volatile private var nodeId = ""
    @Volatile private var trackingLocation = false
    private var lastSentLat: Double? = null
    private var lastSentLon: Double? = null
    private var lastSentMs = 0L

    private val thread: HandlerThread by lazy { HandlerThread("rescuer-share").also { it.start() } }
    private val handler: Handler by lazy { Handler(thread.looper) }
    private val tick = object : Runnable {
        override fun run() {
            shareOnce()
            if (targets.isNotEmpty()) handler.postDelayed(this, INTERVAL_MS)
        }
    }
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    fun isActive(): Boolean = targets.isNotEmpty()
    fun targetCount(): Int = targets.size

    fun addListener(l: () -> Unit) { if (!listeners.contains(l)) listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun notifyChanged() {
        for (l in listeners) {
            try { l() } catch (e: Exception) { Log.e(TAG, "listener failed", e) }
        }
    }

    /** This rescuer was just dispatched to [incidentId]. */
    fun start(incidentId: String, myName: String, myNodeId: String) {
        targets[incidentId] = myName
        nodeId = myNodeId
        persist()
        startLocation()
        appContext?.let { SosKeepAliveService.start(it) }
        handler.removeCallbacks(tick)
        handler.post(tick) // first update right away, then every INTERVAL_MS
        notifyChanged()
    }

    /** The incident was resolved / re-opened / handed over. */
    fun stop(incidentId: String) {
        if (targets.remove(incidentId) == null) return
        if (targets.isEmpty()) {
            handler.removeCallbacks(tick)
            stopLocation()
        }
        persist()
        notifyChanged()
    }

    /** Restores sharing after the process was killed. */
    fun resumeIfSaved(startService: Boolean = true) {
        if (targets.isNotEmpty()) return
        val ctx = appContext ?: return
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = p.getStringSet("targets", null) ?: return
        nodeId = p.getString("nodeId", "") ?: ""
        for (entry in saved) {
            val i = entry.indexOf('=')
            if (i > 0) targets[entry.substring(0, i)] = entry.substring(i + 1)
        }
        if (targets.isEmpty()) return
        startLocation()
        if (startService) SosKeepAliveService.start(ctx)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 1_000L)
        notifyChanged()
    }

    private fun shareOnce() {
        val ctx = appContext
        if (ctx != null && !HardwareBridge.isConnected()) RadioLink.ensureConnected(ctx, nodeId)

        val fix = LocationTracker.currentFix(maxAgeMs = MAX_FIX_AGE_MS) ?: return

        // Not moving and sent recently: skip this round.
        val pLat = lastSentLat
        val pLon = lastSentLon
        val now = System.currentTimeMillis()
        if (pLat != null && pLon != null &&
            GeoMath.distanceMeters(pLat, pLon, fix.latitude, fix.longitude) < STILL_RADIUS_M &&
            now - lastSentMs < STILL_INTERVAL_MS
        ) return
        lastSentLat = fix.latitude
        lastSentLon = fix.longitude
        lastSentMs = now
        val lat = String.format(Locale.US, "%.6f", fix.latitude)
        val lon = String.format(Locale.US, "%.6f", fix.longitude)

        for ((incidentId, name) in targets) {
            val locId = "rl_${System.currentTimeMillis()}_${nodeId.takeLast(4)}"
            val safeName = name.replace("|", " ").replace("]", " ").replace("[", " ")
            val alt = fix.altitudeM?.let { "|z" + String.format(Locale.US, "%.1f", it) } ?: ""
            HardwareBridge.sendLoraPacket("[RLC:$locId|$incidentId|$safeName|$lat|$lon|1$alt|n$nodeId]")

            SosRepository.writeIncident(
                incidentId,
                mapOf(
                    "responderLat" to fix.latitude,
                    "responderLon" to fix.longitude,
                    "responderAlt" to fix.altitudeM,
                    "responderLocUpdatedAt" to FieldValue.serverTimestamp()
                ),
                "Failed to share rescuer location"
            )
        }
    }

    private fun startLocation() {
        val ctx = appContext ?: return
        if (trackingLocation || !LocationTracker.hasPermission(ctx)) return
        trackingLocation = true
        LocationTracker.start(ctx, this, LocationTracker.Rate.ACTIVE)
    }

    private fun stopLocation() {
        if (!trackingLocation) return
        trackingLocation = false
        LocationTracker.stop(this)
    }

    private fun persist() {
        val ctx = appContext ?: return
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (targets.isEmpty()) {
            e.clear()
        } else {
            e.putStringSet("targets", targets.map { "${it.key}=${it.value}" }.toSet())
            e.putString("nodeId", nodeId)
        }
        e.apply()
    }
}
