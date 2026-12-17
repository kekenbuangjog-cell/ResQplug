package com.example.resqplug.view.helpers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.SosIncident

/**
 * Tells people a new SOS has been sent: a heads-up (pop-up) notification, vibration and, for
 * rescuers, an alarm tone.
 *
 * Two audiences, on two separate notification channels so each can be muted on its own in
 * Android's notification settings:
 *  - Rescuers (responders / commanders): full alarm, exact distance, "view coordinates".
 *  - The community (everyone else on the mesh): a shorter alert with only an approximate
 *    distance and no exact position, asking them to help only if it is safe.
 */
object SosAlerter {

    private const val CHANNEL_RESCUER = "sos_alerts"
    private const val CHANNEL_COMMUNITY = "sos_community"

    /** [distanceText] is exact for rescuers and rounded ("about 450 m") for the community. */
    fun alert(context: Context, incident: SosIncident, distanceText: String?, asRescuer: Boolean) {
        val app = context.applicationContext
        vibrate(app, asRescuer)
        if (asRescuer) beep()
        notify(app, incident, distanceText, asRescuer)
    }

    private fun vibrate(context: Context, strong: Boolean) {
        try {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            val pattern = if (strong) longArrayOf(0, 500, 200, 500, 200, 900) else longArrayOf(0, 300, 150, 300)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            // Vibration is best-effort.
        }
    }

    private fun beep() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tone.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1500)
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 2000)
        } catch (e: Exception) {
            // Sound is best-effort.
        }
    }

    private fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RESCUER, "SOS alerts (rescuers)", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "New SOS distress calls, with exact distance, for responders and commanders"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_COMMUNITY, "SOS nearby (community)", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tells you when someone in the community sends an SOS, so you can help if it is safe"
                enableVibration(true)
            }
        )
    }

    private fun notify(context: Context, incident: SosIncident, distanceText: String?, asRescuer: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        createChannels(context)

        // Bring the existing app task back to the front when tapped.
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        val pending = launch?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        val who = IdFormat.withTag(incident.citizenName, incident.id)
        val title: String
        val body: String
        if (asRescuer) {
            title = "New SOS: $who"
            body = buildString {
                append(incident.distressMessage)
                if (distanceText != null) append("\n$distanceText away")
                else if (!incident.hasLocation) append("\nNo location in this SOS")
            }
        } else {
            title = "SOS nearby: $who needs help"
            body = buildString {
                append(incident.distressMessage)
                append("\n")
                if (distanceText != null) append("${distanceText.replaceFirstChar { it.uppercase() }} from you. ")
                append("If it is safe, go to them or alert a responder.")
            }
        }

        val notification = NotificationCompat.Builder(context, if (asRescuer) CHANNEL_RESCUER else CHANNEL_COMMUNITY)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(incident.distressMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .apply { if (pending != null) setContentIntent(pending) }
            .build()

        try {
            NotificationManagerCompat.from(context).notify(incident.id.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }
}
