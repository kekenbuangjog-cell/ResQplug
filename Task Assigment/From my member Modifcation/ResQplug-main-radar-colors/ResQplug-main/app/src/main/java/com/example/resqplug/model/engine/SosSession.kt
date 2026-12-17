package com.example.resqplug.model.engine

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.example.resqplug.model.data.ActiveSos
import com.example.resqplug.model.data.AckKind
import com.example.resqplug.model.data.SosPhase
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.model.proximity.PhoneBeacon
import com.example.resqplug.model.repository.SosRepository
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.transport.RadioLink
import com.example.resqplug.service.SosKeepAliveService
import com.google.firebase.firestore.FieldValue
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The citizen's own live SOS. It is process-wide and independent of any screen, so it keeps
 * re-sending when the Dashboard is closed. [SosKeepAliveService] keeps the process alive.
 *
 * - Re-sends until a responder confirms, then refreshes the GPS pin slowly.
 * - Reconnects to the radio if the link drops.
 * - Sends an extra update (flagged with the battery %) when the phone gets low on battery.
 * - Survives the process being killed: the session is saved and resumed by the service.
 */
object SosSession {

    const val SELF_SAFE_NAME = "CITIZEN"
    const val SELF_SAFE_LABEL = "Citizen (reported safe)"

    private const val TAG = "SosSession"
    private const val PREFS = "resqplug_sos_session"
    private const val LOW_PCT = 15
    private const val CRITICAL_PCT = 5
    private const val MAX_SESSION_AGE_MS = 24 * 60 * 60 * 1000L

    /**
     * For the first half hour of an unconfirmed SOS the CPU is kept awake so re-sends are on time.
     * After that, or once help has it, scheduled wake-ups are used instead (much less battery).
     */
    private const val WAKE_LOCK_WINDOW_MS = 30 * 60 * 1000L
    /** Only write to the internet when the position really changed, or now and then. */
    private const val CLOUD_WRITE_MIN_MOVE_M = 15.0
    private const val CLOUD_WRITE_MAX_AGE_MS = 2 * 60 * 1000L

    private val lock = Any()
    private var appContext: Context? = null

    private val thread: HandlerThread by lazy { HandlerThread("sos-beacon").also { it.start() } }
    private val handler: Handler by lazy { Handler(thread.looper) }
    private val resendRunnable = Runnable { resendNow() }
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    @Volatile
    var active: ActiveSos? = null
        private set

    private var senderId = ""
    private var senderName = ""
    private var batteryPct: Int? = null
    private var batteryStage = 0
    private var trackingLocation = false
    private var lastCloudLat: Double? = null
    private var lastCloudLon: Double? = null
    private var lastCloudMs = 0L

    private class Snap(val s: ActiveSos, val id: String, val name: String, val batt: Int?)

    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    fun isLive(): Boolean = active?.isLive == true

    /** True while the CPU should be kept awake for timely re-sends (see [WAKE_LOCK_WINDOW_MS]). */
    fun needsWakeLock(): Boolean {
        val s = active ?: return false
        return s.isLive && s.phase == SosPhase.SENDING &&
            System.currentTimeMillis() - s.startedMs < WAKE_LOCK_WINDOW_MS
    }

    /** GPS only needs to be fast while the SOS is still unconfirmed. */
    private fun rateFor(phase: SosPhase?): LocationTracker.Rate =
        if (phase == null || phase == SosPhase.SENDING) LocationTracker.Rate.ACTIVE else LocationTracker.Rate.SLOW

    /** Called by [com.example.resqplug.service.SosAlarmReceiver]. */
    fun onAlarm() {
        handler.post { resendNow() }
    }

