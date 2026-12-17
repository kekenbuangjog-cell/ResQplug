package com.example.resqplug.model.transport

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Re-establishes the Bluetooth link to the paired ResQPlug dongle without any screen, so an
 * active SOS (or a rescuer's position sharing) can recover if the link drops or the process
 * was restarted. Blocking: call from a background thread.
 */
object RadioLink {

    private val lock = Any()

    // Each reconnect attempt keeps the Bluetooth radio busy for seconds, so back off when it keeps
    // failing: 10 s, 20 s, 40 s, 80 s, then every 2 minutes. Resets as soon as the link is back.
    private var failures = 0
    private var lastAttemptMs = 0L

    @SuppressLint("MissingPermission")
    fun ensureConnected(context: Context, nodeId: String): Boolean {
        if (HardwareBridge.isConnected()) {
            failures = 0
            return true
        }
        // Only the Bluetooth path can be restored automatically.
        if (HardwareBridge.activeTransport == HardwareBridge.Transport.USB_OTG) return false

        synchronized(lock) {
            if (HardwareBridge.isConnected()) return true

            val wait = minOf(120_000L, 10_000L shl minOf(failures, 4))
            val now = System.currentTimeMillis()
            if (now - lastAttemptMs < wait) return false
            lastAttemptMs = now

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) return false

            val helper = HardwareBridge.getBluetoothHelper(context)
            if (!helper.isBluetoothEnabled()) { failures++; return false }
            val device = helper.findPairedResQPlugDevice() ?: run { failures++; return false }
            if (!helper.connectToDevice(device)) { failures++; return false }
            failures = 0

            HardwareBridge.attachBluetoothSession(
                helper,
                device.name ?: "ResQPlug",
                device.address,
                device.address,
                nodeId
            )
            return true
        }
    }
}
