package com.example.resqplug.presenter

import android.hardware.usb.UsbDevice
import com.example.resqplug.model.data.UserRole

/**
 * MVP Contract for the Dashboard host screen.
 *
 * Presenter owns: the heartbeat loop, the freshness ticker, SOS-tab gating
 * by role, RF-status decisions, and the active/inactive Firestore policy.
 * View owns: widget references, fragment transactions, dialogs, bottom-nav
 * rendering, and the public properties that fragments read.
 */
interface DashboardContract {

    /** Decided RF status line: text + color resource for the view to apply. */
    data class RfStatus(val text: String, val colorRes: Int)

    interface View {
        fun showToast(message: String)
        fun applyRfStatus(status: RfStatus)
        fun updateSosNavBadge(openSosCount: Int)
        fun refreshCurrentFragment()
        fun redirectFromSosToDashboard()
    }

    interface Presenter {
        fun attachView(view: View)
        fun detachView()

        /** One-shot session bootstrap after the Activity reads its Intent. */
        fun onSessionReady(
            nodeId: String,
            dongleId: String,
            transportMode: String,
            hardwareName: String,
            deviceSerial: String,
            vendorId: String,
            productId: String,
            userName: String,
            userRole: UserRole
        )

        // lifecycle — forwarded from the Activity
        fun onStart()
        fun onStop()
        fun onResume()
        fun onPause()
        fun onDestroy()

        // hardware / transport events
        fun onHardwareConnectionChanged(isConnected: Boolean)
        fun onUsbAttached(hardwareName: String, deviceSerial: String, vendorId: String, productId: String)
        fun onUsbDetached()
        fun onExitSession()

        // decisions and user actions
        fun canOpenSosTab(userRole: UserRole): Boolean
        fun onRoleChanged(role: UserRole)
        fun onNameChanged(name: String)
        fun refreshRfStatus()

        /** Combined link check: USB, dongle driver, or Test Override mode. */
        fun isHardwareConnected(): Boolean

        /** Latest result of the Activity's USB permission scan. */
        fun onUsbScanResult(connectedDevice: UsbDevice?)

        // session state — the View's public properties read through to these
        val nodeId: String
        val dongleId: String
        val transportMode: String
        val hardwareName: String
        val deviceSerial: String
        val vendorId: String
        val productId: String
        val userName: String
        val userRole: UserRole
        val isUsbConnected: Boolean
    }
}
