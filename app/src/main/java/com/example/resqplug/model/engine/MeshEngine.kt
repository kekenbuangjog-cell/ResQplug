package com.example.resqplug.model.engine
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.MeshNode
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.repository.DeviceRepository
import com.example.resqplug.model.repository.MessageRepository
import com.example.resqplug.model.repository.SosRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// SX1278 FIFO holds 128 bytes — longer radio packets silently corrupt on air (firmware format frozen).
private const val LORA_MAX_PACKET_BYTES = 120

class MeshEngine(private val onTick: () -> Unit) {

    private val db = FirebaseFirestore.getInstance()

    private val messages = mutableListOf<ChatMessage>()
    private val nodes = mutableListOf<MeshNode>()
    private val sosIncidents = mutableListOf<SosIncident>()

    // Local-first radio peer directory and message deduplication
    private val localLoraNodes = ConcurrentHashMap<String, MeshNode>()
    // Dongle hardware beacons ([BCN:POD-*|ResQPlug-POD-*|...]) are NOT users — captured here
    // and merged into their paired phone's node in rebuildMergedNodes() instead of shown separately.
    private val localDongleBeacons = ConcurrentHashMap<String, MeshNode>()
    private val seenMessageIds = SeenCache()

    // Radio packets arrive on the Bluetooth reader thread; marshal to the main thread so all
    // mutations of `messages` (radio, Firestore listener, sendMessage) happen on one thread.
    private val mainHandler = Handler(Looper.getMainLooper())
    private val radioPacketListener: (String) -> Unit = { packet ->
        mainHandler.post { handleInboundRadioPacket(packet) }
    }

    private var devicesListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null
    private var sosListener: ListenerRegistration? = null
    private var bulletinListener: ListenerRegistration? = null
    private var silenceListener: ListenerRegistration? = null

    var isChannelSilenceActive: Boolean = false
        private set

    // Author, Content, Timestamp
    var latestCommunityBulletin: Triple<String, String, String>? = Triple(
        "Brgy. Disaster Desk",
        "All sectors: Monitoring emergency communication net. Stay safe and report critical status.",
        "JUST NOW"
    )
        private set

    var userNode = MeshNode(
        id = "local_user",
        name = "You",
        color = Color.parseColor("#00FF88"),
        isOnline = true,
        hops = 0,
        isYou = true
    )

    fun setUserNodeId(nodeId: String) {
        if (nodeId.isNotEmpty()) {
            userNode = userNode.copy(id = nodeId)
            onTick()
        }
    }

    fun setUserName(name: String) {
        if (name.isNotEmpty()) {
            userNode.name = name
            onTick()
        }
    }

    fun setUserRole(role: UserRole) {
        userNode.role = role
        onTick()
    }

    fun start(nodeId: String, name: String, role: UserRole) {
        userNode = userNode.copy(id = nodeId)
        if (name.isNotEmpty()) userNode.name = name
        userNode.role = role

        stop() // Clean up existing listeners if re-starting

        HardwareBridge.addPacketListener(radioPacketListener)
        listenToActiveDevices()
        listenToMeshMessages()
        listenToSosIncidents()
        listenToOfficialBulletin()
        listenToChannelSilence()
    }

    fun stop() {
        HardwareBridge.removePacketListener(radioPacketListener)
        devicesListener?.remove()
        devicesListener = null
        messagesListener?.remove()
        messagesListener = null
        sosListener?.remove()
        sosListener = null
        bulletinListener?.remove()
        bulletinListener = null
        silenceListener?.remove()
        silenceListener = null
    }

    fun tick() {
        // Pure event-driven network: No polling or unthrottled UI thread invalidations.
    }

    private var cachedDeviceDocuments = listOf<com.google.firebase.firestore.DocumentSnapshot>()

    private fun listenToActiveDevices() {
        devicesListener = DeviceRepository.listenToActiveDevices(
            onSnapshot = { documents ->
                cachedDeviceDocuments = documents
                rebuildMergedNodes()
            },
            onError = { error ->
                Log.e("MeshEngine", "Active devices listener error", error)
            }
        )
    }

    fun recheckFreshness() {
        rebuildMergedNodes()
    }

