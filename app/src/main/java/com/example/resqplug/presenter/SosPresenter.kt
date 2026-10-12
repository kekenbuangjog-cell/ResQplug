package com.example.resqplug.presenter

import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.model.engine.MeshEngine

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

    override fun getIncidents(): List<SosIncident> = meshEngine.getSosIncidents()

    override fun getOpenSosCount(): Int = meshEngine.getOpenSosCount()

    override fun getUserRole(): UserRole = userRoleProvider()

    override fun triage(incidentId: String, newStatus: TriageStatus) {
        val responderName = userNameProvider().ifEmpty { "Responder" }
        meshEngine.triageIncident(incidentId, newStatus, responderName)
        view?.showOpenCount(meshEngine.getOpenSosCount())
        view?.showIncidents(meshEngine.getSosIncidents(), userRoleProvider())
    }
}
