package com.example.resqplug.view.fragments
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.resqplug.view.DashboardActivity
import com.example.resqplug.R
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.MeshNode
import com.example.resqplug.model.data.Priority
import com.example.resqplug.presenter.MessagesContract
import com.example.resqplug.presenter.MessagesPresenter
import com.example.resqplug.view.adapters.ActiveContactAdapter
import com.example.resqplug.view.adapters.ConversationAdapter
import com.example.resqplug.view.adapters.ConversationItem
import com.example.resqplug.view.adapters.MessageAdapter

class MessagesFragment : Fragment(), MessagesContract.View {

    private lateinit var rvActiveContacts: RecyclerView
    private lateinit var rvConversations: RecyclerView
    private lateinit var tvActiveOnlineCount: TextView

    private lateinit var activeContactAdapter: ActiveContactAdapter
    private lateinit var conversationAdapter: ConversationAdapter

    private lateinit var presenter: MessagesPresenter

    // Active Chat Dialog References (if open)
    private var activeChatDialog: Dialog? = null
    private var dialogMessageAdapter: MessageAdapter? = null
    private var dialogApplyPriorityTheme: ((Priority) -> Unit)? = null
    private var lastShown: List<ChatMessage>? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_messages, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dashActivity = activity as? DashboardActivity ?: return
        presenter = MessagesPresenter(
            meshEngine = dashActivity.MeshEngine,
            userNameProvider = { dashActivity.userName },
            userRoleProvider = { dashActivity.userRole }
        )
        presenter.attachView(this)

        rvActiveContacts = view.findViewById(R.id.rvActiveContacts)
        rvConversations = view.findViewById(R.id.rvConversations)
        tvActiveOnlineCount = view.findViewById(R.id.tvActiveOnlineCount)

        setupActiveContactsRecycler()
        setupConversationsRecycler()

