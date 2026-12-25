package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import id.my.lppai.corner.jamaah.JamaahReminder
import id.my.lppai.corner.theme.EmeraldPrimary

/** Alasan lokasi diminta; menentukan isi pengungkapan. */
enum class LocationPurpose { APP, JAMAAH_CALL, PORTAL }

/**
 * Pengungkapan lokasi yang diwajibkan Google Play (Prominent Disclosure and Consent).
 * WAJIB tampil sebelum setiap permintaan izin lokasi, dan izin hanya boleh diminta dari [onAccept].
 * Menutup dialog dengan tombol kembali dihitung sebagai penolakan.
 */
@Composable
fun LocationDisclosureDialog(
    purpose: LocationPurpose,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val background = "LPPAI Corner mengumpulkan data lokasi untuk mengaktifkan Panggilan Jamaah Dzuhur, " +
        "bahkan saat aplikasi ditutup atau tidak digunakan."
    val backgroundDetail = "Lokasi dicek pukul 11.45 (${JamaahReminder.ACTIVE_DAYS_LABEL}) agar HP hanya " +
        "berdering bila Anda berada di kampus UNISDA. Pengecekan dilakukan di HP; koordinat tidak dikirim ke server LPPAI."

    val paragraphs: List<Pair<String, Boolean>> = when (purpose) {
        LocationPurpose.APP -> listOf(
            background to true,
            "$backgroundDetail Fitur ini opsional dan baru berjalan setelah Anda menyalakannya di Beranda." to false,
            "Saat aplikasi dibuka, lokasi juga dipakai untuk jadwal shalat, arah kiblat, dan nama desa/kota. " +
                "Nama tempat diperoleh melalui layanan geocoder di perangkat." to false,
        )
        LocationPurpose.JAMAAH_CALL -> listOf(
            background to true,
            backgroundDetail to false,
            "Jika Android menanyakan izin lokasi, pilih \"Izinkan sepanjang waktu\". " +
                "Anda bisa mematikan fitur ini kapan saja di Beranda." to false,
        )
        LocationPurpose.PORTAL -> listOf(
            "Halaman Portal LPPAI yang Anda buka meminta lokasi HP Anda." to true,
            "Bila disetujui, lokasi diberikan kepada halaman Portal LPPAI (lppai.quizb.my.id) " +
                "untuk layanan yang sedang Anda gunakan." to false,
        )
    }

    AlertDialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(dismissOnClickOutside = false),
        icon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = EmeraldPrimary) },
        title = { Text("Penggunaan Data Lokasi", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                paragraphs.forEach { (body, emphasized) ->
                    Text(
                        body,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
                        color = if (emphasized) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White)
            ) { Text("Setuju") }
        },
        dismissButton = { TextButton(onClick = onDecline) { Text("Tidak, terima kasih") } }
    )
}
