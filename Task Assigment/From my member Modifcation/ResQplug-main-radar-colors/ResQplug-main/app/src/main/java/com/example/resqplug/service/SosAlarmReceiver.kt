package com.example.resqplug.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.resqplug.model.engine.RescuerShare
import com.example.resqplug.model.engine.SosSession

/** Fires from [com.example.resqplug.model.engine.SosAlarm]: do one SOS re-send, then let the CPU sleep again. */
class SosAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        // Short wake lock just for this one job; it releases itself after 30 s.
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ResQPlug:SosAlarm").apply {
            setReferenceCounted(false)
            acquire(30_000L)
        }
        SosSession.init(app)
        RescuerShare.init(app)
        SosSession.resumeIfSaved() // the process may have been killed since the alarm was set
        SosSession.onAlarm()
    }
}
