package com.example.resqplug.model.engine

import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for PacketParser - the "ears" of the chat system.
 * Guards the F1-F5 garbling fixes, F8/F9 beacon formats, RSSI, and malformed-input safety.
 * SX1278 FIFO budget is 120 bytes (LORA_MAX_PACKET_BYTES in MeshEngine.kt).
 */
class PacketParserTest {

    // ---------- MSG (chat core) ----------

    @Test
    fun `MSG packet parses sender id name priority hops and text`() {
        val raw = "[RX:RSSI:-80 DATA:[MSG:msg_1|RQP-NODE-AAA|king|EVAC|1|hello there]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Message

        assertEquals("msg_1", p.id)
        assertEquals("RQP-NODE-AAA", p.senderId)
        assertEquals("king", p.senderName)
        assertEquals(Priority.EVAC, p.priority)
        assertEquals(1, p.hops)
        assertEquals("hello there", p.text)
        assertEquals(-80, p.rssi)
    }

    @Test
    fun `sanitized sender name round trips without field shift (F1-F5 regression)`() {
        // sendMessage strips |[] from names before building the packet.
        val safeName = "king".replace(Regex("[|\\[\\]]"), "")
        val raw = "[RX:DATA:[MSG:msg_2|RQP-NODE-AAA|$safeName|STATUS|1|hi]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Message

        assertEquals("king", p.senderName)
        assertEquals(Priority.STATUS, p.priority)
        assertEquals("hi", p.text)
    }

    @Test
    fun `unsanitized pipe in sender name demonstrably shifts fields (why sanitize exists)`() {
        // Without sanitization a name like "evil|name" eats the priority/hops/text slots.
        val raw = "[RX:DATA:[MSG:msg_3|RQP-NODE-AAA|evil|name|STATUS|1|hi]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Message

        assertEquals("evil", p.senderName)   // name split at the pipe
        assertEquals("1|hi", p.text)         // text swallowed the leftover fields
    }

    @Test
    fun `message text containing pipe is preserved intact`() {
        val raw = "[RX:DATA:[MSG:msg_4|RQP-NODE-AAA|king|STATUS|1|left|right]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Message
        assertEquals("left|right", p.text)
    }

    @Test
    fun `emoji and multibyte text survive parsing`() {
        val text = "SOS 🚨 rally at gate 🏁"
        val raw = "[RX:DATA:[MSG:msg_5|RQP-NODE-AAA|king|SOS|1|$text]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Message
        assertEquals(text, p.text)
    }

    // ---------- Byte budget (radio FIFO) ----------

    @Test
    fun `max length packet stays within 120 byte FIFO budget and parses`() {
        // Same formula as MeshEngine.sendMessage: prefix + text + closing ']' <= 120
        val prefix = "[MSG:msg_1234|RQP-NODE-8E549C|king|STATUS|1|"
        val budget = 120 - prefix.toByteArray(Charsets.UTF_8).size - 1
        val text = "A".repeat(budget)
        val packet = prefix + text + "]"

        assertTrue(
            "packet is ${packet.toByteArray(Charsets.UTF_8).size} bytes, must be <= 120",
            packet.toByteArray(Charsets.UTF_8).size <= 120
        )

        val p = PacketParser.parse("[RX:DATA:$packet]") as ParsedPacket.Message
        assertEquals(text, p.text)
    }

    // ---------- BCN (F8 dongle vs F9 phone presence) ----------

    @Test
    fun `dongle beacon parses with POD id and ResQPlug name (F8 input)`() {
        val raw = "[RX:RSSI:-91 DATA:[BCN:POD-40C86C|ResQPlug-POD-40C86C|CITIZEN|1]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Beacon

        assertEquals("POD-40C86C", p.id)
        assertEquals("ResQPlug-POD-40C86C", p.name)
        assertEquals(UserRole.CITIZEN, p.role)
        // MeshEngine isDongleBeacon rule: name starts with ResQPlug- AND id is NOT RQP-NODE
        assertTrue(p.name.startsWith("ResQPlug-"))
        assertTrue(!p.id.startsWith("RQP-NODE"))
    }

    @Test
    fun `phone presence beacon parses with RQP-NODE id (F9 input)`() {
        val raw = "[RX:RSSI:-77 DATA:[BCN:RQP-NODE-8E549C|king|COMMANDER|1]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Beacon

        assertEquals("RQP-NODE-8E549C", p.id)
        assertEquals("king", p.name)
        assertEquals(UserRole.COMMANDER, p.role)
        // Phone beacon must NOT match the dongle rule
        assertTrue(p.id.startsWith("RQP-NODE"))
    }

    @Test
    fun `beacon without name or role falls back to safe defaults`() {
        val p = PacketParser.parse("[RX:DATA:[BCN:POD-999999]]") as ParsedPacket.Beacon
        assertEquals("POD-999999", p.id)
        assertEquals("999999", p.name)      // id.takeLast(6).uppercase()
        assertEquals(UserRole.CITIZEN, p.role)
        assertEquals(1, p.hops)
    }

    // ---------- RSSI ----------

    @Test
    fun `negative RSSI is extracted from radio header`() {
        val p = PacketParser.parse("[RX:RSSI:-95 DATA:[MSG:m|RQP-NODE-A|king|STATUS|1|x]]") as ParsedPacket.Message
        assertEquals(-95, p.rssi)
    }

    @Test
    fun `missing RSSI yields null not crash`() {
        val p = PacketParser.parse("[RX:DATA:[MSG:m|RQP-NODE-A|king|STATUS|1|x]]") as ParsedPacket.Message
        assertNull(p.rssi)
    }

    // ---------- SOS ----------

    @Test
    fun `SOS packet parses citizen id name hops and text`() {
        val raw = "[RX:RSSI:-88 DATA:[SOS:sos_9|RQP-NODE-77|king|2|trapped at gate]]"
        val p = PacketParser.parse(raw) as ParsedPacket.Sos

        assertEquals("sos_9", p.id)
        assertEquals("RQP-NODE-77", p.citizenId)
        assertEquals("king", p.citizenName)
        assertEquals(2, p.hops)
        assertEquals("trapped at gate", p.text)
        assertEquals(-88, p.rssi)
    }

    // ---------- Malformed input safety ----------

    @Test
    fun `input without RX prefix returns null`() {
        assertNull(PacketParser.parse("[MSG:m|a|b|STATUS|1|x]"))
    }

    @Test
    fun `input without DATA section returns null`() {
        assertNull(PacketParser.parse("[RX:RSSI:-80 nothing here]"))
    }

    @Test
    fun `unknown packet tag returns null`() {
        assertNull(PacketParser.parse("[RX:DATA:[XYZ:m|a|b]]"))
    }

    @Test
    fun `invalid priority falls back to STATUS instead of crashing`() {
        val p = PacketParser.parse("[RX:DATA:[MSG:m|RQP-NODE-A|king|BOGUS|1|x]]") as ParsedPacket.Message
        assertEquals(Priority.STATUS, p.priority)
    }
}
