package com.example.resqplug.view.fragments
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.resqplug.view.DashboardActivity
import com.example.resqplug.R
import com.example.resqplug.model.data.MarkerKind
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.data.SosPhase
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.engine.RescuerTrack
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.view.CoordinatesActivity

import android.widget.LinearLayout
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.view.helpers.BottomNavHelper

class DashboardFragment : Fragment() {

    private lateinit var tvBulletinSource: TextView
    private lateinit var tvBulletinText: TextView
    private lateinit var tvBulletinUpdated: TextView
    private lateinit var tvMeshActive: TextView
    private lateinit var tvMeshNearest: TextView
    private lateinit var tvMeshFarthest: TextView
    private lateinit var btnSos: Button
    private lateinit var layoutSosStatus: LinearLayout
    private lateinit var tvSosStatusTitle: TextView
    private lateinit var tvSosStatusDetail: TextView
    private lateinit var btnSosCancel: Button
    private lateinit var btnSosTrack: Button
    private lateinit var tvStatMesh: TextView
    private lateinit var tvStatLora: TextView
    private lateinit var tvStatGps: TextView
    private lateinit var tvMyCoords: TextView
    private lateinit var tvMyDms: TextView
    private lateinit var tvMyAccuracy: TextView
    private lateinit var layoutResponderOverview: LinearLayout
    private lateinit var tvRoleOpen: TextView
    private lateinit var tvRoleEnRoute: TextView
    private lateinit var tvRoleNearest: TextView
    private lateinit var btnRoleOpenHub: Button
    private lateinit var btnImSafe: Button
    private lateinit var btnMarkEvacPoint: Button

    private lateinit var layoutCommanderControls: LinearLayout
    private lateinit var btnToggleSilence: Button
    private lateinit var btnBroadcastEvacOrder: Button
    private lateinit var btnComposeBulletin: Button

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_dashboard, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvBulletinSource = view.findViewById(R.id.tvBulletinSource)
        tvBulletinText = view.findViewById(R.id.tvBulletinText)
        tvBulletinUpdated = view.findViewById(R.id.tvBulletinUpdated)
        tvMeshActive = view.findViewById(R.id.tvMeshActive)
        tvMeshNearest = view.findViewById(R.id.tvMeshNearest)
        tvMeshFarthest = view.findViewById(R.id.tvMeshFarthest)
        btnSos = view.findViewById(R.id.btnSos)
        layoutSosStatus = view.findViewById(R.id.layoutSosStatus)
        tvSosStatusTitle = view.findViewById(R.id.tvSosStatusTitle)
        tvSosStatusDetail = view.findViewById(R.id.tvSosStatusDetail)
        btnSosCancel = view.findViewById(R.id.btnSosCancel)
        btnSosTrack = view.findViewById(R.id.btnSosTrack)
        tvStatMesh = view.findViewById(R.id.tvStatMesh)
        tvStatLora = view.findViewById(R.id.tvStatLora)
        tvStatGps = view.findViewById(R.id.tvStatGps)
        tvMyCoords = view.findViewById(R.id.tvMyCoords)
        tvMyDms = view.findViewById(R.id.tvMyDms)
        tvMyAccuracy = view.findViewById(R.id.tvMyAccuracy)
        layoutResponderOverview = view.findViewById(R.id.layoutResponderOverview)
        tvRoleOpen = view.findViewById(R.id.tvRoleOpen)
        tvRoleEnRoute = view.findViewById(R.id.tvRoleEnRoute)
        tvRoleNearest = view.findViewById(R.id.tvRoleNearest)
        btnRoleOpenHub = view.findViewById(R.id.btnRoleOpenHub)
        btnImSafe = view.findViewById(R.id.btnImSafe)
        btnMarkEvacPoint = view.findViewById(R.id.btnMarkEvacPoint)

