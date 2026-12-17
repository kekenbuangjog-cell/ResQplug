package com.example.resqplug.model.proximity

import com.example.resqplug.model.data.IdFormat

/**
 * The tiny Bluetooth Low Energy message a phone with an active SOS broadcasts, so a rescuer's
 * phone can find it in the last few metres. It carries only the short ID (see [IdFormat]).
 *
 *   2 bytes "RQ" (marks it as a ResQPlug beacon) + 6 ASCII characters of the short ID.
 */
object BeaconPayload {

    /** Bluetooth company id 0xFFFF is reserved for internal / testing use. */
    const val COMPANY_ID = 0xFFFF

    private const val ID_LENGTH = 6

    /** The 8 bytes to broadcast (and to filter on when searching) for [nodeId]. */
    fun encode(nodeId: String?): ByteArray {
        val short = IdFormat.short(nodeId).padEnd(ID_LENGTH, '_').take(ID_LENGTH)
        return byteArrayOf('R'.code.toByte(), 'Q'.code.toByte()) + short.toByteArray(Charsets.US_ASCII)
    }

    /** The short ID inside a received beacon, or null if the bytes are not a ResQPlug beacon. */
    fun decode(bytes: ByteArray?): String? {
        if (bytes == null || bytes.size < 2 + ID_LENGTH) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'Q'.code.toByte()) return null
        return String(bytes, 2, ID_LENGTH, Charsets.US_ASCII).trimEnd('_')
    }
}
