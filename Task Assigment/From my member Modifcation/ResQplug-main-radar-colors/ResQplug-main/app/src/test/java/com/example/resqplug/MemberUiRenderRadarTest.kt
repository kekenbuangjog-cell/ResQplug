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
import com.example.resqplug.view.widgets.RadarView
import org.junit.Rule
import org.junit.Test

/**
 * Renders the SOS coordinates screen (FrameLayout + weighted ScrollView root) at exact
 * device size. V_SCROLL shrank it to content width, so NORMAL + a content-sized device.
 */
class MemberUiRenderRadarTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = memberDeviceConfig(3520),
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
    fun memberFigure05_radar_coordinates() {
        val view: View = paparazzi.inflate(R.layout.activity_coordinates)
        fullScreen(view)
        tv(view, R.id.tvCoordSubtitle).text = "2 open SOS · GPS fix acquired · radar shows exact positions"
        val radar = view.findViewById<RadarView>(R.id.coordRadar)
        radar.setData(
            hasFix = true,
            targets = listOf(
                RadarView.Target(
                    id = "maria", label = "Maria",
                    eastM = 120.0, northM = 180.0,
                    color = color(R.color.radar_sos),
                    selected = true, shape = RadarView.Shape.CIRCLE
                ),
                RadarView.Target(
                    id = "juan", label = "Juan",
                    eastM = -220.0, northM = 90.0,
                    color = color(R.color.radar_sos),
                    selected = false, shape = RadarView.Shape.CIRCLE, dim = true
                ),
                RadarView.Target(
                    id = "reyes", label = "Reyes",
                    eastM = 60.0, northM = -150.0,
                    color = color(R.color.radar_responder),
                    selected = false, shape = RadarView.Shape.TRIANGLE
                ),
                RadarView.Target(
                    id = "evac", label = "Evac",
                    eastM = -140.0, northM = -190.0,
                    color = color(R.color.radar_evac),
                    selected = false, shape = RadarView.Shape.SQUARE
                )
            )
        )
        val container = view.findViewById<LinearLayout>(R.id.coordContainer)

        fun bakeCard(card: View, name: String, status: String, id: String, message: String,
                     dec: String, dms: String, dist: String, arrow: String, vertical: String, age: String) {
            tv(card, R.id.tvCoordName).text = name
            tv(card, R.id.tvCoordStatus).text = status
            tv(card, R.id.tvCoordId).text = id
            tv(card, R.id.tvCoordMessage).text = message
            tv(card, R.id.tvCoordDecimal).text = dec
            tv(card, R.id.tvCoordDms).text = dms
            tv(card, R.id.tvCoordDistance).text = dist
            tv(card, R.id.tvCoordArrow).text = arrow
            tv(card, R.id.tvCoordVertical).text = vertical
            tv(card, R.id.tvCoordAge).text = age
        }

        val card1: View = paparazzi.inflate(R.layout.item_coordinate_card)
        bakeCard(
            card1, "Maria Santos", "Open", "ID 8E549C",
            "Need medical aid. Flood water rising.",
            "10.315700, 123.885400", "10°18'56.5\"N 123°53'07.4\"E",
            "450 M away · head NW (315°)", "↑",
            "About 6 m above you (±14 m)", "Position updated 4 min ago"
        )
        container.addView(card1)

        val card2: View = paparazzi.inflate(R.layout.item_coordinate_card)
        bakeCard(
            card2, "Juan Dela Cruz", "Dispatched", "ID C4B912",
            "Trapped on rooftop, 5 people.",
            "10.312100, 123.889900", "10°18'43.6\"N 123°53'23.6\"E",
            "1.2 KM away · head SE (142°)", "↘",
            "Roughly level with you (±18 m)", "Position updated 2 min ago"
        )
        container.addView(card2)
        paparazzi.snapshot(view, "MemberFigure05")
    }
}
