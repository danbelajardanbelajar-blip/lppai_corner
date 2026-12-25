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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.LiveHelp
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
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
import id.my.lppai.corner.ui.screens.LocationDisclosureDialog
import id.my.lppai.corner.ui.screens.LocationPurpose
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import id.my.lppai.corner.theme.LPPAICornerTheme
import id.my.lppai.corner.update.ForceUpdateScreen
import id.my.lppai.corner.update.ForcedUpdate
import id.my.lppai.corner.update.UpdateGate
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import id.my.lppai.corner.theme.ThemePreference
import id.my.lppai.corner.theme.isAppInDarkTheme
import id.my.lppai.corner.ui.screens.LainnyaScreen
import id.my.lppai.corner.ui.main.AppBottomBar
import id.my.lppai.corner.ui.main.BottomItem
import id.my.lppai.corner.ui.splash.SeamlessMorphSplashOverlay
import androidx.compose.material.icons.filled.MoreHoriz
import id.my.lppai.corner.ui.screens.AppTab
import id.my.lppai.corner.ui.screens.HomeScreen
import id.my.lppai.corner.ui.screens.KetakmiranScreen
import id.my.lppai.corner.ui.screens.PortalWebViewHolder
import id.my.lppai.corner.ui.screens.PortalWebViewScreen
import id.my.lppai.corner.ui.screens.QuranScreen
import id.my.lppai.corner.ui.screens.TanyaUstadzScreen

private val NAV_SCRIM_LIGHT = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val NAV_SCRIM_DARK = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)
private val LOCATION_PERMISSIONS = listOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

