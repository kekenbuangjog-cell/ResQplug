package com.example.resqplug.presenter

import android.graphics.Color
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.MeshNode
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.engine.MeshEngine

class MessagesPresenter(
    private val meshEngine: MeshEngine,
    private val userNameProvider: () -> String,
    private val userRoleProvider: () -> UserRole
) : MessagesContract.Presenter {

    private var view: MessagesContract.View? = null

    private var currentChatRecipientId: String? = null
    private var currentChatRecipientName: String? = null

    override val currentRecipientName: String?
        get() = currentChatRecipientName

    override fun attachView(view: MessagesContract.View) {
        this.view = view
    }

    override fun detachView() {
        view = null
    }

    override fun onChatOpened(recipientId: String?, recipientName: String?) {
        currentChatRecipientId = recipientId
        currentChatRecipientName = recipientName
    }

    override fun onChatClosed() {
        currentChatRecipientId = null
        currentChatRecipientName = null
    }

    override fun onSendRequested(text: String, priority: Priority): Boolean {
        if (text.isEmpty()) return false

        // Channel Silence Enforcement: non-emergency status traffic is blocked during silence override
        if (meshEngine.isChannelSilenceActive && priority == Priority.STATUS) {
            view?.showToast("Mesh silence active: only SOS and evacuation messages allowed")
            return false
        }

        val channel = if (currentChatRecipientName == null) "BROADCAST" else "DIRECT"
        meshEngine.sendMessage(
            text = text,
            priority = priority,
            channel = channel,
            recipientId = currentChatRecipientId,
            recipientName = currentChatRecipientName
        )
        view?.clearComposeInput()
        view?.applyPriorityTheme(Priority.STATUS)
        view?.refreshMessagesDisplay()
        return true
    }

    override fun nextPriority(current: Priority): Priority = when (current) {
        Priority.STATUS -> Priority.EVAC
        Priority.EVAC -> Priority.SOS
        Priority.SOS -> if (userRoleProvider() == UserRole.COMMANDER) Priority.BULLETIN else Priority.STATUS
        Priority.BULLETIN -> Priority.STATUS
    }

    override fun getFilteredMessages(): List<ChatMessage> {
        val allMsgs = meshEngine.getMessages()
        val recipient = currentChatRecipientName
        val userName = userNameProvider()

        return if (recipient == null) {
            // Broadcast room shows all broadcast messages + system announcements
            allMsgs.filter { it.channel == "BROADCAST" || it.isSystem || it.recipientName.isNullOrEmpty() }
        } else {
            // Direct chat shows messages between this device and target recipient + system alerts
            allMsgs.filter {
                it.isSystem ||
                (it.channel == "DIRECT" && (
                    (it.sender.equals(recipient, ignoreCase = true) && (it.recipientName.isNullOrEmpty() || it.recipientName.equals(userName, ignoreCase = true))) ||
                    (it.isSent && it.recipientName?.equals(recipient, ignoreCase = true) == true)
                )) ||
                (!it.isSent && it.sender.equals(recipient, ignoreCase = true)) ||
                (it.isSent && it.recipientName?.equals(recipient, ignoreCase = true) == true)
            }
        }
    }

    override fun getActiveNodes(): List<MeshNode> = meshEngine.getAllActiveNodes()

    override fun getOnlineNodeCount(): Int = meshEngine.getAllActiveNodes().count { it.isOnline }

    override fun getNodeCount(): Int = meshEngine.getNodeCount()

    override fun getLatestMessage(): ChatMessage? = meshEngine.getLatestMessage()

    override fun getNodes(): List<MeshNode> = meshEngine.getNodes()

    override fun getLastMessageForNode(name: String): ChatMessage? = meshEngine.getLastMessageForNode(name)

    override fun resolveNodeForCitizen(citizenName: String, citizenId: String?): MeshNode {
        val nodes = meshEngine.getAllActiveNodes()
        // Match by the real ID first (names can repeat), then by name.
        return nodes.firstOrNull { citizenId != null && it.id == citizenId }
            ?: nodes.firstOrNull { it.name.equals(citizenName, ignoreCase = true) }
            ?: MeshNode(
                id = citizenId ?: "node_${System.currentTimeMillis()}",
                name = citizenName,
                color = Color.parseColor("#58A6FF"),
                isOnline = true,
                hops = 1,
                isYou = false
            )
    }

    override fun chatSubtitleFor(node: MeshNode): String {
        val hopTag = when {
            node.transport == "CLOUD" -> "Cloud link · Firebase"
            node.hops == 1 -> if (node.rssi != null) "1 HOP (${node.rssi} dBm) • DIRECT LORA" else "1 HOP • DIRECT LORA"
            else -> "${node.hops} HOPS • RELAYED VIA MESH"
        }
        return "Online · $hopTag"
    }
}
