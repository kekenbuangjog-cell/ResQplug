package com.example.resqplug.view

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.resqplug.R
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.MarkerKind
import com.example.resqplug.model.data.RadarMarker
import com.example.resqplug.model.data.SosIncident
import com.example.resqplug.model.data.TriageStatus
import com.example.resqplug.model.engine.RadarFeed
import com.example.resqplug.model.engine.RescuerLocation
import com.example.resqplug.model.engine.RescuerTrack
import com.example.resqplug.model.engine.SosFeed
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.view.widgets.RadarView

/**
 * Shows the exact GPS coordinates of people who need help, instead of a map.
 *
 * Needs no map tiles, no internet and no signal: only GPS. Each person is a card with the
 * coordinates (decimal and degrees-minutes-seconds), how old the pin is, the live distance and
 * direction from this phone, and Copy / Share buttons so the numbers can be read out over a
 * voice radio or sent in any messaging app.
 *
 * Responder mode ([intentFor]): every SOS that has a GPS pin, most urgent first.
 * Citizen mode ([intentForCitizen]): my own coordinates and my rescuer's coordinates.
 */
class CoordinatesActivity : AppCompatActivity() {

    /** What has to stay live on a card: distance, direction and pin age. */
    private class CardRef(
        val lat: Double,
        val lon: Double,
        val updatedMs: Long?,
        val showDirection: Boolean,
        val altitudeM: Double?,
        val distance: TextView,
        val vertical: TextView,
        val age: TextView,
        val arrow: TextView,
        val id: String,
        val name: String,
        val color: Int,
        val view: View,
        val dotColor: Int,
        val shape: RadarView.Shape,
        val ringColor: Int,
        val dim: Boolean
    )

    private lateinit var container: LinearLayout
    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvGps: TextView
    private lateinit var radar: RadarView
    private lateinit var scroll: ScrollView
    private var selectedId: String? = null
    private var myId: String = ""
    private var fitAllRadar = false

    private val refs = mutableListOf<CardRef>()
    private var citizenMode = false
    private var focusId: String? = null
    private var rescuer: RescuerLocation? = null
    private var trackingLocation = false

    private var sensorManager: SensorManager? = null
    private var heading: Float? = null

    private val feedListener: (List<SosIncident>) -> Unit = { renderIncidents(it) }
    private val radarFeedListener: () -> Unit = {
        runOnUiThread { if (citizenMode) renderCitizen() else renderIncidents(SosFeed.incidents) }
    }
    private val trackListener: (RescuerLocation?) -> Unit = { r ->
        runOnUiThread {
            rescuer = r
            renderCitizen()
        }
    }
    private val fixListener: (LocationTracker.Fix) -> Unit = { fix ->
        runOnUiThread {
            renderGps(fix)
            refreshLive()
        }
    }
    private val ticker = object : Runnable {
        override fun run() {
            refreshLive()
            container.postDelayed(this, 5_000L)
        }
    }

