package com.example.resqplug.model.transport
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Central singleton managing the active physical link (Bluetooth SPP / USB-OTG)
 * between the Android application and the ESP32 LoRa transceiver.
 */
object HardwareBridge {

    private const val TAG = "ResQPlugBridge"

    enum class Transport {
        NONE,
        USB_OTG,
        BLUETOOTH,
        TEST_OVERRIDE
    }

    var activeTransport: Transport = Transport.NONE
        private set

    var hardwareName: String = ""
        private set
    var dongleId: String = ""
        private set
    var deviceSerial: String = ""
        private set
    var nodeId: String = ""
        private set
    var isLoraOnline: Boolean = true
        private set

    private var bluetoothHelper: BluetoothTransport? = null
    private var readerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    // Listeners for incoming raw packets from ESP32 (e.g. [RX:RSSI:...|DATA:...], [BEACON_TX:...])
    private val packetListeners = CopyOnWriteArrayList<(String) -> Unit>()
    private val connectionStateListeners = CopyOnWriteArrayList<(Boolean, Transport) -> Unit>()

    fun getBluetoothHelper(context: Context): BluetoothTransport {
        if (bluetoothHelper == null) {
            bluetoothHelper = BluetoothTransport(context.applicationContext)
        }
        return bluetoothHelper!!
    }

    /**
     * Handover already established Bluetooth connection from MainActivity
     */
    fun attachBluetoothSession(
        helper: BluetoothTransport,
        name: String,
        id: String,
        serial: String,
        phoneNodeId: String
    ) {
        bluetoothHelper = helper
        hardwareName = name
        dongleId = id
        deviceSerial = serial
        nodeId = phoneNodeId
        activeTransport = Transport.BLUETOOTH

        startReaderLoop()
        notifyConnectionState(true)
        Log.d(TAG, "Attached Bluetooth session: $name ($id)")
    }

    fun attachUsbSession(
        name: String,
        id: String,
        serial: String,
        phoneNodeId: String
    ) {
        hardwareName = name
        dongleId = id
        deviceSerial = serial
        nodeId = phoneNodeId
        activeTransport = Transport.USB_OTG

        notifyConnectionState(true)
        Log.d(TAG, "Attached USB session: $name ($id)")
    }

    fun setTestOverrideMode(phoneNodeId: String) {
        disconnect()
        nodeId = phoneNodeId
        hardwareName = "Virtual LoRa Pod"
        dongleId = "POD-SIM"
        activeTransport = Transport.TEST_OVERRIDE
        notifyConnectionState(true)
    }

    fun addPacketListener(listener: (String) -> Unit) {
        if (!packetListeners.contains(listener)) {
            packetListeners.add(listener)
        }
    }

    fun removePacketListener(listener: (String) -> Unit) {
        packetListeners.remove(listener)
    }

    fun addConnectionStateListener(listener: (Boolean, Transport) -> Unit) {
        if (!connectionStateListeners.contains(listener)) {
            connectionStateListeners.add(listener)
        }
    }

    fun removeConnectionStateListener(listener: (Boolean, Transport) -> Unit) {
        connectionStateListeners.remove(listener)
    }

    private fun notifyConnectionState(isConnected: Boolean) {
        for (listener in connectionStateListeners) {
            try {
                listener(isConnected, activeTransport)
            } catch (e: Exception) {
                Log.e(TAG, "Error in connection listener", e)
            }
        }
    }

    fun sendCommand(cmd: String): Boolean {
        Log.d(TAG, "sendCommand: $cmd via $activeTransport")
        return when (activeTransport) {
            Transport.BLUETOOTH -> {
                val helper = bluetoothHelper
                if (helper != null && helper.isConnected()) {
                    helper.sendData(cmd)
                } else {
                    Log.w(TAG, "Bluetooth not connected, cannot send: $cmd")
                    false
                }
            }
            Transport.USB_OTG -> {
                Log.w(TAG, "USB_OTG send not implemented — returning false")
                false
            }
            Transport.TEST_OVERRIDE -> {
                true
            }
            Transport.NONE -> false
        }
    }

    /**
     * Formats and transmits a packet over the LoRa physical radio
     */
    fun sendLoraPacket(packet: String): Boolean {
        val cmd = if (packet.startsWith("TX:")) packet else "TX:$packet"
        return sendCommand(cmd)
    }

    fun isConnected(): Boolean {
        return when (activeTransport) {
            Transport.BLUETOOTH -> bluetoothHelper?.isConnected() == true
            Transport.USB_OTG -> false
            Transport.TEST_OVERRIDE -> true
            Transport.NONE -> false
        }
    }

    private fun startReaderLoop() {
        readerJob?.cancel()
        val helper = bluetoothHelper ?: return
        val inputStream = helper.getInputStream() ?: return

        readerJob = scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
                Log.d(TAG, "Started background packet reader loop")
                while (isActive && helper.isConnected()) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        dispatchPacket(trimmed)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Reader loop terminated: ${e.message}")
            } finally {
                if (activeTransport == Transport.BLUETOOTH && helper.isConnected() == false) {
                    notifyConnectionState(false)
                }
            }
        }
    }

    // Line-start markers the dongle firmware prints over SerialBT (verified in resqplug_unified_node.ino).
    // If a newline is lost on the SPP link, two lines arrive merged into one; the parser would then
    // read the second line's bytes as id/text (garbled messages with phantom ids). Split them apart.
    private val FRAME_MARKERS = listOf(
        "[RX:RSSI:",
        "[BEACON_TX]:",
        "[RELAY_TX]:",
        "[ACK:",
        "[LORA_STATUS",
        "[ACTUAL_LED:",
        "[STATUS:",
        "[RESQPLUG_ID:",
        "[USB -> LORA]:",
        "[USB_RAW]:"
    )

    private fun splitMergedFrames(packet: String): List<String> {
        val cuts = mutableListOf<Int>()
        for (marker in FRAME_MARKERS) {
            var idx = packet.indexOf(marker)
            while (idx > 0) {
                cuts.add(idx)
                idx = packet.indexOf(marker, idx + 1)
            }
        }
        if (cuts.isEmpty()) return listOf(packet)
        cuts.sort()
        val segments = mutableListOf<String>()
        var start = 0
        for (cut in cuts) {
            segments.add(packet.substring(start, cut))
            start = cut
        }
        segments.add(packet.substring(start))
        return segments.filter { it.isNotBlank() }
    }

    private fun dispatchPacket(packet: String) {
        if (packet.contains("|LORA:OFFLINE") || packet.contains("[LORA_STATUS:OFFLINE]")) {
            isLoraOnline = false
        } else if (packet.contains("|LORA:ONLINE_433MHZ") || packet.contains("[LORA_STATUS:ONLINE_433MHZ]")) {
            isLoraOnline = true
        }
        Log.d(TAG, "RX Packet: $packet")
        val segments = splitMergedFrames(packet)
        if (segments.size > 1) {
            Log.w(TAG, "Split merged frame into ${segments.size} segments: $packet")
        }
        for (segment in segments) {
            for (listener in packetListeners) {
                try {
                    listener(segment)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in packet listener", e)
                }
            }
        }
    }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        if (activeTransport == Transport.BLUETOOTH) {
            bluetoothHelper?.disconnect()
        }
        activeTransport = Transport.NONE
        notifyConnectionState(false)
    }
}
