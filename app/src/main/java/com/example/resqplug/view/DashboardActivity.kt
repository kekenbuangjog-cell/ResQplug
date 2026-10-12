package com.example.resqplug.view
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.resqplug.R
import com.example.resqplug.model.transport.HardwareBridge
import com.example.resqplug.model.data.ChatMessage
import com.example.resqplug.model.data.Priority
import com.example.resqplug.model.engine.MeshEngine
import com.example.resqplug.model.data.UserRole
import com.example.resqplug.presenter.DashboardContract
import com.example.resqplug.presenter.DashboardPresenter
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

    // Bottom Nav Views
    private lateinit var navDashboard: LinearLayout
    private lateinit var navSos: LinearLayout
    private lateinit var navMessages: LinearLayout
    private lateinit var navSettings: LinearLayout
    private lateinit var tvNavDashboardIcon: TextView
    private lateinit var tvNavDashboardText: TextView
    private lateinit var tvNavSosIcon: TextView
    private lateinit var tvNavSosText: TextView
    private lateinit var tvNavMessagesIcon: TextView
    private lateinit var tvNavMessagesText: TextView
    private lateinit var tvNavSettingsIcon: TextView
    private lateinit var tvNavSettingsText: TextView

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

    private lateinit var usbHelper: com.example.resqplug.model.transport.UsbDeviceHelper
    private var usbReceiver: com.example.resqplug.model.transport.UsbConnectionReceiver? = null

    val MeshEngine = MeshEngine {
        runOnUiThread {
            onTestOverrideUpdated()
        }
    }

    private lateinit var presenter: DashboardPresenter

    private var activeTab = Tab.DASHBOARD

    enum class Tab {
        DASHBOARD, SOS_HUB, MESSAGES, SETTINGS
    }

    private val bridgePacketListener = { packet: String ->
        if (packet.contains("|LORA:OFFLINE") || packet.contains("[LORA_STATUS:OFFLINE]") ||
            packet.contains("|LORA:ONLINE_433MHZ") || packet.contains("[LORA_STATUS:ONLINE_433MHZ]")
        ) {
            runOnUiThread { presenter.refreshRfStatus() }
        }
    }

    private val bridgeConnectionListener = { isConnected: Boolean, _: HardwareBridge.Transport ->
        runOnUiThread { presenter.onHardwareConnectionChanged(isConnected) }
    }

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

        usbHelper = com.example.resqplug.model.transport.UsbDeviceHelper(this)

        presenter = DashboardPresenter(this, MeshEngine)
        presenter.attachView(this)

        // Init Header views
        tvNodeId = findViewById(R.id.tvNodeId)
        tvBatteryPct = findViewById(R.id.tvBatteryPct)
        tvRfStatus = findViewById(R.id.tvRfStatus)
        val btnExitSession = findViewById<TextView>(R.id.btnExitSession)

        btnExitSession.setOnClickListener {
            presenter.onExitSession()
            Toast.makeText(this, "[ ⏻ SESSION CLOSED - OFFLINE ]", Toast.LENGTH_SHORT).show()
            finishAffinity()
        }

        // Init Bottom Nav views
        navDashboard = findViewById(R.id.nav_dashboard)
        navSos = findViewById(R.id.nav_sos)
        navMessages = findViewById(R.id.nav_messages)
        navSettings = findViewById(R.id.nav_settings)
        tvNavDashboardIcon = findViewById(R.id.tvNavDashboardIcon)
        tvNavDashboardText = findViewById(R.id.tvNavDashboardText)
        tvNavSosIcon = findViewById(R.id.tvNavSosIcon)
        tvNavSosText = findViewById(R.id.tvNavSosText)
        tvNavMessagesIcon = findViewById(R.id.tvNavMessagesIcon)
        tvNavMessagesText = findViewById(R.id.tvNavMessagesText)
        tvNavSettingsIcon = findViewById(R.id.tvNavSettingsIcon)
        tvNavSettingsText = findViewById(R.id.tvNavSettingsText)

        // Get device telemetry from intent or phone hardware
        val intentNodeId = intent.getStringExtra("NODE_ID") ?: intent.getStringExtra("DEVICE_ID")
        val resolvedNodeId = if (!intentNodeId.isNullOrEmpty() && intentNodeId != "UNKNOWN") {
            intentNodeId
        } else {
            usbHelper.getPhoneNodeId(this)
        }

        val intentHardwareName = intent.getStringExtra("HARDWARE_NAME") ?: "ESP32 Node"
        val intentDeviceSerial = intent.getStringExtra("DEVICE_SERIAL") ?: ""
        val intentVendorId = intent.getStringExtra("VENDOR_ID") ?: ""
        val intentProductId = intent.getStringExtra("PRODUCT_ID") ?: ""
        val intentTransportMode = intent.getStringExtra("TRANSPORT") ?: "USB"
        val intentDongleId = intent.getStringExtra("DONGLE_ID") ?: ""

        val shortId = resolvedNodeId.takeLast(6).uppercase()
        tvNodeId.text = getString(R.string.dash_node_id, "#$shortId")
        tvBatteryPct.text = getString(R.string.dash_battery_pct, 100)

        // Set initial fragment if first load
        if (savedInstanceState == null) {
            selectTab(Tab.DASHBOARD)
        }

        // Bottom Nav Listeners
        navDashboard.setOnClickListener { selectTab(Tab.DASHBOARD) }
        navSos.setOnClickListener { selectTab(Tab.SOS_HUB) }
        navMessages.setOnClickListener { selectTab(Tab.MESSAGES) }
        navSettings.setOnClickListener { selectTab(Tab.SETTINGS) }

        // Load saved User Role (default to CITIZEN if not set)
        val savedRoleStr = getSharedPreferences("resqplug_prefs", MODE_PRIVATE)
            .getString("USER_ROLE", "CITIZEN") ?: "CITIZEN"
        val loadedRole = try { UserRole.valueOf(savedRoleStr) } catch (e: Exception) { UserRole.CITIZEN }

        // Load saved Callsign / Name from SharedPreferences (or prompt if first boot)
        val savedName = getSharedPreferences("resqplug_prefs", MODE_PRIVATE)
            .getString("USER_NAME", "") ?: ""

        presenter.onSessionReady(
            nodeId = resolvedNodeId,
            dongleId = intentDongleId,
            transportMode = intentTransportMode,
            hardwareName = intentHardwareName,
            deviceSerial = intentDeviceSerial,
            vendorId = intentVendorId,
            productId = intentProductId,
            userName = savedName,
            userRole = loadedRole
        )

        if (savedName.isEmpty()) {
            showNameDialog()
        }

        // Starfield background (8 FPS retro twinkle)
        val starfieldView = findViewById<StarfieldView>(R.id.dashStarfield)
        startStarfieldTwinkle(starfieldView)
    }

    override fun onStart() {
        super.onStart()

        // Register USB receiver to handle unplug & replug in real time
        usbReceiver = com.example.resqplug.model.transport.UsbConnectionReceiver(
            onDeviceAttached = { device -> onUsbDeviceAttached(device) },
            onDeviceDetached = { device -> onUsbDeviceDetached(device) }
        )
        registerReceiver(usbReceiver, usbReceiver!!.createIntentFilter())

        // Check if currently connected via USB or inherited from Bridge
        val connectedDevice = usbHelper.findResQPlugDevice()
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

        HardwareBridge.addConnectionStateListener(bridgeConnectionListener)
        HardwareBridge.addPacketListener(bridgePacketListener)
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
        usbReceiver?.let { unregisterReceiver(it) }
        presenter.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        HardwareBridge.removeConnectionStateListener(bridgeConnectionListener)
        HardwareBridge.removePacketListener(bridgePacketListener)
        presenter.onDestroy()
        presenter.detachView()
    }

    // region DashboardContract.View

    override fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun applyRfStatus(status: DashboardContract.RfStatus) {
        tvRfStatus.text = status.text
        tvRfStatus.setTextColor(ContextCompat.getColor(this, status.colorRes))
    }

    override fun updateSosNavBadge(openSosCount: Int) {
        tvNavSosText.text = if (openSosCount > 0) "SOS ($openSosCount)" else "SOS Hub"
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
        selectTab(Tab.DASHBOARD)
    }

    // endregion

    private fun onUsbDeviceAttached(device: android.hardware.usb.UsbDevice) {
        if (!usbHelper.isResQPlugDevice(device)) return
        runOnUiThread {
            presenter.onUsbAttached(
                hardwareName = usbHelper.getHardwareName(device),
                deviceSerial = usbHelper.getSerialNumber(device),
                vendorId = usbHelper.getVendorIdHex(device),
                productId = usbHelper.getProductIdHex(device)
            )
        }
    }

    private fun onUsbDeviceDetached(@Suppress("UNUSED_PARAMETER") device: android.hardware.usb.UsbDevice) {
        runOnUiThread {
            presenter.onUsbDetached()
        }
    }

    fun isHardwareConnected(): Boolean {
        return presenter.isHardwareConnected()
    }

    fun selectTab(tab: Tab) {
        // Restrict SOS Hub tab to verified Responders and Commanders only
        if (tab == Tab.SOS_HUB && !presenter.canOpenSosTab(presenter.userRole)) {
            selectTab(Tab.DASHBOARD)
            return
        }

        activeTab = tab

        val fragment: Fragment = when (tab) {
            Tab.DASHBOARD -> DashboardFragment()
            Tab.SOS_HUB -> SosHubFragment()
            Tab.MESSAGES -> MessagesFragment()
            Tab.SETTINGS -> SettingsFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainerView, fragment)
            .commit()

        updateBottomNavUI(tab)
    }

    private fun updateBottomNavUI(tab: Tab) {
        val activeColor = ContextCompat.getColor(this, R.color.accent_green)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_gray)
        val alertRed = ContextCompat.getColor(this, R.color.alert_red)

        tvNavDashboardIcon.setTextColor(if (tab == Tab.DASHBOARD) activeColor else inactiveColor)
        tvNavDashboardText.setTextColor(if (tab == Tab.DASHBOARD) activeColor else inactiveColor)
        navDashboard.isSelected = (tab == Tab.DASHBOARD)

        // Only show SOS Hub tab to verified Responders & Commanders
        val isAuthorizedResponder = presenter.canOpenSosTab(presenter.userRole)
        navSos.visibility = if (isAuthorizedResponder) View.VISIBLE else View.GONE

        val openSosCount = MeshEngine.getOpenSosCount()
        tvNavSosIcon.setTextColor(if (tab == Tab.SOS_HUB) alertRed else if (openSosCount > 0) alertRed else inactiveColor)
        tvNavSosText.setTextColor(if (tab == Tab.SOS_HUB) alertRed else inactiveColor)
        tvNavSosText.text = if (openSosCount > 0) "SOS ($openSosCount)" else "SOS Hub"
        navSos.isSelected = (tab == Tab.SOS_HUB)

        tvNavMessagesIcon.setTextColor(if (tab == Tab.MESSAGES) activeColor else inactiveColor)
        tvNavMessagesText.setTextColor(if (tab == Tab.MESSAGES) activeColor else inactiveColor)
        navMessages.isSelected = (tab == Tab.MESSAGES)

        tvNavSettingsIcon.setTextColor(if (tab == Tab.SETTINGS) activeColor else inactiveColor)
        tvNavSettingsText.setTextColor(if (tab == Tab.SETTINGS) activeColor else inactiveColor)
        navSettings.isSelected = (tab == Tab.SETTINGS)
    }

    fun openDirectChatWithCitizen(citizenName: String) {
        selectTab(Tab.MESSAGES)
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
        val openSosCount = MeshEngine.getOpenSosCount()
        updateSosNavBadge(openSosCount)
        refreshCurrentFragment()
    }

    private fun showNameDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_name_input, null)
        val etUserName = dialogView.findViewById<EditText>(R.id.etUserName)
        val btnOk = dialogView.findViewById<Button>(R.id.btnDialogOk)

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.black)

        btnOk.setOnClickListener {
            val name = etUserName.text.toString().trim()
            if (name.isNotEmpty()) {
                presenter.onNameChanged(name)
                refreshCurrentFragment()
                dialog.dismiss()
            } else {
                Toast.makeText(this, "Please enter your name / callsign", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    fun showEditNameDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_name_input, null)
        val etUserName = dialogView.findViewById<EditText>(R.id.etUserName)
        val btnOk = dialogView.findViewById<Button>(R.id.btnDialogOk)

        if (userName.isNotEmpty()) {
            etUserName.setText(userName)
            etUserName.setSelection(userName.length)
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.black)

        btnOk.setOnClickListener {
            val name = etUserName.text.toString().trim()
            if (name.isNotEmpty()) {
                presenter.onNameChanged(name)
                refreshCurrentFragment()
                Toast.makeText(this, "[ CALLSIGN UPDATED: $name ]", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            } else {
                Toast.makeText(this, "Please enter your name / callsign", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    fun updateUserRole(role: UserRole) {
        presenter.onRoleChanged(role)

        // If downgraded to Citizen while currently on SOS Hub tab, redirect to Dashboard
        if (role == UserRole.CITIZEN && activeTab == Tab.SOS_HUB) {
            selectTab(Tab.DASHBOARD)
        } else {
            updateBottomNavUI(activeTab)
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