    private val headingListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val rot = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rot, event.values)
            val o = FloatArray(3)
            SensorManager.getOrientation(rot, o)
            // Phone held upright (normal when walking): use the direction the back of the phone faces.
            if (Math.abs(o[1]) > 0.9f) {
                val remapped = FloatArray(9)
                SensorManager.remapCoordinateSystem(rot, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                SensorManager.getOrientation(remapped, o)
            }
            var deg = Math.toDegrees(o[0].toDouble()).toFloat()
            LocationTracker.currentFix()?.let {
                // magnetic north -> true north
                deg += GeomagneticField(it.latitude.toFloat(), it.longitude.toFloat(), 0f, System.currentTimeMillis()).declination
            }
            deg = (deg + 360f) % 360f
            val prev = heading
            // Ignore tiny wobbles: no re-draw, no extra work.
            if (prev != null) {
                var d = deg - prev
                if (d > 180f) d -= 360f
                if (d < -180f) d += 360f
                if (Math.abs(d) < 2f) return
            }
            heading = if (prev == null) deg else {
                var diff = deg - prev
                if (diff > 180f) diff -= 360f
                if (diff < -180f) diff += 360f
                (prev + diff * 0.15f + 360f) % 360f
            }
            radar.setHeading(heading)
            rotateArrows()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_coordinates)

        container = findViewById(R.id.coordContainer)
        tvTitle = findViewById(R.id.tvCoordTitle)
        tvSubtitle = findViewById(R.id.tvCoordSubtitle)
        tvGps = findViewById(R.id.tvCoordGps)
        findViewById<TextView>(R.id.btnCoordClose).setOnClickListener { finish() }
        radar = findViewById(R.id.coordRadar)
        scroll = findViewById(R.id.coordScroll)

        citizenMode = intent.getBooleanExtra(EXTRA_CITIZEN_MODE, false)
        myId = intent.getStringExtra(EXTRA_MY_ID) ?: ""
        focusId = intent.getStringExtra(EXTRA_FOCUS_ID)

        // Several people and nobody picked: show everyone. Otherwise zoom to the selected person.
        fitAllRadar = !citizenMode && focusId == null
        radar.setFitAll(fitAllRadar)
        radar.onTargetTapped = { id ->
            selectedId = id
            fitAllRadar = false
            radar.setFitAll(false)
            updateRadar()
            scrollToCard(id)
        }
        radar.onBackgroundTapped = {
            fitAllRadar = !fitAllRadar
            radar.setFitAll(fitAllRadar)
        }

        if (citizenMode) {
            tvTitle.text = "Your rescuer"
            tvSubtitle.text = "Your coordinates and your rescuer's coordinates. Stay where you are."
            rescuer = RescuerTrack.current
            renderCitizen()
        } else {
            tvTitle.text = "SOS coordinates"
            tvSubtitle.text = "Exact GPS coordinates of people asking for help. Copy or share them."
            renderIncidents(SosFeed.incidents)
        }
    }

    override fun onStart() {
        super.onStart()
        trackingLocation = LocationTracker.hasPermission(this)
        if (trackingLocation) LocationTracker.start(this, this, LocationTracker.Rate.LIVE)
        LocationTracker.addListener(fixListener)
        if (citizenMode) RescuerTrack.addListener(trackListener) else SosFeed.addListener(feedListener)
        RadarFeed.addListener(radarFeedListener)

        renderGps(LocationTracker.currentFix())
        refreshLive()
        container.postDelayed(ticker, 5_000L)

        // Compass: turns the direction arrow so it points the way you should walk.
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sensorManager?.registerListener(headingListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        } ?: radar.setHeading(null)
    }

    override fun onStop() {
        super.onStop()
        sensorManager?.unregisterListener(headingListener)
        container.removeCallbacks(ticker)
        LocationTracker.removeListener(fixListener)
        SosFeed.removeListener(feedListener)
        RadarFeed.removeListener(radarFeedListener)
        RescuerTrack.removeListener(trackListener)
        if (trackingLocation) {
            LocationTracker.stop(this)
            trackingLocation = false
        }
    }

    // region rendering

    private fun rank(s: TriageStatus) = when (s) {
        TriageStatus.OPEN -> 0
        TriageStatus.DISPATCHED -> 1
        TriageStatus.RESOLVED -> 2
    }

    private fun statusColor(s: TriageStatus) = ContextCompat.getColor(
        this,
        when (s) {
            TriageStatus.OPEN -> R.color.radar_sos
            TriageStatus.DISPATCHED -> R.color.radar_responder
            TriageStatus.RESOLVED -> R.color.text_gray
        }
    )

    private fun c(colorRes: Int) = ContextCompat.getColor(this, colorRes)

    /** Responder mode: one card per SOS that has a GPS pin. Rebuilt when the incident list changes. */
    private fun renderIncidents(incidents: List<SosIncident>) {
        container.removeAllViews()
        refs.clear()

        val me = LocationTracker.currentFix()
        val located = incidents.filter { it.hasLocation }.sortedWith(
            compareBy<SosIncident>(
                { if (it.id == focusId) 0 else 1 },
                { rank(it.triageStatus) },
                {
                    val lat = it.latitude
                    val lon = it.longitude
                    if (me == null || lat == null || lon == null) Double.MAX_VALUE
                    else GeoMath.distanceMeters(me.latitude, me.longitude, lat, lon)
                }
            )
        )

        if (located.isEmpty()) {
            addNote("No SOS with coordinates yet. They appear here as soon as one arrives.")
        }
        for (inc in located) {
            val lat = inc.latitude ?: continue
            val lon = inc.longitude ?: continue
            addCard(
                id = inc.id,
                idTag = IdFormat.tag(inc.id),
                name = inc.citizenName,
                message = inc.distressMessage,
                status = inc.triageStatus.label,
                color = statusColor(inc.triageStatus),
                lat = lat, lon = lon,
                updatedMs = inc.locationUpdatedMs,
                showDirection = true,
                altitudeM = inc.altitudeM,
                dotColor = c(R.color.radar_sos),
                shape = RadarView.Shape.CIRCLE,
                ringColor = if (inc.triageStatus == TriageStatus.DISPATCHED) c(R.color.radar_responder) else 0,
                dim = inc.triageStatus == TriageStatus.RESOLVED,
                canFind = true
            )
        }
        addMarkerCards(me, includeResponders = true, includeStatus = true)
        if (selectedId == null || refs.none { it.id == selectedId }) {
            selectedId = focusId?.takeIf { f -> refs.any { it.id == f } } ?: refs.firstOrNull { it.showDirection }?.id
        }
        refreshLive()
    }

    /** Citizen mode: my own coordinates (to read out) and my rescuer's coordinates. */
    private fun renderCitizen() {
        container.removeAllViews()
        refs.clear()

        val me = LocationTracker.currentFix()
        if (me != null) {
            addCard(
                id = "you",
                idTag = IdFormat.tag(myId),
                name = "You",
                message = "If you cannot send a message, read these numbers out to your rescuer.",
                status = "Your position",
                color = ContextCompat.getColor(this, R.color.signal_cyan),
                lat = me.latitude, lon = me.longitude,
                updatedMs = me.timeMs,
                showDirection = false,
                altitudeM = me.altitudeM
            )
        } else {
            addNote("Waiting for your GPS fix. Go near a window or outdoors if you can.")
        }

        val r = rescuer
        if (r != null) {
            addCard(
                id = "rescuer",
                idTag = IdFormat.tag(r.responderId),
                name = r.name,
                message = "Your rescuer is on the way. Stay where you are.",
                status = "En route",
                color = c(R.color.radar_responder),
                lat = r.latitude, lon = r.longitude,
                updatedMs = r.updatedMs,
                showDirection = true,
                altitudeM = r.altitudeM,
                dotColor = c(R.color.radar_responder),
                shape = RadarView.Shape.TRIANGLE
            )
        } else {
            addNote("Waiting for your rescuer's coordinates…")
        }
        addMarkerCards(me, includeResponders = false, includeStatus = false)
        selectedId = refs.firstOrNull { it.id == "rescuer" }?.id
        refreshLive()
    }

    /**
     * The non-SOS dots: responders (orange triangles), evacuation points (yellow squares) and
     * "I'm safe" reports (green diamonds). Nearest first within each kind.
     */
    private fun addMarkerCards(me: LocationTracker.Fix?, includeResponders: Boolean, includeStatus: Boolean) {
        fun dist(m: RadarMarker) =
            if (me == null) Double.MAX_VALUE else GeoMath.distanceMeters(me.latitude, me.longitude, m.latitude, m.longitude)
        val all = RadarFeed.all()
        fun of(kind: MarkerKind) = all.filter { it.kind == kind }.sortedBy { dist(it) }

        if (includeResponders) for (m in of(MarkerKind.RESPONDER)) {
            addCard(
                id = "RESPONDER:${m.id}", idTag = IdFormat.tag(m.id), name = m.name,
                message = "Rescuer on duty. Position shared by their phone.",
                status = MarkerKind.RESPONDER.label, color = c(R.color.radar_responder),
                lat = m.latitude, lon = m.longitude, updatedMs = m.updatedMs,
                showDirection = true, altitudeM = null,
                dotColor = c(R.color.radar_responder), shape = RadarView.Shape.TRIANGLE
            )
        }
        for (m in of(MarkerKind.EVAC)) {
            addCard(
                id = "EVAC:${m.id}", idTag = "", name = m.label.ifEmpty { "Evacuation point" },
                message = "Go here for shelter. Marked by ${m.name}.",
                status = MarkerKind.EVAC.label, color = c(R.color.radar_evac),
                lat = m.latitude, lon = m.longitude, updatedMs = m.updatedMs,
                showDirection = true, altitudeM = null,
                dotColor = c(R.color.radar_evac), shape = RadarView.Shape.SQUARE
            )
        }
        if (includeStatus) for (m in of(MarkerKind.STATUS)) {
            addCard(
                id = "STATUS:${m.id}", idTag = IdFormat.tag(m.id), name = m.name,
                message = m.label.ifEmpty { "Reported safe." },
                status = MarkerKind.STATUS.label, color = c(R.color.radar_status),
                lat = m.latitude, lon = m.longitude, updatedMs = m.updatedMs,
                showDirection = true, altitudeM = null,
                dotColor = c(R.color.radar_status), shape = RadarView.Shape.DIAMOND
            )
        }
    }

    private fun addNote(text: String) {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.text_gray))
            setPadding(0, 24, 0, 24)
        }
        container.addView(tv)
    }

    private fun addCard(
        id: String, idTag: String, name: String, message: String, status: String, color: Int,
        lat: Double, lon: Double, updatedMs: Long?, showDirection: Boolean, altitudeM: Double?,
        dotColor: Int = color,
        shape: RadarView.Shape = RadarView.Shape.CIRCLE,
        ringColor: Int = 0,
        dim: Boolean = false,
        canFind: Boolean = false
    ) {
        val card = layoutInflater.inflate(R.layout.item_coordinate_card, container, false)

        card.findViewById<TextView>(R.id.tvCoordName).text = name
        card.findViewById<TextView>(R.id.tvCoordId).apply {
            text = idTag
            visibility = if (idTag.isEmpty()) View.GONE else View.VISIBLE
        }
        card.findViewById<TextView>(R.id.tvCoordStatus).apply {
            text = status
            setTextColor(color)
        }
        card.findViewById<TextView>(R.id.tvCoordMessage).text = message
        card.findViewById<TextView>(R.id.tvCoordDecimal).text = GeoMath.formatDecimal(lat, lon)
        card.findViewById<TextView>(R.id.tvCoordDms).text = GeoMath.formatDms(lat, lon)

        val distance = card.findViewById<TextView>(R.id.tvCoordDistance)
        val arrow = card.findViewById<TextView>(R.id.tvCoordArrow)
        val age = card.findViewById<TextView>(R.id.tvCoordAge)
        val vertical = card.findViewById<TextView>(R.id.tvCoordVertical)
        // Rescuers can home in on the exact phone once GPS has brought them close.
        val findId = id
        val findName = name
        card.findViewById<Button>(R.id.btnCoordFind).apply {
            if (!citizenMode && canFind) {
                visibility = View.VISIBLE
                setOnClickListener { startActivity(PhoneFinderActivity.intentFor(this@CoordinatesActivity, findId, findName)) }
            }
        }
        if (!showDirection) {
            distance.visibility = View.GONE
            arrow.visibility = View.GONE
        }

        val shareText = "$name: ${GeoMath.formatDecimal(lat, lon)} (${GeoMath.formatDms(lat, lon)})"
        card.findViewById<Button>(R.id.btnCoordCopy).setOnClickListener {
            val text = GeoMath.formatDecimal(lat, lon)
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("Coordinates", text))
            Toast.makeText(this, "Copied: $text", Toast.LENGTH_SHORT).show()
        }
        card.findViewById<Button>(R.id.btnCoordShare).setOnClickListener {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(send, "Share coordinates"))
        }

        container.addView(card)
        refs.add(CardRef(lat, lon, updatedMs, showDirection, altitudeM, distance, vertical, age, arrow, id, name, color, card, dotColor, shape, ringColor, dim))
    }

    /** Updates distance, height difference, direction arrow and pin age without rebuilding (buttons stay tappable). */
    private fun refreshLive() {
        val me = LocationTracker.currentFix()
        for (r in refs) {
            r.age.text = r.updatedMs?.let { "Position updated ${GeoMath.formatAge(System.currentTimeMillis() - it)}" } ?: ""

            if (!r.showDirection) {
                // My own card: just my GPS height, so I can read it out.
                r.vertical.text = r.altitudeM?.let { "Your GPS altitude: ${it.toInt()} m (only accurate to about ±15 m)" } ?: ""
                r.vertical.visibility = if (r.vertical.text.isEmpty()) View.GONE else View.VISIBLE
                continue
            }
            if (me == null) {
                r.distance.text = "Waiting for your GPS fix…"
                r.vertical.visibility = View.GONE
                continue
            }

            val meters = GeoMath.distanceMeters(me.latitude, me.longitude, r.lat, r.lon)
            val bearing = GeoMath.bearingDegrees(me.latitude, me.longitude, r.lat, r.lon)
            val accuracy = me.accuracyM.toDouble()
            // Closer than GPS can resolve: say so honestly instead of showing a made-up number.
            r.distance.text = if (meters < Math.max(5.0, accuracy)) {
                "Very close: within GPS accuracy (±${accuracy.toInt()} m). Look around."
            } else {
                "${GeoMath.formatDistancePrecise(meters)} away · head ${GeoMath.compass8(bearing)} (${bearing.toInt()}°)" +
                    (if (!citizenMode && meters <= 60.0) "\nClose: use Find phone" else "")
            }

            // Above / below: GPS height is rough, so the wording includes how sure it can be.
            val mine = me.altitudeM
            val theirs = r.altitudeM
            r.vertical.visibility = View.VISIBLE
            r.vertical.text = if (mine != null && theirs != null) {
                GeoMath.describeVertical(theirs - mine, GeoMath.verticalUncertainty(me.verticalAccM?.toDouble()))
            } else {
                "Height difference unknown (a phone did not report its GPS altitude)"
            }
        }
        rotateArrows()
        updateRadar()
    }

    /** Puts everyone on the radar from their coordinates (no map, no internet). */
    private fun updateRadar() {
        val me = LocationTracker.currentFix()
        val targets = mutableListOf<RadarView.Target>()
        if (me != null) {
            val cosLat = Math.cos(Math.toRadians(me.latitude))
            for (r in refs) {
                if (!r.showDirection) continue
                val east = (r.lon - me.longitude) * 111_320.0 * cosLat
                val north = (r.lat - me.latitude) * 110_540.0
                targets.add(
                    RadarView.Target(r.id, r.name, east, north, r.dotColor, r.id == selectedId, r.shape, r.ringColor, r.dim)
                )
            }
        }
        radar.setData(me != null, targets)
    }

    private fun scrollToCard(id: String) {
        val card = refs.firstOrNull { it.id == id }?.view ?: return
        scroll.post { scroll.smoothScrollTo(0, container.top + card.top) }
    }

    /** The arrow points toward the person: relative to the way you face if the compass works, else relative to north. */
    private fun rotateArrows() {
        val me = LocationTracker.currentFix() ?: return
        val h = heading ?: 0f
        for (r in refs) {
            if (!r.showDirection) continue
            val bearing = GeoMath.bearingDegrees(me.latitude, me.longitude, r.lat, r.lon).toFloat()
            r.arrow.rotation = (bearing - h + 360f) % 360f
        }
    }

    private fun renderGps(fix: LocationTracker.Fix?) {
        if (fix == null) {
            tvGps.text = "GPS searching"
            tvGps.setTextColor(ContextCompat.getColor(this, R.color.alert_amber))
        } else {
            tvGps.text = "GPS ±${fix.accuracyM.toInt()} m"
            tvGps.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
        }
    }

    // endregion

    companion object {
        private const val EXTRA_FOCUS_ID = "focus_id"
        private const val EXTRA_CITIZEN_MODE = "citizen_mode"
        private const val EXTRA_MY_ID = "my_id"

        /**
         * Opens the coordinates of the SOS calls. [incidents] seeds the shared [SosFeed] so the
         * screen has data immediately and then follows live updates. [focusId] puts one person first.
         */
        fun intentFor(context: Context, incidents: List<SosIncident>, focusId: String? = null): Intent {
            SosFeed.publish(incidents)
            return Intent(context, CoordinatesActivity::class.java).putExtra(EXTRA_FOCUS_ID, focusId)
        }

        /** For the person being rescued: my coordinates and my rescuer's coordinates. */
        fun intentForCitizen(context: Context, myId: String = ""): Intent =
            Intent(context, CoordinatesActivity::class.java)
                .putExtra(EXTRA_CITIZEN_MODE, true)
                .putExtra(EXTRA_MY_ID, myId)
    }
}
