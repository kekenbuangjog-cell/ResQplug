package com.example.resqplug.model.engine

import com.example.resqplug.model.data.AckKind
import com.example.resqplug.model.data.MarkerKind
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.UserRole

/**
 * Pure, side-effect-free parser for inbound LoRa radio packets.
 *
 * Input wire format (from HardwareBridge serial): a single line shaped like
 *   [RX:RSSI:<rssi>|SNR:<snr>|DATA:[<TAG>:<ID>|<fields...>]]
 * Tags parsed: BCN (beacon), MSG (chat message), SOS (distress, optionally with GPS lat/lon),
 * ACK (receipt / dispatch / resolve update for an SOS incident).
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
        val rssi: Int?,
        val latitude: Double? = null,
        val longitude: Double? = null,
        val altitude: Double? = null
    ) : ParsedPacket()

    /** A dispatched rescuer's live position, addressed to the citizen they are rescuing. */
    data class RescuerLoc(
        val id: String,
        val incidentId: String,
        val responderName: String,
        val latitude: Double,
        val longitude: Double,
        val hops: Int,
        val rssi: Int?,
        val altitude: Double? = null,
        /** The rescuer's own node id, so the citizen can see who is coming. */
        val responderId: String? = null
    ) : ParsedPacket()

    /** A rescuer's phone saying where it is (so other rescuers can see the team on the radar). */
    data class Team(
        val id: String,
        val nodeId: String,
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val hops: Int,
        val rssi: Int?
    ) : ParsedPacket()

    /** An evacuation point or an "I'm safe" report, with the sender's position. */
    data class Marker(
        val id: String,
        val nodeId: String,
        val name: String,
        val kind: MarkerKind,
        val latitude: Double,
        val longitude: Double,
        val hops: Int,
        val label: String,
        val rssi: Int?
    ) : ParsedPacket()

    /** A responder (or the citizen) acknowledging / updating an SOS incident. */
    data class Ack(
        val id: String,
        val incidentId: String,
        val kind: AckKind,
        val responderName: String,
        val hops: Int,
        val rssi: Int?,
        /** The sender's own node id (the responder, or the citizen if they cancelled). */
        val responderId: String? = null
    ) : ParsedPacket()
}

/** Optional altitude field in a packet: "z" + metres, e.g. z12.5 or z-3. */
private val ALT_FIELD = Regex("z-?\\d+(\\.\\d+)?")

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
                // [SOS:ID|CITIZEN_ID|CITIZEN_NAME|HOPS|LAT|LON|zALT|TEXT] (GPS pin + altitude)
                // [SOS:ID|CITIZEN_ID|CITIZEN_NAME|HOPS|LAT|LON|TEXT]   (GPS pin, no altitude)
                // [SOS:ID|CITIZEN_ID|CITIZEN_NAME|HOPS|TEXT]           (legacy / no GPS fix)
                val citizenId = if (parts.size > 1) parts[1] else ""
                val citizenName = if (parts.size > 2) parts[2] else "Evacuee in Distress"
                val hops = if (parts.size > 3) parts[3].toIntOrNull() ?: 1 else 1

                var lat: Double? = null
                var lon: Double? = null
                var alt: Double? = null
                var textStart = 4
                if (parts.size >= 7) {
                    val la = parts[4].toDoubleOrNull()
                    val lo = parts[5].toDoubleOrNull()
                    if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) {
                        lat = la
                        lon = lo
                        textStart = 6
                        // Optional altitude field "z12.5", present only when the phone reported one.
                        if (parts.size >= 8 && ALT_FIELD.matches(parts[6])) {
                            alt = parts[6].substring(1).toDoubleOrNull()
                            textStart = 7
                        }
                    }
                }
                val text = if (parts.size > textStart) parts.drop(textStart).joinToString("|") else ""
                ParsedPacket.Sos(id, citizenId, citizenName, hops, text, rssi, lat, lon, alt)
            }
            "RLC" -> {
                // [RLC:LOC_ID|INCIDENT_ID|RESPONDER_NAME|LAT|LON|HOPS|zALT|nNODEID]  (z.. and n.. optional)
                if (parts.size < 5) return null
                val lat = parts[3].toDoubleOrNull() ?: return null
                val lon = parts[4].toDoubleOrNull() ?: return null
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                val hops = if (parts.size > 5) parts[5].toIntOrNull() ?: 1 else 1
                var alt: Double? = null
                var responderId: String? = null
                for (i in 6 until parts.size) {
                    val f = parts[i]
                    if (ALT_FIELD.matches(f)) alt = f.substring(1).toDoubleOrNull()
                    else if (f.length > 1 && f[0] == 'n') responderId = f.substring(1)
                }
                ParsedPacket.RescuerLoc(id, parts[1], parts[2], lat, lon, hops, rssi, alt, responderId)
            }
            "TEAM" -> {
                // [TEAM:ID|NODE_ID|NAME|LAT|LON|HOPS]
                if (parts.size < 5) return null
                val lat = parts[3].toDoubleOrNull() ?: return null
                val lon = parts[4].toDoubleOrNull() ?: return null
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                val hops = if (parts.size > 5) parts[5].toIntOrNull() ?: 1 else 1
                ParsedPacket.Team(id, parts[1], parts[2], lat, lon, hops, rssi)
            }
            "MRK" -> {
                // [MRK:ID|NODE_ID|NAME|KIND|LAT|LON|HOPS|LABEL]   KIND = EVAC or STATUS
                if (parts.size < 6) return null
                val kind = try { MarkerKind.valueOf(parts[3]) } catch (e: Exception) { return null }
                if (kind == MarkerKind.RESPONDER) return null // responders use TEAM, not MRK
                val lat = parts[4].toDoubleOrNull() ?: return null
                val lon = parts[5].toDoubleOrNull() ?: return null
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                val hops = if (parts.size > 6) parts[6].toIntOrNull() ?: 1 else 1
                val label = if (parts.size > 7) parts.drop(7).joinToString("|") else ""
                ParsedPacket.Marker(id, parts[1], parts[2], kind, lat, lon, hops, label, rssi)
            }
            "ACK" -> {
                // [ACK:ACK_ID|INCIDENT_ID|KIND|RESPONDER_NAME|HOPS|nNODEID]   (nNODEID optional)
                if (parts.size < 3) return null
                val kind = try { AckKind.valueOf(parts[2]) } catch (e: Exception) { return null }
                val responder = if (parts.size > 3) parts[3] else "Responder"
                val hops = if (parts.size > 4) parts[4].toIntOrNull() ?: 1 else 1
                val senderId = if (parts.size > 5 && parts[5].length > 1 && parts[5][0] == 'n') parts[5].substring(1) else null
                ParsedPacket.Ack(id, parts[1], kind, responder, hops, rssi, senderId)
            }
            else -> null
        }
    }
}
