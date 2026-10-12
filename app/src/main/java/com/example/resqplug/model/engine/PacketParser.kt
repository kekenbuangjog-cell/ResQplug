package com.example.resqplug.model.engine

import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.UserRole

/**
 * Pure, side-effect-free parser for inbound LoRa radio packets.
 *
 * Input wire format (from HardwareBridge serial): a single line shaped like
 *   [RX:RSSI:<rssi>|SNR:<snr>|DATA:[<TAG>:<ID>|<fields...>]]
 * Tags parsed: BCN (beacon), MSG (chat message), SOS (distress).
 *
 * Returns a sealed [ParsedPacket] for the caller (MeshEngine) to apply as
 * side effects, or null for anything that is not a parseable RX packet.
 */
sealed class ParsedPacket {
    data class Beacon(
        val id: String,
        val name: String,
        val role: UserRole,
        val hops: Int,
        val rssi: Int?
    ) : ParsedPacket()

    data class Message(
        val id: String,
        val senderId: String,
        val senderName: String,
        val priority: Priority,
        val hops: Int,
        val text: String,
        val rssi: Int?
    ) : ParsedPacket()

    data class Sos(
        val id: String,
        val citizenId: String,
        val citizenName: String,
        val hops: Int,
        val text: String,
        val rssi: Int?
    ) : ParsedPacket()
}

object PacketParser {

    fun parse(rawPacket: String): ParsedPacket? {
        if (!rawPacket.startsWith("[RX:")) return null

        var rssi: Int? = null
        val rssiMatch = Regex("""RSSI:(-?\d+)""").find(rawPacket)
        if (rssiMatch != null) {
            rssi = rssiMatch.groupValues[1].toIntOrNull()
        }

        val dataIndex = rawPacket.indexOf("DATA:")
        if (dataIndex < 0) return null
        val lastBracket = rawPacket.lastIndexOf(']')
        if (lastBracket <= dataIndex + 5) return null
        val payload = rawPacket.substring(dataIndex + 5, lastBracket).trim().removePrefix("[").removeSuffix("]")

        val parts = payload.split('|')
        if (parts.isEmpty()) return null

        val tagAndId = parts[0]
        val tag = tagAndId.substringBefore(':')
        val id = tagAndId.substringAfter(':')

        return when (tag) {
            "BCN" -> {
                // [BCN:ID|NAME|ROLE|HOPS]
                val name = if (parts.size > 1) parts[1] else id.takeLast(6).uppercase()
                val roleStr = if (parts.size > 2) parts[2] else "CITIZEN"
                val role = try { UserRole.valueOf(roleStr) } catch (e: Exception) { UserRole.CITIZEN }
                val hops = if (parts.size > 3) parts[3].toIntOrNull() ?: 1 else 1
                ParsedPacket.Beacon(id, name, role, hops, rssi)
            }
            "MSG" -> {
                // [MSG:ID|FROM_ID|FROM_NAME|PRIORITY|HOPS|TEXT]
                val senderId = if (parts.size > 1) parts[1] else ""
                val senderName = if (parts.size > 2) parts[2] else "Unknown"
                val prioStr = if (parts.size > 3) parts[3] else "STATUS"
                val priority = try { Priority.valueOf(prioStr) } catch (e: Exception) { Priority.STATUS }
                val hops = if (parts.size > 4) parts[4].toIntOrNull() ?: 1 else 1
                val text = if (parts.size > 5) parts.drop(5).joinToString("|") else ""
                ParsedPacket.Message(id, senderId, senderName, priority, hops, text, rssi)
            }
            "SOS" -> {
                // [SOS:ID|CITIZEN_ID|CITIZEN_NAME|HOPS|TEXT]
                val citizenId = if (parts.size > 1) parts[1] else ""
                val citizenName = if (parts.size > 2) parts[2] else "Evacuee in Distress"
                val hops = if (parts.size > 3) parts[3].toIntOrNull() ?: 1 else 1
                val text = if (parts.size > 4) parts.drop(4).joinToString("|") else ""
                ParsedPacket.Sos(id, citizenId, citizenName, hops, text, rssi)
            }
            else -> null
        }
    }
}