        // Citizen: one tap tells the rescuers "I'm safe" and where (a green diamond on their radar).
        btnImSafe.setOnClickListener {
            val dash = activity as? DashboardActivity ?: return@setOnClickListener
            if (dash.MeshEngine.sendMarker(MarkerKind.STATUS, "I'm safe")) {
                dash.sendBroadcastMessage("I'm safe.", Priority.STATUS)
                Toast.makeText(requireContext(), "Sent. Rescuers can see that you are safe.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(requireContext(), "Waiting for your GPS fix. Go near a window or outdoors.", Toast.LENGTH_LONG).show()
            }
        }

        // Commander: stand at the shelter and mark it (a yellow square on everyone's radar).
        btnMarkEvacPoint.setOnClickListener {
            val dash = activity as? DashboardActivity ?: return@setOnClickListener
            val input = android.widget.EditText(requireContext()).apply {
                hint = "Name, for example Banilad Gym"
                setText("Evacuation point")
                setPadding(48, 32, 48, 32)
            }
            android.app.AlertDialog.Builder(requireContext())
                .setTitle("Mark evacuation point here")
                .setMessage("Uses your current GPS position. Everyone on the mesh will see it.")
                .setView(input)
                .setPositiveButton("Mark") { _, _ ->
                    val label = input.text.toString().trim().ifEmpty { "Evacuation point" }
                    val sent = dash.MeshEngine.sendMarker(MarkerKind.EVAC, label)
                    Toast.makeText(
                        requireContext(),
                        if (sent) "Evacuation point marked: $label" else "Waiting for your GPS fix. Try again outdoors.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        layoutCommanderControls = view.findViewById(R.id.layoutCommanderControls)
        btnToggleSilence = view.findViewById(R.id.btnToggleSilence)
        btnBroadcastEvacOrder = view.findViewById(R.id.btnBroadcastEvacOrder)
        btnComposeBulletin = view.findViewById(R.id.btnComposeBulletin)

        // Instant SOS trigger
        btnSos.setOnClickListener {
            val dashActivity = activity as? DashboardActivity
            if (dashActivity?.MeshEngine?.isSosActive() == true) {
                Toast.makeText(
                    requireContext(),
                    "Your SOS is already active. See the status below.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            val hasGpsPin = LocationTracker.currentFix() != null
            dashActivity?.sendBroadcastMessage("Emergency: I need help. Please send a rescuer.", Priority.SOS)
            if (hasGpsPin) {
                Toast.makeText(requireContext(), "SOS sent with your GPS location", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    requireContext(),
                    if (LocationTracker.isGpsEnabled(requireContext())) "SOS sent. No GPS fix yet: go near a window or outdoors."
                    else "SOS sent without coordinates because Location (GPS) is off. Turn it on in Settings.",
                    Toast.LENGTH_LONG
                ).show()
                dashActivity?.ensureLocationPermission()
            }
        }

        btnToggleSilence.setOnClickListener {
            val dashActivity = activity as? DashboardActivity ?: return@setOnClickListener
            val isNowActive = dashActivity.MeshEngine.toggleChannelSilence()
            val msg = if (isNowActive) "Mesh silence activated" else "Mesh silence deactivated"
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            updateMeshHealth()
        }

        btnBroadcastEvacOrder.setOnClickListener {
            val dashActivity = activity as? DashboardActivity ?: return@setOnClickListener
            val cmdName = if (dashActivity.userName.isNotEmpty()) dashActivity.userName else "Barangay Commander"
            dashActivity.MeshEngine.broadcastEvacuationOrder(cmdName)
            Toast.makeText(requireContext(), "Evacuation order broadcast", Toast.LENGTH_SHORT).show()
            updateMeshHealth()
        }

        btnComposeBulletin.setOnClickListener {
            showComposeBulletinDialog()
        }

        updateMeshHealth()
    }

    /** Night Ops status strip: mesh size, radio link and GPS accuracy at a glance. */
    /** Responders and commanders get a work overview; citizens do not see it. */
    private fun renderRoleOverview(dashActivity: DashboardActivity) {
        val isRescuer = dashActivity.userRole == UserRole.RESPONDER || dashActivity.userRole == UserRole.COMMANDER
        btnImSafe.visibility = if (dashActivity.userRole == UserRole.CITIZEN) View.VISIBLE else View.GONE
        layoutResponderOverview.visibility = if (isRescuer) View.VISIBLE else View.GONE
        if (!isRescuer) return

        val incidents = dashActivity.MeshEngine.getSosIncidents()
        val open = incidents.filter { it.triageStatus == TriageStatus.OPEN }
        tvRoleOpen.text = open.size.toString()
        tvRoleEnRoute.text = incidents.count { it.triageStatus == TriageStatus.DISPATCHED }.toString()

        val me = LocationTracker.currentFix()
        val nearest = if (me == null) null else open.mapNotNull { i ->
            val la = i.latitude
            val lo = i.longitude
            if (la == null || lo == null) null else GeoMath.distanceMeters(me.latitude, me.longitude, la, lo)
        }.minOrNull()
        tvRoleNearest.text = nearest?.let { GeoMath.formatDistancePrecise(it) } ?: "–"

        btnRoleOpenHub.setOnClickListener { dashActivity.selectTab(BottomNavHelper.Tab.SOS_HUB) }
    }

    private fun renderStatusStrip(dashActivity: DashboardActivity) {
        renderRoleOverview(dashActivity)
        val ctx = requireContext()
        fun color(id: Int) = androidx.core.content.ContextCompat.getColor(ctx, id)

        val nodes = dashActivity.MeshEngine.getNodeCount()
        tvStatMesh.text = if (nodes == 1) "1 node" else "$nodes nodes"
        tvStatMesh.setTextColor(color(if (nodes > 0) R.color.accent_green else R.color.text_gray))

        val radioUp = com.example.resqplug.model.transport.HardwareBridge.isConnected()
        tvStatLora.text = if (radioUp) "ONLINE" else "OFFLINE"
        tvStatLora.setTextColor(color(if (radioUp) R.color.accent_green else R.color.alert_red))

        val gpsOn = LocationTracker.isGpsEnabled(ctx)
        val fix = LocationTracker.currentFix(maxAgeMs = 120_000L)
        tvStatGps.text = when {
            !gpsOn -> "Off"
            fix != null -> "±${fix.accuracyM.toInt()} m"
            else -> "No fix"
        }
        tvStatGps.setTextColor(color(when {
            !gpsOn -> R.color.alert_red
            fix != null -> R.color.accent_green
            else -> R.color.alert_amber
        }))

        // "Your location": detected automatically from GPS, shown as coordinates.
        val known = LocationTracker.currentFix()
        if (known != null) {
            tvMyCoords.text = GeoMath.formatDecimal(known.latitude, known.longitude)
            tvMyDms.text = GeoMath.formatDms(known.latitude, known.longitude)
            val alt = known.altitudeM?.let { " · altitude ${it.toInt()} m" } ?: ""
            tvMyAccuracy.text = "Accuracy ±${known.accuracyM.toInt()} m$alt · updated ${GeoMath.formatAge(System.currentTimeMillis() - known.timeMs)}"
        } else {
            tvMyCoords.text = "Detecting…"
            tvMyDms.text = ""
            tvMyAccuracy.text = if (gpsOn) "Looking for GPS satellites. Go near a window or outdoors."
            else "Location (GPS) is off. Turn it on in Settings so your location can be detected."
        }
    }

    /** Shows / updates the citizen's own SOS status card. */
    private fun renderSosStatus() {
        val engine = (activity as? DashboardActivity)?.MeshEngine
        val sos = engine?.activeSos
        if (engine == null || sos == null) {
            layoutSosStatus.visibility = View.GONE
            return
        }
        layoutSosStatus.visibility = View.VISIBLE

        val gps = (if (sos.hasGps) "Location shared automatically" else "No GPS fix yet. Go outdoors or enable location.") +
            (if (!sos.linkUp) "\nRadio link lost. Reconnecting to your ResQPlug device…" else "")
        val lastSent = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date(sos.lastSentMs))
        val unit = IdFormat.withTag(sos.responderName?.takeIf { it.isNotEmpty() } ?: "A responder", sos.responderId)
        // My own ID, so I can read it out to a rescuer and they can find me in their list.
        val myId = IdFormat.tag(engine.userNode.id).let { if (it.isEmpty()) "" else "Your $it" }

        // "Where is my rescuer?" - only meaningful once someone is on the way.
        btnSosTrack.visibility = if (sos.phase == SosPhase.EN_ROUTE) View.VISIBLE else View.GONE
        btnSosTrack.setOnClickListener {
            startActivity(CoordinatesActivity.intentForCitizen(requireContext(), engine.userNode.id))
        }
        val track = RescuerTrack.current
        val me = LocationTracker.currentFix()
        val rescuerLine = when {
            track != null && me != null -> {
                val d = GeoMath.distanceMeters(me.latitude, me.longitude, track.latitude, track.longitude)
                "Rescuer is ${GeoMath.formatDistancePrecise(d)} away (updated ${GeoMath.formatAge(System.currentTimeMillis() - track.updatedMs)})."
            }
            track != null -> "Rescuer location received. Tap to see the coordinates."
            else -> "Waiting for the rescuer's live location..."
        }

        when (sos.phase) {
            SosPhase.SENDING -> {
                tvSosStatusTitle.text = "Sending SOS…"
                tvSosStatusTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.alert_amber))
                tvSosStatusDetail.text = "Broadcast #${sos.attempts} at $lastSent. Re-sending automatically until a responder confirms.\n$gps\n$myId"
                btnSosCancel.text = "I'm safe, cancel SOS"
            }
            SosPhase.RECEIVED -> {
                tvSosStatusTitle.text = "Help has your SOS"
                tvSosStatusTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_green))
                tvSosStatusDetail.text = "$unit received your SOS. STAY WHERE YOU ARE and keep this phone on. Your location keeps refreshing.\n$gps\n$myId"
                btnSosCancel.text = "I'm safe, cancel SOS"
            }
            SosPhase.EN_ROUTE -> {
                tvSosStatusTitle.text = "Rescuer en route"
                tvSosStatusTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_green))
                tvSosStatusDetail.text = "$unit is coming to you. STAY WHERE YOU ARE, stay visible, keep this phone on.\n$rescuerLine\n$gps\n$myId"
                btnSosCancel.text = "I'm safe, cancel SOS"
            }
            SosPhase.RESOLVED -> {
                tvSosStatusTitle.text = "Rescue marked complete"
                tvSosStatusTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_green))
                tvSosStatusDetail.text = "This SOS was closed. If you still need help, press SOS again."
                btnSosCancel.text = "DISMISS"
            }
        }

        btnSosCancel.setOnClickListener {
            if (sos.phase == SosPhase.RESOLVED) {
                engine.dismissSosStatus()
            } else {
                // Guard against an accidental tap: cancelling tells every rescuer to stand down.
                android.app.AlertDialog.Builder(requireContext())
                    .setTitle("Cancel your SOS?")
                    .setMessage("Only do this if you are SAFE. Rescuers will be told to stand down.")
                    .setPositiveButton("I'm safe, cancel") { _, _ -> engine.cancelActiveSos() }
                    .setNegativeButton("Keep SOS active", null)
                    .show()
            }
        }
    }

    private fun showComposeBulletinDialog() {
        val dashActivity = activity as? DashboardActivity ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_compose_bulletin, null)
        val etContent = dialogView.findViewById<android.widget.EditText>(R.id.etBulletinContent)
        val btnFlood = dialogView.findViewById<Button>(R.id.btnTplFlood)
        val btnRelief = dialogView.findViewById<Button>(R.id.btnTplRelief)
        val btnMedical = dialogView.findViewById<Button>(R.id.btnTplMedical)
        val btnUtility = dialogView.findViewById<Button>(R.id.btnTplUtility)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelBulletin)
        val btnBroadcast = dialogView.findViewById<Button>(R.id.btnBroadcastBulletin)

        val dialog = android.app.AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnFlood.setOnClickListener {
            etContent.setText("Heavy rainfall warning in effect. Water level near riverbanks rising rapidly. Prepare go-bags.")
        }
        btnRelief.setOnClickListener {
            etContent.setText("Relief goods & potable water distribution starting at Banilad Gym evacuation center.")
        }
        btnMedical.setOnClickListener {
            etContent.setText("Medical triage station and emergency shelter active at Banilad Covered Court.")
        }
        btnUtility.setOnClickListener {
            etContent.setText("Power and communication restoration teams deployed. Stay clear of downed utility lines.")
        }

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnBroadcast.setOnClickListener {
            val text = etContent.text.toString().trim()
            if (text.isNotEmpty()) {
                val cmdName = if (dashActivity.userName.isNotEmpty()) dashActivity.userName else "Barangay Commander"
                dashActivity.MeshEngine.postOfficialBulletin(cmdName, text)
                Toast.makeText(requireContext(), "Official bulletin broadcast across the mesh", Toast.LENGTH_SHORT).show()
                updateMeshHealth()
                dialog.dismiss()
            } else {
                Toast.makeText(requireContext(), "Please type bulletin message or select a template", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    // A new GPS fix arrives every ~20 s: refresh the location card straight away.
    private val fixListener: (LocationTracker.Fix) -> Unit = {
        activity?.runOnUiThread {
            if (isAdded) (activity as? DashboardActivity)?.let { renderStatusStrip(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        LocationTracker.addListener(fixListener)
    }

    override fun onPause() {
        super.onPause()
        LocationTracker.removeListener(fixListener)
    }

    override fun onDestroyView() {
        super.onDestroyView()
    }

    fun updateMeshHealth() {
        if (!isAdded) return
        val dashActivity = activity as? DashboardActivity ?: return
        renderSosStatus()
        renderStatusStrip(dashActivity)

        // Live Community Bulletin Binding
        val bulletin = dashActivity.MeshEngine.latestCommunityBulletin
        if (bulletin != null) {
            tvBulletinSource.text = "Official bulletin · ${bulletin.first}"
            tvBulletinText.text = bulletin.second
            tvBulletinUpdated.text = "Updated ${bulletin.third} · sent over the LoRa mesh"
        }

        // Commander Command & Control Panel Visibility
        if (dashActivity.userRole == UserRole.COMMANDER) {
            layoutCommanderControls.visibility = View.VISIBLE
            val isSilence = dashActivity.MeshEngine.isChannelSilenceActive
            btnToggleSilence.text = if (isSilence) {
                "Silence active · tap to deactivate"
            } else {
                "Toggle mesh silence mode"
            }
        } else {
            layoutCommanderControls.visibility = View.GONE
        }

        // Use unified MeshEngine node count (which filters for active & un-stale heartbeats)
        val count = dashActivity.MeshEngine.getNodeCount()
        tvMeshActive.text = getString(R.string.dash_mesh_active, count)

        val activeNodes = dashActivity.MeshEngine.getNodes().filter { it.isOnline }
        val nearestLora = activeNodes.filter { it.rssi != null }.maxByOrNull { it.rssi!! }
        if (nearestLora != null) {
            val hopStr = if (nearestLora.hops == 1) "Direct / 1 Hop" else "${nearestLora.hops} Hops"
            tvMeshNearest.text = getString(R.string.dash_mesh_nearest, nearestLora.rssi, hopStr)
        } else if (activeNodes.isNotEmpty()) {
            tvMeshNearest.text = getString(R.string.dash_mesh_nearest, -72, "Cloud / 1 Hop")
        } else {
            tvMeshNearest.text = "Nearest link: -- dBm (searching…)"
        }

        val maxHopsNode = activeNodes.maxByOrNull { it.hops }
        if (maxHopsNode != null) {
            val estimatedKm = (maxHopsNode.hops * 1.5f)
            tvMeshFarthest.text = getString(R.string.dash_mesh_farthest, maxHopsNode.hops, estimatedKm)
        } else {
            tvMeshFarthest.text = "Farthest reach: 1 hop (~1.5 km)"
        }
    }
}