    private fun rebuildMergedNodes() {
        val now = System.currentTimeMillis()
        val staleThresholdMs = 90_000L // 90 seconds timeout
        val peerMap = mutableMapOf<String, MeshNode>()

        // 1. Process Cloud Firestore snapshots first
        for (doc in cachedDeviceDocuments) {
            val docNodeId = doc.getString("nodeId") ?: doc.id
            val docName = doc.getString("userName") ?: docNodeId.takeLast(6).uppercase()
            val docRoleStr = doc.getString("role") ?: "CITIZEN"
            val docRole = try { UserRole.valueOf(docRoleStr) } catch (e: Exception) { UserRole.CITIZEN }
            val status = doc.getString("status") ?: "inactive"

            val lastSeenTs = doc.getTimestamp("last_seen")?.toDate()?.time
            val isStale = if (lastSeenTs != null) {
                (now - lastSeenTs) > staleThresholdMs
            } else {
                false
            }

            val isOnline = (status == "active") && !isStale
            val isSelf = (docNodeId == userNode.id)
            val color = getNodeColorForRole(docRole)

            if (isSelf) {
                if (docName.isNotEmpty() && docName != "UNKNOWN") {
                    userNode.name = docName
                }
                userNode.role = docRole
            } else {
                peerMap[docNodeId] = MeshNode(
                    id = docNodeId,
                    name = if (docName.isNotEmpty()) docName else docNodeId.takeLast(6).uppercase(),
                    color = color,
                    isOnline = isOnline,
                    hops = 1,
                    isYou = false,
                    role = docRole,
                    rssi = null,
                    transport = "CLOUD",
                    lastSeenMs = lastSeenTs ?: now
                )
            }
        }

        // 2. Overlay live LoRa peers (Local RF takes precedence for link metrics!)
        for ((nodeId, loraNode) in localLoraNodes) {
            if (nodeId == userNode.id) continue

            val isStale = (now - loraNode.lastSeenMs) > staleThresholdMs
            val online = !isStale

            val existingCloud = peerMap[nodeId]
            if (existingCloud != null) {
                peerMap[nodeId] = existingCloud.copy(
                    isOnline = online || existingCloud.isOnline,
                    hops = loraNode.hops,
                    rssi = loraNode.rssi,
                    transport = if (online && existingCloud.isOnline) "HYBRID" else if (online) "LORA" else "CLOUD",
                    lastSeenMs = maxOf(loraNode.lastSeenMs, existingCloud.lastSeenMs)
                )
            } else {
                peerMap[nodeId] = loraNode.copy(isOnline = online)
            }
        }

        // 3. Overlay paired-dongle beacons onto their owner phone (matched via the cloud's
        //    dongleId / connectedDongle fields). The dongle is transport, not a user: it must
        //    never appear as its own node. Unmatched dongles are dropped entirely.
        if (localDongleBeacons.isNotEmpty()) {
            val ownerByDongleId = mutableMapOf<String, String>()
            val ownerByDongleName = mutableMapOf<String, String>()
            for (doc in cachedDeviceDocuments) {
                val docNodeId = doc.getString("nodeId") ?: doc.id
                doc.getString("dongleId")?.takeIf { it.isNotEmpty() && !it.startsWith("NONE") }?.let {
                    ownerByDongleId[it] = docNodeId
                }
                doc.getString("connectedDongle")?.takeIf { it.isNotEmpty() && !it.startsWith("NONE") }?.let {
                    ownerByDongleName[it] = docNodeId
                }
            }

            for ((dongleKey, dongleNode) in localDongleBeacons) {
                val ownerId = ownerByDongleId[dongleKey]
                    ?: ownerByDongleName[dongleNode.name]
                    ?: continue // unknown owner: never render the dongle as its own node
                if (ownerId == userNode.id) continue // own dongle already represented by userNode

                val isStale = (now - dongleNode.lastSeenMs) > staleThresholdMs
                val online = !isStale
                val existing = peerMap[ownerId]
                if (existing != null && online) {
                    peerMap[ownerId] = existing.copy(
                        isOnline = true,
                        hops = dongleNode.hops,
                        rssi = dongleNode.rssi,
                        transport = if (existing.isOnline) "HYBRID" else "LORA",
                        lastSeenMs = maxOf(dongleNode.lastSeenMs, existing.lastSeenMs)
                    )
                }
            }
        }

        nodes.clear()
        nodes.addAll(peerMap.values)
        onTick()
    }

