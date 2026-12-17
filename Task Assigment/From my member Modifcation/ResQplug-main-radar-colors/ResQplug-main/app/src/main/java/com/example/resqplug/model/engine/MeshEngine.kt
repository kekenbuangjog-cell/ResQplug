package com.example.resqplug.model.engine
import android.graphics.Color
import android.util.Log
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.data.ActiveSos
import com.example.resqplug.model.data.AckKind
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.MarkerKind
import com.example.resqplug.model.data.MeshNode
import com.example.resqplug.model.data.RadarMarker
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.SosPhase
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.location.LocationTracker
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

class MeshEngine(private val onTick: () -> Unit) {

    private val db = FirebaseFirestore.getInstance()

    private val messages = mutableListOf<ChatMessage>()
    private val nodes = mutableListOf<MeshNode>()
    private val sosIncidents = mutableListOf<SosIncident>()

    // Local-first radio peer directory and message deduplication
    private val localLoraNodes = ConcurrentHashMap<String, MeshNode>()
    private val seenMessageIds = SeenCache()
    private val radioPacketListener = { packet: String -> handleInboundRadioPacket(packet) }

    private var devicesListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null
    private var sosListener: ListenerRegistration? = null
    private var bulletinListener: ListenerRegistration? = null
    private var silenceListener: ListenerRegistration? = null

    var isChannelSilenceActive: Boolean = false
        private set

    // ---- The citizen's own live SOS (and a rescuer's position sharing) live in SosSession /
    //      RescuerShare: process-wide, so they keep working after this screen is gone. ----
    val activeSos: ActiveSos? get() = SosSession.active
    private val sessionListener: () -> Unit = { onTick() }

    // ---- Rescuer alerts: fired when a NEW SOS from someone else shows up ----
    /** Set by the Dashboard; called (on any thread) so it can vibrate / beep / notify. */
    var onNewSos: ((SosIncident) -> Unit)? = null
    private var sosFeedPrimed = false
    private val lastAlertMs = ConcurrentHashMap<String, Long>()

    /**
     * True at most once per incident per minute, so radio + internet copies of one SOS alert once.
     * Everyone on the mesh is alerted (responders AND the community), except the person who sent it.
     */
    private fun shouldAlert(incidentId: String): Boolean {
        if (incidentId == "sos_${userNode.id}") return false
        val now = System.currentTimeMillis()
        val last = lastAlertMs[incidentId]
        if (last != null && now - last < 60_000L) return false
        lastAlertMs[incidentId] = now
        return true
    }

    // Author, Content, Timestamp
    var latestCommunityBulletin: Triple<String, String, String>? = Triple(
        "Brgy. Disaster Desk",
        "All sectors: Monitoring emergency communication net. Stay safe and report critical status.",
        "Just now"
    )
        private set

    var userNode = MeshNode(
        id = "local_user",
        name = "You",
        color = Color.parseColor("#3FB950"),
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
        SosSession.addListener(sessionListener)
    }

