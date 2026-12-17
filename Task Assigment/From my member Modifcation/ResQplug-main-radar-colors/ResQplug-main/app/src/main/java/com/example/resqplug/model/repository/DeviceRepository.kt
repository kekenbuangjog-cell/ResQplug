package com.example.resqplug.model.repository

import android.os.Build
import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * Owns every read and write to the `active_devices` and `hardware_dongle_audit`
 * collections.
 *
 * Extracted from `MainActivity` and `DashboardActivity` in Phase 4 so that no
 * Activity holds a Firestore import.
 */
object DeviceRepository {

    private val db get() = FirebaseFirestore.getInstance()

    /** Matches the pre-Phase-4 guard on every DashboardActivity Firestore write. */
    private fun isValidNode(nodeId: String): Boolean =
        nodeId.isNotEmpty() && nodeId != "UNKNOWN"

    /** Live peer directory. Hands back raw snapshots; the caller maps them. */
    fun listenToActiveDevices(
        onSnapshot: (List<DocumentSnapshot>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration =
        db.collection("active_devices")
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshots != null) {
                    onSnapshot(snapshots.documents)
                }
            }

    /** Full presence + audit write. Pre-Phase-4 `registerDeviceToFirebase()`. */
    fun registerDevice(
        nodeId: String,
        dongleId: String,
        hardwareName: String,
        serialNumber: String,
        vendorId: String,
        productId: String,
        transportMode: String
    ) {
        val phoneModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val androidVersion = Build.VERSION.RELEASE ?: "Unknown"

        // 1. Live Presence in 'active_devices' (keyed by phoneNodeId)
        val liveDevice = hashMapOf(
            "nodeId" to nodeId,
            "deviceId" to nodeId,
            "dongleId" to dongleId,
            "connectedDongle" to hardwareName,
            "dongleSerial" to serialNumber,
            "dongleVendorId" to vendorId,
            "dongleProductId" to productId,
            "transportMode" to transportMode,
            "phoneManufacturer" to Build.MANUFACTURER,
            "phoneModel" to phoneModel,
            "androidVersion" to androidVersion,
            "userName" to "",
            "role" to "CITIZEN",
            "status" to "active",
            "platform" to "android",
            "connected_at" to FieldValue.serverTimestamp(),
            "last_seen" to FieldValue.serverTimestamp()
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(liveDevice, SetOptions.merge())
            .addOnSuccessListener {
                Log.d("Firebase", "Registered active node: $nodeId with dongle: $dongleId via $transportMode")
            }
            .addOnFailureListener { Log.e("Firebase", "Live node registration failed", it) }

        // 2. Append-Only Historical Log in 'hardware_dongle_audit' (keyed by auto-ID)
        val auditRecord = hashMapOf(
            "dongleId" to dongleId,
            "dongleSerial" to serialNumber,
            "dongleVendorId" to vendorId,
            "dongleProductId" to productId,
            "phoneNodeId" to nodeId,
            "phoneManufacturer" to Build.MANUFACTURER,
            "phoneModel" to phoneModel,
            "androidVersion" to androidVersion,
            "transportMode" to transportMode,
            "hardwareName" to hardwareName,
            "connectionState" to "DETECTED_AND_LINKED",
            "timestamp" to FieldValue.serverTimestamp()
        )
        db.collection("hardware_dongle_audit")
            .add(auditRecord)
            .addOnSuccessListener { docRef ->
                Log.d("Firebase", "Audit log created [ID: ${docRef.id}] for Dongle: $dongleId on $phoneModel")
            }
            .addOnFailureListener { Log.w("Firebase", "Audit log write failed", it) }
    }

    fun markActive(
        nodeId: String,
        dongleId: String,
        transportMode: String,
        hardwareName: String,
        deviceSerial: String,
        vendorId: String,
        productId: String,
        userName: String,
        roleName: String
    ) {
        if (!isValidNode(nodeId)) return
        val phoneModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val updates = hashMapOf(
            "nodeId" to nodeId,
            "deviceId" to nodeId,
            "dongleId" to dongleId,
            "transportMode" to transportMode,
            "connectedDongle" to hardwareName,
            "dongleSerial" to deviceSerial,
            "dongleVendorId" to vendorId,
            "dongleProductId" to productId,
            "phoneManufacturer" to Build.MANUFACTURER,
            "phoneModel" to phoneModel,
            "userName" to userName,
            "role" to roleName,
            "status" to "active",
            "platform" to "android",
            "last_seen" to FieldValue.serverTimestamp()
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener { Log.d("Firebase", "Node $nodeId marked active in Firestore with dongle: $dongleId ($transportMode)") }
            .addOnFailureListener { Log.e("Firebase", "Failed to mark active in Firestore", it) }
    }

    fun markInactive(nodeId: String) {
        if (!isValidNode(nodeId)) return
        val updates = hashMapOf(
            "nodeId" to nodeId,
            "deviceId" to nodeId,
            "status" to "inactive",
            "connectedDongle" to "None (unplugged)",
            "last_seen" to FieldValue.serverTimestamp()
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener { Log.d("Firebase", "Node $nodeId marked inactive in Firestore") }
            .addOnFailureListener { Log.e("Firebase", "Failed to mark device inactive", it) }
    }

    fun updateUserName(nodeId: String, name: String) {
        if (!isValidNode(nodeId)) return
        val updates = hashMapOf(
            "nodeId" to nodeId,
            "deviceId" to nodeId,
            "userName" to name,
            "last_seen" to FieldValue.serverTimestamp()
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener { Log.d("Firebase", "User name updated to: $name for node $nodeId") }
            .addOnFailureListener { Log.e("Firebase", "Failed to update user name", it) }
    }

    fun updateUserRole(nodeId: String, roleName: String) {
        if (!isValidNode(nodeId)) return
        val updates = hashMapOf(
            "nodeId" to nodeId,
            "deviceId" to nodeId,
            "role" to roleName,
            "last_seen" to FieldValue.serverTimestamp()
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener { Log.d("Firebase", "User role updated to: $roleName for node $nodeId") }
            .addOnFailureListener { Log.e("Firebase", "Failed to update user role", it) }
    }

    /** 30-second presence pulse. Caller owns the loop and the connection guard. */
    fun heartbeat(nodeId: String) {
        val pulse = hashMapOf(
            "last_seen" to FieldValue.serverTimestamp(),
            "status" to "active"
        )
        db.collection("active_devices")
            .document(nodeId)
            .set(pulse, SetOptions.merge())
            .addOnSuccessListener {
                Log.d("Heartbeat", "Heartbeat pulse sent for node: $nodeId")
            }
            .addOnFailureListener {
                Log.w("Heartbeat", "Heartbeat pulse failed", it)
            }
    }
}
