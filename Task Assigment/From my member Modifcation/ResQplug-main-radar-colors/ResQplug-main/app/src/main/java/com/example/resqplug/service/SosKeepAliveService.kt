package com.example.resqplug.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.SosPhase
import com.example.resqplug.model.engine.PacketParser
import com.example.resqplug.model.engine.ParsedPacket
import com.example.resqplug.model.engine.RescuerShare
import com.example.resqplug.model.engine.SosSession
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.model.transport.HardwareBridge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the app alive while an SOS is active or while this rescuer is dispatched, so the
 * re-sending, GPS and radio link continue with the screen off or the app swiped away.
 *
 * - Foreground notification showing the live status.
 * - Partial wake lock ONLY for the first half hour of an unconfirmed SOS (then scheduled wake-ups
 *   are used), so a long emergency does not drain the battery.
 * - Listens for ACK / rescuer-location packets itself, so status keeps updating with no screen.
 * - Watches the battery and triggers a "low battery" update.
 * - Stops itself when nothing is active any more.
 */
class SosKeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private val sessionListener: () -> Unit = { refresh() }
    private val radioListener: (String) -> Unit = { raw -> onRadio(raw) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SosSession.init(this)
        RescuerShare.init(this)
        createChannel()
        SosSession.addListener(sessionListener)
        RescuerShare.addListener(sessionListener)
        HardwareBridge.addPacketListener(radioListener)
        registerBattery()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // After a process restart the in-memory state is gone: restore it from disk first (fast),
        // so the very first notification already shows the right status.
        SosSession.resumeIfSaved(startService = false)
        RescuerShare.resumeIfSaved(startService = false)

        // Must go foreground promptly after startForegroundService().
        enterForeground(buildNotification())

        if (!isNeeded()) {
            finish()
            return START_NOT_STICKY
        }
        syncWakeLock()
        refresh()
        return START_STICKY
    }

    override fun onDestroy() {
        SosSession.removeListener(sessionListener)
        RescuerShare.removeListener(sessionListener)
        HardwareBridge.removePacketListener(radioListener)
        batteryReceiver?.let { try { unregisterReceiver(it) } catch (e: Exception) { } }
        batteryReceiver = null
        releaseWakeLock()
        super.onDestroy()
    }

    // region state

    private fun isNeeded(): Boolean = SosSession.isLive() || RescuerShare.isActive()

    private fun refresh() {
        if (!isNeeded()) {
            finish()
            return
        }
        syncWakeLock()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIF_ID, buildNotification())
    }

    /** Hold the CPU awake only while the SOS is unconfirmed and young; release it otherwise. */
    private fun syncWakeLock() {
        if (SosSession.needsWakeLock()) acquireWakeLock() else releaseWakeLock()
    }

    private fun finish() {
        val ended = SosSession.active
        stopForeground(STOP_FOREGROUND_REMOVE)
        releaseWakeLock()
        // If the SOS was just closed by a rescuer, leave a normal notification saying so.
        if (ended != null && ended.phase == SosPhase.RESOLVED) {
            val n = baseBuilder()
                .setContentTitle("Your SOS was closed")
                .setContentText("A rescuer marked your emergency as resolved. Open ResQPlug if you still need help.")
                .setOngoing(false)
                .setAutoCancel(true)
                .build()
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID + 1, n)
        }
        stopSelf()
    }

    // endregion

    // region radio + battery

    /** Handles the packets that matter while no screen is open. Idempotent with the engine's handling. */
    private fun onRadio(raw: String) {
        when (val p = PacketParser.parse(raw)) {
            is ParsedPacket.Ack -> SosSession.onAck(p.incidentId, p.kind, p.responderName, p.responderId)
            is ParsedPacket.RescuerLoc -> {
                if (SosSession.active?.incidentId == p.incidentId) {
                    SosSession.onRescuerLocation(p.responderName, p.latitude, p.longitude, p.altitude, p.responderId)
                }
            }
            else -> Unit
        }
    }

    private fun registerBattery() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent != null) handleBattery(intent)
            }
        }
        batteryReceiver = receiver
        // ACTION_BATTERY_CHANGED is sticky: this also returns the current state immediately.
        val sticky = registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) handleBattery(sticky)
    }

    private fun handleBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        SosSession.onBattery(level * 100 / scale, plugged)
    }

    // endregion

    // region wake lock

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ResQPlug:SosBeacon").apply {
            setReferenceCounted(false)
            acquire(35 * 60 * 1000L) // safety cap just above the 30-minute window
        }
    }

    private fun releaseWakeLock() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (e: Exception) { }
        wakeLock = null
    }

    // endregion

    // region notification

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "SOS running", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while an SOS or a rescue is active so it keeps working in the background"
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun baseBuilder(): NotificationCompat.Builder {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        val pending = launch?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOnlyAlertOnce(true)
            .apply { if (pending != null) setContentIntent(pending) }
    }

    private fun buildNotification(): Notification {
        val sos = SosSession.active
        val sharing = RescuerShare.targetCount()
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        var title: String
        var text: String
        if (sos != null && sos.isLive) {
            val gps = if (sos.hasGps) "location shared" else "location not detected yet"
            val unit = IdFormat.withTag(sos.responderName?.takeIf { it.isNotEmpty() } ?: "A responder", sos.responderId)
            when (sos.phase) {
                SosPhase.SENDING -> {
                    title = "SOS active · sending…"
                    text = "Broadcast #${sos.attempts}, last at ${timeFmt.format(Date(sos.lastSentMs))} · $gps"
                }
                SosPhase.RECEIVED -> {
                    title = "Help has your SOS"
                    text = "$unit received it. Stay where you are · $gps"
                }
                else -> {
                    title = "Rescuer en route"
                    text = "$unit is coming. Stay where you are · $gps"
                }
            }
            if (!sos.linkUp) text += " · radio link lost, reconnecting"
        } else {
            title = "Rescue in progress"
            text = "Sharing your live location with $sharing citizen(s) you are rescuing"
        }
        if (sos != null && sos.isLive && sharing > 0) {
            text += " · also sharing your location with $sharing citizen(s)"
        }

        return baseBuilder()
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .build()
    }

    private fun foregroundType(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        var type = 0
        if (LocationTracker.hasPermission(this)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        val btOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        if (btOk) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        return type
    }

    private fun enterForeground(notification: Notification) {
        try {
            val type = foregroundType()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && type != 0) {
                startForeground(NOTIF_ID, notification, type)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            // e.g. a required permission is missing: the SOS still works while the app is open.
            Log.e(TAG, "Could not start foreground service", e)
            stopSelf()
        }
    }

    // endregion

    companion object {
        private const val TAG = "SosKeepAliveService"
        private const val CHANNEL_ID = "sos_keepalive"
        private const val NOTIF_ID = 4101

        /** Safe to call repeatedly. Never throws (background-start limits are caught). */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, SosKeepAliveService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Could not start keep-alive service: ${e.message}")
            }
        }
    }
}
