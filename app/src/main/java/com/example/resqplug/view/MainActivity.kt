package com.example.resqplug.view
import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.resqplug.R
import com.example.resqplug.model.transport.UsbConnectionReceiver
import com.example.resqplug.presenter.MainContract
import com.example.resqplug.presenter.MainPresenter
import com.example.resqplug.view.widgets.StarfieldView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), MainContract.View {

    private val frameDurationMs = 125L // 8 FPS = 125ms per frame step
    private val loadingDelayMs = 2000L // 2s simulated connecting sequence

    private lateinit var presenter: MainPresenter
    private var usbReceiver: UsbConnectionReceiver? = null

    private lateinit var tvEmoticon: TextView
    private lateinit var tvSearchingStatus: TextView
    private lateinit var tvDeviceId: TextView
    private lateinit var btnConnectBluetooth: Button
    private lateinit var btnTestOverride: Button
    private lateinit var starfieldView: StarfieldView

    private lateinit var bluetoothPermissionLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        presenter = MainPresenter(this)

        tvEmoticon = findViewById(R.id.tvEmoticon)
        tvSearchingStatus = findViewById(R.id.tvSearchingStatus)
        tvDeviceId = findViewById(R.id.tvDeviceId)
        btnConnectBluetooth = findViewById(R.id.btnConnectBluetooth)
        btnTestOverride = findViewById(R.id.btnTestOverride)
        starfieldView = findViewById(R.id.starfieldView)

        bluetoothPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val granted = permissions.entries.all { it.value }
            presenter.onBluetoothPermissionResult(granted)
        }

        presenter.attachView(this)

        // 8 FPS Stepped Dot Searching Animation
        startSteppedSearchingAnimation()

        // 8 FPS Emoticon Blink
        startEmoticonBlink()

        // 8 FPS Starfield Twinkle
        startStarfieldTwinkle(starfieldView)

        // Handle USB intent from manifest auto-launch (e.g. app launched by plugging in device)
        presenter.onNewUsbIntent(intent)

        // Handle Bluetooth Connection Button
        btnConnectBluetooth.setOnClickListener {
            presenter.onBluetoothConnectClicked()
        }

        // Handle Test Override Code Button
        btnTestOverride.setOnClickListener {
            presenter.onTestOverrideClicked()
        }
    }

    override fun onStart() {
        super.onStart()

        // Register USB attach/detach receiver
        usbReceiver = UsbConnectionReceiver(
            onDeviceAttached = { device -> presenter.onUsbDeviceAttached(device) },
            onDeviceDetached = { device -> presenter.onUsbDeviceDetached(device) }
        )
        registerReceiver(usbReceiver, usbReceiver!!.createIntentFilter())

        // Scan for already-connected devices (e.g. device was already plugged in before app launched)
        presenter.scanForExistingDevices()
    }

    override fun onStop() {
        super.onStop()
        usbReceiver?.let { unregisterReceiver(it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        presenter.detachView()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        presenter.onNewUsbIntent(intent)
    }

    // region MainContract.View

    override fun showSearchingAnimation() {
        startSteppedSearchingAnimation()
    }

    override fun showToast(message: String, long: Boolean) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    override fun showStatus(text: String, colorRes: Int) {
        tvSearchingStatus.text = text
        tvSearchingStatus.setTextColor(getColor(colorRes))
    }

    override fun requestBluetoothPermissions(permissions: Array<String>) {
        bluetoothPermissionLauncher.launch(permissions)
    }

    override fun runLinkingAnimation(
        initialStatus: String,
        initialColorRes: Int,
        dotFrames: Array<String>,
        onLinked: () -> Unit
    ) {
        lifecycleScope.launch {
            tvSearchingStatus.text = initialStatus
            tvSearchingStatus.setTextColor(getColor(initialColorRes))

            var step = 0
            val totalTicks = (loadingDelayMs / frameDurationMs).toInt()
            for (tick in 0 until totalTicks) {
                delay(frameDurationMs * 2)
                tvSearchingStatus.text = dotFrames[step % dotFrames.size]
                step++
            }

            onLinked()
        }
    }

    override fun showLinkedAndShowNodeId(linkedStatus: String, linkedColorRes: Int, nodeId: String) {
        tvSearchingStatus.text = linkedStatus
        tvSearchingStatus.setTextColor(getColor(linkedColorRes))
        tvDeviceId.text = "NODE ID: $nodeId"
        tvDeviceId.visibility = View.VISIBLE
    }

    override fun fadeToDashboard(info: MainContract.ConnectionInfo) {
        val mainLayout = findViewById<FrameLayout>(R.id.main)

        // Create fade overlay
        val fadeOverlay = View(this)
        fadeOverlay.setBackgroundColor(Color.BLACK)
        fadeOverlay.alpha = 0f
        mainLayout.addView(fadeOverlay)

        lifecycleScope.launch {
            // 8 ticks x 125ms = 1000ms fade to black
            for (tick in 0 until 8) {
                delay(frameDurationMs)
                val alpha = (tick + 1) * 0.125f
                fadeOverlay.alpha = alpha.coerceAtMost(1f)
            }
            fadeOverlay.alpha = 1f

            // Launch dashboard with Phone Node ID and attached dongle telemetry
            val intent = Intent(this@MainActivity, DashboardActivity::class.java).apply {
                putExtra("NODE_ID", info.nodeId)
                putExtra("DEVICE_ID", info.nodeId)
                putExtra("DONGLE_ID", info.dongleId)
                putExtra("HARDWARE_NAME", info.hardwareName)
                putExtra("DEVICE_SERIAL", info.serial)
                putExtra("VENDOR_ID", info.vendorId)
                putExtra("PRODUCT_ID", info.productId)
                putExtra("TRANSPORT", info.transportMode)
            }
            startActivity(intent)
            finish()
        }
    }

    override fun showFailedAndReset(failStatus: String, failColorRes: Int, toastMessage: String, resetDelayMs: Long) {
        tvSearchingStatus.text = failStatus
        tvSearchingStatus.setTextColor(getColor(failColorRes))
        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            delay(resetDelayMs)
            tvSearchingStatus.text = getString(R.string.splash_searching)
            tvSearchingStatus.setTextColor(getColor(R.color.accent_green))
            startSteppedSearchingAnimation()
        }
    }

    override fun onDetachedReset() {
        lifecycleScope.launch {
            tvSearchingStatus.text = getString(R.string.splash_searching)
            tvSearchingStatus.setTextColor(getColor(R.color.accent_green))
            tvDeviceId.visibility = View.GONE
            startSteppedSearchingAnimation()
        }
    }

    // endregion

    private fun showTestOverrideDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_test_override, null)
        val etTestCode = dialogView.findViewById<EditText>(R.id.etTestCode)
        val tvFeedback = dialogView.findViewById<TextView>(R.id.tvTestFeedback)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelTest)
        val btnSubmit = dialogView.findViewById<Button>(R.id.btnSubmitTest)

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSubmit.setOnClickListener {
            val code = etTestCode.text.toString().trim()
            if (code.equals("T3ST", ignoreCase = true)) {
                dialog.dismiss()
                presenter.onTestOverrideClicked()
            } else {
                tvFeedback.text = "[ ACCESS DENIED: INVALID CODE ]"
                tvFeedback.visibility = View.VISIBLE
            }
        }

        dialog.show()
    }

    private fun startSteppedSearchingAnimation() {
        lifecycleScope.launch {
            val dotPatterns = arrayOf(
                "[ SEARCHING FOR RESQPLUG DEVICE     ]",
                "[ SEARCHING FOR RESQPLUG DEVICE .   ]",
                "[ SEARCHING FOR RESQPLUG DEVICE . . ]",
                "[ SEARCHING FOR RESQPLUG DEVICE . . . ]"
            )
            var step = 0
            while (isActive) {
                if (!presenter.isDeviceConnected && !presenter.isConnecting) {
                    delay(frameDurationMs * 2) // Step dots every 250ms (2 ticks at 8 FPS)
                    tvSearchingStatus.text = dotPatterns[step % dotPatterns.size]
                    step++
                } else {
                    delay(frameDurationMs)
                }
            }
        }
    }

    private fun startEmoticonBlink() {
        lifecycleScope.launch {
            var isOn = true
            while (isActive) {
                delay(frameDurationMs * 4) // Blink every 500ms (4 ticks at 8 FPS)
                isOn = !isOn
                tvEmoticon.alpha = if (isOn) 1.0f else 0.2f
            }
        }
    }

    private fun startStarfieldTwinkle(starfieldView: StarfieldView) {
        lifecycleScope.launch {
            while (isActive) {
                delay(frameDurationMs) // Tick every 125ms (8 FPS)
                starfieldView.tick()
            }
        }
    }
}
