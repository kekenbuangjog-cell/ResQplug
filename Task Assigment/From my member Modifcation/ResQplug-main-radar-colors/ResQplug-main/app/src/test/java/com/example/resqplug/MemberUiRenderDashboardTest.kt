package com.example.resqplug

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import org.junit.Rule
import org.junit.Test

/**
 * Renders the dashboard (ScrollView root) at exact device size.
 * V_SCROLL shrank it to content width, so NORMAL + a content-sized device is used.
 */
class MemberUiRenderDashboardTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = memberDeviceConfig(2700),
        theme = "Theme.ResQplug",
        renderingMode = RenderingMode.NORMAL,
        useDeviceResolution = true
    )

    private fun tv(root: View, id: Int): TextView = root.findViewById(id)

    private fun color(id: Int): Int = ContextCompat.getColor(paparazzi.context, id)

    private fun fullScreen(view: View) {
        val width = paparazzi.context.resources.displayMetrics.widthPixels
        view.minimumWidth = width
        view.layoutParams = ViewGroup.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT)
        view.setBackgroundColor(color(R.color.bg_black))
    }

    @Test
    fun memberFigure02_dashboard_responder() {
        val view: View = paparazzi.inflate(R.layout.fragment_dashboard)
        fullScreen(view)
        tv(view, R.id.tvStatMesh).text = "5"
        tv(view, R.id.tvStatLora).text = "ONLINE"
        tv(view, R.id.tvStatGps).text = "FIX"
        view.findViewById<View>(R.id.layoutResponderOverview).visibility = View.VISIBLE
        tv(view, R.id.tvRoleOpen).text = "2"
        tv(view, R.id.tvRoleEnRoute).text = "1"
        tv(view, R.id.tvRoleNearest).text = "450 m"
        tv(view, R.id.tvMyCoords).text = "10.315700, 123.885400"
        tv(view, R.id.tvMyDms).text = "10°18'56.5\"N 123°53'07.4\"E"
        tv(view, R.id.tvMyAccuracy).text = "GPS accuracy ±8 m"
        tv(view, R.id.tvBulletinSource).text = "Official bulletin"
        tv(view, R.id.tvBulletinText).text =
            "Evacuation center at Banilad Elementary School is open. Bring water and IDs."
        tv(view, R.id.tvBulletinUpdated).text = "Updated 12:41 by Commander Reyes"
        tv(view, R.id.tvMeshActive).text = "📡 Active Nodes in Range: 5 reachable"
        tv(view, R.id.tvMeshNearest).text = "🟢 Nearest Link: -68 dBm (Direct / 1 Hop)"
        tv(view, R.id.tvMeshFarthest).text = "🔁 Furthest Reach: 3 Hops away (~4.2 km)"
        paparazzi.snapshot(view, "MemberFigure02")
    }
}
