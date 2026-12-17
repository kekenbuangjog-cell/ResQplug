package com.example.resqplug

import android.view.View
import android.widget.TextView
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import org.junit.Rule
import org.junit.Test

class FigureTallRenderTest {

    @get:Rule
    val paparazzi = Paparazzi(
        theme = "Theme.ResQplug",
        renderingMode = RenderingMode.V_SCROLL
    )

    @Test
    fun figure04_dashboard_commander() {
        val view: View = paparazzi.inflate(R.layout.figure_04_dashboard_commander)
        view.findViewById<TextView>(R.id.tvMeshActive).text =
            "📡 Active Nodes in Range: 5 reachable"
        view.findViewById<TextView>(R.id.tvMeshNearest).text =
            "🟢 Nearest Link: -68 dBm (Direct / 1 Hop)"
        view.findViewById<TextView>(R.id.tvMeshFarthest).text =
            "🔁 Furthest Reach: 3 Hops away (~4.2 km)"
        view.findViewById<View>(R.id.layoutCommanderControls).visibility = View.VISIBLE
        paparazzi.snapshot(view, "Figure21")
    }
}
