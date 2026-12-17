package com.example.resqplug.view.adapters
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.resqplug.R
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.Priority

import android.graphics.Color
import com.example.resqplug.model.data.UserRole

class MessageAdapter(private var messages: List<ChatMessage>) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val VIEW_TYPE_SENT = 1
        private const val VIEW_TYPE_RECEIVED = 2
        private const val VIEW_TYPE_SYSTEM = 3
    }

    override fun getItemViewType(position: Int): Int {
        val msg = messages[position]
        return when {
            msg.isSystem -> VIEW_TYPE_SYSTEM
            msg.isSent -> VIEW_TYPE_SENT
            else -> VIEW_TYPE_RECEIVED
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_SENT -> {
                val view = inflater.inflate(R.layout.item_message_sent, parent, false)
                SentViewHolder(view)
            }
            VIEW_TYPE_RECEIVED -> {
                val view = inflater.inflate(R.layout.item_message_received, parent, false)
                ReceivedViewHolder(view)
            }
            else -> {
                val view = inflater.inflate(R.layout.item_message_system, parent, false)
                SystemViewHolder(view)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = messages[position]
        when (holder) {
            is SentViewHolder -> holder.bind(msg)
            is ReceivedViewHolder -> holder.bind(msg)
            is SystemViewHolder -> holder.bind(msg)
        }
    }

    override fun getItemCount(): Int = messages.size

    fun updateMessages(newMessages: List<ChatMessage>) {
        this.messages = newMessages
        notifyDataSetChanged()
    }

    class SentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvPriority: TextView = itemView.findViewById(R.id.tvPriority)
        private val tvSentRoleBadge: TextView = itemView.findViewById(R.id.tvSentRoleBadge)
        private val tvMessage: TextView = itemView.findViewById(R.id.tvMessage)
        private val tvTime: TextView = itemView.findViewById(R.id.tvTime)
        private val tvSentSender: TextView = itemView.findViewById(R.id.tvSentSender)

        fun bind(msg: ChatMessage) {
            // Routine "Status" messages need no label; anything urgent is flagged.
            tvPriority.text = msg.priority.label
            tvPriority.setTextColor(getPriorityColor(itemView, msg.priority))
            tvPriority.visibility = if (msg.priority == Priority.STATUS) View.GONE else View.VISIBLE
            tvMessage.text = msg.text
            tvTime.text = msg.timestamp
            val who = if (msg.sender.isNotEmpty() && msg.sender != "You") {
                "${msg.sender} (You)"
            } else {
                "You"
            }
            val idTag = IdFormat.tag(msg.senderId)
            tvSentSender.text = if (idTag.isEmpty()) who else "$who · $idTag"

            // Role Badge Binding
            bindRoleBadge(tvSentRoleBadge, msg.role)
        }
    }

    class ReceivedViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDot: TextView = itemView.findViewById(R.id.tvDot)
        private val tvSender: TextView = itemView.findViewById(R.id.tvSender)
        private val tvReceivedRoleBadge: TextView = itemView.findViewById(R.id.tvReceivedRoleBadge)
        private val tvMessage: TextView = itemView.findViewById(R.id.tvMessage)
        private val tvTime: TextView = itemView.findViewById(R.id.tvTime)
        private val tvPriority: TextView = itemView.findViewById(R.id.tvReceivedPriority)

        fun bind(msg: ChatMessage) {
            tvPriority.text = msg.priority.label
            tvPriority.setTextColor(getPriorityColor(itemView, msg.priority))
            tvPriority.visibility = if (msg.priority == Priority.STATUS) View.GONE else View.VISIBLE
            tvDot.setTextColor(msg.nodeColor)
            tvSender.text = IdFormat.withTag(msg.sender, msg.senderId)
            tvSender.setTextColor(msg.nodeColor)
            tvMessage.text = msg.text
            tvTime.text = msg.timestamp

            // Role Badge Binding
            bindRoleBadge(tvReceivedRoleBadge, msg.role)
        }
    }

    class SystemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvSystemMsg: TextView = itemView.findViewById(R.id.tvSystemMsg)

        fun bind(msg: ChatMessage) {
            tvSystemMsg.text = msg.text
        }
    }
}

private fun bindRoleBadge(tvBadge: TextView, role: UserRole) {
    tvBadge.text = role.badgeText
    when (role) {
        UserRole.CITIZEN -> {
            tvBadge.setTextColor(ContextCompat.getColor(tvBadge.context, R.color.accent_green))
            tvBadge.setBackgroundResource(R.drawable.badge_role_citizen)
        }
        UserRole.RESPONDER -> {
            tvBadge.setTextColor(ContextCompat.getColor(tvBadge.context, R.color.radar_responder))
            tvBadge.setBackgroundResource(R.drawable.badge_role_responder)
        }
        UserRole.COMMANDER -> {
            tvBadge.setTextColor(ContextCompat.getColor(tvBadge.context, R.color.alert_red))
            tvBadge.setBackgroundResource(R.drawable.badge_role_commander)
        }
    }
}

private fun getPriorityColor(view: View, priority: Priority): Int {
    return when (priority) {
        Priority.SOS -> ContextCompat.getColor(view.context, R.color.alert_red)
        Priority.EVAC -> ContextCompat.getColor(view.context, R.color.radar_evac)
        Priority.STATUS -> ContextCompat.getColor(view.context, R.color.accent_green)
        Priority.BULLETIN -> Color.parseColor("#A371F7")
    }
}
