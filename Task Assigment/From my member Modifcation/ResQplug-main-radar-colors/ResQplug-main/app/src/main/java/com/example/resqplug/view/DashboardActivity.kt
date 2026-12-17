package com.example.resqplug.view
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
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
import com.example.resqplug.model.engine.RescuerShare
import com.example.resqplug.model.engine.SosFeed
import com.example.resqplug.model.engine.SosSession
import com.example.resqplug.model.engine.TeamBeacon
import com.example.resqplug.model.location.GeoMath
import com.example.resqplug.model.location.LocationTracker
import com.example.resqplug.view.helpers.SosAlerter
import com.example.resqplug.view.helpers.SosPopup
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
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
    private lateinit var tvRoleChip: TextView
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

    // GPS for the SOS pin. Tracking is reference-counted in LocationTracker.
    private var trackingLocation = false
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startLocationTracking()
        } else {
            Toast.makeText(
                this,
                "Allow PRECISE location to share your coordinates, or your SOS will be sent without them.",
                Toast.LENGTH_LONG
            ).show()
        }
        maybeAskNotificationPermission()
    }

    // Without this exemption some phones (Xiaomi, Oppo, Vivo, Samsung "sleeping apps"...) kill the
    // background service even though it is a foreground service.
    private var askedBatteryOptimization = false

    private fun promptBatteryOptimizationIfNeeded() {
        if (askedBatteryOptimization) return
        val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        askedBatteryOptimization = true
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Keep SOS running")
            .setMessage(
                "To keep sending your SOS and location while the screen is off or the app is closed, " +
                    "allow ResQPlug to run without battery restrictions."
            )
            .setPositiveButton("ALLOW") { _, _ ->
                try {
                    startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            android.net.Uri.parse("package:$packageName")
                        )
                    )
                } catch (e: Exception) {
                    startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            .setNegativeButton("LATER", null)
            .show()
    }

    // Everyone needs notifications to be alerted to new SOS calls (Android 13+).
    private var askedNotificationPermission = false
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* alerts still vibrate + beep in-app if denied */ maybeAskBeaconPermission() }

    private fun maybeAskNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) { maybeAskBeaconPermission(); return }
        if (askedNotificationPermission) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED) { maybeAskBeaconPermission(); return }
        askedNotificationPermission = true
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Android 12+: a phone with an active SOS broadcasts a tiny Bluetooth beacon (so rescuers can
    // find it up close), and rescuers scan for it. Ask once, up front, so an SOS is never delayed.
    private var askedBeaconPermission = false
    private val beaconPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* the phone finder simply stays off if denied */ }

    private fun maybeAskBeaconPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || askedBeaconPermission) return
        val missing = listOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_SCAN)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) return
        askedBeaconPermission = true
        beaconPermissionLauncher.launch(missing.toTypedArray())
    }

    /** Called when the screen starts and after the user grants permission. */
    private fun startLocationTracking() {
        if (trackingLocation) return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (!LocationTracker.hasPermission(this)) return
        LocationTracker.start(this, this, LocationTracker.Rate.IDLE)
        trackingLocation = true
    }

    /** Asks for the location permission if it is still missing. Safe to call repeatedly. */
    fun ensureLocationPermission() {
        if (LocationTracker.hasPermission(this)) {
            startLocationTracking()
            maybeAskNotificationPermission()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.dashMain)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // The SOS session and rescuer sharing outlive this screen; (re)attach them and resume
        // anything that was running when the app was last closed or killed.
        SosSession.init(applicationContext)
        RescuerShare.init(applicationContext)
        SosSession.resumeIfSaved()
        RescuerShare.resumeIfSaved()

        // A new SOS from someone else: tell this phone's owner, whoever they are.
        //  - Rescuers: alarm + exact distance + "view coordinates".
        //  - Community: shorter alert + approximate distance (no exact position).
        MeshEngine.onNewSos = { incident ->
            runOnUiThread {
                val asRescuer = presenter.userRole == UserRole.RESPONDER || presenter.userRole == UserRole.COMMANDER
                val fix = LocationTracker.currentFix()
                val lat = incident.latitude
                val lon = incident.longitude
                val meters = if (fix != null && lat != null && lon != null) {
                    GeoMath.distanceMeters(fix.latitude, fix.longitude, lat, lon)
                } else null
                val distanceText = meters?.let { if (asRescuer) GeoMath.formatDistancePrecise(it) else GeoMath.formatApprox(it) }

                SosAlerter.alert(this, incident, distanceText, asRescuer)

                // App is open: also show a pop-up window over the screen.
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    SosPopup.show(this, incident, distanceText, asRescuer) {
                        if (incident.hasLocation) {
                            startActivity(CoordinatesActivity.intentFor(this, MeshEngine.getSosIncidents(), incident.id))
                        } else {
                            selectTab(BottomNavHelper.Tab.SOS_HUB)
                        }
                    }
                }
            }
        }

        usbHelper = UsbDeviceHelper(this)
        presenter = DashboardPresenter(this, MeshEngine)
        presenter.attachView(this)

        tvNodeId = findViewById(R.id.tvNodeId)
        tvBatteryPct = findViewById(R.id.tvBatteryPct)
        tvRoleChip = findViewById(R.id.tvRoleChip)
        renderRoleChip()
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
            Toast.makeText(this, "Session closed · offline", Toast.LENGTH_SHORT).show()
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
        ensureLocationPermission()
        syncTeamBeacon()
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
        TeamBeacon.stop()
        if (trackingLocation) {
            LocationTracker.stop(this)
            trackingLocation = false
        }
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

    fun openDirectChatWithCitizen(citizenName: String, citizenId: String? = null) {
        selectTab(BottomNavHelper.Tab.MESSAGES)
        supportFragmentManager.executePendingTransactions()
        val frag = supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
        if (frag is MessagesFragment) {
            frag.openDirectChatForCitizen(citizenName, citizenId)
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
        SosFeed.publish(MeshEngine.getSosIncidents()) // keeps the rescuer map live
        if (SosSession.isLive() || RescuerShare.isActive()) promptBatteryOptimizationIfNeeded()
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
            Toast.makeText(this, "CALLSIGN UPDATED: $name", Toast.LENGTH_SHORT).show()
        }
    }

    /** Shows who you are in the app: Citizen, Responder or Commander. */
    private fun renderRoleChip() {
        val (label, colorRes) = when (presenter.userRole) {
            UserRole.CITIZEN -> "Citizen" to R.color.accent_green
            UserRole.RESPONDER -> "Responder" to R.color.radar_responder
            UserRole.COMMANDER -> "Commander" to R.color.alert_red
        }
        tvRoleChip.text = label
        tvRoleChip.setTextColor(androidx.core.content.ContextCompat.getColor(this, colorRes))
    }

    /** Rescuers appear as orange dots on each other's radar while the app is open. */
    private fun syncTeamBeacon() {
        val rescuer = presenter.userRole == UserRole.RESPONDER || presenter.userRole == UserRole.COMMANDER
        if (rescuer) {
            TeamBeacon.start(MeshEngine.userNode.id, MeshEngine.userNode.name.ifEmpty { "Responder" })
        } else {
            TeamBeacon.stop()
        }
    }

    fun updateUserRole(role: UserRole) {
        presenter.onRoleChanged(role)
        renderRoleChip()
        syncTeamBeacon()
        maybeAskNotificationPermission()

        // If downgraded to Citizen while currently on SOS Hub tab, redirect to Dashboard
        if (role == UserRole.CITIZEN && activeTab == BottomNavHelper.Tab.SOS_HUB) {
            selectTab(BottomNavHelper.Tab.DASHBOARD)
        } else {
            bottomNav.render(activeTab, presenter.canOpenSosTab(presenter.userRole), MeshEngine.getOpenSosCount())
        }

        refreshCurrentFragment()
    }

    // The background is static now: no animation loop (it used to wake the CPU 8 times a second).
    private fun startStarfieldTwinkle(starfieldView: StarfieldView) {}
}
