package com.example.resqplug.model.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for SeenCache - the message deduplication set.
 * Guards against the "same message shown twice" regression class
 * (radio packet + Firestore copy arriving for the same message id).
 */
class SeenCacheTest {

    @Test
    fun `added id is reported as seen`() {
        val cache = SeenCache()
        cache.add("msg_1")
        assertTrue(cache.contains("msg_1"))
    }

    @Test
    fun `never added id is not seen`() {
        val cache = SeenCache()
        assertFalse(cache.contains("msg_999"))
    }

    @Test
    fun `duplicate add stays seen and does not crash`() {
        val cache = SeenCache()
        cache.add("msg_1")
        cache.add("msg_1")
        assertTrue(cache.contains("msg_1"))
    }

    @Test
    fun `addAll marks every id as seen`() {
        val cache = SeenCache()
        cache.addAll(listOf("a", "b", "c"))
        assertTrue(cache.contains("a"))
        assertTrue(cache.contains("b"))
        assertTrue(cache.contains("c"))
        assertFalse(cache.contains("d"))
    }

    @Test
    fun `unrelated ids do not leak into each other`() {
        val cache = SeenCache()
        cache.add("msg_1")
        assertFalse(cache.contains("msg_10"))
        assertFalse(cache.contains("msg_1X"))
    }
}
