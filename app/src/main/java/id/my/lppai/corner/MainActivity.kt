package id.my.lppai.corner

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import id.my.lppai.corner.prayer.DetectedLocation
import id.my.lppai.corner.prayer.LocationHelper
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import id.my.lppai.corner.theme.LPPAICornerTheme
import id.my.lppai.corner.ui.screens.AppTab
import id.my.lppai.corner.ui.screens.HomeScreen
import id.my.lppai.corner.ui.screens.KetakmiranScreen
import id.my.lppai.corner.ui.screens.PortalWebViewHolder
import id.my.lppai.corner.ui.screens.PortalWebViewScreen
import id.my.lppai.corner.ui.screens.QuranScreen
import id.my.lppai.corner.ui.screens.TanyaUstadzScreen

private val NAV_SCRIM_LIGHT = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val NAV_SCRIM_DARK = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)

class MainActivity : ComponentActivity() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var geoCallback: GeolocationPermissions.Callback? = null
    private var geoOrigin: String? = null
    private var webPermissionRequest: PermissionRequest? = null

    private lateinit var appUpdateManager: AppUpdateManager
    private val portalWebViewHolder = PortalWebViewHolder()

    private var activeTab by mutableStateOf(AppTab.HOME)
    private var detectedLocation by mutableStateOf(
        DetectedLocation(
            latitude = PrayerTimeCalculator.DEFAULT_LAT,
            longitude = PrayerTimeCalculator.DEFAULT_LNG,
            cityName = PrayerTimeCalculator.DEFAULT_CITY,
            isGpsDetected = false
        )
    )
    private var quranFullscreen by mutableStateOf(false)
    /** Bertambah setiap notifikasi balasan diketuk: membuka tab Pertanyaan Saya di Tanya Ustadz. */
    private var ustadzChatRequest by mutableStateOf(0)
    /** Ustadz/admin: percakapan penanya yang dibuka dari notifikasi. */
    private var ustadzThreadRequest by mutableStateOf(0L)
    private var isLocating by mutableStateOf(false)

    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val dataString = result.data?.dataString
            if (dataString != null) {
                filePathCallback?.onReceiveValue(arrayOf(Uri.parse(dataString)))
            } else if (result.data?.clipData != null) {
                val clipData = result.data?.clipData
                val uris = Array(clipData!!.itemCount) { i -> clipData.getItemAt(i).uri }
                filePathCallback?.onReceiveValue(uris)
            } else {
                filePathCallback?.onReceiveValue(null)
            }
        } else {
            filePathCallback?.onReceiveValue(null)
        }
        filePathCallback = null
    }

    private val locationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            LocationHelper.hasLocationPermission(this)

        if (geoCallback != null) {
            geoCallback?.invoke(geoOrigin, granted, false)
            geoCallback = null
            geoOrigin = null
        }

        if (granted) {
            refreshDeviceLocation()
        } else {
            isLocating = false
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            webPermissionRequest?.grant(webPermissionRequest?.resources)
        } else {
            webPermissionRequest?.deny()
        }
        webPermissionRequest = null
    }

    // Notifikasi dan lokasi diminta dalam satu permintaan: Android menolak permintaan izin
    // kedua selama dialog permintaan pertama masih tampil.
    private val startupPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            refreshDeviceLocation()
        }
    }

    private val inAppUpdateLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != RESULT_OK) {
            Toast.makeText(
                this,
                "Pembaruan aplikasi dibatalkan atau gagal. Anda bisa memperbaruinya nanti lewat Play Store.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupNotifications()
        setupInAppUpdates()
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocation()
        }
        if (savedInstanceState == null) {
            requestStartupPermissions()
            openFromIntent(intent)
        }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            // Ikon status bar gelap di mode terang dan sebaliknya; diulang saat mode berubah
            // karena activity tidak dibuat ulang (configChanges uiMode)
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(NAV_SCRIM_LIGHT, NAV_SCRIM_DARK) { darkTheme }
                )
                onDispose { }
            }
            LaunchedEffect(quranFullscreen) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (quranFullscreen) bars.hide(WindowInsetsCompat.Type.systemBars())
                else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            LPPAICornerTheme(darkTheme = darkTheme) {
                BackHandler(enabled = activeTab != AppTab.HOME) {
                    if (activeTab == AppTab.PORTAL && portalWebViewHolder.canGoBack()) {
                        portalWebViewHolder.goBack()
                    } else {
                        activeTab = AppTab.HOME
                    }
                }

                Scaffold(
                    bottomBar = {
                        if (!quranFullscreen) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            val navItems = listOf(
                                Triple(AppTab.HOME, "Beranda", Icons.Default.Home),
                                Triple(AppTab.QURAN, "Al-Qur'an", Icons.AutoMirrored.Filled.MenuBook),
                                Triple(AppTab.USTADZ, "Ustadz", Icons.Default.QuestionAnswer),
                                Triple(AppTab.TAKMIR, "Takmir", Icons.Default.Mosque),
                                Triple(AppTab.PORTAL, "Portal", Icons.Default.School),
                            )
                            navItems.forEach { (tab, label, icon) ->
                                NavigationBarItem(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = EmeraldPrimary,
                                        selectedTextColor = if (darkTheme) MaterialTheme.colorScheme.onSurface else EmeraldDark,
                                        indicatorColor = EmeraldSoft
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            // Saat bilah sistem disembunyikan, jangan sampai teks tertutup lubang kamera
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .imePadding()
                    ) {
                        when (activeTab) {
                            AppTab.HOME -> HomeScreen(
                                detectedLocation = detectedLocation,
                                isLocating = isLocating,
                                onRefreshLocation = { requestAndFetchLocation() },
                                onNavigateTab = { target -> activeTab = target }
                            )
                            AppTab.QURAN -> QuranScreen(
                                fullscreen = quranFullscreen,
                                onFullscreenChange = { quranFullscreen = it }
                            )
                            AppTab.USTADZ -> TanyaUstadzScreen(
                                onOpenPortal = { activeTab = AppTab.PORTAL },
                                openChatRequest = ustadzChatRequest,
                                openThreadId = ustadzThreadRequest,
                                onOpenRequestHandled = {
                                    ustadzChatRequest = 0
                                    ustadzThreadRequest = 0L
                                }
                            )
                            AppTab.TAKMIR -> KetakmiranScreen(
                                onOpenPortal = { activeTab = AppTab.PORTAL }
                            )
                            AppTab.PORTAL -> PortalWebViewScreen(
                                webViewHolder = portalWebViewHolder,
                                onRequestFileChooser = { callback, fileIntent ->
                                    filePathCallback?.onReceiveValue(null)
                                    filePathCallback = callback
                                    try {
                                        fileChooserLauncher.launch(fileIntent)
                                        true
                                    } catch (_: ActivityNotFoundException) {
                                        filePathCallback = null
                                        false
                                    }
                                },
                                onRequestLocationPermission = { origin, callback ->
                                    if (LocationHelper.hasLocationPermission(this@MainActivity)) {
                                        callback?.invoke(origin, true, false)
                                    } else {
                                        geoCallback = callback
                                        geoOrigin = origin
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                onRequestCameraPermission = { request ->
                                    if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            request.grant(request.resources)
                                        } else {
                                            webPermissionRequest = request
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    } else {
                                        request.grant(request.resources)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFromIntent(intent)
    }

    override fun onDestroy() {
        portalWebViewHolder.destroy()
        super.onDestroy()
    }

    private fun openFromIntent(intent: Intent?) {
        if (intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_SCREEN) == NotificationHelper.SCREEN_TANYA_USTADZ) {
            activeTab = AppTab.USTADZ
            ustadzThreadRequest = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, 0L)
            ustadzChatRequest++
            return
        }
        openPortalFromIntent(intent)
    }

    private fun openPortalFromIntent(intent: Intent?) {
        val targetUrl = extractAllowedNotificationUrl(intent) ?: return
        portalWebViewHolder.load(targetUrl)
        activeTab = AppTab.PORTAL
    }

    private fun extractAllowedNotificationUrl(intent: Intent?): String? {
        val rawUrl = intent?.getStringExtra(NotificationHelper.EXTRA_TARGET_URL)
            ?: intent?.getStringExtra("url")
            ?: return null
        return PortalUrl.toTrustedOrNull(rawUrl)
    }

    private fun requestAndFetchLocation() {
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun refreshDeviceLocation() {
        isLocating = true
        LocationHelper.fetchCurrentLocation(this) { result ->
            // Jangan ganti lokasi GPS yang sudah didapat dengan lokasi default
            if (result.isGpsDetected || !detectedLocation.isGpsDetected) {
                detectedLocation = result
            }
            isLocating = false
        }
    }

    private fun setupNotifications() {
        NotificationHelper.createNotificationChannel(this)
        NotificationHelper.initFirebaseMessaging(this)
    }

    private fun requestStartupPermissions() {
        val missing = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!LocationHelper.hasLocationPermission(this@MainActivity)) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (missing.isNotEmpty()) {
            startupPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun setupInAppUpdates() {
        appUpdateManager = AppUpdateManagerFactory.create(this)
        checkImmediateUpdate(isResumeCheck = false)
    }

    override fun onResume() {
        super.onResume()
        if (::appUpdateManager.isInitialized) {
            checkImmediateUpdate(isResumeCheck = true)
        }
    }

    private fun checkImmediateUpdate(isResumeCheck: Boolean) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                val shouldStartImmediate = if (isResumeCheck) {
                    appUpdateInfo.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                } else {
                    appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                }

                if (shouldStartImmediate) {
                    appUpdateManager.startUpdateFlowForResult(
                        appUpdateInfo,
                        inAppUpdateLauncher,
                        AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                    )
                }
            }
            .addOnFailureListener {
                // Play Store unavailable (e.g. sideloaded/debug build); ignore silently
            }
    }
}
