package id.my.lppai.corner.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.quran.MushafPageStore
import id.my.lppai.corner.theme.EmeraldPrimary

/** Mengunduh semua halaman atau surah supaya bisa dibaca tanpa internet. */
@Composable
internal fun MushafDownloadDialog(title: String, store: MushafPageStore, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val download by store.download.collectAsState()
    val total = store.count
    val complete = download.saved >= total
    val animatedProgress by animateFloatAsState(
        targetValue = (download.saved / total.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "mushafDownloadProgress"
    )

    LaunchedEffect(Unit) { store.refreshSavedCount(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when {
                        complete -> "Semua ${store.unit} sudah tersimpan dan bisa dibaca tanpa internet."
                        download.running -> "Sedang mengunduh. Anda boleh menutup jendela ini dan tetap membaca, asalkan aplikasi tidak ditutup."
                        else -> "Simpan semua ${store.unit} (sekitar ${store.totalSizeMb} MB) supaya bisa dibaca tanpa internet. Sebaiknya gunakan Wi-Fi."
                    }
                )
                val shimmer = rememberInfiniteTransition(label = "dlShimmer")
                val shift by shimmer.animateFloat(
                    initialValue = -180f,
                    targetValue = 600f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "dlShift"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldPrimary.copy(alpha = 0.16f))
                ) {
                    val barModifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                    if (download.running) {
                        Box(
                            modifier = barModifier.background(
                                Brush.linearGradient(
                                    colors = listOf(EmeraldPrimary, Color(0xFF34D399), EmeraldPrimary),
                                    start = Offset(shift, 0f),
                                    end = Offset(shift + 180f, 0f)
                                )
                            )
                        )
                    } else {
                        Box(modifier = barModifier.background(EmeraldPrimary))
                    }
                }
                Text("${download.saved} dari $total ${store.unit}", style = MaterialTheme.typography.bodySmall)
                if (download.failed) {
                    Text(
                        text = "Unduhan terhenti. Periksa internet dan ruang penyimpanan, lalu lanjutkan.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            when {
                complete -> TextButton(onClick = onDismiss) { Text("Selesai") }
                download.running -> TextButton(onClick = { store.stopDownload() }) { Text("Hentikan") }
                else -> TextButton(onClick = { store.downloadAll(context) }) {
                    Text(if (download.saved > 0) "Lanjutkan" else "Unduh")
                }
            }
        },
        dismissButton = {
            if (!complete) TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
