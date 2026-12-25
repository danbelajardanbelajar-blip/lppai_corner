package id.my.lppai.corner.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import id.my.lppai.corner.theme.ThemeMode
import id.my.lppai.corner.theme.ThemePreference

private enum class LainnyaPage { MENU, PRIVACY, ABOUT, SETTINGS }

/** Menu "Lainnya": Kebijakan Privasi, Tentang Aplikasi, dan Pengaturan (tema, izin & lokasi). */
@Composable
fun LainnyaScreen(modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableStateOf(LainnyaPage.MENU) }
    BackHandler(enabled = page != LainnyaPage.MENU) { page = LainnyaPage.MENU }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (page) {
            LainnyaPage.MENU -> LainnyaMenu(onOpen = { page = it })
            LainnyaPage.PRIVACY -> SubPage("Kebijakan Privasi", onBack = { page = LainnyaPage.MENU }) { PrivacyContent() }
            LainnyaPage.ABOUT -> SubPage("Tentang Aplikasi", onBack = { page = LainnyaPage.MENU }) { AboutContent(onOpenPrivacy = { page = LainnyaPage.PRIVACY }) }
            LainnyaPage.SETTINGS -> SubPage("Pengaturan", onBack = { page = LainnyaPage.MENU }) { SettingsContent() }
        }
    }
}

@Composable
private fun LainnyaMenu(onOpen: (LainnyaPage) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Lainnya", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Pengaturan & informasi aplikasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                MenuRow(Icons.Default.Settings, "Pengaturan", "Tema tampilan, izin & lokasi") { onOpen(LainnyaPage.SETTINGS) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                MenuRow(Icons.Default.PrivacyTip, "Kebijakan Privasi", "Data apa yang dipakai aplikasi") { onOpen(LainnyaPage.PRIVACY) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                MenuRow(Icons.Default.Info, "Tentang Aplikasi", "Versi & informasi LPPAI Corner") { onOpen(LainnyaPage.ABOUT) }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EmeraldPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { content() }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

// ---------------- Pengaturan ----------------

@Composable
private fun SettingsContent() {
    val context = LocalContext.current
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = EmeraldPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tema Tampilan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        ThemeMode.entries.forEach { mode ->
            val selected = ThemePreference.mode == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) EmeraldSoft.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface)
                    .selectable(selected = selected, role = Role.RadioButton) { ThemePreference.set(context, mode) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = EmeraldPrimary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) id.my.lppai.corner.theme.EmeraldDark else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) id.my.lppai.corner.theme.EmeraldDark.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    PermissionSettingsSection()
}

