package com.example.resqplug.model.proximity

/**
 * Turns Bluetooth signal strength (RSSI, in dBm) into "how close is the other phone".
 *
 * Signal strength is only a rough guide: walls, rubble, bodies and different phone models all
 * change it. So this reports bands and a warmer / colder trend instead of exact metres.
 */
object ProximityMath {

    enum class Band(val label: String) {
        VERY_CLOSE("Very close: within about 2 m"),
        CLOSE("Close: about 3 to 5 m"),
        NEAR("Near: about 5 to 10 m"),
        FAR("Far: about 10 to 20 m"),
        VERY_FAR("Weak signal: 20 m or more")
    }

    enum class Trend { WARMER, COLDER, STEADY }

    /** 0 (barely audible) .. 100 (right next to it). */
    fun level(rssi: Double): Int = ((rssi + 95.0) / 50.0 * 100.0).coerceIn(0.0, 100.0).toInt()

    fun band(rssi: Double): Band = when {
        rssi >= -55.0 -> Band.VERY_CLOSE
        rssi >= -65.0 -> Band.CLOSE
        rssi >= -75.0 -> Band.NEAR
        rssi >= -85.0 -> Band.FAR
        else -> Band.VERY_FAR
    }

    /** Time between pulses: 1.5 s when far, down to 0.25 s when very close. */
    fun pulseIntervalMs(level: Int): Long = (1500.0 - level.coerceIn(0, 100) / 100.0 * 1250.0).toLong()

    /**
     * Smooths the jumpy signal: the median of the last 5 readings, then a gentle moving average.
     */
    class Smoother {
        private val recent = mutableListOf<Int>()
        private var ema: Double? = null

        fun add(rssi: Int): Double {
            recent.add(rssi)
            if (recent.size > 5) recent.removeAt(0)
            val sorted = recent.sorted()
            val median = sorted[sorted.size / 2].toDouble()
            val prev = ema
            val next = if (prev == null) median else prev + 0.35 * (median - prev)
            ema = next
            return next
        }

        fun reset() {
            recent.clear()
            ema = null
        }
    }

    /**
     * Compares the last 3 seconds with the 3 seconds before that. [history] is (time ms, smoothed rssi).
     * A change of 3 dB or more counts as warmer / colder.
     */
    fun trend(history: List<Pair<Long, Double>>, nowMs: Long): Trend {
        val recent = history.filter { nowMs - it.first <= 3_000L }.map { it.second }
        val before = history.filter { nowMs - it.first in 3_001L..6_000L }.map { it.second }
        if (recent.size < 2 || before.size < 2) return Trend.STEADY
        val diff = recent.average() - before.average()
        return when {
            diff >= 3.0 -> Trend.WARMER
            diff <= -3.0 -> Trend.COLDER
            else -> Trend.STEADY
        }
    }
}
