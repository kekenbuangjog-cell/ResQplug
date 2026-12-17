package com.example.resqplug.presenter

import android.content.Context
import android.hardware.usb.UsbDevice
import com.example.resqplug.R
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.engine.MeshEngine
import com.example.resqplug.model.repository.DeviceRepository
import com.example.resqplug.model.transport.HardwareBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Presenter for the Dashboard host screen.
 * Owns: the heartbeat loop, the freshness ticker, SOS-tab gating by role,
 * RF-status decisions, and the active/inactive Firestore policy.
 */
class DashboardPresenter(
    private val context: Context,
    private val meshEngine: MeshEngine
) : DashboardContract.Presenter {

    private var view: DashboardContract.View? = null
    private val presenterScope = CoroutineScope(Dispatchers.Main + Job())

    private var heartbeatJob: Job? = null
    private var freshnessTickerJob: Job? = null

    override var nodeId: String = "UNKNOWN"
        private set
    override var dongleId: String = ""
        private set
    override var transportMode: String = "USB"
        private set
    override var hardwareName: String = "ESP32 Node"
        private set
    override var deviceSerial: String = ""
        private set
    override var vendorId: String = ""
        private set
    override var productId: String = ""
        private set
    override var userName: String = ""
        private set
    override var userRole: UserRole = UserRole.CITIZEN
        private set
    override var isUsbConnected: Boolean = true
        private set

    override fun attachView(view: DashboardContract.View) {
        this.view = view
    }

    override fun detachView() {
        stopHeartbeatLoop()
        stopFreshnessTicker()
        this.view = null
    }

    override fun onSessionReady(
        nodeId: String,
        dongleId: String,
        transportMode: String,
        hardwareName: String,
        deviceSerial: String,
        vendorId: String,
        productId: String,
        userName: String,
        userRole: UserRole
    ) {
        this.nodeId = nodeId
        this.dongleId = dongleId
        this.transportMode = transportMode
        this.hardwareName = hardwareName
        this.deviceSerial = deviceSerial
        this.vendorId = vendorId
        this.productId = productId
        this.userName = userName
        this.userRole = userRole
        meshEngine.start(nodeId, userName, userRole)
    }

    override fun onStart() {
        startHeartbeatLoop()
        startFreshnessTicker()
        refreshRfStatus()
        if (isHardwareConnected()) {
            markDeviceActive()
        }
    }

    override fun onStop() {
        stopHeartbeatLoop()
        stopFreshnessTicker()
    }

    override fun onResume() {
        if (isHardwareConnected()) {
            markDeviceActive()
        }
    }

    override fun onPause() {
        markDeviceInactive()
    }

    override fun onDestroy() {
        markDeviceInactive()
        meshEngine.stop()
    }

    override fun onHardwareConnectionChanged(isConnected: Boolean) {
        refreshRfStatus()
        if (isConnected) {
            markDeviceActive()
        } else if (!isUsbConnected && transportMode != "TEST_OVERRIDE") {
            markDeviceInactive()
        }
    }

    override fun onUsbAttached(hardwareName: String, deviceSerial: String, vendorId: String, productId: String) {
        this.hardwareName = hardwareName
        this.deviceSerial = deviceSerial
        this.vendorId = vendorId
        this.productId = productId
        isUsbConnected = true
        refreshRfStatus()
        markDeviceActive()
        view?.showToast("[ ⚡ ESP32 LINKED: $hardwareName ]")
        view?.refreshCurrentFragment()
    }

    override fun onUsbDetached() {
        if (transportMode != "BLUETOOTH") {
            isUsbConnected = false
            refreshRfStatus()
            markDeviceInactive()
            view?.showToast("[ ⚠️ DONGLE UNPLUGGED - OFFLINE ]")
            view?.refreshCurrentFragment()
        }
    }

    override fun onExitSession() {
        markDeviceInactive()
    }

    override fun canOpenSosTab(userRole: UserRole): Boolean {
        return userRole != UserRole.CITIZEN
    }

    override fun onRoleChanged(role: UserRole) {
        userRole = role
        context.getSharedPreferences("resqplug_prefs", Context.MODE_PRIVATE).edit()
            .putString("USER_ROLE", role.name)
            .apply()
        meshEngine.setUserRole(role)
        DeviceRepository.updateUserRole(nodeId, role.name)
    }

    override fun onNameChanged(name: String) {
        userName = name
        context.getSharedPreferences("resqplug_prefs", Context.MODE_PRIVATE).edit()
            .putString("USER_NAME", name)
            .apply()
        meshEngine.setUserName(name)
        DeviceRepository.updateUserName(nodeId, name)
    }

    override fun refreshRfStatus() {
        view?.applyRfStatus(decideRfStatus(isHardwareConnected()))
    }

    override fun isHardwareConnected(): Boolean {
        return isUsbConnected || HardwareBridge.isConnected() || (transportMode == "TEST_OVERRIDE")
    }

    override fun onUsbScanResult(connectedDevice: UsbDevice?) {
        isUsbConnected = (connectedDevice != null)
    }

    private fun startHeartbeatLoop() {
        stopHeartbeatLoop()
        heartbeatJob = presenterScope.launch {
            while (isActive) {
                if (isHardwareConnected() && nodeId.isNotEmpty() && nodeId != "UNKNOWN") {
                    DeviceRepository.heartbeat(nodeId)
                    // Radio presence beacon: keeps this user visible on other phones
                    // even with no internet and before any chat message is sent.
                    meshEngine.sendPresenceBeacon()
                }
                delay(30_000L)
            }
        }
    }

    private fun stopHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun startFreshnessTicker() {
        stopFreshnessTicker()
        freshnessTickerJob = presenterScope.launch {
            while (isActive) {
                delay(15_000L)
                meshEngine.recheckFreshness()
            }
        }
    }

    private fun stopFreshnessTicker() {
        freshnessTickerJob?.cancel()
        freshnessTickerJob = null
    }

    private fun markDeviceActive() {
        DeviceRepository.markActive(
            nodeId = nodeId,
            dongleId = dongleId,
            transportMode = transportMode,
            hardwareName = hardwareName,
            deviceSerial = deviceSerial,
            vendorId = vendorId,
            productId = productId,
            userName = userName,
            roleName = userRole.name
        )
    }

    private fun markDeviceInactive() {
        DeviceRepository.markInactive(nodeId)
    }

    private fun decideRfStatus(isConnected: Boolean): DashboardContract.RfStatus {
        return if (isConnected) {
            when {
                transportMode == "TEST_OVERRIDE" ->
                    DashboardContract.RfStatus("[ ⚙️ TEST MODE ACTIVE ]", R.color.accent_green)
                !HardwareBridge.isLoraOnline ->
                    DashboardContract.RfStatus("[ ⚠️ LORA RADIO OFFLINE ]", R.color.alert_amber)
                transportMode == "BLUETOOTH" || HardwareBridge.activeTransport == HardwareBridge.Transport.BLUETOOTH ->
                    DashboardContract.RfStatus("[ 📶 BT + 📡 LORA ONLINE ]", R.color.accent_green)
                else ->
                    DashboardContract.RfStatus("[ ⚡ USB + 📡 LORA ONLINE ]", R.color.accent_green)
            }
        } else {
            if (transportMode == "BLUETOOTH" || HardwareBridge.activeTransport == HardwareBridge.Transport.BLUETOOTH)
                DashboardContract.RfStatus("[ ⚠️ BT DISCONNECTED ]", R.color.alert_red)
            else
                DashboardContract.RfStatus("[ ⚠️ DONGLE UNPLUGGED ]", R.color.alert_red)
        }
    }
}
