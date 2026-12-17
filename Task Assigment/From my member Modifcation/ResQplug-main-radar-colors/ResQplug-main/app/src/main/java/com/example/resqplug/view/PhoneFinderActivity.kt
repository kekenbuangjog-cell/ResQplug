package com.example.resqplug.view

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.resqplug.R
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.proximity.PhoneFinder
import com.example.resqplug.model.proximity.ProximityMath
import com.example.resqplug.view.widgets.PulseView

/**
 * The rescuer's "heartbeat sensor" for a phone: when the GPS has brought you close, this finds
 * the exact spot. It listens for the Bluetooth beacon that the victim's phone broadcasts during
 * an SOS. The pulse gets faster and bigger as you get closer, and tells you warmer / colder.
 *
 * Works phone to phone: no internet, no signal, no LoRa.
 */
class PhoneFinderActivity : AppCompatActivity() {

    private lateinit var pulse: PulseView
    private lateinit var tvBand: TextView
    private lateinit var tvTrend: TextView
    private lateinit var tvDetail: TextView
    private lateinit var tvHint: TextView
    private lateinit var btnHaptic: Button

    private var targetId = ""
    private var targetName = ""
    private var finder: PhoneFinder? = null
    private var last: PhoneFinder.Reading? = null
    private var hapticOn = true
    private val handler = Handler(Looper.getMainLooper())

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startFinder() else showProblem("Bluetooth permission is needed to find the phone. Allow it in Settings.")
    }

    /** One heartbeat, then schedule the next one: faster when the signal is stronger. */
    private val beatLoop = object : Runnable {
        override fun run() {
            val r = last
            val fresh = r != null && System.currentTimeMillis() - r.atMs < SIGNAL_TIMEOUT_MS
            if (fresh && r != null) {
                pulse.beat()
                if (hapticOn) vibrate()
                handler.postDelayed(this, ProximityMath.pulseIntervalMs(r.level))
            } else {
                if (r != null) renderLost()
                handler.postDelayed(this, 1_000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_phone_finder)

        pulse = findViewById(R.id.finderPulse)
        tvBand = findViewById(R.id.tvFinderBand)
        tvTrend = findViewById(R.id.tvFinderTrend)
        tvDetail = findViewById(R.id.tvFinderDetail)
        tvHint = findViewById(R.id.tvFinderHint)
        btnHaptic = findViewById(R.id.btnFinderHaptic)

        targetId = intent.getStringExtra(EXTRA_TARGET_ID) ?: ""
        targetName = intent.getStringExtra(EXTRA_TARGET_NAME) ?: "this person"
        findViewById<TextView>(R.id.tvFinderTarget).text = IdFormat.withTag(targetName, targetId)

        findViewById<TextView>(R.id.btnFinderClose).setOnClickListener { finish() }
        btnHaptic.setOnClickListener {
            hapticOn = !hapticOn
            btnHaptic.text = if (hapticOn) "Vibration with each pulse: On" else "Vibration with each pulse: Off"
        }
    }

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            startFinder()
        }
        handler.post(beatLoop)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(beatLoop)
        finder?.stop()
        finder = null
    }

    private fun startFinder() {
        if (finder != null) return
        val f = PhoneFinder(this, targetId) { reading -> runOnUiThread { render(reading) } }
        when (f.start()) {
            PhoneFinder.StartResult.OK -> finder = f
            PhoneFinder.StartResult.NO_PERMISSION -> showProblem("Bluetooth permission is needed to find the phone.")
            PhoneFinder.StartResult.BLUETOOTH_OFF -> showProblem("Turn on Bluetooth, then open this screen again.")
            PhoneFinder.StartResult.UNSUPPORTED -> showProblem("This phone cannot scan for Bluetooth beacons.")
        }
    }

    private fun render(r: PhoneFinder.Reading) {
        last = r
        val color = ContextCompat.getColor(
            this,
            when {
                r.level >= 70 -> R.color.accent_green
                r.level >= 40 -> R.color.alert_amber
                else -> R.color.text_gray
            }
        )
        pulse.setSignal(r.level, color)
        tvBand.text = r.band.label
        tvDetail.text = "Signal ${r.rssi} dBm"
        when (r.trend) {
            ProximityMath.Trend.WARMER -> {
                tvTrend.text = "Getting closer"
                tvTrend.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
            }
            ProximityMath.Trend.COLDER -> {
                tvTrend.text = "Moving away"
                tvTrend.setTextColor(ContextCompat.getColor(this, R.color.alert_red))
            }
            ProximityMath.Trend.STEADY -> {
                tvTrend.text = "Steady"
                tvTrend.setTextColor(ContextCompat.getColor(this, R.color.text_gray))
            }
        }
        tvHint.text = "This is a rough guide. Walls and rubble weaken the signal. Walk slowly and watch the pulse speed up."
    }

    private fun renderLost() {
        pulse.setSignal(0, ContextCompat.getColor(this, R.color.text_gray))
        tvBand.text = "Signal lost"
        tvTrend.text = ""
        tvDetail.text = ""
        tvHint.text = "Move a little and wait. The other phone needs Bluetooth on and an active SOS. " +
            "Heavy walls or rubble can block the signal."
    }

    private fun showProblem(message: String) {
        tvBand.text = "Cannot search"
        tvTrend.text = ""
        tvDetail.text = ""
        tvHint.text = message
    }

    private fun vibrate() {
        try {
            @Suppress("DEPRECATION")
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(35L, 160))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(35L)
            }
        } catch (e: Exception) {
            // best effort
        }
    }

    companion object {
        private const val EXTRA_TARGET_ID = "target_id"
        private const val EXTRA_TARGET_NAME = "target_name"
        private const val SIGNAL_TIMEOUT_MS = 5_000L

        /** [targetId] is the person's id or SOS incident id ("sos_" + node id both work). */
        fun intentFor(context: Context, targetId: String, targetName: String): Intent =
            Intent(context, PhoneFinderActivity::class.java)
                .putExtra(EXTRA_TARGET_ID, targetId)
                .putExtra(EXTRA_TARGET_NAME, targetName)
    }
}
