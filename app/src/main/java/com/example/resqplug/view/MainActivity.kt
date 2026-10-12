package com.example.resqplug.view
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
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
import com.example.resqplug.view.helpers.SplashAnimator
import com.example.resqplug.view.helpers.TestOverrideDialog
import com.example.resqplug.view.widgets.StarfieldView

class MainActivity : AppCompatActivity(), MainContract.View {

    private lateinit var presenter: MainPresenter
    private lateinit var animator: SplashAnimator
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
        animator = SplashAnimator(lifecycleScope)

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

        animator.startSteppedSearching(tvSearchingStatus) {
            presenter.isDeviceConnected || presenter.isConnecting
        }
        animator.startEmoticonBlink(tvEmoticon)
        animator.startStarfieldTwinkle(starfieldView)

        presenter.onNewUsbIntent(intent)

        btnConnectBluetooth.setOnClickListener {
            presenter.onBluetoothConnectClicked()
        }
        btnTestOverride.setOnClickListener {
            TestOverrideDialog.show(this) { presenter.onTestOverrideClicked() }
        }
    }

    override fun onStart() {
        super.onStart()
        usbReceiver = UsbConnectionReceiver(
            onDeviceAttached = { device -> presenter.onUsbDeviceAttached(device) },
            onDeviceDetached = { device -> presenter.onUsbDeviceDetached(device) }
        )
        registerReceiver(usbReceiver, usbReceiver!!.createIntentFilter())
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
        animator.startSteppedSearching(tvSearchingStatus) {
            presenter.isDeviceConnected || presenter.isConnecting
        }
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
        animator.runLinking(tvSearchingStatus, initialStatus, getColor(initialColorRes), dotFrames, onLinked)
    }

    override fun showLinkedAndShowNodeId(linkedStatus: String, linkedColorRes: Int, nodeId: String) {
        tvSearchingStatus.text = linkedStatus
        tvSearchingStatus.setTextColor(getColor(linkedColorRes))
        tvDeviceId.text = "NODE ID: $nodeId"
        tvDeviceId.visibility = View.VISIBLE
    }

    override fun fadeToDashboard(info: MainContract.ConnectionInfo) {
        val mainLayout = findViewById<FrameLayout>(R.id.main)
        animator.fadeToBlack(mainLayout) {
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
        animator.afterDelay(resetDelayMs) {
            tvSearchingStatus.text = getString(R.string.splash_searching)
            tvSearchingStatus.setTextColor(getColor(R.color.accent_green))
            showSearchingAnimation()
        }
    }

    override fun onDetachedReset() {
        tvSearchingStatus.text = getString(R.string.splash_searching)
        tvSearchingStatus.setTextColor(getColor(R.color.accent_green))
        tvDeviceId.visibility = View.GONE
        showSearchingAnimation()
    }

    // endregion
}
