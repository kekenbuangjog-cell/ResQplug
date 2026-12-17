package com.example.resqplug

import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import org.junit.Rule
import org.junit.Test

class FigureRenderTest {

    @get:Rule
    val paparazzi = Paparazzi(
        theme = "Theme.ResQplug",
        renderingMode = RenderingMode.SHRINK
    )

    private fun tv(root: View, id: Int): TextView = root.findViewById(id)

    private fun applyMeshBakes(root: View) {
        tv(root, R.id.tvMeshActive).text = "📡 Active Nodes in Range: 5 reachable"
        tv(root, R.id.tvMeshNearest).text = "🟢 Nearest Link: -68 dBm (Direct / 1 Hop)"
        tv(root, R.id.tvMeshFarthest).text = "🔁 Furthest Reach: 3 Hops away (~4.2 km)"
    }

    private fun applyResponderSettingsBakes(root: View) {
        tv(root, R.id.tvSettingsNodeName).text = "Callsign / Name: Juan"
        tv(root, R.id.tvSettingsDeviceId).text = "Phone UID: #8E549C"
        tv(root, R.id.tvSettingsFrequency).text = "Frequency: 433.00 MHz (ISM)"
        val badge = tv(root, R.id.tvSettingsRoleBadge)
        badge.text = "[ RESPONDER ]"
        badge.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_amber))
        badge.setBackgroundResource(R.drawable.badge_role_responder)
        tv(root, R.id.tvSettingsRoleDesc).text =
            "Verified First Responder (MDRRMO / Medic / Tanod). Field triage clearance."
        root.findViewById<View>(R.id.btnSettingsResetRole).visibility = View.VISIBLE
    }

    private fun applyClearanceBakes(root: View) {
        val header = tv(root, R.id.tvClearanceHeader)
        header.text = "[ RESPONDER CLEARANCE ACTIVATED ]"
        header.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_amber))
        val badge = tv(root, R.id.tvClearanceBadge)
        badge.text = "[ RESPONDER ]"
        badge.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_amber))
        badge.setBackgroundResource(R.drawable.badge_role_responder)
        tv(root, R.id.tvClearanceDesc).text =
            "Field triage and emergency dispatch capabilities are now unlocked in the SOS Hub."
    }

    private fun applyCitizenSettingsBakes(root: View) {
        tv(root, R.id.tvSettingsNodeName).text = "Callsign / Name: Juan"
        tv(root, R.id.tvSettingsDeviceId).text = "Phone UID: #8E549C"
        tv(root, R.id.tvSettingsFrequency).text = "Frequency: 433.00 MHz (ISM)"
        val badge = tv(root, R.id.tvSettingsRoleBadge)
        badge.text = "[ CITIZEN ]"
        badge.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.accent_green))
        badge.setBackgroundResource(R.drawable.badge_role_citizen)
        tv(root, R.id.tvSettingsRoleDesc).text =
            "Standard citizen profile. Reports emergency & status updates."
        root.findViewById<View>(R.id.btnSettingsResetRole).visibility = View.GONE
    }

    private fun applyCommanderSettingsBakes(root: View) {
        tv(root, R.id.tvSettingsNodeName).text = "Callsign / Name: Juan"
        tv(root, R.id.tvSettingsDeviceId).text = "Phone UID: #8E549C"
        tv(root, R.id.tvSettingsFrequency).text = "Frequency: 433.00 MHz (ISM)"
        val badge = tv(root, R.id.tvSettingsRoleBadge)
        badge.text = "[ COMMANDER ]"
        badge.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_red))
        badge.setBackgroundResource(R.drawable.badge_role_commander)
        tv(root, R.id.tvSettingsRoleDesc).text =
            "Verified Incident Commander. Full official advisory & broadcast clearance."
        root.findViewById<View>(R.id.btnSettingsResetRole).visibility = View.VISIBLE
    }

    private fun applyCommanderClearanceBakes(root: View) {
        val header = tv(root, R.id.tvClearanceHeader)
        header.text = "[ COMMANDER CLEARANCE ACTIVATED ]"
        header.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_red))
        val badge = tv(root, R.id.tvClearanceBadge)
        badge.text = "[ COMMANDER ]"
        badge.setTextColor(ContextCompat.getColor(paparazzi.context, R.color.alert_red))
        badge.setBackgroundResource(R.drawable.badge_role_commander)
        tv(root, R.id.tvClearanceDesc).text =
            "Command authority active. Unlocks Official Bulletins, Mesh Silence override, and Evacuation Orders."
    }

    @Test
    fun figure01_splash() {
        val view: View = paparazzi.inflate(R.layout.figure_01_splash)
        paparazzi.snapshot(view, "Figure10")
    }

    @Test
    fun figure02_name_dialog() {
        val view: View = paparazzi.inflate(R.layout.figure_02_name_dialog)
        view.findViewById<EditText>(R.id.etUserName).setText("Juan")
        paparazzi.snapshot(view, "Figure11")
    }

    @Test
    fun figure03_dashboard_citizen() {
        val view: View = paparazzi.inflate(R.layout.figure_03_dashboard_citizen)
        applyMeshBakes(view)
        paparazzi.snapshot(view, "Figure12")
    }

    @Test
    fun figure11_messages_citizen() {
        val view: View = paparazzi.inflate(R.layout.figure_11_messages_citizen)
        paparazzi.snapshot(view, "Figure13")
    }

    @Test
    fun figure10_chat() {
        val view: View = paparazzi.inflate(R.layout.figure_10_chat)
        paparazzi.snapshot(view, "Figure14")
    }

    @Test
    fun figure12_settings_citizen() {
        val view: View = paparazzi.inflate(R.layout.figure_12_settings_citizen)
        applyCitizenSettingsBakes(view)
        paparazzi.snapshot(view, "Figure15")
    }

    @Test
    fun figure13_dashboard_responder() {
        val view: View = paparazzi.inflate(R.layout.figure_13_dashboard_responder)
        applyMeshBakes(view)
        paparazzi.snapshot(view, "Figure16")
    }

    @Test
    fun figure06_messages() {
        val view: View = paparazzi.inflate(R.layout.figure_06_messages)
        paparazzi.snapshot(view, "Figure17")
    }

    @Test
    fun figure05_sos_hub() {
        val view: View = paparazzi.inflate(R.layout.figure_05_sos_hub)
        paparazzi.snapshot(view, "Figure18")
    }

    @Test
    fun figure07_settings() {
        val view: View = paparazzi.inflate(R.layout.figure_07_settings)
        applyResponderSettingsBakes(view)
        paparazzi.snapshot(view, "Figure19")
    }

    @Test
    fun figure09_clearance_granted() {
        val view: View = paparazzi.inflate(R.layout.figure_09_clearance_granted)
        applyResponderSettingsBakes(view)
        applyClearanceBakes(view)
        paparazzi.snapshot(view, "Figure20")
    }

    @Test
    fun figure08_compose_bulletin() {
        val view: View = paparazzi.inflate(R.layout.figure_08_compose_bulletin)
        applyMeshBakes(view)
        view.findViewById<View>(R.id.layoutCommanderControls).visibility = View.VISIBLE
        view.findViewById<EditText>(R.id.etBulletinContent).setText(
            "Evacuation Order: Residents of Zone B proceed to Banilad Gym. Bring essentials. Monitor 433 MHz mesh for updates."
        )
        paparazzi.snapshot(view, "Figure22")
    }

    @Test
    fun figure14_chat_commander() {
        val view: View = paparazzi.inflate(R.layout.figure_14_chat_commander)
        paparazzi.snapshot(view, "Figure23")
    }

    @Test
    fun figure15_settings_commander() {
        val view: View = paparazzi.inflate(R.layout.figure_15_settings_commander)
        applyCommanderSettingsBakes(view)
        paparazzi.snapshot(view, "Figure24")
    }

    @Test
    fun figure16_clearance_commander() {
        val view: View = paparazzi.inflate(R.layout.figure_16_clearance_commander)
        applyCommanderSettingsBakes(view)
        applyCommanderClearanceBakes(view)
        paparazzi.snapshot(view, "Figure25")
    }
}
