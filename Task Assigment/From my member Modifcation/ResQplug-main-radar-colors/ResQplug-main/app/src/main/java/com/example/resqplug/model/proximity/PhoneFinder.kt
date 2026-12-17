package com.example.resqplug.model.proximity

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * The rescuer's side of the "phone finder": listens for the beacon of ONE person's phone and
 * reports how strong it is, as a smoothed level, a "how close" band and a warmer / colder trend.
 *
 * Scanning is fast (and uses more battery), so it only runs while the Finder screen is open.
 */
class PhoneFinder(
    context: Context,
    targetId: String,
    private val onReading: (Reading) -> Unit
) {

    class Reading(
        val rssi: Int,
        val smoothedRssi: Double,
        val level: Int,
        val band: ProximityMath.Band,
        val trend: ProximityMath.Trend,
        val atMs: Long
    )

    enum class StartResult { OK, NO_PERMISSION, BLUETOOTH_OFF, UNSUPPORTED }

    private val app = context.applicationContext
    private val payload = BeaconPayload.encode(targetId)
    private val smoother = ProximityMath.Smoother()
    private val history = ArrayList<Pair<Long, Double>>()
    private var scanner: BluetoothLeScanner? = null

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val bytes = result.scanRecord?.getManufacturerSpecificData(BeaconPayload.COMPANY_ID) ?: return
            // Make sure it really is the person we are looking for.
            if (BeaconPayload.decode(bytes) != BeaconPayload.decode(payload)) return

            val now = System.currentTimeMillis()
            val smooth = smoother.add(result.rssi)
            history.add(now to smooth)
            history.removeAll { now - it.first > 8_000L }
            onReading(
                Reading(
                    rssi = result.rssi,
                    smoothedRssi = smooth,
                    level = ProximityMath.level(smooth),
                    band = ProximityMath.band(smooth),
                    trend = ProximityMath.trend(history, now),
                    atMs = now
                )
            )
        }

        override fun onScanFailed(errorCode: Int) {
            Log.w(TAG, "Scan failed (error $errorCode)")
        }
    }

    @SuppressLint("MissingPermission")
    fun start(): StartResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
        ) return StartResult.NO_PERMISSION

        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return StartResult.UNSUPPORTED
        if (!adapter.isEnabled) return StartResult.BLUETOOTH_OFF
        val sc = adapter.bluetoothLeScanner ?: return StartResult.UNSUPPORTED

        smoother.reset()
        history.clear()
        val filter = ScanFilter.Builder().setManufacturerData(BeaconPayload.COMPANY_ID, payload).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        return try {
            sc.startScan(listOf(filter), settings, callback)
            scanner = sc
            StartResult.OK
        } catch (e: Exception) {
            Log.w(TAG, "Could not start scan: ${e.message}")
            StartResult.UNSUPPORTED
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        try {
            scanner?.stopScan(callback)
        } catch (e: Exception) {
            Log.w(TAG, "stopScan failed: ${e.message}")
        }
        scanner = null
    }

    private companion object {
        const val TAG = "PhoneFinder"
    }
}