    fun addListener(l: () -> Unit) { if (!listeners.contains(l)) listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun notifyChanged() {
        for (l in listeners) {
            try { l() } catch (e: Exception) { Log.e(TAG, "listener failed", e) }
        }
    }

    // region packets

    fun buildSosPacket(
        msgId: String,
        senderId: String,
        senderName: String,
        text: String,
        fix: LocationTracker.Fix?
    ): String {
        return if (fix != null) {
            val lat = String.format(Locale.US, "%.6f", fix.latitude)
            val lon = String.format(Locale.US, "%.6f", fix.longitude)
            // Optional altitude field ("z12.5") so rescuers can tell if they are above or below you.
            val alt = fix.altitudeM?.let { "|z" + String.format(Locale.US, "%.1f", it) } ?: ""
            "[SOS:$msgId|$senderId|$senderName|1|$lat|$lon$alt|$text]"
        } else {
            "[SOS:$msgId|$senderId|$senderName|1|$text]"
        }
    }

    private fun sendAck(incidentId: String, kind: AckKind, who: String, nodeId: String) {
        val ackId = "ack_${System.currentTimeMillis()}_${nodeId.takeLast(4)}"
        HardwareBridge.sendLoraPacket("[ACK:$ackId|$incidentId|${kind.name}|$who|1|n$nodeId]")
    }

    // endregion

    // region lifecycle

    /** A new SOS was just sent. */
    fun begin(msgId: String, senderId: String, senderName: String, text: String, hasGps: Boolean) {
        synchronized(lock) {
            this.senderId = senderId
            this.senderName = senderName
            batteryPct = null
            batteryStage = 0
            lastCloudLat = null
            lastCloudLon = null
            lastCloudMs = 0L
            active = ActiveSos(
                msgId = msgId,
                incidentId = "sos_$senderId",
                text = text,
                startedMs = System.currentTimeMillis(),
                hasGps = hasGps
            )
            persist()
        }
        startLocation()
        appContext?.let {
            SosKeepAliveService.start(it)
            PhoneBeacon.start(it, senderId) // lets a rescuer find this phone up close
        }
        scheduleNextResend()
        notifyChanged()
    }

    /** Restores a session saved before the process died. Returns true if a live SOS is running. */
    fun resumeIfSaved(startService: Boolean = true): Boolean {
        if (active != null) return isLive()
        val ctx = appContext ?: return false
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val msgId = p.getString("msgId", null) ?: return false

        val started = p.getLong("startedMs", 0L)
        if (System.currentTimeMillis() - started > MAX_SESSION_AGE_MS) {
            clearPersisted()
            return false
        }
        val phase = try { SosPhase.valueOf(p.getString("phase", "SENDING") ?: "SENDING") }
        catch (e: Exception) { SosPhase.SENDING }

        val restored = ActiveSos(
            msgId = msgId,
            incidentId = p.getString("incidentId", "") ?: "",
            text = p.getString("text", "") ?: "",
            startedMs = started,
            phase = phase,
            attempts = p.getInt("attempts", 1),
            lastSentMs = p.getLong("lastSentMs", started),
            responderName = p.getString("responderName", null),
            responderId = p.getString("responderId", null),
            hasGps = p.getBoolean("hasGps", false)
        )
        synchronized(lock) {
            senderId = p.getString("senderId", "") ?: ""
            senderName = p.getString("senderName", "") ?: ""
            active = restored
        }
        if (restored.isLive) {
            startLocation()
            PhoneBeacon.start(ctx, senderId)
            if (startService) SosKeepAliveService.start(ctx)
            scheduleNextResend(immediate = true)
        }
        notifyChanged()
        return restored.isLive
    }

    /** "I'm safe": stops the session and tells every responder to stand down. */
    fun cancel() {
        val (s, id) = synchronized(lock) {
            val cur = active ?: return
            val sid = senderId
            active = null
            clearPersisted()
            cur to sid
        }
        handler.removeCallbacks(resendRunnable)
        appContext?.let { SosAlarm.cancel(it) }
        RescuerTrack.clear()
        stopLocation()
        PhoneBeacon.stop()

        // LoRa is lossy: tell responders three times.
        for (delayMs in longArrayOf(0L, 3_000L, 9_000L)) {
            handler.postDelayed({ sendAck(s.incidentId, AckKind.RESOLVED, SELF_SAFE_NAME, id) }, delayMs)
        }
        SosRepository.writeIncident(
            s.incidentId,
            mapOf(
                "triageStatus" to TriageStatus.RESOLVED.name,
                "dispatchedResponder" to SELF_SAFE_LABEL,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "Failed to publish SOS cancellation"
        )
        notifyChanged()
    }

    /** Clears the finished-rescue banner. */
    fun dismiss() {
        val dismissed = synchronized(lock) {
            if (active?.isLive == false) {
                active = null
                clearPersisted()
                true
            } else false
        }
        if (dismissed) {
            RescuerTrack.clear()
            notifyChanged()
        }
    }

    // endregion

    // region status updates from the network

    private fun mutate(transform: (ActiveSos) -> ActiveSos?): Boolean {
        return synchronized(lock) {
            val cur = active
            val next = if (cur == null) null else transform(cur)
            if (cur == null || next == null || next == cur) {
                false
            } else {
                active = next
                persist()
                true
            }
        }
    }

    private fun setPhase(phase: SosPhase, responder: String? = null, responderId: String? = null) {
        val changed = mutate { s ->
            if (!s.isLive) null
            else if (s.phase == phase &&
                (responder == null || responder == s.responderName) &&
                (responderId == null || responderId == s.responderId)
            ) null
            else s.copy(
                phase = phase,
                responderName = responder ?: s.responderName,
                responderId = responderId ?: s.responderId
            )
        }
        if (!changed) return
        if (phase == SosPhase.RESOLVED || phase == SosPhase.RECEIVED) RescuerTrack.clear()
        if (phase == SosPhase.RESOLVED) {
            stopLocation()
            PhoneBeacon.stop()
        } else {
            LocationTracker.setRate(this, rateFor(phase))
        }
        scheduleNextResend()
        notifyChanged()
    }

    /** An ACK arrived over LoRa. Safe to call more than once for the same ACK. */
    fun onAck(incidentId: String, kind: AckKind, responder: String, responderId: String? = null) {
        val s = active ?: return
        if (!s.isLive || s.incidentId != incidentId || responder == SELF_SAFE_NAME) return
        when (kind) {
            AckKind.RECEIVED -> if (s.phase == SosPhase.SENDING) setPhase(SosPhase.RECEIVED, responder, responderId)
            AckKind.DISPATCHED -> setPhase(SosPhase.EN_ROUTE, responder, responderId)
            AckKind.RESOLVED -> setPhase(SosPhase.RESOLVED, responder, responderId)
            AckKind.OPEN -> setPhase(SosPhase.RECEIVED)
        }
    }

    /** Internet path: the Firestore incident document changed. */
    fun onIncidentStatus(status: TriageStatus, responder: String?, responderId: String? = null) {
        if (!isLive()) return
        when (status) {
            TriageStatus.DISPATCHED -> setPhase(SosPhase.EN_ROUTE, responder, responderId)
            TriageStatus.RESOLVED -> setPhase(SosPhase.RESOLVED, responder, responderId)
            TriageStatus.OPEN -> Unit
        }
    }

    /** A rescuer's position arrived over LoRa. */
    fun onRescuerLocation(name: String, lat: Double, lon: Double, altitudeM: Double? = null, responderId: String? = null) {
        val s = active ?: return
        if (!s.isLive) return
        RescuerTrack.update(RescuerLocation(s.incidentId, name, lat, lon, System.currentTimeMillis(), altitudeM, responderId))
        // A rescuer heading to me means I was dispatched, even if the ACK was lost.
        if (s.phase != SosPhase.EN_ROUTE) setPhase(SosPhase.EN_ROUTE, name, responderId) else notifyChanged()
    }

    // endregion

    // region battery last-gasp

    /** Called by the service. Sends an extra update when the battery gets low (15%, then 5%). */
    fun onBattery(pct: Int, plugged: Boolean) {
        var fireNow = false
        synchronized(lock) {
            if (active?.isLive != true) return
            if (plugged || pct > LOW_PCT) {
                batteryPct = null
                batteryStage = 0
                return
            }
            val stage = if (pct <= CRITICAL_PCT) 2 else 1
            batteryPct = pct
            if (stage > batteryStage) {
                batteryStage = stage
                fireNow = true
            }
        }
        if (fireNow) {
            handler.removeCallbacks(resendRunnable)
            handler.post { resendNow() }
        }
    }

    // endregion

    // region resend loop (runs on its own thread)

    /**
     * While the CPU is kept awake (first half hour of an unconfirmed SOS): a handler timer, every
     * 30 s (60 s after 5 tries). Otherwise a scheduled wake-up: every 2 min while still unconfirmed,
     * every 3 min once help has it. A lost radio link is retried at the same pace (with back-off).
     */
    private fun scheduleNextResend(immediate: Boolean = false) {
        handler.removeCallbacks(resendRunnable)
        val s = active ?: return
        if (!s.isLive) {
            appContext?.let { SosAlarm.cancel(it) }
            return
        }
        val awake = needsWakeLock() || immediate
        val delayMs = when {
            immediate -> 1_000L
            awake && !s.linkUp -> 15_000L
            awake -> if (s.attempts < 5) 30_000L else 60_000L
            !s.linkUp -> 60_000L
            s.phase == SosPhase.SENDING -> 120_000L
            else -> 180_000L
        }
        val ctx = appContext
        if (awake || ctx == null) {
            ctx?.let { SosAlarm.cancel(it) }
            handler.postDelayed(resendRunnable, delayMs)
        } else {
            SosAlarm.schedule(ctx, delayMs)
        }
    }

    private fun resendNow() {
        val snap = synchronized(lock) {
            val s = active
            if (s == null || !s.isLive) null else Snap(s, senderId, senderName, batteryPct)
        } ?: return

        val ctx = appContext
        val linkUp = HardwareBridge.isConnected() || (ctx != null && RadioLink.ensureConnected(ctx, snap.id))
        val fix = LocationTracker.currentFix()

        var sent = false
        if (linkUp) {
            val text = if (snap.batt != null) "${snap.s.text} [BATT ${snap.batt}%]" else snap.s.text
            // Same message id on purpose: receivers de-duplicate it (no chat spam) but refresh the pin.
            sent = HardwareBridge.sendLoraPacket(buildSosPacket(snap.s.msgId, snap.id, snap.name, text, fix))
        }

        if (fix != null && shouldWriteToCloud(fix)) {
            SosRepository.writeIncident(
                snap.s.incidentId,
                mapOf(
                    "latitude" to fix.latitude,
                    "longitude" to fix.longitude,
                    "locationAccuracyM" to fix.accuracyM.toDouble(),
                    "altitudeM" to fix.altitudeM,
                    "locationUpdatedAt" to FieldValue.serverTimestamp()
                ),
                "Failed to refresh SOS location"
            )
        }

        mutate { cur ->
            if (cur.msgId != snap.s.msgId || !cur.isLive) null
            else cur.copy(
                attempts = if (sent) cur.attempts + 1 else cur.attempts,
                lastSentMs = if (sent) System.currentTimeMillis() else cur.lastSentMs,
                hasGps = fix != null,
                linkUp = sent
            )
        }
        scheduleNextResend()
        notifyChanged()
    }

    // endregion

    /** Skips internet writes when the phone has not moved: each one wakes the mobile radio. */
    private fun shouldWriteToCloud(fix: LocationTracker.Fix): Boolean {
        val now = System.currentTimeMillis()
        val lat = lastCloudLat
        val lon = lastCloudLon
        val moved = lat == null || lon == null ||
            GeoMath.distanceMeters(lat, lon, fix.latitude, fix.longitude) >= CLOUD_WRITE_MIN_MOVE_M
        if (!moved && now - lastCloudMs < CLOUD_WRITE_MAX_AGE_MS) return false
        lastCloudLat = fix.latitude
        lastCloudLon = fix.longitude
        lastCloudMs = now
        return true
    }

    // region location + persistence

    private fun startLocation() {
        val ctx = appContext ?: return
        synchronized(lock) {
            if (trackingLocation || !LocationTracker.hasPermission(ctx)) return
            trackingLocation = true
        }
        LocationTracker.start(ctx, this, rateFor(active?.phase))
    }

    private fun stopLocation() {
        val was = synchronized(lock) { val t = trackingLocation; trackingLocation = false; t }
        if (was) LocationTracker.stop(this)
    }

    private fun persist() {
        val ctx = appContext ?: return
        val s = active ?: return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("msgId", s.msgId)
            .putString("incidentId", s.incidentId)
            .putString("text", s.text)
            .putLong("startedMs", s.startedMs)
            .putString("phase", s.phase.name)
            .putInt("attempts", s.attempts)
            .putLong("lastSentMs", s.lastSentMs)
            .putString("responderName", s.responderName)
            .putString("responderId", s.responderId)
            .putBoolean("hasGps", s.hasGps)
            .putString("senderId", senderId)
            .putString("senderName", senderName)
            .apply()
    }

    private fun clearPersisted() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.clear()?.apply()
    }

    // endregion
}
