package com.example.resqplug.model.engine

import com.example.resqplug.model.data.SosIncident
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Latest snapshot of the SOS incident list, shared with screens that live outside the
 * Dashboard (the rescuer map). The Dashboard publishes on every engine update; the map
 * listens, so it stays live when a new SOS or a fresher GPS pin arrives.
 * Always published and observed on the main thread.
 */
object SosFeed {

    @Volatile
    var incidents: List<SosIncident> = emptyList()
        private set

    private val listeners = CopyOnWriteArrayList<(List<SosIncident>) -> Unit>()

    fun publish(list: List<SosIncident>) {
        incidents = list
        for (l in listeners) l(list)
    }

    fun addListener(listener: (List<SosIncident>) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: (List<SosIncident>) -> Unit) {
        listeners.remove(listener)
    }
}