        refreshMeshComms()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        presenter.detachView()
        activeChatDialog?.dismiss()
        activeChatDialog = null
    }

    private fun setupActiveContactsRecycler() {
        rvActiveContacts.layoutManager = LinearLayoutManager(
            requireContext(),
            LinearLayoutManager.HORIZONTAL,
            false
        )

        activeContactAdapter = ActiveContactAdapter(emptyList()) { node ->
            openChatForNode(node)
        }
        rvActiveContacts.adapter = activeContactAdapter
    }

    private fun setupConversationsRecycler() {
        rvConversations.layoutManager = LinearLayoutManager(requireContext())

        conversationAdapter = ConversationAdapter(emptyList()) { item ->
            when (item) {
                is ConversationItem.BroadcastRoom -> openBroadcastChat()
                is ConversationItem.DirectChat -> openChatForNode(item.node)
            }
        }
        rvConversations.adapter = conversationAdapter
    }

    fun refreshMessages() { refreshMeshComms() }

    fun refreshMeshComms() {
        if (!isAdded || !::presenter.isInitialized) return

        val allNodes = presenter.getActiveNodes()
        val onlineCount = presenter.getOnlineNodeCount()
        tvActiveOnlineCount.text = getString(R.string.msg_active_count, onlineCount)

        activeContactAdapter.updateContacts(allNodes)

        val convItems = mutableListOf<ConversationItem>()
        convItems.add(
            ConversationItem.BroadcastRoom(
                activeCount = presenter.getNodeCount(),
                lastMessage = presenter.getLatestMessage()
            )
        )
        for (node in presenter.getNodes()) {
            convItems.add(
                ConversationItem.DirectChat(
                    node = node,
                    lastMessage = presenter.getLastMessageForNode(node.name)
                )
            )
        }
        conversationAdapter.updateItems(convItems)

        refreshOpenChatDialog()
    }

    private fun openBroadcastChat() {
        presenter.onChatOpened(recipientId = null, recipientName = null)
        showChatDialog(
            title = "📡 PUBLIC MESH BROADCAST",
            subtitle = "⚡ ONLINE • ALL NODES IN RANGE • LORA / REAL-TIME"
        )
    }

    private fun openChatForNode(node: MeshNode) {
        if (node.isYou) {
            openBroadcastChat()
            return
        }
        presenter.onChatOpened(recipientId = node.id, recipientName = node.name)
        showChatDialog(
            title = node.name.uppercase(),
            subtitle = presenter.chatSubtitleFor(node)
        )
    }

    private fun showChatDialog(title: String, subtitle: String) {
        val dialog = Dialog(requireContext())
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_retro_chat)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))

        val tvTitle = dialog.findViewById<TextView>(R.id.tvChatTitle)
        val tvSub = dialog.findViewById<TextView>(R.id.tvChatSubtitle)
        val btnBack = dialog.findViewById<Button>(R.id.btnChatBack)
        val rvDialogMessages = dialog.findViewById<RecyclerView>(R.id.rvDialogMessages)
        val btnPriorityCycle = dialog.findViewById<Button>(R.id.btnPriorityCycle)
        val etInput = dialog.findViewById<EditText>(R.id.etDialogMessageInput)
        val btnSend = dialog.findViewById<ImageButton>(R.id.btnDialogSendMessage)

        tvTitle.text = title
        tvSub.text = subtitle

        btnBack.setOnClickListener { dialog.dismiss() }

        var currentPriority = Priority.STATUS

        fun applyPriorityTheme(priority: Priority) {
            currentPriority = priority
            when (priority) {
                Priority.STATUS -> {
                    btnPriorityCycle.text = "[ STATUS ]"
                    btnPriorityCycle.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green))
                    btnPriorityCycle.setBackgroundResource(R.drawable.badge_priority_cycle_status)
                    etInput.setBackgroundResource(R.drawable.compose_input_bg)
                    btnSend.setBackgroundResource(R.drawable.btn_send)
                    btnSend.setColorFilter(ContextCompat.getColor(requireContext(), R.color.bg_navy))
                }
                Priority.EVAC -> {
                    btnPriorityCycle.text = "[ EVAC ]"
                    btnPriorityCycle.setTextColor(ContextCompat.getColor(requireContext(), R.color.alert_amber))
                    btnPriorityCycle.setBackgroundResource(R.drawable.badge_priority_cycle_evac)
                    etInput.setBackgroundResource(R.drawable.compose_input_bg_evac)
                    btnSend.setBackgroundResource(R.drawable.btn_send_evac)
                    btnSend.setColorFilter(ContextCompat.getColor(requireContext(), R.color.bg_navy))
                }
                Priority.SOS -> {
                    btnPriorityCycle.text = "[ 🚨 SOS ]"
                    btnPriorityCycle.setTextColor(ContextCompat.getColor(requireContext(), R.color.alert_red))
                    btnPriorityCycle.setBackgroundResource(R.drawable.badge_priority_cycle_sos)
                    etInput.setBackgroundResource(R.drawable.compose_input_bg_sos)
                    btnSend.setBackgroundResource(R.drawable.btn_send_sos)
                    btnSend.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_white))
                }
                Priority.BULLETIN -> {
                    btnPriorityCycle.text = "[ 📢 BULLETIN ]"
                    btnPriorityCycle.setTextColor(Color.parseColor("#9B59B6"))
                    btnPriorityCycle.setBackgroundResource(R.drawable.badge_priority_cycle_bulletin)
                    etInput.setBackgroundResource(R.drawable.compose_input_bg_bulletin)
                    btnSend.setBackgroundResource(R.drawable.btn_send_bulletin)
                    btnSend.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_white))
                }
            }
        }

        applyPriorityTheme(Priority.STATUS)
        dialogApplyPriorityTheme = ::applyPriorityTheme

        btnPriorityCycle.setOnClickListener {
            applyPriorityTheme(presenter.nextPriority(currentPriority))
        }

        val layoutManager = LinearLayoutManager(requireContext())
        layoutManager.stackFromEnd = true
        rvDialogMessages.layoutManager = layoutManager

        val filteredMessages = presenter.getFilteredMessages()
        dialogMessageAdapter = MessageAdapter(filteredMessages)
        rvDialogMessages.adapter = dialogMessageAdapter
        if (filteredMessages.isNotEmpty()) {
            rvDialogMessages.scrollToPosition(filteredMessages.size - 1)
        }

        fun doSendMessage() {
            presenter.onSendRequested(etInput.text.toString().trim(), currentPriority)
        }

        btnSend.setOnClickListener { doSendMessage() }
        etInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                doSendMessage()
                true
            } else {
                false
            }
        }

        dialog.setOnDismissListener {
            activeChatDialog = null
            dialogMessageAdapter = null
            dialogApplyPriorityTheme = null
            lastShown = null
            presenter.onChatClosed()
        }

        activeChatDialog = dialog
        dialog.show()
    }

    // MessagesContract.View

    override fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun clearComposeInput() {
        activeChatDialog?.findViewById<EditText>(R.id.etDialogMessageInput)?.text?.clear()
    }

    override fun applyPriorityTheme(priority: Priority) {
        dialogApplyPriorityTheme?.invoke(priority)
    }

    override fun refreshMessagesDisplay() {
        refreshMeshComms()
    }

    private fun refreshOpenChatDialog() {
        val adapter = dialogMessageAdapter ?: return
        val dialog = activeChatDialog ?: return
        val rv = dialog.findViewById<RecyclerView>(R.id.rvDialogMessages)
        val lm = rv.layoutManager as? LinearLayoutManager

        // Was the user already sitting at the bottom BEFORE the list updates?
        // findLastVisibleItemPosition is compared against the OLD item count (pre-update).
        val oldCount = adapter.itemCount
        val wasAtBottom = if (oldCount == 0) {
            true
        } else {
            lm == null || lm.findLastVisibleItemPosition() >= oldCount - 1
        }

        val msgs = presenter.getFilteredMessages()
        val changed = msgs != lastShown
        val newBottom = msgs.lastOrNull()
        val atNewBottom = newBottom != null && newBottom.id != lastShown?.lastOrNull()?.id
        lastShown = msgs
        if (changed) {
            adapter.updateMessages(msgs)
        }

        if (atNewBottom && msgs.isNotEmpty()) {
            // Own chat send: always snap down (WhatsApp-style).
            // Incoming/system message: only snap if the user was already at the bottom;
            // otherwise keep their reading position untouched.
            val isOwnChatSend = newBottom?.isSent == true && newBottom.isSystem != true
            if (isOwnChatSend || wasAtBottom) {
                rv.scrollToPosition(msgs.size - 1)
            }
        }
    }

    fun openDirectChatForCitizen(citizenName: String) {
        val targetNode = presenter.resolveNodeForCitizen(citizenName)
        openChatForNode(targetNode)
    }
}
