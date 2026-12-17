package com.example.resqplug.view.adapters
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.resqplug.R
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus

import com.example.resqplug.model.data.UserRole

class SosIncidentAdapter(
    private var incidents: List<SosIncident>,
    private var userRole: UserRole = UserRole.CITIZEN,
    private val onTriageClick: (SosIncident, TriageStatus) -> Unit,
    private val onChatClick: (SosIncident) -> Unit,
    private val onMapClick: (SosIncident) -> Unit = {},
    private val locationLabel: (SosIncident) -> String? = { null }
) : RecyclerView.Adapter<SosIncidentAdapter.IncidentViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): IncidentViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sos_incident, parent, false)
        return IncidentViewHolder(view)
    }

    override fun onBindViewHolder(holder: IncidentViewHolder, position: Int) {
        val incident = incidents[position]
        holder.bind(incident, userRole, onTriageClick, onChatClick, onMapClick, locationLabel(incident))
    }

    override fun getItemCount(): Int = incidents.size

    fun updateData(newIncidents: List<SosIncident>, newRole: UserRole) {
        this.incidents = newIncidents
        this.userRole = newRole
        notifyDataSetChanged()
    }

    fun updateIncidents(newIncidents: List<SosIncident>) {
        this.incidents = newIncidents
        notifyDataSetChanged()
    }

    class IncidentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvCitizen: TextView = itemView.findViewById(R.id.tvIncidentCitizen)
        private val tvHop: TextView = itemView.findViewById(R.id.tvIncidentHop)
        private val tvTime: TextView = itemView.findViewById(R.id.tvIncidentTime)
        private val tvMessage: TextView = itemView.findViewById(R.id.tvIncidentMessage)
        private val tvLocation: TextView = itemView.findViewById(R.id.tvIncidentLocation)
        private val tvId: TextView = itemView.findViewById(R.id.tvIncidentId)
        private val tvStatusBadge: TextView = itemView.findViewById(R.id.tvIncidentStatusBadge)
        private val tvResponderTag: TextView = itemView.findViewById(R.id.tvIncidentResponderTag)
        private val btnTriage: Button = itemView.findViewById(R.id.btnIncidentTriage)
        private val btnChat: Button = itemView.findViewById(R.id.btnIncidentChat)
        private val btnMap: Button = itemView.findViewById(R.id.btnIncidentMap)

        fun bind(
            incident: SosIncident,
            userRole: UserRole,
            onTriageClick: (SosIncident, TriageStatus) -> Unit,
            onChatClick: (SosIncident) -> Unit,
            onMapClick: (SosIncident) -> Unit,
            locationText: String?
        ) {
            tvLocation.visibility = if (locationText != null) View.VISIBLE else View.GONE
            tvLocation.text = locationText ?: ""
            tvCitizen.text = "${incident.citizenName}"
            // The citizen's ID, so the responder knows exactly who is calling (names can repeat).
            tvId.text = IdFormat.tag(incident.id)
            tvId.visibility = if (tvId.text.isEmpty()) View.GONE else View.VISIBLE
            tvHop.text = if (incident.hops == 0) "LOCAL" else if (incident.hops == 1) "1 HOP" else "${incident.hops} HOPS"
            tvTime.text = incident.timestamp
            tvMessage.text = incident.distressMessage

            val isAuthorizedResponder = (userRole == UserRole.RESPONDER || userRole == UserRole.COMMANDER)

            // Status Badge & Triage button state
            when (incident.triageStatus) {
                TriageStatus.OPEN -> {
                    tvStatusBadge.text = "Open · awaiting aid"
                    tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.context, R.color.alert_red))
                    tvStatusBadge.setBackgroundResource(R.drawable.badge_triage_open)

                    tvResponderTag.visibility = View.GONE

                    if (isAuthorizedResponder) {
                        btnTriage.visibility = View.VISIBLE
                        btnTriage.text = "Dispatch aid"
                        btnTriage.setBackgroundResource(R.drawable.btn_send_evac)
                        btnTriage.setOnClickListener { onTriageClick(incident, TriageStatus.DISPATCHED) }
                    } else {
                        btnTriage.visibility = View.GONE
                    }
                }
                TriageStatus.DISPATCHED -> {
                    val resp = incident.dispatchedResponder ?: "Responder"
                    tvStatusBadge.text = "Rescuer en route"
                    tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.context, R.color.alert_amber))
                    tvStatusBadge.setBackgroundResource(R.drawable.badge_triage_dispatched)

                    tvResponderTag.text = "Unit: ${IdFormat.withTag(resp, incident.dispatchedResponderId)}"
                    tvResponderTag.visibility = View.VISIBLE

                    if (isAuthorizedResponder) {
                        btnTriage.visibility = View.VISIBLE
                        btnTriage.text = "Mark resolved"
                        btnTriage.setBackgroundResource(R.drawable.btn_send)
                        btnTriage.setOnClickListener { onTriageClick(incident, TriageStatus.RESOLVED) }
                    } else {
                        btnTriage.visibility = View.GONE
                    }
                }
                TriageStatus.RESOLVED -> {
                    tvStatusBadge.text = "Resolved"
                    tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.context, R.color.accent_green))
                    tvStatusBadge.setBackgroundResource(R.drawable.badge_triage_resolved)

                    tvResponderTag.visibility = View.GONE

                    if (isAuthorizedResponder) {
                        btnTriage.visibility = View.VISIBLE
                        btnTriage.text = "Re-open"
                        btnTriage.setBackgroundResource(R.drawable.pixel_status_box)
                        btnTriage.setOnClickListener { onTriageClick(incident, TriageStatus.OPEN) }
                    } else {
                        btnTriage.visibility = View.GONE
                    }
                }
            }

            btnChat.setOnClickListener {
                onChatClick(incident)
            }

            // Map / navigate: only possible when the citizen's phone sent a GPS pin.
            if (incident.hasLocation) {
                btnMap.isEnabled = true
                btnMap.alpha = 1f
                btnMap.text = "View coordinates"
                btnMap.setOnClickListener { onMapClick(incident) }
            } else {
                btnMap.isEnabled = false
                btnMap.alpha = 0.5f
                btnMap.text = "No location in this SOS"
                btnMap.setOnClickListener(null)
            }
        }
    }
}
