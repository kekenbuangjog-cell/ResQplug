package com.example.resqplug.model.engine

import java.util.concurrent.CopyOnWriteArrayList

/** Where the rescuer who is coming to THIS citizen currently is. */
data class RescuerLocation(
    val incidentId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Epoch ms when this phone learned the position. */
    val updatedMs: Long,
    /** GPS height of the rescuer in metres, if known. */
    val altitudeM: Double? = null,
    /** The rescuer's node id, if their phone sent it. */
    val responderId: String? = null
)

/**
 * The citizen-side view of "my rescuer": fed by LoRa location packets and by the Firestore
 * incident document, whichever arrives first. Listeners may be called on any thread.
 */
object RescuerTrack {

    @Volatile
    var current: RescuerLocation? = null
        private set

    private val listeners = CopyOnWriteArrayList<(RescuerLocation?) -> Unit>()

    /** Ignores an older position than the one we already have. */
    fun update(loc: RescuerLocation) {
        val c = current
        if (c != null && c.incidentId == loc.incidentId && loc.updatedMs < c.updatedMs) return
        current = loc
        for (l in listeners) l(loc)
    }

    fun clear() {
        if (current == null) return
        current = null
        for (l in listeners) l(null)
    }

    fun addListener(listener: (RescuerLocation?) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: (RescuerLocation?) -> Unit) {
        listeners.remove(listener)
    }
}
