package com.example.resqplug.model.data

/** Where the citizen's own SOS currently stands, from the citizen's point of view. */
enum class SosPhase {
    /** Broadcasting; no responder has confirmed yet. Keeps re-sending. */
    SENDING,
    /** At least one responder's phone has the SOS. */
    RECEIVED,
    /** A responder has been dispatched to this citizen. */
    EN_ROUTE,
    /** A responder (or the citizen) closed the incident. */
    RESOLVED
}

/** The citizen's live SOS session. Immutable; the engine swaps in updated copies. */
data class ActiveSos(
    val msgId: String,
    val incidentId: String,
    val text: String,
    val startedMs: Long,
    val phase: SosPhase = SosPhase.SENDING,
    val attempts: Int = 1,
    val lastSentMs: Long = startedMs,
    val responderName: String? = null,
    /** The responder's node id, so the citizen can see exactly who is coming. */
    val responderId: String? = null,
    val hasGps: Boolean = false,
    /** False while the phone cannot reach its ResQPlug radio (the session keeps retrying the link). */
    val linkUp: Boolean = true
) {
    val isLive: Boolean get() = phase != SosPhase.RESOLVED
}

/** What an ACK packet tells the network about an SOS. */
enum class AckKind { RECEIVED, DISPATCHED, RESOLVED, OPEN }