    private fun handleInboundRadioPacket(rawPacket: String) {
        try {
            val packet = PacketParser.parse(rawPacket) ?: return

            when (packet) {
                is ParsedPacket.Beacon -> {
                    if (packet.id != userNode.id && packet.id.isNotEmpty()) {
                        val node = MeshNode(
                            id = packet.id,
                            name = packet.name,
                            color = getNodeColorForRole(packet.role),
                            isOnline = true,
                            hops = packet.hops,
                            isYou = false,
                            role = packet.role,
                            rssi = packet.rssi,
                            transport = "LORA",
                            lastSeenMs = System.currentTimeMillis()
                        )
                        // Dongle = firmware beacon only: name is always "ResQPlug-<dongleId>"
                        // and its id is a POD-* hardware id, never a phone's RQP-NODE-* id.
                        // The id guard keeps a user who names themselves "ResQPlug-..." visible.
                        val isDongleBeacon = packet.name.startsWith("ResQPlug-", ignoreCase = true) &&
                            !packet.id.startsWith("RQP-NODE", ignoreCase = true)
                        if (isDongleBeacon) {
                            // Paired-dongle hardware beacon: park it for owner-merge, never a peer.
                            localDongleBeacons[packet.id] = node
                        } else {
                            localLoraNodes[packet.id] = node
                        }
                        rebuildMergedNodes()
                    }
                }
                is ParsedPacket.Message -> {
                    if (packet.senderId == userNode.id) return
                    if (seenMessageIds.contains(packet.id) || messages.any { it.id == packet.id }) return
                    seenMessageIds.add(packet.id)

                    val chatMsg = ChatMessage(
                        id = packet.id,
                        sender = packet.senderName,
                        text = packet.text,
                        priority = packet.priority,
                        isSent = false,
                        isSystem = false,
                        timestamp = getCurrentTime(),
                        nodeColor = getNodeColorForRole(UserRole.CITIZEN),
                        role = UserRole.CITIZEN,
                        senderId = packet.senderId,
                        channel = "BROADCAST",
                        recipientId = null,
                        recipientName = null
                    )
                    messages.add(chatMsg)

                    if (packet.senderId.isNotEmpty()) {
                        localLoraNodes[packet.senderId] = MeshNode(
                            id = packet.senderId,
                            name = packet.senderName,
                            color = getNodeColorForRole(UserRole.CITIZEN),
                            isOnline = true,
                            hops = packet.hops,
                            isYou = false,
                            role = UserRole.CITIZEN,
                            rssi = packet.rssi,
                            transport = "LORA",
                            lastSeenMs = System.currentTimeMillis()
                        )
                        rebuildMergedNodes()
                    } else {
                        onTick()
                    }
                }
                is ParsedPacket.Sos -> {
                    if (packet.citizenId == userNode.id) return
                    if (seenMessageIds.contains(packet.id) || messages.any { it.id == packet.id }) return
                    seenMessageIds.add(packet.id)

                    val incidentId = "sos_${packet.citizenId.ifEmpty { packet.id }}"
                    val incident = SosIncident(
                        id = incidentId,
                        citizenName = packet.citizenName,
                        distressMessage = packet.text,
                        timestamp = getCurrentTime(),
                        hops = packet.hops,
                        triageStatus = TriageStatus.OPEN,
                        dispatchedResponder = null
                    )
                    val existingIdx = sosIncidents.indexOfFirst { it.id == incidentId }
                    if (existingIdx >= 0) {
                        sosIncidents[existingIdx] = incident
                    } else {
                        sosIncidents.add(0, incident)
                    }

                    val chatMsg = ChatMessage(
                        id = packet.id,
                        sender = packet.citizenName,
                        text = "🚨 SOS DISTRESS: ${packet.text}",
                        priority = Priority.SOS,
                        isSent = false,
                        isSystem = false,
                        timestamp = getCurrentTime(),
                        nodeColor = Color.parseColor("#E74C3C"),
                        role = UserRole.CITIZEN,
                        senderId = packet.citizenId,
                        channel = "BROADCAST",
                        recipientId = null,
                        recipientName = null
                    )
                    messages.add(chatMsg)

                    if (packet.citizenId.isNotEmpty()) {
                        localLoraNodes[packet.citizenId] = MeshNode(
                            id = packet.citizenId,
                            name = packet.citizenName,
                            color = Color.parseColor("#E74C3C"),
                            isOnline = true,
                            hops = packet.hops,
                            isYou = false,
                            role = UserRole.CITIZEN,
                            rssi = packet.rssi,
                            transport = "LORA",
                            lastSeenMs = System.currentTimeMillis()
                        )
                        rebuildMergedNodes()
                    } else {
                        onTick()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MeshEngine", "Error handling inbound radio packet: $rawPacket", e)
        }
    }

    private fun listenToMeshMessages() {
        messagesListener = MessageRepository.listen(
            onSnapshot = { documents ->
                // Preserve original local arrival/send times: re-stamping with the server
                // clock on every snapshot shuffles sort order and makes the "bottom"
                // message change identity, which yanked the chat view to the bottom.
                val existingTimes = messages.associate { it.id to it.receivedAtMs }
                val msgList = mutableListOf<ChatMessage>()
                for (doc in documents) {
                    val msgId = doc.id
                    val senderId = doc.getString("senderId") ?: ""
                    val senderName = doc.getString("senderName") ?: "Unknown"
                    val senderRoleStr = doc.getString("senderRole") ?: "CITIZEN"
                    val senderRole = try { UserRole.valueOf(senderRoleStr) } catch (e: Exception) { UserRole.CITIZEN }
                    val text = doc.getString("text") ?: ""
                    val priorityStr = doc.getString("priority") ?: "STATUS"
                    val priority = try { Priority.valueOf(priorityStr) } catch (e: Exception) { Priority.STATUS }
                    val channel = doc.getString("channel") ?: "BROADCAST"
                    val recipientId = doc.getString("recipientId")
                    val recipientName = doc.getString("recipientName")
                    val isSystem = doc.getBoolean("isSystem") ?: false

                    val timestampStr = doc.getString("timeStr")
                        ?: doc.getTimestamp("createdAt")?.let { formatTimestamp(it) }
                        ?: "--:--"
                    val createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()

                    val isSent = (senderId == userNode.id || (senderId.isEmpty() && senderName.equals(userNode.name, ignoreCase = true)))

                    val color = getNodeColorForRole(senderRole)

                    msgList.add(
                        ChatMessage(
                            id = msgId,
                            sender = senderName,
                            text = text,
                            priority = priority,
                            isSent = isSent,
                            isSystem = isSystem,
                            timestamp = timestampStr,
                            nodeColor = color,
                            role = senderRole,
                            senderId = senderId,
                            channel = channel,
                            recipientId = recipientId,
                            recipientName = recipientName,
                            receivedAtMs = existingTimes[msgId] ?: createdAtMs
                        )
                    )
                }
                val firestoreIds = msgList.map { it.id }.toSet()
                seenMessageIds.addAll(firestoreIds)
                val localOnly = messages.filter { !firestoreIds.contains(it.id) }
                messages.clear()
                messages.addAll(msgList)
                messages.addAll(localOnly)
                messages.sortBy { it.receivedAtMs }
                onTick()
            },
            onError = { error ->
                Log.e("MeshEngine", "Mesh messages listener error", error)
            }
        )
    }

    private fun listenToSosIncidents() {
        sosListener = SosRepository.listen(
            onSnapshot = { documents ->
                val incidentList = mutableListOf<SosIncident>()
                for (doc in documents) {
                    val incidentId = doc.id
                    val citizenName = doc.getString("citizenName") ?: "Unknown Citizen"
                    val distressMessage = doc.getString("distressMessage") ?: "Emergency Distress Signal"
                    val timeStr = doc.getString("timestamp")
                        ?: doc.getTimestamp("createdAt")?.let { formatTimestamp(it) }
                        ?: "--:--"
                    val hops = doc.getLong("hops")?.toInt() ?: 1
                    val statusStr = doc.getString("triageStatus") ?: "OPEN"
                    val triageStatus = try { TriageStatus.valueOf(statusStr) } catch (e: Exception) { TriageStatus.OPEN }
                    val dispatchedResponder = doc.getString("dispatchedResponder")

                    incidentList.add(
                        SosIncident(
                            id = incidentId,
                            citizenName = citizenName,
                            distressMessage = distressMessage,
                            timestamp = timeStr,
                            hops = hops,
                            triageStatus = triageStatus,
                            dispatchedResponder = dispatchedResponder
                        )
                    )
                }

                sosIncidents.clear()
                sosIncidents.addAll(incidentList)
                onTick()
            },
            onError = { error ->
                Log.e("MeshEngine", "SOS incidents listener error", error)
            }
        )
    }

    private fun listenToOfficialBulletin() {
        bulletinListener = db.collection("official_bulletins")
            .document("latest")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("MeshEngine", "Official bulletin listener error", error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val author = snapshot.getString("author") ?: "Brgy. Disaster Desk"
                    val text = snapshot.getString("text") ?: "All sectors: Monitoring emergency channels."
                    val timeStr = snapshot.getString("timestamp") ?: "JUST NOW"
                    latestCommunityBulletin = Triple(author, text, timeStr)
                    onTick()
                }
            }
    }

    private fun listenToChannelSilence() {
        silenceListener = db.collection("system_config")
            .document("channel_silence")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("MeshEngine", "Channel silence listener error", error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    isChannelSilenceActive = snapshot.getBoolean("isActive") ?: false
                    onTick()
                }
            }
    }

    // Truncates on a code-point boundary so multi-byte emoji are never split mid-character.
    private fun truncateUtf8(s: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        if (s.toByteArray(Charsets.UTF_8).size <= maxBytes) return s
        val budget = if (maxBytes > 3) maxBytes - 3 else maxBytes
        val sb = StringBuilder()
        var used = 0
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            val b = String(Character.toChars(cp)).toByteArray(Charsets.UTF_8).size
            if (used + b > budget) break
            sb.appendCodePoint(cp)
            used += b
            i += Character.charCount(cp)
        }
        if (maxBytes > 3) sb.append('…')
        return sb.toString()
    }

