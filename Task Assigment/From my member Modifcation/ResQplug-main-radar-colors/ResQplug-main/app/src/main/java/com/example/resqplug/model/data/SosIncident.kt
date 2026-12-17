package com.example.resqplug.model.data
enum class TriageStatus(val label: String) {
    OPEN("Open · awaiting aid"),
    DISPATCHED("Rescuer en route"),
    RESOLVED("Resolved")
}

data class SosIncident(
    val id: String,
    val citizenName: String,
    val distressMessage: String,
    val timestamp: String,
    val hops: Int,
    var triageStatus: TriageStatus = TriageStatus.OPEN,
    var dispatchedResponder: String? = null,
    /** Node id of the dispatched responder, if known. */
    var dispatchedResponderId: String? = null,
    /** GPS pin of the citizen at the moment SOS was pressed (null = no fix). */
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** When this device last learned the position (epoch ms). Used for "updated 4 min ago". */
    val locationUpdatedMs: Long? = null,
    /** GPS height of the citizen in metres, if their phone reported one. */
    val altitudeM: Double? = null
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null
}
