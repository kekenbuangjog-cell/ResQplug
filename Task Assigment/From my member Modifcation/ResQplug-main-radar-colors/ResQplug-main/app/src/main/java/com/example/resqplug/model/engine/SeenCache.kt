package com.example.resqplug.model.engine

import java.util.Collections
import java.util.HashSet

/**
 * Thread-safe set of already-processed message IDs, used to deduplicate
 * inbound radio packets and Firestore-synced messages.
 */
class SeenCache {
    private val ids = Collections.synchronizedSet(HashSet<String>())

    fun contains(id: String): Boolean = ids.contains(id)

    fun add(id: String) { ids.add(id) }

    fun addAll(collection: Collection<String>) { ids.addAll(collection) }
}
