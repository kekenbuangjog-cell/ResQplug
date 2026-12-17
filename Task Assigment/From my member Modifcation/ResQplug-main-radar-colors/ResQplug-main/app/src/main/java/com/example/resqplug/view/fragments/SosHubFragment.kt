package com.example.resqplug.view.fragments
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.resqplug.view.DashboardActivity
import com.example.resqplug.R
import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.presenter.SosContract
import com.example.resqplug.presenter.SosPresenter
import com.example.resqplug.view.CoordinatesActivity
import com.example.resqplug.view.adapters.SosIncidentAdapter

class SosHubFragment : Fragment(), SosContract.View {

    private lateinit var rvSosIncidents: RecyclerView
    private lateinit var layoutSosEmptyState: LinearLayout
    private lateinit var tvSosActiveCount: TextView
    private lateinit var incidentAdapter: SosIncidentAdapter

    private lateinit var presenter: SosPresenter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_sos_hub, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dashActivity = activity as? DashboardActivity ?: return
        presenter = SosPresenter(
            meshEngine = dashActivity.MeshEngine,
            userNameProvider = { dashActivity.userName },
            userRoleProvider = { dashActivity.userRole }
        )
        presenter.attachView(this)

        rvSosIncidents = view.findViewById(R.id.rvSosIncidents)
        layoutSosEmptyState = view.findViewById(R.id.layoutSosEmptyState)
        tvSosActiveCount = view.findViewById(R.id.tvSosActiveCount)

        view.findViewById<TextView>(R.id.btnSosMapAll).setOnClickListener {
            val incidents = presenter.getIncidents()
            if (incidents.none { it.hasLocation }) {
                showToast("No SOS with GPS coordinates yet")
            } else {
                startActivity(CoordinatesActivity.intentFor(requireContext(), incidents))
            }
        }

        setupRecyclerView()
        refreshSosIncidents()
    }

    // Distances and "updated N min ago" go stale without new packets, so re-render every 20 s.
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshTick = object : Runnable {
        override fun run() {
            refreshSosIncidents()
            refreshHandler.postDelayed(this, 20_000L)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHandler.postDelayed(refreshTick, 20_000L)
    }

    override fun onPause() {
        super.onPause()
        refreshHandler.removeCallbacks(refreshTick)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        presenter.detachView()
    }

    private fun setupRecyclerView() {
        val dashActivity = activity as? DashboardActivity ?: return
        rvSosIncidents.layoutManager = LinearLayoutManager(requireContext())

        incidentAdapter = SosIncidentAdapter(
            incidents = emptyList(),
            userRole = presenter.getUserRole(),
            onTriageClick = { incident, newStatus ->
                presenter.triage(incident.id, newStatus)
            },
            onChatClick = { incident ->
                // The incident id is "sos_" + the citizen's node id: open the chat with THAT person.
                dashActivity.openDirectChatWithCitizen(incident.citizenName, incident.id.removePrefix("sos_"))
            },
            locationLabel = { presenter.locationLabel(it) },
            onMapClick = { incident ->
                // Open on this incident, but include the others so the rescuer sees the whole picture.
                startActivity(CoordinatesActivity.intentFor(requireContext(), presenter.getIncidents(), incident.id))
            }
        )
        rvSosIncidents.adapter = incidentAdapter
    }

    fun refreshSosIncidents() {
        if (!isAdded || !::presenter.isInitialized) return
        val incidents = presenter.getIncidents()
        val openCount = presenter.getOpenSosCount()

        showOpenCount(openCount)

        if (incidents.isEmpty()) {
            showEmptyState()
        } else {
            showIncidents(incidents, presenter.getUserRole())
        }
    }

    // SosContract.View

    override fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun showIncidents(incidents: List<SosIncident>, userRole: UserRole) {
        layoutSosEmptyState.visibility = View.GONE
        rvSosIncidents.visibility = View.VISIBLE
        incidentAdapter.updateData(incidents, userRole)
    }

    override fun showEmptyState() {
        layoutSosEmptyState.visibility = View.VISIBLE
        rvSosIncidents.visibility = View.GONE
    }

    override fun showOpenCount(count: Int) {
        tvSosActiveCount.text = "$count OPEN"
    }
}
