package com.example.resqplug.presenter

import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.engine.MeshEngine
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker

class SosPresenter(
    private val meshEngine: MeshEngine,
    private val userNameProvider: () -> String,
    private val userRoleProvider: () -> UserRole
) : SosContract.Presenter {

    private var view: SosContract.View? = null

    override fun attachView(view: SosContract.View) {
        this.view = view
    }

    override fun detachView() {
        view = null
    }

    override fun getIncidents(): List<SosIncident> {
        val fix = LocationTracker.currentFix()
        return meshEngine.getSosIncidents().sortedWith(
            compareBy<SosIncident>(
                { statusRank(it.triageStatus) },
                { distanceMeters(it, fix) ?: Double.MAX_VALUE }
            )
        ) // stable sort: ties keep the engine's newest-first order
    }

    override fun locationLabel(incident: SosIncident): String? {
        if (!incident.hasLocation) return null
        val parts = mutableListOf<String>()
        // The coordinates themselves, right on the card.
        parts.add(GeoMath.formatDecimal(incident.latitude ?: 0.0, incident.longitude ?: 0.0))
        distanceMeters(incident, LocationTracker.currentFix())?.let {
            parts.add("${GeoMath.formatDistancePrecise(it)} away")
        }
        incident.locationUpdatedMs?.let {
            parts.add("updated ${GeoMath.formatAge(System.currentTimeMillis() - it)}")
        }
        return parts.joinToString(" · ")
    }

    private fun statusRank(status: TriageStatus): Int = when (status) {
        TriageStatus.OPEN -> 0
        TriageStatus.DISPATCHED -> 1
        TriageStatus.RESOLVED -> 2
    }

    private fun distanceMeters(incident: SosIncident, fix: LocationTracker.Fix?): Double? {
        val lat = incident.latitude ?: return null
        val lon = incident.longitude ?: return null
        if (fix == null) return null
        return GeoMath.distanceMeters(fix.latitude, fix.longitude, lat, lon)
    }

    override fun getOpenSosCount(): Int = meshEngine.getOpenSosCount()

    override fun getUserRole(): UserRole = userRoleProvider()

    override fun triage(incidentId: String, newStatus: TriageStatus) {
        val responderName = userNameProvider().ifEmpty { "Responder" }
        meshEngine.triageIncident(incidentId, newStatus, responderName)
        view?.showOpenCount(meshEngine.getOpenSosCount())
        view?.showIncidents(meshEngine.getSosIncidents(), userRoleProvider())
    }
}