    // Offline presence: each phone announces its own identity over LoRa so a paired
    // user is visible to others without internet and without sending a chat message.
    // Mirrors the firmware BCN format; receivers classify it as a real peer (RQP-NODE id).
    fun sendPresenceBeacon() {
        val id = userNode.id
        if (id.isEmpty() || id == "UNKNOWN") return
        val safeName = userNode.name.replace(Regex("[|\\[\\]]"), "").ifEmpty { "Node" }
        HardwareBridge.sendLoraPacket("[BCN:$id|$safeName|${userNode.role.name}|1]")
    }

    fun sendMessage(
        text: String,
        priority: Priority,
        channel: String = "BROADCAST",
        recipientId: String? = null,
        recipientName: String? = null
    ): ChatMessage {
        val senderDisplayName = if (userNode.name.isNotEmpty()) userNode.name else "You"
        // Packet-safe name only: '|', '[', ']' shift parsed fields on the receiving node and
        // break the firmware relay's hop-field surgery.
        val safeName = senderDisplayName.replace(Regex("[|\\[\\]]"), "").ifEmpty { "You" }
        val timeStr = getCurrentTime()
        val msgId = "msg_${System.currentTimeMillis()}_${userNode.id.takeLast(4)}"

        val localMsg = ChatMessage(
            id = msgId,
            sender = senderDisplayName,
            text = text,
            priority = priority,
            isSent = true,
            isSystem = false,
            timestamp = timeStr,
            nodeColor = userNode.color,
            role = userNode.role,
            senderId = userNode.id,
            channel = channel,
            recipientId = recipientId,
            recipientName = recipientName
        )

        // Optimistically add to local message list immediately
        seenMessageIds.add(msgId)
        messages.add(localMsg)
        onTick()

        // 0. Format and transmit over live LoRa radio via HardwareBridge.
        // Keep the packet within the 120-byte budget; the Firestore copy below keeps the full text.
        val prefix = if (priority == Priority.SOS) {
            "[SOS:$msgId|${userNode.id}|$safeName|1|"
        } else {
            "[MSG:$msgId|${userNode.id}|$safeName|${priority.name}|1|"
        }
        val maxTextBytes = LORA_MAX_PACKET_BYTES - prefix.toByteArray(Charsets.UTF_8).size - 1 // closing ']'
        val loraPacket = prefix + truncateUtf8(text, maxTextBytes) + "]"
        HardwareBridge.sendLoraPacket(loraPacket)

        // 1. Write to Firestore mesh_messages
        val messageDoc = hashMapOf(
            "messageId" to msgId,
            "senderId" to userNode.id,
            "senderName" to senderDisplayName,
            "senderRole" to userNode.role.name,
            "text" to text,
            "priority" to priority.name,
            "channel" to channel,
            "recipientId" to recipientId,
            "recipientName" to recipientName,
            "isSystem" to false,
            "timeStr" to timeStr,
            "createdAt" to FieldValue.serverTimestamp()
        )

        MessageRepository.write(msgId, messageDoc, "Failed to send mesh message")

        // 2. Track SOS Incidents in Firestore
        if (priority == Priority.SOS) {
            val incidentId = "sos_${userNode.id}"
            val incidentDoc = hashMapOf(
                "incidentId" to incidentId,
                "citizenNodeId" to userNode.id,
                "citizenName" to senderDisplayName,
                "distressMessage" to text,
                "timestamp" to timeStr,
                "hops" to 0,
                "triageStatus" to TriageStatus.OPEN.name,
                "dispatchedResponder" to null,
                "createdAt" to FieldValue.serverTimestamp()
            )

            SosRepository.writeIncident(incidentId, incidentDoc, "Failed to publish SOS incident")
        }

        // 3. Track Bulletin if posted via Commander
        if (priority == Priority.BULLETIN) {
            postOfficialBulletin(senderDisplayName, text)
        }

        return localMsg
    }