@Composable
private fun PermissionSettingsSection() {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refreshTick++
        onPauseOrDispose { }
    }

    fun hasPerm(p: String): Boolean =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    val locationGranted = remember(refreshTick) {
        hasPerm(Manifest.permission.ACCESS_FINE_LOCATION) || hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val bgLocationGranted = remember(refreshTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            (locationGranted && hasPerm(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    }
    val notifGranted = remember(refreshTick) {
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasPerm(Manifest.permission.POST_NOTIFICATIONS))
    }
    val cameraGranted = remember(refreshTick) {
        hasPerm(Manifest.permission.CAMERA)
    }

    fun openAppSettings(hint: String? = null) {
        hint?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            )
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refreshTick++
        if (result.values.none { it }) {
            openAppSettings("Jika izin pernah ditolak permanen, aktifkan lewat Pengaturan HP.")
        }
    }
    val singlePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshTick++
        if (!granted) {
            openAppSettings("Jika izin pernah ditolak permanen, aktifkan lewat Pengaturan HP.")
        }
    }

    // Google Play mewajibkan pengungkapan tampil sebelum setiap permintaan izin lokasi
    var disclosure by remember { mutableStateOf<LocationPurpose?>(null) }
    disclosure?.let { purpose ->
        LocationDisclosureDialog(
            purpose = purpose,
            onAccept = {
                disclosure = null
                if (purpose == LocationPurpose.JAMAAH_CALL) {
                    singlePermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onDecline = { disclosure = null }
        )
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Izin & Lokasi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Text(
            "Kelola izin aplikasi. Untuk menonaktifkan izin yang sudah aktif, sistem Android mengarahkan ke Pengaturan HP.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        PermissionToggleRow(
            icon = Icons.Default.LocationOn,
            title = "Lokasi (GPS)",
            subtitle = if (locationGranted) "Aktif · jadwal shalat & arah kiblat" else "Nonaktif · ketuk untuk mengizinkan",
            checked = locationGranted,
            onToggle = { enable ->
                if (enable) {
                    disclosure = LocationPurpose.APP
                } else {
                    openAppSettings("Matikan izin Lokasi melalui menu Izin di Pengaturan HP.")
                }
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            PermissionToggleRow(
                icon = Icons.Default.LocationOn,
                title = "Lokasi Latar Belakang",
                subtitle = if (bgLocationGranted) "Aktif · panggilan jamaah otomatis" else "Nonaktif · butuh izin lokasi terlebih dahulu",
                checked = bgLocationGranted,
                onToggle = { enable ->
                    if (enable) {
                        if (!locationGranted) {
                            Toast.makeText(context, "Aktifkan izin Lokasi (GPS) terlebih dahulu.", Toast.LENGTH_SHORT).show()
                        } else {
                            disclosure = LocationPurpose.JAMAAH_CALL
                        }
                    } else {
                        openAppSettings("Ubah ke \"Izinkan hanya saat digunakan\" di Pengaturan HP.")
                    }
                }
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        PermissionToggleRow(
            icon = Icons.Default.Notifications,
            title = "Notifikasi",
            subtitle = if (notifGranted) "Aktif · adzan & balasan Tanya Ustadz" else "Nonaktif · ketuk untuk mengizinkan",
            checked = notifGranted,
            onToggle = { enable ->
                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
                    singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        } else {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        }
                        context.startActivity(intent)
                    }
                }
            }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        PermissionToggleRow(
            icon = Icons.Default.PhotoCamera,
            title = "Kamera",
            subtitle = if (cameraGranted) "Aktif · unggah foto di Portal" else "Nonaktif · ketuk untuk mengizinkan",
            checked = cameraGranted,
            onToggle = { enable ->
                if (enable) {
                    singlePermLauncher.launch(Manifest.permission.CAMERA)
                } else {
                    openAppSettings("Matikan izin Kamera melalui menu Izin di Pengaturan HP.")
                }
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
            onClick = { openAppSettings() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Buka Pengaturan Izin Sistem", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PermissionToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = EmeraldPrimary
            )
        )
    }
}

// ---------------- Kebijakan Privasi ----------------

@Composable
private fun PrivacyContent() {
    val sections = listOf(
        "Ringkasan" to "LPPAI Corner tidak menjual data Anda dan tidak menampilkan iklan. Data hanya dipakai " +
            "untuk menjalankan fitur aplikasi seperti dijelaskan di bawah ini.",
        "Lokasi" to "Lokasi GPS dipakai untuk menghitung jadwal shalat, arah kiblat, dan menampilkan nama desa/kota. " +
            "Jika Panggilan Jamaah Dzuhur diaktifkan, lokasi juga dibaca di latar belakang (bahkan saat aplikasi " +
            "ditutup atau tidak digunakan) pukul 11.45 " +
            "pada hari jamaah untuk memastikan Anda berada di area kampus UNISDA. Perhitungan ini dilakukan di HP; " +
            "koordinat tidak dikirim ke server LPPAI. Nama tempat diperoleh dari layanan geocoder Google di perangkat. " +
            "Bila halaman Portal LPPAI meminta lokasi dan Anda menyetujuinya, lokasi diberikan kepada halaman Portal tersebut. " +
            "Pada absensi Al-Khidmah, koordinat dikirim ke server LPPAI untuk memeriksa jarak dan tidak disimpan.",
        "Notifikasi" to "Aplikasi memakai Firebase Cloud Messaging untuk mengirim pengumuman dan balasan Tanya Ustadz. " +
            "Untuk itu perangkat Anda memiliki token notifikasi yang dapat disimpan di server Portal LPPAI.",
        "Tanya Ustadz & Portal" to "Pertanyaan, pesan, dan data akun yang Anda masukkan di Tanya Ustadz atau Portal LPPAI " +
            "dikirim ke dan disimpan di server Portal LPPAI (lppai.quizb.my.id) agar dapat dijawab dan dikelola oleh LPPAI.",
        "Kamera & Berkas" to "Kamera dan pemilih berkas hanya dipakai di Portal LPPAI, yaitu saat Anda memindai kode QR, " +
            "mengambil foto selfie absensi, atau mengunggah dokumen dan foto. Foto absensi disimpan di server Portal LPPAI.",
        "Kehadiran Jamaah" to "Jawaban \"Hadir berjamaah\" atau \"Tidak hadir\" disimpan di HP Anda saja.",
        "Data yang Diunduh" to "Halaman mushaf, teks ayat, dan berita diunduh dari server LPPAI, Quran Foundation, " +
            "equran.id, dan unisda.ac.id lalu disimpan di HP. Server tersebut dapat mencatat alamat IP seperti " +
            "akses internet pada umumnya.",
        "Hak Anda" to "Anda dapat mencabut izin lokasi, notifikasi, atau kamera kapan saja melalui Pengaturan HP, " +
            "mematikan Panggilan Jamaah di Beranda, atau menghapus data aplikasi. Untuk permintaan penghapusan data " +
            "di Portal LPPAI, hubungi LPPAI UNISDA Lamongan.",
    )
    sections.forEach { (title, body) ->
        SectionCard {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
