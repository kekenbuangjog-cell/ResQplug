package com.example.resqplug.presenter

import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole

/**
 * MVP Contract for the SOS Hub screen.
 *
 * Presenter owns: incident queries, open-count computation, and triage
 * routing (including the responder-name fallback to "Responder"). View owns:
 * widgets, RecyclerView/adapter management, and empty-state rendering.
 */
interface SosContract {

    interface View {
        fun showToast(message: String)
        fun showIncidents(incidents: List<SosIncident>, userRole: UserRole)
        fun showEmptyState()
        fun showOpenCount(count: Int)
    }

    interface Presenter {
        fun attachView(view: View)
        fun detachView()

        fun getIncidents(): List<SosIncident>
        fun getOpenSosCount(): Int
        fun getUserRole(): UserRole

        /** Triage an incident; uses the resolved responder name. */
        fun triage(incidentId: String, newStatus: TriageStatus)
    }
}
