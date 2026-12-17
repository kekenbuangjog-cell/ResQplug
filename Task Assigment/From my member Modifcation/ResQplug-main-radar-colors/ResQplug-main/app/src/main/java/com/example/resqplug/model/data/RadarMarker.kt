package com.example.resqplug.model.data

/** The kinds of dot on the radar, besides SOS calls (those come from [SosIncident]). */
enum class MarkerKind(val label: String) {
    /** A rescuer's phone. Orange. */
    RESPONDER("Responder"),
    /** A place people should go to, marked by a commander. Yellow. */
    EVAC("Evacuation point"),
    /** Someone who reported they are safe. Green. */
    STATUS("Status: safe")
}

/** One dot on the radar: who/what, where, and how fresh the position is. */
data class RadarMarker(
    val id: String,
    val name: String,
    val kind: MarkerKind,
    val latitude: Double,
    val longitude: Double,
    val updatedMs: Long,
    /** Short text, e.g. "Banilad Gym" or "I'm safe". */
    val label: String = ""
)