    fun stop() {
        SosSession.removeListener(sessionListener)
        sosFeedPrimed = false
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
                        localLoraNodes[packet.id] = MeshNode(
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
                    val incidentId = "sos_${packet.citizenId.ifEmpty { packet.id }}"

                    if (seenMessageIds.contains(packet.id) || messages.any { it.id == packet.id }) {
                        // Re-send of an SOS we already have: no new chat entry, just refresh the GPS pin.
                        if (packet.latitude != null && packet.longitude != null) {
                            val idx = sosIncidents.indexOfFirst { it.id == incidentId }
                            if (idx >= 0) {
                                sosIncidents[idx] = sosIncidents[idx].copy(
                                    latitude = packet.latitude,
                                    longitude = packet.longitude,
                                    altitudeM = packet.altitude ?: sosIncidents[idx].altitudeM,
                                    locationUpdatedMs = System.currentTimeMillis()
                                )
                                onTick()
                            }
                        }
                        return
                    }
                    seenMessageIds.add(packet.id)

                    val incident = SosIncident(
                        id = incidentId,
                        citizenName = packet.citizenName,
                        distressMessage = packet.text,
                        timestamp = getCurrentTime(),
                        hops = packet.hops,
                        triageStatus = TriageStatus.OPEN,
                        dispatchedResponder = null,
                        latitude = packet.latitude,
                        longitude = packet.longitude,
                        altitudeM = packet.altitude,
                        locationUpdatedMs = if (packet.latitude != null) System.currentTimeMillis() else null
                    )
                    val existingIdx = sosIncidents.indexOfFirst { it.id == incidentId }
                    if (existingIdx >= 0) {
                        // A repeat SOS without a GPS fix must not erase the earlier pin.
                        val old = sosIncidents[existingIdx]
                        sosIncidents[existingIdx] = incident.copy(
                            latitude = incident.latitude ?: old.latitude,
                            longitude = incident.longitude ?: old.longitude,
                            altitudeM = incident.altitudeM ?: old.altitudeM,
                            locationUpdatedMs = incident.locationUpdatedMs ?: old.locationUpdatedMs
                        )
                    } else {
                        sosIncidents.add(0, incident)
                    }

                    val chatMsg = ChatMessage(
                        id = packet.id,
                        sender = packet.citizenName,
                        text = "SOS: ${packet.text}",
                        priority = Priority.SOS,
                        isSent = false,
                        isSystem = false,
                        timestamp = getCurrentTime(),
                        nodeColor = Color.parseColor("#E5383B"),
                        role = UserRole.CITIZEN,
                        senderId = packet.citizenId,
                        channel = "BROADCAST",
                        recipientId = null,
                        recipientName = null
                    )
                    messages.add(chatMsg)

                    // Only a responder's phone confirms to the citizen that help has their SOS.
                    if (userNode.role == UserRole.RESPONDER || userNode.role == UserRole.COMMANDER) {
                        sendAck(incidentId, AckKind.RECEIVED, userNode.name.ifEmpty { "Responder" })
                    }
                    // Pop-up for everyone who hears it: rescuers and the community.
                    if (shouldAlert(incidentId)) {
                        sosIncidents.firstOrNull { it.id == incidentId }?.let { onNewSos?.invoke(it) }
                    }

                    if (packet.citizenId.isNotEmpty()) {
                        localLoraNodes[packet.citizenId] = MeshNode(
                            id = packet.citizenId,
                            name = packet.citizenName,
                            color = Color.parseColor("#E5383B"),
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
                is ParsedPacket.Ack -> handleAck(packet)
                is ParsedPacket.RescuerLoc -> handleRescuerLoc(packet)
                is ParsedPacket.Team -> handleTeam(packet)
                is ParsedPacket.Marker -> handleMarker(packet)
            }
        } catch (e: Exception) {
            Log.e("MeshEngine", "Error handling inbound radio packet: $rawPacket", e)
        }
    }

    private fun listenToMeshMessages() {
        messagesListener = MessageRepository.listen(
            onSnapshot = { documents ->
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
                            recipientName = recipientName
                        )
                    )
                }
                val firestoreIds = msgList.map { it.id }.toSet()
                seenMessageIds.addAll(firestoreIds)
                val localOnly = messages.filter { !firestoreIds.contains(it.id) }
                messages.clear()
                messages.addAll(msgList)
                messages.addAll(localOnly)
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
                    val dispatchedResponderId = doc.getString("dispatchedResponderId")
                    val latitude = doc.getDouble("latitude")
                    val longitude = doc.getDouble("longitude")
                    val altitudeM = doc.getDouble("altitudeM")
                    val pinTimeMs = doc.getTimestamp("locationUpdatedAt")?.toDate()?.time
                        ?: doc.getTimestamp("createdAt")?.toDate()?.time

                    // Internet path for "where is my rescuer": the dispatched responder writes
                    // their position into the incident document.
                    if (incidentId == "sos_${userNode.id}" && triageStatus == TriageStatus.DISPATCHED) {
                        val rLat = doc.getDouble("responderLat")
                        val rLon = doc.getDouble("responderLon")
                        if (rLat != null && rLon != null && activeSos?.isLive == true) {
                            RescuerTrack.update(
                                RescuerLocation(
                                    incidentId, dispatchedResponder ?: "Rescuer", rLat, rLon,
                                    doc.getTimestamp("responderLocUpdatedAt")?.toDate()?.time
                                        ?: System.currentTimeMillis(),
                                    doc.getDouble("responderAlt"),
                                    dispatchedResponderId
                                )
                            )
                        }
                    }
                    // A resolved incident ends any sharing this device was doing for it.
                    if (triageStatus == TriageStatus.RESOLVED) RescuerShare.stop(incidentId)

                    incidentList.add(
                        SosIncident(
                            id = incidentId,
                            citizenName = citizenName,
                            distressMessage = distressMessage,
                            timestamp = timeStr,
                            hops = hops,
                            triageStatus = triageStatus,
                            dispatchedResponder = dispatchedResponder,
                            dispatchedResponderId = dispatchedResponderId,
                            latitude = latitude,
                            longitude = longitude,
                            altitudeM = altitudeM,
                            locationUpdatedMs = if (latitude != null) pinTimeMs else null
                        )
                    )
                }

