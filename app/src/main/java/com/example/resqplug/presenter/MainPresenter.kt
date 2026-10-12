package com.example.resqplug.presenter

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.example.resqplug.R
import com.example.resqplug.model.repository.DeviceRepository
import com.example.resqplug.model.transport.BluetoothTransport
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.transport.UsbDeviceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Presenter for the Splash/Connection screen.
 * Owns: Bluetooth permission flow, USB attach/detach handling,
 * the connection state machine, transport selection, and Firebase
 * device registration.
 */
class MainPresenter(
    private val context: Context,
    private val usbHelper: UsbDeviceHelper = UsbDeviceHelper(context),
    private val bluetoothHelper: BluetoothTransport = BluetoothTransport(context)
) : MainContract.Presenter {

    private var view: MainContract.View? = null
    private val presenterScope = CoroutineScope(Dispatchers.Main + Job())

    private var connectedDeviceId: String = ""
    private var phoneNodeId: String = ""
    private var connectedDongleId: String = "RQP-POD-01"
    private var connectedHardwareName: String = "ESP32 Node"
    private var connectedSerial: String = ""
    private var connectedVendorId: String = ""
    private var connectedProductId: String = ""
    private var connectedTransportMode: String = "USB_OTG"

    override var isDeviceConnected = false
        private set
    override var isConnecting = false
        private set

    override fun attachView(view: MainContract.View) {
        this.view = view
    }

    override fun detachView() {
        this.view = null
    }

    override fun onBluetoothConnectClicked() {
        if (!isDeviceConnected && !isConnecting) {
            checkBluetoothPermissionsAndConnect()
        }
    }

    override fun onTestOverrideClicked() {
        if (!isDeviceConnected && !isConnecting) {
            startTestModeSequence()
        }
    }

    override fun onBluetoothPermissionResult(granted: Boolean) {
        if (granted) {
            connectToResQPlugBluetooth()
        } else {
            view?.showToast("[ ⚠️ BLUETOOTH PERMISSION DENIED ]")
        }
    }

    override fun onUsbDeviceAttached(device: UsbDevice) {
        if (!usbHelper.isResQPlugDevice(device)) return
        if (isDeviceConnected || isConnecting) return
        startConnectionSequence(device)
    }

    override fun onUsbDeviceDetached(device: UsbDevice) {
        if (!isDeviceConnected) return
        val detachedId = usbHelper.getUniqueDeviceId(device)
        if (connectedDeviceId.isNotEmpty() && detachedId != connectedDeviceId) return
        isDeviceConnected = false
        isConnecting = false
        view?.onDetachedReset()
    }

    override fun onNewUsbIntent(intent: Intent?) {
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            val device: UsbDevice? = IntentCompat.getParcelableExtra(
                intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java
            )
            device?.let { onUsbDeviceAttached(it) }
        }
    }

    override fun scanForExistingDevices() {
        val device = usbHelper.findResQPlugDevice()
        if (device != null && !isDeviceConnected) {
            onUsbDeviceAttached(device)
        }
    }

    private fun checkBluetoothPermissionsAndConnect() {
        if (!bluetoothHelper.isBluetoothSupported()) {
            view?.showToast("[ ❌ BLUETOOTH NOT SUPPORTED ON THIS DEVICE ]")
            return
        }
        if (!bluetoothHelper.isBluetoothEnabled()) {
            view?.showToast("[ ⚠️ PLEASE TURN ON BLUETOOTH IN SETTINGS ]")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val connectGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            val scanGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            if (!connectGranted || !scanGranted) {
                view?.requestBluetoothPermissions(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
                return
            }
        } else {
            val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!locGranted) {
                view?.requestBluetoothPermissions(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                )
                return
            }
        }
        connectToResQPlugBluetooth()
    }

    private fun startConnectionSequence(device: UsbDevice) {
        isConnecting = true
        phoneNodeId = usbHelper.getPhoneNodeId(context)
        val hardwareName = usbHelper.getHardwareName(device)
        val serialNumber = usbHelper.getSerialNumber(device)
        val vendorIdHex = usbHelper.getVendorIdHex(device)
        val productIdHex = usbHelper.getProductIdHex(device)
        val dongleId = usbHelper.getUniqueDeviceId(device)

        connectedDeviceId = phoneNodeId
        connectedDongleId = dongleId
        connectedHardwareName = hardwareName
        connectedSerial = serialNumber
        connectedVendorId = vendorIdHex
        connectedProductId = productIdHex
        connectedTransportMode = "USB_OTG"

        HardwareBridge.attachUsbSession(
            name = hardwareName,
            id = dongleId,
            serial = serialNumber,
            phoneNodeId = phoneNodeId
        )

        DeviceRepository.registerDevice(
            nodeId = phoneNodeId,
            dongleId = dongleId,
            hardwareName = hardwareName,
            serialNumber = serialNumber,
            vendorId = vendorIdHex,
            productId = productIdHex,
            transportMode = "USB_OTG"
        )

        val connectDots = arrayOf(
            "[ LINKING TO $hardwareName     ]",
            "[ LINKING TO $hardwareName .   ]",
            "[ LINKING TO $hardwareName . . ]",
            "[ LINKING TO $hardwareName . . . ]"
        )

        view?.runLinkingAnimation(
            initialStatus = "[ DETECTED: $hardwareName ]",
            initialColorRes = R.color.alert_amber,
            dotFrames = connectDots
        ) {
            isDeviceConnected = true
            isConnecting = false
            view?.showLinkedAndShowNodeId(
                linkedStatus = "[ ⚡ ESP32 HARDWARE LINKED ]",
                linkedColorRes = R.color.accent_green_alt,
                nodeId = phoneNodeId
            )
            presenterScope.launch {
                delay(1500L)
                view?.fadeToDashboard(buildConnectionInfo())
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToResQPlugBluetooth() {
        val device: BluetoothDevice? = bluetoothHelper.findPairedResQPlugDevice()
        if (device == null) {
            view?.showToast(
                "[ ⚠️ 'ResQPlug-Radio-01' NOT FOUND IN PAIRED DEVICES.\nPLEASE PAIR IT IN ANDROID SETTINGS FIRST! ]",
                long = true
            )
            return
        }

        isConnecting = true
        phoneNodeId = usbHelper.getPhoneNodeId(context)
        val btHardwareName = device.name ?: "ESP32 BT Pod"
        val btAddress = device.address
        val dongleId = if (btHardwareName.startsWith("ResQPlug-", ignoreCase = true)) {
            btHardwareName.removePrefix("ResQPlug-").trim()
        } else {
            "RQP-BT-" + btAddress.replace(":", "").takeLast(6).uppercase()
        }

        connectedDeviceId = phoneNodeId
        connectedDongleId = dongleId
        connectedHardwareName = btHardwareName
        connectedSerial = btAddress
        connectedVendorId = "0xBT"
        connectedProductId = "0x0001"
        connectedTransportMode = "BLUETOOTH"

        DeviceRepository.registerDevice(
            nodeId = phoneNodeId,
            dongleId = dongleId,
            hardwareName = btHardwareName,
            serialNumber = btAddress,
            vendorId = "0xBT",
            productId = "0x0001",
            transportMode = "BLUETOOTH"
        )

        val connectDots = arrayOf(
            "[ LINKING TO $btHardwareName     ]",
            "[ LINKING TO $btHardwareName .   ]",
            "[ LINKING TO $btHardwareName . . ]",
            "[ LINKING TO $btHardwareName . . . ]"
        )

        view?.runLinkingAnimation(
            initialStatus = "[ CONNECTING VIA BLUETOOTH... ]",
            initialColorRes = R.color.signal_cyan,
            dotFrames = connectDots
        ) {
            presenterScope.launch {
                val connected = withContext(Dispatchers.IO) {
                    bluetoothHelper.connectToDevice(device)
                }
                if (connected) {
                    HardwareBridge.attachBluetoothSession(
                        helper = bluetoothHelper,
                        name = btHardwareName,
                        id = dongleId,
                        serial = btAddress,
                        phoneNodeId = phoneNodeId
                    )
                    isDeviceConnected = true
                    isConnecting = false
                    view?.showLinkedAndShowNodeId(
                        linkedStatus = "[ 📶 BLUETOOTH POD LINKED ]",
                        linkedColorRes = R.color.signal_cyan,
                        nodeId = phoneNodeId
                    )
                    delay(1500L)
                    view?.fadeToDashboard(buildConnectionInfo())
                } else {
                    isConnecting = false
                    view?.showFailedAndReset(
                        failStatus = "[ ❌ BLUETOOTH CONNECTION FAILED ]",
                        failColorRes = R.color.alert_red,
                        toastMessage = "Failed to connect to $btHardwareName. Ensure it is powered on!",
                        resetDelayMs = 2000L
                    )
                }
            }
        }
    }

    private fun startTestModeSequence() {
        isConnecting = true
        phoneNodeId = usbHelper.getPhoneNodeId(context)
        val testHardwareName = "ESP32 DevKit (T3ST Test Mode)"
        val testSerial = "T3ST-SIM-001"
        val testVendorId = "0x303A"
        val testProductId = "0x0002"
        val testDongleId = "RQP-TEST-OVERRIDE"

        connectedDeviceId = phoneNodeId
        connectedDongleId = testDongleId
        connectedHardwareName = testHardwareName
        connectedSerial = testSerial
        connectedVendorId = testVendorId
        connectedProductId = testProductId
        connectedTransportMode = "TEST_OVERRIDE"

        HardwareBridge.setTestOverrideMode(phoneNodeId)
        DeviceRepository.registerDevice(
            nodeId = phoneNodeId,
            dongleId = testDongleId,
            hardwareName = testHardwareName,
            serialNumber = testSerial,
            vendorId = testVendorId,
            productId = testProductId,
            transportMode = "TEST_OVERRIDE"
        )

        val connectDots = arrayOf(
            "[ LINKING IN TEST MODE     ]",
            "[ LINKING IN TEST MODE .   ]",
            "[ LINKING IN TEST MODE . . ]",
            "[ LINKING IN TEST MODE . . . ]"
        )

        view?.runLinkingAnimation(
            initialStatus = "[ TEST OVERRIDE: T3ST DETECTED ]",
            initialColorRes = R.color.alert_amber,
            dotFrames = connectDots
        ) {
            isDeviceConnected = true
            isConnecting = false
            view?.showLinkedAndShowNodeId(
                linkedStatus = "[ ⚡ TEST OVERRIDE: T3ST LINKED ]",
                linkedColorRes = R.color.accent_green_alt,
                nodeId = phoneNodeId
            )
            presenterScope.launch {
                delay(1500L)
                view?.fadeToDashboard(buildConnectionInfo())
            }
        }
    }

    private fun buildConnectionInfo(): MainContract.ConnectionInfo {
        return MainContract.ConnectionInfo(
            nodeId = phoneNodeId,
            dongleId = connectedDongleId,
            hardwareName = connectedHardwareName,
            serial = connectedSerial,
            vendorId = connectedVendorId,
            productId = connectedProductId,
            transportMode = connectedTransportMode
        )
    }
}
