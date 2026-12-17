package com.example.resqplug.model.engine

import android.os.Handler
import android.os.HandlerThread
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.model.transport.HardwareBridge
import java.util.Locale

/**
 * Lets a responder's / commander's phone appear as an ORANGE dot on other rescuers' radars.
 *
 * It sends one tiny position message (TEAM packet) about once a minute while the app is open, and
 * only every 3 minutes if the rescuer is standing still. That keeps radio traffic and battery
 * use very low. Citizens never run this.
 */
object TeamBeacon {

    private const val INTERVAL_MS = 60_000L
    private const val STILL_INTERVAL_MS = 180_000L
    private const val STILL_RADIUS_M = 10.0
    private const val MAX_FIX_AGE_MS = 90_000L

    private val thread: HandlerThread by lazy { HandlerThread("team-beacon").also { it.start() } }
    private val handler: Handler by lazy { Handler(thread.looper) }

    @Volatile private var running = false
    private var nodeId = ""
    private var name = ""
    private var lastLat: Double? = null
    private var lastLon: Double? = null
    private var lastSentMs = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            sendOnce()
            handler.postDelayed(this, INTERVAL_MS)
        }
    }

    @Synchronized
    fun start(nodeId: String, name: String) {
        this.nodeId = nodeId
        this.name = name
        if (running) return
        running = true
        handler.postDelayed(tick, 5_000L) // first one shortly after the app opens
    }

    @Synchronized
    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    private fun sendOnce() {
        val fix = LocationTracker.currentFix(maxAgeMs = MAX_FIX_AGE_MS) ?: return
        val now = System.currentTimeMillis()
        val pLat = lastLat
        val pLon = lastLon
        if (pLat != null && pLon != null &&
            GeoMath.distanceMeters(pLat, pLon, fix.latitude, fix.longitude) < STILL_RADIUS_M &&
            now - lastSentMs < STILL_INTERVAL_MS
        ) return

        val lat = String.format(Locale.US, "%.6f", fix.latitude)
        val lon = String.format(Locale.US, "%.6f", fix.longitude)
        val safeName = name.replace("|", " ").replace("]", " ").replace("[", " ")
        val id = "tm_${now}_${nodeId.takeLast(4)}"
        if (HardwareBridge.sendLoraPacket("[TEAM:$id|$nodeId|$safeName|$lat|$lon|1]")) {
            lastLat = fix.latitude
            lastLon = fix.longitude
            lastSentMs = now
        }
    }
}