class MainActivity : ComponentActivity() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var geoCallback: GeolocationPermissions.Callback? = null
    private var geoOrigin: String? = null
    private var webPermissionRequest: PermissionRequest? = null

    private lateinit var appUpdateManager: AppUpdateManager
    private var latestPlayUpdate: com.google.android.play.core.appupdate.AppUpdateInfo? = null
    private var optionalUpdateOffered = false
    /** Pengguna membatalkan layar Google Play; jangan langsung dibuka lagi sampai aplikasi dibuka berikutnya. */
    private var updateFlowDeclined = false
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
    /** Pengungkapan lokasi yang sedang tampil; izin lokasi hanya diminta setelah disetujui. */
    private var locationDisclosure by mutableStateOf<LocationDisclosure?>(null)

    private class LocationDisclosure(
        val purpose: LocationPurpose,
        val onAccept: () -> Unit,
        val onDecline: () -> Unit = {},
    )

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
        if (result.resultCode != RESULT_OK) updateFlowDeclined = true
        if (result.resultCode != RESULT_OK && UpdateGate.forced == null) {
            Toast.makeText(
                this,
                "Pembaruan aplikasi dibatalkan atau gagal. Anda bisa memperbaruinya nanti lewat Play Store.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemePreference.init(this)
        // Mulai dari lokasi GPS terakhir, supaya jadwal di layar sama dengan jadwal notifikasi
        id.my.lppai.corner.prayer.PrayerNotifier.savedLocation(this)?.let { detectedLocation = it }
        setupNotifications()
        setupInAppUpdates()
        id.my.lppai.corner.jamaah.JamaahReminder.scheduleNext(this)
        id.my.lppai.corner.prayer.PrayerNotifier.scheduleAll(this)
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocation()
        }
        if (savedInstanceState == null) {
            requestStartupPermissions()
            openFromIntent(intent)
        }

        setContent {
            val darkTheme = isAppInDarkTheme()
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
                val forcedUpdate = UpdateGate.forced
                if (forcedUpdate != null) {
                    ForceUpdateScreen(
                        update = forcedUpdate,
                        currentVersion = installedVersionName(),
                        onUpdate = { startForcedUpdate(forcedUpdate) },
                        onExit = { finishAffinity() }
                    )
                } else {
                BackHandler(enabled = activeTab != AppTab.HOME) {
                    if (activeTab == AppTab.PORTAL && portalWebViewHolder.canGoBack()) {
                        portalWebViewHolder.goBack()
                    } else {
                        activeTab = AppTab.HOME
                    }
                }

                locationDisclosure?.let { disclosure ->
                    LocationDisclosureDialog(
                        purpose = disclosure.purpose,
                        onAccept = {
                            locationDisclosure = null
                            disclosure.onAccept()
                        },
                        onDecline = {
                            locationDisclosure = null
                            disclosure.onDecline()
                        }
                    )
                }

                var showSplash by rememberSaveable { mutableStateOf(true) }
                var homeLogoBounds by remember { mutableStateOf<Rect?>(null) }

                Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    bottomBar = {
                        if (!quranFullscreen) AppBottomBar(
                            items = listOf(
                                BottomItem(AppTab.HOME, "Beranda", Icons.Default.Home),
                                BottomItem(AppTab.QURAN, "Al-Qur'an", Icons.AutoMirrored.Filled.MenuBook),
                                BottomItem(AppTab.USTADZ, "Tanya", Icons.AutoMirrored.Filled.LiveHelp),
                                BottomItem(AppTab.TAKMIR, "Takmir", Icons.Default.Mosque),
                                BottomItem(AppTab.PORTAL, "Portal", Icons.Default.School),
                                BottomItem(AppTab.LAINNYA, "Lainnya", Icons.Default.MoreHoriz),
                            ),
                            selected = activeTab,
                            darkTheme = darkTheme,
                            onSelect = { activeTab = it }
                        )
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
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val enter = slideInHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing)
                                ) { full -> if (forward) full else -full } + fadeIn(tween(180))
                                val exit = slideOutHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing)
                                ) { full -> if (forward) -full / 3 else full / 3 } + fadeOut(tween(200))
                                enter togetherWith exit
                            },
                            label = "tabTransition"
                        ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                detectedLocation = detectedLocation,
                                isLocating = isLocating,
                                onRefreshLocation = { requestAndFetchLocation() },
                                onNavigateTab = { target -> activeTab = target },
                                hideHeaderLogo = showSplash,
                                onHeaderLogoBounds = { homeLogoBounds = it }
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
                            AppTab.LAINNYA -> LainnyaScreen()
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
                                        locationDisclosure = LocationDisclosure(
                                            purpose = LocationPurpose.PORTAL,
                                            onAccept = {
                                                geoCallback = callback
                                                geoOrigin = origin
                                                locationPermissionLauncher.launch(LOCATION_PERMISSIONS.toTypedArray())
                                            },
                                            onDecline = { callback?.invoke(origin, false, false) }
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
                if (showSplash) {
                    SeamlessMorphSplashOverlay(
                        targetLogoBounds = if (activeTab == AppTab.HOME) homeLogoBounds else null,
                        onFinished = { showSplash = false }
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
        if (intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_SCREEN) == NotificationHelper.SCREEN_QURAN) {
            activeTab = AppTab.QURAN
            return
        }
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
            locationDisclosure = LocationDisclosure(
                purpose = LocationPurpose.APP,
                onAccept = { locationPermissionLauncher.launch(LOCATION_PERMISSIONS.toTypedArray()) }
            )
        }
    }

    private fun refreshDeviceLocation() {
        isLocating = true
        LocationHelper.fetchCurrentLocation(this) { result ->
            // Jangan ganti lokasi GPS (baru maupun tersimpan) dengan lokasi default
            val hasRealLocation = detectedLocation.isGpsDetected ||
                id.my.lppai.corner.prayer.PrayerNotifier.savedLocation(this) != null
            if (result.isGpsDetected || !hasRealLocation) {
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
        val notifications = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        fun request(permissions: List<String>) {
            if (permissions.isNotEmpty()) startupPermissionLauncher.launch(permissions.toTypedArray())
        }

        // Pengungkapan lokasi cukup sekali saat awal; setelah ditolak, lokasi bisa diaktifkan
        // lewat tombol lokasi di Beranda.
        val prefs = getSharedPreferences("location_disclosure", MODE_PRIVATE)
        if (LocationHelper.hasLocationPermission(this) || prefs.getBoolean("answered", false)) {
            request(notifications)
            return
        }
        fun answered() = prefs.edit().putBoolean("answered", true).apply()
        locationDisclosure = LocationDisclosure(
            purpose = LocationPurpose.APP,
            onAccept = {
                answered()
                request(notifications + LOCATION_PERMISSIONS)
            },
            onDecline = {
                answered()
                request(notifications)
            }
        )
    }

    private fun setupInAppUpdates() {
        // Pengecekan pertama dilakukan onResume, yang selalu menyusul onCreate
        appUpdateManager = AppUpdateManagerFactory.create(this)
    }

    override fun onStop() {
        super.onStop()
        // Hasil "dibatalkan" dari layar Google Play selalu tiba setelah onStop ini, jadi tidak ikut terhapus
        updateFlowDeclined = false
    }

    override fun onResume() {
        super.onResume()
        // Cek ulang setiap kali aplikasi kembali dibuka (versi minimum bisa naik kapan saja)
        if (::appUpdateManager.isInitialized) refreshUpdateState()
    }

    /** Versi minimum dari server portal, lalu tawaran pembaruan Google Play. */
    private fun refreshUpdateState() {
        lifecycleScope.launch {
            UpdateGate.refresh(this@MainActivity)
            checkImmediateUpdate()
        }
    }

    /** Tombol "Perbarui Sekarang": lewat Google Play bila tersedia, selain itu buka tautan dari server. */
    private fun startForcedUpdate(update: ForcedUpdate) {
        val info = latestPlayUpdate
        if (info != null && info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
        ) {
            runCatching {
                appUpdateManager.startUpdateFlowForResult(info, inAppUpdateLauncher, AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build())
            }.onSuccess { return }
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.updateUrl)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Buka Play Store untuk memperbarui LPPAI Corner", Toast.LENGTH_LONG).show()
        }
    }

    private fun installedVersionName(): String = runCatching {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull() ?: "-"

    private fun checkImmediateUpdate() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                latestPlayUpdate = appUpdateInfo
                val inProgress = appUpdateInfo.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                val available = appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                // Pembaruan wajib: ditawarkan setiap kali aplikasi dibuka. Pembaruan biasa: sekali per sesi.
                val mandatory = UpdateGate.forced != null
                val shouldStartImmediate = !updateFlowDeclined &&
                    (inProgress || (available && (mandatory || !optionalUpdateOffered)))

                if (shouldStartImmediate) {
                    if (!mandatory) optionalUpdateOffered = true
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
