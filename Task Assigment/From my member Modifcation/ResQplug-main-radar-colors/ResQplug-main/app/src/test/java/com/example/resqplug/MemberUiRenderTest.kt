package com.example.resqplug

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import org.junit.Rule
import org.junit.Test

/**
 * Renders the member's modified UI (radar-colors fork) to PNG snapshots.
 * Inflates the real app layouts with baked sample data — no device needed.
 */
class MemberUiRenderTest {

    @get:Rule
    val paparazzi = Paparazzi(
        theme = "Theme.ResQplug",
        renderingMode = RenderingMode.V_SCROLL,
        useDeviceResolution = true
    )

    private fun tv(root: View, id: Int): TextView = root.findViewById(id)

    private fun color(id: Int): Int = ContextCompat.getColor(paparazzi.context, id)

    private fun darkBg(view: View, padDp: Int = 16) {
        val d = paparazzi.context.resources.displayMetrics.density
        view.background = ColorDrawable(Color.parseColor("#0D1117"))
        view.setPadding((padDp * d).toInt(), (padDp * d).toInt(), (padDp * d).toInt(), (padDp * d).toInt())
    }

    /** Fragments normally inherit their dark backdrop and width from DashboardActivity. */
    private fun fullScreen(view: View) {
        val width = paparazzi.context.resources.displayMetrics.widthPixels
        view.minimumWidth = width
        view.layoutParams = ViewGroup.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT)
        view.setBackgroundColor(color(R.color.bg_black))
    }

    /** Inserts an inflated item view right after the given RecyclerView (inside its parent). */
    private fun insertAfter(rv: View, item: View, index: Int) {
        val parent = rv.parent as ViewGroup
        parent.addView(item, parent.indexOfChild(rv) + 1 + index)
    }

    @Test
    fun memberFigure01_splash() {
        val view: View = paparazzi.inflate(R.layout.activity_main)
        tv(view, R.id.tvSearchingStatus).text = "[ RESQPLUG CONNECTED : MESH READY ]"
        tv(view, R.id.tvDeviceId).text = "DEVICE ID: POD-C8E720"
        paparazzi.snapshot(view, "MemberFigure01")
    }

    @Test
    fun memberFigure03_messages() {
        val view: View = paparazzi.inflate(R.layout.fragment_messages)
        fullScreen(view)
        tv(view, R.id.tvActiveOnlineCount).text = "4 ONLINE"
        val rvContacts = view.findViewById<View>(R.id.rvActiveContacts)
        val rvConvos = view.findViewById<View>(R.id.rvConversations)
        rvContacts.visibility = View.GONE
        rvConvos.visibility = View.GONE

        val contactsRow = LinearLayout(paparazzi.context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        fun addContact(letter: String, name: String, id: String, hops: String, role: String) {
            val contact: View = paparazzi.inflate(R.layout.item_online_contact)
            tv(contact, R.id.tvContactAvatar).text = letter
            tv(contact, R.id.tvContactName).text = name
            tv(contact, R.id.tvContactId).text = id
            tv(contact, R.id.tvContactHop).text = hops
            tv(contact, R.id.tvContactRole).text = role
            contactsRow.addView(contact)
        }
        addContact("M", "Maria", "ID 8E549C", "1 HOP", "CITIZEN")
        addContact("J", "Juan", "ID C4B912", "2 HOPS", "CITIZEN")
        addContact("R", "Reyes", "ID A21F03", "1 HOP", "RESPONDER")
        addContact("A", "Ana", "ID F7D204", "3 HOPS", "CITIZEN")
        insertAfter(rvContacts, contactsRow, 0)

        val convo1: View = paparazzi.inflate(R.layout.item_conversation)
        tv(convo1, R.id.tvConvAvatar).text = "M"
        tv(convo1, R.id.tvConvName).text = "Maria Santos"
        tv(convo1, R.id.tvConvId).text = "ID 8E549C"
        tv(convo1, R.id.tvConvTime).text = "12:34"
        tv(convo1, R.id.tvConvPriorityBadge).text = "STATUS"
        tv(convo1, R.id.tvConvLastMessage).text = "All clear here at Banilad Gym"
        insertAfter(rvConvos, convo1, 0)

        val convo2: View = paparazzi.inflate(R.layout.item_conversation)
        tv(convo2, R.id.tvConvAvatar).text = "R"
        tv(convo2, R.id.tvConvName).text = "Capt. Reyes"
        tv(convo2, R.id.tvConvId).text = "ID A21F03"
        tv(convo2, R.id.tvConvTime).text = "12:31"
        tv(convo2, R.id.tvConvPriorityBadge).text = "SOS"
        tv(convo2, R.id.tvConvLastMessage).text = "En route to your location. Stay put."
        insertAfter(rvConvos, convo2, 1)
        paparazzi.snapshot(view, "MemberFigure03")
    }

    @Test
    fun memberFigure04_sos_hub() {
        val view: View = paparazzi.inflate(R.layout.fragment_sos_hub)
        fullScreen(view)
        tv(view, R.id.tvSosActiveCount).text = "2 ACTIVE"
        val rv = view.findViewById<View>(R.id.rvSosIncidents)
        val empty = view.findViewById<View>(R.id.layoutSosEmptyState)
        rv.visibility = View.GONE
        empty.visibility = View.GONE

        fun bakeIncident(card: View, citizen: String, hops: String, time: String, id: String,
                         message: String, location: String, badge: String, responder: String?) {
            tv(card, R.id.tvIncidentCitizen).text = citizen
            tv(card, R.id.tvIncidentHop).text = hops
            tv(card, R.id.tvIncidentTime).text = time
            tv(card, R.id.tvIncidentId).text = id
            tv(card, R.id.tvIncidentMessage).text = message
            tv(card, R.id.tvIncidentLocation).text = location
            tv(card, R.id.tvIncidentStatusBadge).text = badge
            if (responder == null) {
                card.findViewById<View>(R.id.tvIncidentResponderTag).visibility = View.GONE
            } else {
                tv(card, R.id.tvIncidentResponderTag).text = responder
            }
        }

        val inc1: View = paparazzi.inflate(R.layout.item_sos_incident)
        bakeIncident(
            inc1, "MARIA SANTOS", "1 HOP", "12:35", "ID 8E549C",
            "Need emergency medical aid at Block 3. Flood water rising fast!",
            "450 M away · updated 4 min ago", "OPEN · AWAITING AID", null
        )
        insertAfter(rv, inc1, 0)

        val inc2: View = paparazzi.inflate(R.layout.item_sos_incident)
        bakeIncident(
            inc2, "JUAN DELA CRUZ", "2 HOPS", "12:29", "ID C4B912",
            "Trapped on rooftop, 5 people including a child.",
            "1.2 KM away · updated 11 min ago", "DISPATCHED", "Resp: Capt. Reyes"
        )
        insertAfter(rv, inc2, 1)
        paparazzi.snapshot(view, "MemberFigure04")
    }

    @Test
    fun memberFigure06_phone_finder() {
        val view: View = paparazzi.inflate(R.layout.activity_phone_finder)
        tv(view, R.id.tvFinderTarget).text = "Maria Santos · ID 8E549C"
        val pulse = view.findViewById<com.example.resqplug.view.widgets.PulseView>(R.id.finderPulse)
        pulse.setSignal(72, color(R.color.signal_cyan))
        pulse.beat()
        tv(view, R.id.tvFinderBand).text = "Getting closer"
        tv(view, R.id.tvFinderTrend).text = "Signal strengthening"
        tv(view, R.id.tvFinderDetail).text = "Signal -62 dBm"
        paparazzi.snapshot(view, "MemberFigure06")
    }

    @Test
    fun memberFigure07_sos_alert_dialog() {
        val view: View = paparazzi.inflate(R.layout.dialog_sos_alert)
        darkBg(view)
        tv(view, R.id.tvSosPopupWho).text = "Maria Santos · ID 8E549C"
        tv(view, R.id.tvSosPopupMessage).text = "Need medical aid. Flood water rising."
        tv(view, R.id.tvSosPopupDistance).text = "450 m away"
        tv(view, R.id.tvSosPopupHint).text = "If it is safe, go to them or alert a responder."
        paparazzi.snapshot(view, "MemberFigure07")
    }

    @Test
    fun memberFigure08_coordinate_card() {
        val view: View = paparazzi.inflate(R.layout.item_coordinate_card)
        darkBg(view)
        tv(view, R.id.tvCoordName).text = "Maria Santos"
        tv(view, R.id.tvCoordStatus).text = "Open"
        tv(view, R.id.tvCoordId).text = "ID 8E549C"
        tv(view, R.id.tvCoordMessage).text = "Need medical aid. Flood water rising."
        tv(view, R.id.tvCoordDecimal).text = "10.315700, 123.885400"
        tv(view, R.id.tvCoordDms).text = "10°18'56.5\"N 123°53'07.4\"E"
        tv(view, R.id.tvCoordDistance).text = "450 M away · head NW (315°)"
        tv(view, R.id.tvCoordArrow).text = "↑"
        tv(view, R.id.tvCoordVertical).text = "About 6 m above you (±14 m)"
        tv(view, R.id.tvCoordAge).text = "Position updated 4 min ago"
        paparazzi.snapshot(view, "MemberFigure08")
    }
}
