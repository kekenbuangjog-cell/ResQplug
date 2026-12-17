package com.example.resqplug.model.engine

import com.example.resqplug.model.data.MarkerKind
import com.example.resqplug.model.data.RadarMarker
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Everything on the radar except SOS calls: responders (orange), evacuation points (yellow) and
 * people who reported they are safe (green). Fed by radio packets; held in memory only.
 * Old entries expire so the radar never shows stale positions as if they were live.
 * Listeners may be called on any thread.
 */
object RadarFeed {

    private val markers = ConcurrentHashMap<String, RadarMarker>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    private fun maxAgeMs(kind: MarkerKind): Long = when (kind) {
        MarkerKind.RESPONDER -> 15 * 60_000L          // a rescuer who went quiet for 15 min is probably gone
        MarkerKind.STATUS -> 6 * 3_600_000L
        MarkerKind.EVAC -> 24 * 3_600_000L
    }

    /** Adds or replaces the marker with the same kind + id. */
    fun update(marker: RadarMarker) {
        val key = "${marker.kind.name}:${marker.id}"
        val old = markers[key]
        if (old != null && old.updatedMs > marker.updatedMs) return
        markers[key] = marker
        for (l in listeners) l()
    }

    /** Current markers, newest data only (expired ones are dropped). */
    fun all(now: Long = System.currentTimeMillis()): List<RadarMarker> {
        val it = markers.entries.iterator()
        while (it.hasNext()) {
            val m = it.next().value
            if (now - m.updatedMs > maxAgeMs(m.kind)) it.remove()
        }
        return markers.values.toList()
    }

    fun clear() {
        markers.clear()
        for (l in listeners) l()
    }

    fun addListener(l: () -> Unit) { if (!listeners.contains(l)) listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
}