                val knownIds = sosIncidents.map { it.id }.toSet()
                sosIncidents.clear()
                sosIncidents.addAll(incidentList)
                syncActiveSosFromIncidents()

                // The first snapshot is just existing history; only later arrivals are "new".
                if (sosFeedPrimed) {
                    for (inc in incidentList) {
                        if (inc.id !in knownIds && inc.triageStatus == TriageStatus.OPEN && shouldAlert(inc.id)) {
                            onNewSos?.invoke(inc)
                        }
                    }
                }
                sosFeedPrimed = true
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
                    val timeStr = snapshot.getString("timestamp") ?: "Just now"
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

    fun sendMessage(
        text: String,
        priority: Priority,
        channel: String = "BROADCAST",
        recipientId: String? = null,
        recipientName: String? = null
    ): ChatMessage {
        val senderDisplayName = if (userNode.name.isNotEmpty()) userNode.name else "You"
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

        // 0. Format and transmit over live LoRa radio via HardwareBridge
        // SOS carries the sender's GPS pin (if the phone has a fix) so rescuers can navigate to it.
        val sosFix = if (priority == Priority.SOS) LocationTracker.currentFix() else null
        val loraPacket = if (priority == Priority.SOS) {
            SosSession.buildSosPacket(msgId, userNode.id, senderDisplayName, text, sosFix)
        } else {
            "[MSG:$msgId|${userNode.id}|$senderDisplayName|${priority.name}|1|$text]"
        }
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
            val incidentDoc = hashMapOf<String, Any?>(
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
            if (sosFix != null) {
                incidentDoc["latitude"] = sosFix.latitude
                incidentDoc["longitude"] = sosFix.longitude
                incidentDoc["locationAccuracyM"] = sosFix.accuracyM.toDouble()
                sosFix.altitudeM?.let { incidentDoc["altitudeM"] = it }
            }

            SosRepository.writeIncident(incidentId, incidentDoc, "Failed to publish SOS incident")

            // Start the delivery-confirmation session: re-send until a responder confirms.
            // A previous session may have left this incident RESOLVED; start clean.
            sosIncidents.firstOrNull { it.id == incidentId }?.let {
                it.triageStatus = TriageStatus.OPEN
                it.dispatchedResponder = null
            }
            SosSession.begin(msgId, userNode.id, senderDisplayName, text, sosFix != null)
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
        targetIncident?.dispatchedResponderId = if (status == TriageStatus.OPEN) null else userNode.id

        // 1. Update Firestore sos_incidents doc
        val updates = hashMapOf<String, Any?>(
            "triageStatus" to status.name,
            "dispatchedResponder" to (if (status == TriageStatus.OPEN) null else responderName),
            "dispatchedResponderId" to (if (status == TriageStatus.OPEN) null else userNode.id),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        SosRepository.writeIncident(incidentId, updates, "Failed to update SOS triage in Firestore")

        // 2. Broadcast ACK message over mesh
        val ackText = when (status) {
            TriageStatus.DISPATCHED -> "$responderName is on the way to $victimName"
            TriageStatus.RESOLVED -> "$victimName's emergency was resolved by $responderName"
            TriageStatus.OPEN -> "$victimName's emergency was re-opened"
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

        // Once dispatched, keep the citizen informed of where the rescuer is.
        when (status) {
            TriageStatus.DISPATCHED -> RescuerShare.start(incidentId, responderName, userNode.id)
            TriageStatus.RESOLVED, TriageStatus.OPEN -> RescuerShare.stop(incidentId)
        }

        // 3. Structured ACK over LoRa so the citizen's phone (and every other
        //    responder's triage board) updates even with no internet.
        val kind = when (status) {
            TriageStatus.DISPATCHED -> AckKind.DISPATCHED
            TriageStatus.RESOLVED -> AckKind.RESOLVED
            TriageStatus.OPEN -> AckKind.OPEN
        }
        sendAck(incidentId, kind, responderName)

        onTick()
    }

    // region SOS delivery + rescuer position: thin glue to SosSession / RescuerShare

    private fun sendAck(incidentId: String, kind: AckKind, responderName: String) {
        val ackId = "ack_${System.currentTimeMillis()}_${userNode.id.takeLast(4)}"
        seenMessageIds.add(ackId)
        val safeName = responderName.replace("|", " ").replace("]", " ").replace("[", " ")
        HardwareBridge.sendLoraPacket("[ACK:$ackId|$incidentId|${kind.name}|$safeName|1|n${userNode.id}]")
    }

    fun isSosActive(): Boolean = SosSession.isLive()

    /** An ACK arrived over LoRa. */
    private fun handleAck(ack: ParsedPacket.Ack) {
        if (seenMessageIds.contains(ack.id)) return
        seenMessageIds.add(ack.id)

        val isMine = ack.incidentId == "sos_${userNode.id}"
        val selfCancel = ack.responderName == SosSession.SELF_SAFE_NAME
        if (ack.kind == AckKind.RESOLVED || ack.kind == AckKind.OPEN) RescuerShare.stop(ack.incidentId)

        // Keep every device's triage board in sync, not just the ones with internet.
        val incident = sosIncidents.firstOrNull { it.id == ack.incidentId }
        if (incident != null) {
            when (ack.kind) {
                AckKind.DISPATCHED -> {
                    incident.triageStatus = TriageStatus.DISPATCHED
                    incident.dispatchedResponder = ack.responderName
                    incident.dispatchedResponderId = ack.responderId
                }
                AckKind.RESOLVED -> {
                    incident.triageStatus = TriageStatus.RESOLVED
                    incident.dispatchedResponder =
                        if (selfCancel) SosSession.SELF_SAFE_LABEL else ack.responderName
                }
                AckKind.OPEN -> {
                    incident.triageStatus = TriageStatus.OPEN
                    incident.dispatchedResponder = null
                    incident.dispatchedResponderId = null
                }
                AckKind.RECEIVED -> Unit
            }
        }

        if (isMine && !selfCancel) SosSession.onAck(ack.incidentId, ack.kind, ack.responderName, ack.responderId)
        onTick()
    }

    /** Internet path: the Firestore incident changed (e.g. a responder dispatched). */
    private fun syncActiveSosFromIncidents() {
        val s = activeSos ?: return
        val incident = sosIncidents.firstOrNull { it.id == s.incidentId } ?: return
        SosSession.onIncidentStatus(incident.triageStatus, incident.dispatchedResponder, incident.dispatchedResponderId)
    }

    /** "I'm safe": tells every responder to stand down. */
    fun cancelActiveSos() {
        val s = activeSos ?: return
        SosSession.cancel()
        sosIncidents.firstOrNull { it.id == s.incidentId }?.let {
            it.triageStatus = TriageStatus.RESOLVED
            it.dispatchedResponder = SosSession.SELF_SAFE_LABEL
        }
        onTick()
    }

    /** Clears the finished-rescue banner. */
    fun dismissSosStatus() = SosSession.dismiss()

    /** Citizen side: a rescuer's position packet arrived over LoRa. */
    private fun handleRescuerLoc(p: ParsedPacket.RescuerLoc) {
        if (seenMessageIds.contains(p.id)) return
        seenMessageIds.add(p.id)

        // Any rescuer on the way to anyone is also an orange dot for the other rescuers.
        val rid = p.responderId ?: p.responderName
        if (rid != userNode.id) {
            RadarFeed.update(RadarMarker(rid, p.responderName, MarkerKind.RESPONDER, p.latitude, p.longitude, System.currentTimeMillis()))
        }

        if (p.incidentId != "sos_${userNode.id}") return
        SosSession.onRescuerLocation(p.responderName, p.latitude, p.longitude, p.altitude, p.responderId)
    }

    /** A rescuer's phone said where it is: an orange dot on the radar. */
    private fun handleTeam(p: ParsedPacket.Team) {
        if (seenMessageIds.contains(p.id)) return
        seenMessageIds.add(p.id)
        if (p.nodeId == userNode.id) return
        RadarFeed.update(RadarMarker(p.nodeId, p.name, MarkerKind.RESPONDER, p.latitude, p.longitude, System.currentTimeMillis()))
    }

    /**
     * An evacuation point (yellow, shown to everyone) or an "I'm safe" report (green). Safe
     * reports are only kept by rescuers' phones, so ordinary citizens' phones don't hold other
     * people's positions.
     */
    private fun handleMarker(p: ParsedPacket.Marker) {
        if (seenMessageIds.contains(p.id)) return
        seenMessageIds.add(p.id)
        val isRescuer = userNode.role == UserRole.RESPONDER || userNode.role == UserRole.COMMANDER
        if (p.kind == MarkerKind.STATUS && !isRescuer && p.nodeId != userNode.id) return
        RadarFeed.update(RadarMarker(p.nodeId, p.name, p.kind, p.latitude, p.longitude, System.currentTimeMillis(), p.label))
    }

    /**
     * Sends my current position as an evacuation point (commander, yellow) or an "I'm safe" report
     * (citizen, green). Returns false if there is no GPS fix yet, so nothing was sent.
     */
    fun sendMarker(kind: MarkerKind, label: String): Boolean {
        val fix = LocationTracker.currentFix(maxAgeMs = 120_000L) ?: return false
        val lat = String.format(java.util.Locale.US, "%.6f", fix.latitude)
        val lon = String.format(java.util.Locale.US, "%.6f", fix.longitude)
        val id = "mk_${System.currentTimeMillis()}_${userNode.id.takeLast(4)}"
        seenMessageIds.add(id)
        val safeName = userNode.name.ifEmpty { "Someone" }.replace("|", " ").replace("]", " ").replace("[", " ")
        val safeLabel = label.replace("]", " ").replace("[", " ")
        HardwareBridge.sendLoraPacket("[MRK:$id|${userNode.id}|$safeName|${kind.name}|$lat|$lon|1|$safeLabel]")
        // Show it on my own radar too.
        RadarFeed.update(RadarMarker(userNode.id, userNode.name.ifEmpty { "You" }, kind, fix.latitude, fix.longitude, System.currentTimeMillis(), label))
        return true
    }

    // endregion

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
            "Commander override: mesh silence is on. Only SOS and evacuation messages are allowed."
        } else {
            "Commander override: mesh silence is off. Normal messages can resume."
        }

        val silenceMsgId = "silence_${System.currentTimeMillis()}"
        val silenceDoc = hashMapOf(
            "messageId" to silenceMsgId,
            "senderId" to userNode.id,
            "senderName" to "Command override",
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
        val evacText = "Mandatory evacuation order: all high-risk sectors proceed to Banilad Gym immediately. Flooding imminent."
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
            UserRole.CITIZEN -> Color.parseColor("#58A6FF") // Blue
            UserRole.RESPONDER -> Color.parseColor("#FFB020") // Amber
            UserRole.COMMANDER -> Color.parseColor("#E5383B") // Red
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
