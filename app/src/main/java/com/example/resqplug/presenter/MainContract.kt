package com.example.resqplug.presenter

import android.content.Intent
import android.hardware.usb.UsbDevice

/**
 * MVP Contract for the Splash/Connection screen (MainActivity).
 *
 * Presenter owns: Bluetooth permission flow, USB attach/detach handling,
 * the connection state machine, transport selection, and Firebase device
 * registration. View owns: widget references, the ActivityResult launcher,
 * lifecycle-scoped animations, and the fade-to-dashboard transition.
 */
interface MainContract {

    /** Telemetry carried from connection setup to DashboardActivity. */
    data class ConnectionInfo(
        val nodeId: String,
        val dongleId: String,
        val hardwareName: String,
        val serial: String,
        val vendorId: String,
        val productId: String,
        val transportMode: String
    )

    interface View {
        fun showSearchingAnimation()
        fun showToast(message: String, long: Boolean = false)
        fun showStatus(text: String, colorRes: Int)
        fun requestBluetoothPermissions(permissions: Array<String>)

        /**
         * Show an initial status line, then run the linking dots animation
         * for the standard duration, then invoke [onLinked]. The view owns
         * the coroutine timing; the presenter owns what happens around it.
         */
        fun runLinkingAnimation(
            initialStatus: String,
            initialColorRes: Int,
            dotFrames: Array<String>,
            onLinked: () -> Unit
        )

        fun showLinkedAndShowNodeId(linkedStatus: String, linkedColorRes: Int, nodeId: String)
        fun fadeToDashboard(info: ConnectionInfo)
        fun showFailedAndReset(failStatus: String, failColorRes: Int, toastMessage: String, resetDelayMs: Long)
        fun onDetachedReset()
    }

    interface Presenter {
        fun attachView(view: View)
        fun detachView()

        val isDeviceConnected: Boolean
        val isConnecting: Boolean

        fun onBluetoothConnectClicked()
        fun onTestOverrideClicked()
        fun onBluetoothPermissionResult(granted: Boolean)

        fun onUsbDeviceAttached(device: UsbDevice)
        fun onUsbDeviceDetached(device: UsbDevice)
        fun onNewUsbIntent(intent: Intent?)
        fun scanForExistingDevices()
    }
}
