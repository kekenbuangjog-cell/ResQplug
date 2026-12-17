package com.example.resqplug.view.helpers

import android.hardware.usb.UsbDevice
import androidx.appcompat.app.AppCompatActivity
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.transport.UsbConnectionReceiver
import com.example.resqplug.model.transport.UsbDeviceHelper

/**
 * USB attach/detach receiver + HardwareBridge listener wiring for the
 * dashboard session. Extracted from DashboardActivity in Phase 6.2 —
 * pure Android plumbing, no business decisions.
 */
class UsbSessionBinder(
    private val activity: AppCompatActivity,
    private val usbHelper: UsbDeviceHelper,
    private val onUsbAttached: (hardwareName: String, deviceSerial: String, vendorId: String, productId: String) -> Unit,
    private val onUsbDetached: () -> Unit,
    private val onRfPacket: (String) -> Unit,
    private val onHardwareConnectionChanged: (Boolean) -> Unit
) {
    private var receiver: UsbConnectionReceiver? = null

    private val bridgePacketListener = { packet: String ->
        if (packet.contains("|LORA:OFFLINE") || packet.contains("[LORA_STATUS:OFFLINE]") ||
            packet.contains("|LORA:ONLINE_433MHZ") || packet.contains("[LORA_STATUS:ONLINE_433MHZ]")
        ) {
            activity.runOnUiThread { onRfPacket(packet) }
        }
    }

    private val bridgeConnectionListener = { isConnected: Boolean, _: HardwareBridge.Transport ->
        activity.runOnUiThread { onHardwareConnectionChanged(isConnected) }
    }

    fun register() {
        receiver = UsbConnectionReceiver(
            onDeviceAttached = { device -> handleUsbAttached(device) },
            onDeviceDetached = { _ -> activity.runOnUiThread { onUsbDetached() } }
        )
        activity.registerReceiver(receiver, receiver!!.createIntentFilter())

        HardwareBridge.addConnectionStateListener(bridgeConnectionListener)
        HardwareBridge.addPacketListener(bridgePacketListener)
    }

    fun unregister() {
        receiver?.let { activity.unregisterReceiver(it) }
        receiver = null
        HardwareBridge.removeConnectionStateListener(bridgeConnectionListener)
        HardwareBridge.removePacketListener(bridgePacketListener)
    }

    /** Scan for an already-connected ResQPlug device; returns true if found. */
    fun scanExisting(): UsbDevice? = usbHelper.findResQPlugDevice()

    private fun handleUsbAttached(device: UsbDevice) {
        if (!usbHelper.isResQPlugDevice(device)) return
        activity.runOnUiThread {
            onUsbAttached(
                usbHelper.getHardwareName(device),
                usbHelper.getSerialNumber(device),
                usbHelper.getVendorIdHex(device),
                usbHelper.getProductIdHex(device)
            )
        }
    }
}
