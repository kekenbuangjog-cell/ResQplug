package com.example.resqplug.presenter

import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.MeshNode
import com.example.resqplug.model.data.Priority

/**
 * MVP Contract for the Messages screen.
 *
 * Presenter owns: message send/route decisions — channel selection
 * (BROADCAST vs DIRECT), channel-silence enforcement, the priority cycle
 * (Commander unlocks BULLETIN), message filtering per chat, and node
 * resolution for direct chats. View owns: widgets, dialog construction,
 * adapter management, and priority theme rendering.
 */
interface MessagesContract {

    interface View {
        fun showToast(message: String)
        fun clearComposeInput()
        fun applyPriorityTheme(priority: Priority)
        fun refreshMessagesDisplay()
    }

    interface Presenter {
        fun attachView(view: View)
        fun detachView()

        /** Called when the user opens a chat. null recipient = broadcast room. */
        fun onChatOpened(recipientId: String?, recipientName: String?)
        fun onChatClosed()

        /**
         * Attempt to send. Returns false if blocked (empty text or
         * channel-silence override on STATUS traffic); shows a toast itself.
         */
        fun onSendRequested(text: String, priority: Priority): Boolean

        /** Next priority in the cycle; BULLETIN only for Commanders. */
        fun nextPriority(current: Priority): Priority

        fun getFilteredMessages(): List<ChatMessage>
        fun getActiveNodes(): List<MeshNode>
        fun getOnlineNodeCount(): Int
        fun getNodeCount(): Int
        fun getLatestMessage(): ChatMessage?
        fun getNodes(): List<MeshNode>
        fun getLastMessageForNode(name: String): ChatMessage?

        /** Resolve an existing active node by name, or synthesize an offline one. */
        fun resolveNodeForCitizen(citizenName: String, citizenId: String? = null): MeshNode

        /** Subtitle line for a node's chat dialog, including hop/transport tag. */
        fun chatSubtitleFor(node: MeshNode): String

        val currentRecipientName: String?
    }
}