    fun triageIncident(incidentId: String, status: TriageStatus, responderName: String) {
        val targetIncident = sosIncidents.firstOrNull { it.id == incidentId }
        val victimName = targetIncident?.citizenName ?: "Citizen"

        // Update local incident
        targetIncident?.triageStatus = status
        targetIncident?.dispatchedResponder = if (status == TriageStatus.OPEN) null else responderName

        // 1. Update Firestore sos_incidents doc
        val updates = hashMapOf<String, Any?>(
            "triageStatus" to status.name,
            "dispatchedResponder" to (if (status == TriageStatus.OPEN) null else responderName),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        SosRepository.writeIncident(incidentId, updates, "Failed to update SOS triage in Firestore")

        // 2. Broadcast ACK message over mesh
        val ackText = when (status) {
            TriageStatus.DISPATCHED -> "[DISPATCH ACK: $responderName is EN ROUTE to $victimName]"
            TriageStatus.RESOLVED -> "[RESOLVED: $victimName's emergency resolved by $responderName]"
            TriageStatus.OPEN -> "[RE-OPENED: $victimName's distress status reset to OPEN]"
        }

        val ackMsgId = "ack_${System.currentTimeMillis()}"
        val ackDoc = hashMapOf(
            "messageId" to ackMsgId,
            "senderId" to userNode.id,
            "senderName" to responderName,
            "senderRole" to UserRole.RESPONDER.name,
            "text" to ackText,
            "priority" to Priority.EVAC.name,
            "channel" to "BROADCAST",
            "isSystem" to true,
            "timeStr" to getCurrentTime(),
            "createdAt" to FieldValue.serverTimestamp()
        )

        MessageRepository.write(ackMsgId, ackDoc, "Failed to broadcast ACK message")

        onTick()
    }

    fun toggleChannelSilence(): Boolean {
        isChannelSilenceActive = !isChannelSilenceActive
        val newSilenceState = isChannelSilenceActive

        // 1. Update Firestore system_config/channel_silence
        val configDoc = hashMapOf(
            "isActive" to newSilenceState,
            "activatedBy" to userNode.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("system_config").document("channel_silence")
            .set(configDoc, SetOptions.merge())
            .addOnFailureListener { Log.e("MeshEngine", "Failed to toggle silence in Firestore", it) }

        // 2. Broadcast system message
        val silenceText = if (newSilenceState) {
            "[COMMANDER OVERRIDE: MESH SILENCE ACTIVATED. EMERGENCY TRAFFIC ONLY (SOS / EVAC)]"
        } else {
            "[COMMANDER OVERRIDE: MESH SILENCE DEACTIVATED. ROUTINE TRAFFIC RESUMED]"
        }

        val silenceMsgId = "silence_${System.currentTimeMillis()}"
        val silenceDoc = hashMapOf(
            "messageId" to silenceMsgId,
            "senderId" to userNode.id,
            "senderName" to "COMMAND OVERRIDE",
            "senderRole" to UserRole.COMMANDER.name,
            "text" to silenceText,
            "priority" to Priority.EVAC.name,
            "channel" to "BROADCAST",
            "isSystem" to true,
            "timeStr" to getCurrentTime(),
            "createdAt" to FieldValue.serverTimestamp()
        )

        MessageRepository.write(silenceMsgId, silenceDoc, "Failed to broadcast silence message")

        onTick()
        return isChannelSilenceActive
    }

    fun broadcastEvacuationOrder(commanderName: String) {
        val evacText = "🚨 MANDATORY EVACUATION ORDER: All high-risk sectors proceed to Banilad Gym immediately. Flooding imminent."
        postOfficialBulletin(commanderName, evacText)
    }

    fun postOfficialBulletin(author: String, text: String) {
        val timeStr = getCurrentTime()
        latestCommunityBulletin = Triple(author, text, timeStr)

        // 1. Write to official_bulletins/latest
        val bulletinDoc = hashMapOf(
            "author" to author,
            "text" to text,
            "timestamp" to timeStr,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("official_bulletins").document("latest")
            .set(bulletinDoc, SetOptions.merge())
            .addOnFailureListener { Log.e("MeshEngine", "Failed to post official bulletin", it) }

        // 2. Broadcast to mesh_messages
        val msgId = "bulletin_${System.currentTimeMillis()}"
        val messageDoc = hashMapOf(
            "messageId" to msgId,
            "senderId" to userNode.id,
            "senderName" to author,
            "senderRole" to UserRole.COMMANDER.name,
            "text" to text,
            "priority" to Priority.BULLETIN.name,
            "channel" to "BROADCAST",
            "isSystem" to false,
            "timeStr" to timeStr,
            "createdAt" to FieldValue.serverTimestamp()
        )

        MessageRepository.write(msgId, messageDoc, "Failed to broadcast bulletin message")

        onTick()
    }

    fun getSosIncidents(): List<SosIncident> = sosIncidents.toList()

    fun getOpenSosCount(): Int = sosIncidents.count { it.triageStatus != TriageStatus.RESOLVED }

    fun getMessages(): List<ChatMessage> = messages.toList()

    fun getAllActiveNodes(): List<MeshNode> {
        val list = mutableListOf<MeshNode>()
        list.add(userNode)
        list.addAll(nodes)
        return list
    }

    fun getNodes(): List<MeshNode> = nodes.toList()

    fun getNodeCount(): Int {
        val remoteOnline = nodes.count { it.isOnline }
        val localOnline = if (userNode.isOnline) 1 else 0
        return remoteOnline + localOnline
    }

    fun getLastMessageForNode(senderName: String): ChatMessage? {
        return messages.filter {
            it.sender.equals(senderName, ignoreCase = true) ||
            it.recipientName?.equals(senderName, ignoreCase = true) == true
        }.lastOrNull()
    }

    fun getLatestMessage(): ChatMessage? {
        return messages.filter { !it.isSystem && (it.channel == "BROADCAST" || it.recipientName.isNullOrEmpty()) }.lastOrNull()
            ?: messages.filter { !it.isSystem }.lastOrNull()
    }

    private fun getNodeColorForRole(role: UserRole): Int {
        return when (role) {
            UserRole.CITIZEN -> Color.parseColor("#3498DB") // Blue
            UserRole.RESPONDER -> Color.parseColor("#F39C12") // Amber
            UserRole.COMMANDER -> Color.parseColor("#E74C3C") // Red
        }
    }

    private fun getCurrentTime(): String {
        val cal = java.util.Calendar.getInstance()
        return "%02d:%02d".format(
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE)
        )
    }

    private fun formatTimestamp(timestamp: Timestamp): String {
        return try {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            sdf.format(timestamp.toDate())
        } catch (e: Exception) {
            getCurrentTime()
        }
    }
}
