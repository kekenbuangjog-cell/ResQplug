package com.example.resqplug.model.proximity

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * The victim's side of the "phone finder": while an SOS is active, the phone quietly broadcasts a
 * tiny Bluetooth Low Energy beacon (see [BeaconPayload]) so a rescuer's phone can home in on it.
 * It needs no internet, no signal and nothing from the victim.
 *
 * BALANCED advertising uses very little battery. It is switched off as soon as the SOS ends.
 */
object PhoneBeacon {

    private const val TAG = "PhoneBeacon"

    private var advertiser: BluetoothLeAdvertiser? = null
    private var callback: AdvertiseCallback? = null

    @Volatile
    var isAdvertising: Boolean = false
        private set

    /** Starts the beacon for [nodeId]. Quietly does nothing if Bluetooth/permission is missing. */
    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(context: Context, nodeId: String) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "No BLUETOOTH_ADVERTISE permission: phone finder beacon is off")
            return
        }
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter ?: return
        if (!adapter.isEnabled) return
        val adv = adapter.bluetoothLeAdvertiser
        if (adv == null) {
            Log.w(TAG, "This phone cannot broadcast Bluetooth beacons")
            return
        }

        stop()
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(false)
            .setTimeout(0)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addManufacturerData(BeaconPayload.COMPANY_ID, BeaconPayload.encode(nodeId))
            .build()
        val cb = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) { isAdvertising = true }
            override fun onStartFailure(errorCode: Int) {
                isAdvertising = false
                Log.w(TAG, "Beacon failed to start (error $errorCode)")
            }
        }
        try {
            adv.startAdvertising(settings, data, cb)
            advertiser = adv
            callback = cb
        } catch (e: Exception) {
            Log.w(TAG, "Beacon failed: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun stop() {
        try {
            callback?.let { advertiser?.stopAdvertising(it) }
        } catch (e: Exception) {
            Log.w(TAG, "stop failed: ${e.message}")
        }
        advertiser = null
        callback = null
        isAdvertising = false
    }
}
