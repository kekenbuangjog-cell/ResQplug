package com.example.resqplug.view
import android.os.Bundle
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.resqplug.R
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.transport.UsbDeviceHelper
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.engine.MeshEngine
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.presenter.DashboardContract
import com.example.resqplug.presenter.DashboardPresenter
import com.example.resqplug.view.helpers.BottomNavHelper
import com.example.resqplug.view.helpers.NameDialogs
import com.example.resqplug.view.helpers.UsbSessionBinder
import com.example.resqplug.view.widgets.StarfieldView
import com.example.resqplug.view.fragments.DashboardFragment
import com.example.resqplug.view.fragments.MessagesFragment
import com.example.resqplug.view.fragments.SettingsFragment
import com.example.resqplug.view.fragments.SosHubFragment
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DashboardActivity : AppCompatActivity(), DashboardContract.View {

    private val frameDurationMs = 125L // 8 FPS

    private lateinit var tvNodeId: TextView
    private lateinit var tvBatteryPct: TextView
    private lateinit var tvRfStatus: TextView
    private lateinit var bottomNav: BottomNavHelper
    private lateinit var usbBinder: UsbSessionBinder
    private lateinit var usbHelper: UsbDeviceHelper

    // Public properties read by fragments — delegate to presenter
    val userName: String get() = presenter.userName
    val nodeId: String get() = presenter.nodeId
    val deviceId: String get() = presenter.nodeId
    val hardwareName: String get() = presenter.hardwareName
    val deviceSerial: String get() = presenter.deviceSerial
    val vendorId: String get() = presenter.vendorId
    val productId: String get() = presenter.productId
    val userRole: UserRole get() = presenter.userRole
    val isUsbConnected: Boolean get() = presenter.isUsbConnected
    val transportMode: String get() = presenter.transportMode
    val dongleId: String get() = presenter.dongleId

    val MeshEngine = MeshEngine {
        runOnUiThread { onTestOverrideUpdated() }
    }

    private lateinit var presenter: DashboardPresenter

    private var activeTab = BottomNavHelper.Tab.DASHBOARD

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.dashMain)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        usbHelper = UsbDeviceHelper(this)
        presenter = DashboardPresenter(this, MeshEngine)
        presenter.attachView(this)

        tvNodeId = findViewById(R.id.tvNodeId)
        tvBatteryPct = findViewById(R.id.tvBatteryPct)
        tvRfStatus = findViewById(R.id.tvRfStatus)
        bottomNav = BottomNavHelper(this)
        bottomNav.bind(findViewById(android.R.id.content))

        usbBinder = UsbSessionBinder(
            activity = this,
            usbHelper = usbHelper,
            onUsbAttached = { name, serial, vid, pid -> presenter.onUsbAttached(name, serial, vid, pid) },
            onUsbDetached = { presenter.onUsbDetached() },
            onRfPacket = { _ -> presenter.refreshRfStatus() },
            onHardwareConnectionChanged = { connected -> presenter.onHardwareConnectionChanged(connected) }
        )

        findViewById<TextView>(R.id.btnExitSession).setOnClickListener {
            presenter.onExitSession()
            Toast.makeText(this, "[ ⏻ SESSION CLOSED - OFFLINE ]", Toast.LENGTH_SHORT).show()
            finishAffinity()
        }

        // Get device telemetry from intent or phone hardware
        val intentNodeId = intent.getStringExtra("NODE_ID") ?: intent.getStringExtra("DEVICE_ID")
        val resolvedNodeId = if (!intentNodeId.isNullOrEmpty() && intentNodeId != "UNKNOWN") {
            intentNodeId
        } else {
            usbHelper.getPhoneNodeId(this)
        }

        val shortId = resolvedNodeId.takeLast(6).uppercase()
        tvNodeId.text = getString(R.string.dash_node_id, "#$shortId")
        tvBatteryPct.text = getString(R.string.dash_battery_pct, 100)

        // Set initial fragment if first load
        if (savedInstanceState == null) {
            selectTab(BottomNavHelper.Tab.DASHBOARD)
        }

        bottomNav.setOnTabSelected { tab -> selectTab(tab) }

        // Load saved User Role (default to CITIZEN if not set)
        val prefs = getSharedPreferences("resqplug_prefs", MODE_PRIVATE)
        val savedRoleStr = prefs.getString("USER_ROLE", "CITIZEN") ?: "CITIZEN"
        val loadedRole = try { UserRole.valueOf(savedRoleStr) } catch (e: Exception) { UserRole.CITIZEN }
        val savedName = prefs.getString("USER_NAME", "") ?: ""

        presenter.onSessionReady(
            nodeId = resolvedNodeId,
            dongleId = intent.getStringExtra("DONGLE_ID") ?: "",
            transportMode = intent.getStringExtra("TRANSPORT") ?: "USB",
            hardwareName = intent.getStringExtra("HARDWARE_NAME") ?: "ESP32 Node",
            deviceSerial = intent.getStringExtra("DEVICE_SERIAL") ?: "",
            vendorId = intent.getStringExtra("VENDOR_ID") ?: "",
            productId = intent.getStringExtra("PRODUCT_ID") ?: "",
            userName = savedName,
            userRole = loadedRole
        )

        if (savedName.isEmpty()) {
            showNameDialog()
        }

        startStarfieldTwinkle(findViewById(R.id.dashStarfield))
    }

    override fun onStart() {
        super.onStart()
        usbBinder.register()

        // Check if currently connected via USB or inherited from Bridge
        val connectedDevice = usbBinder.scanExisting()
        presenter.onUsbScanResult(connectedDevice)
        if (connectedDevice != null) {
            presenter.onUsbAttached(
                hardwareName = usbHelper.getHardwareName(connectedDevice),
                deviceSerial = usbHelper.getSerialNumber(connectedDevice),
                vendorId = usbHelper.getVendorIdHex(connectedDevice),
                productId = usbHelper.getProductIdHex(connectedDevice)
            )
        } else if (HardwareBridge.isConnected()) {
            if (presenter.hardwareName.isEmpty() || presenter.hardwareName == "ESP32 Node") {
                presenter.onUsbAttached(
                    hardwareName = HardwareBridge.hardwareName,
                    deviceSerial = presenter.deviceSerial,
                    vendorId = presenter.vendorId,
                    productId = presenter.productId
                )
            }
        }

        presenter.onStart()
    }

    override fun onResume() {
        super.onResume()
        presenter.onResume()
    }

    override fun onPause() {
        super.onPause()
        presenter.onPause()
    }

    override fun onStop() {
        super.onStop()
        usbBinder.unregister()
        presenter.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        presenter.onDestroy()
        presenter.detachView()
    }

    // region DashboardContract.View

    override fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun applyRfStatus(status: DashboardContract.RfStatus) {
        tvRfStatus.text = status.text
        tvRfStatus.setTextColor(androidx.core.content.ContextCompat.getColor(this, status.colorRes))
    }

    override fun updateSosNavBadge(openSosCount: Int) {
        bottomNav.updateSosBadge(openSosCount)
    }

    override fun refreshCurrentFragment() {
        val currentFrag = supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
        when (currentFrag) {
            is SettingsFragment -> currentFrag.updateSettingsInfo()
            is MessagesFragment -> currentFrag.refreshMeshComms()
            is DashboardFragment -> currentFrag.updateMeshHealth()
            is SosHubFragment -> currentFrag.refreshSosIncidents()
        }
    }

    override fun redirectFromSosToDashboard() {
        selectTab(BottomNavHelper.Tab.DASHBOARD)
    }

    // endregion

    fun isHardwareConnected(): Boolean = presenter.isHardwareConnected()

    fun selectTab(tab: BottomNavHelper.Tab) {
        // Restrict SOS Hub tab to verified Responders and Commanders only
        if (tab == BottomNavHelper.Tab.SOS_HUB && !presenter.canOpenSosTab(presenter.userRole)) {
            selectTab(BottomNavHelper.Tab.DASHBOARD)
            return
        }

        activeTab = tab

        val fragment: Fragment = when (tab) {
            BottomNavHelper.Tab.DASHBOARD -> DashboardFragment()
            BottomNavHelper.Tab.SOS_HUB -> SosHubFragment()
            BottomNavHelper.Tab.MESSAGES -> MessagesFragment()
            BottomNavHelper.Tab.SETTINGS -> SettingsFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainerView, fragment)
            .commit()

        bottomNav.render(activeTab, presenter.canOpenSosTab(presenter.userRole), MeshEngine.getOpenSosCount())
    }

    fun openDirectChatWithCitizen(citizenName: String) {
        selectTab(BottomNavHelper.Tab.MESSAGES)
        supportFragmentManager.executePendingTransactions()
        val frag = supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
        if (frag is MessagesFragment) {
            frag.openDirectChatForCitizen(citizenName)
        }
    }

    fun sendBroadcastMessage(
        text: String,
        priority: Priority,
        channel: String = "BROADCAST",
        recipientId: String? = null,
        recipientName: String? = null
    ): ChatMessage {
        val msg = MeshEngine.sendMessage(text, priority, channel, recipientId, recipientName)
        val currentFrag = supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
        if (currentFrag is MessagesFragment) {
            currentFrag.refreshMeshComms()
        }
        return msg
    }

    private fun onTestOverrideUpdated() {
        updateSosNavBadge(MeshEngine.getOpenSosCount())
        refreshCurrentFragment()
    }

    private fun showNameDialog() {
        NameDialogs.showFirstBoot(this) { name ->
            presenter.onNameChanged(name)
            refreshCurrentFragment()
        }
    }

    fun showEditNameDialog() {
        NameDialogs.showEdit(this, userName) { name ->
            presenter.onNameChanged(name)
            refreshCurrentFragment()
            Toast.makeText(this, "[ CALLSIGN UPDATED: $name ]", Toast.LENGTH_SHORT).show()
        }
    }

    fun updateUserRole(role: UserRole) {
        presenter.onRoleChanged(role)

        // If downgraded to Citizen while currently on SOS Hub tab, redirect to Dashboard
        if (role == UserRole.CITIZEN && activeTab == BottomNavHelper.Tab.SOS_HUB) {
            selectTab(BottomNavHelper.Tab.DASHBOARD)
        } else {
            bottomNav.render(activeTab, presenter.canOpenSosTab(presenter.userRole), MeshEngine.getOpenSosCount())
        }

        refreshCurrentFragment()
    }

    private fun startStarfieldTwinkle(starfieldView: StarfieldView) {
        lifecycleScope.launch {
            while (isActive) {
                delay(frameDurationMs)
                starfieldView.tick()
            }
        }
    }
}
