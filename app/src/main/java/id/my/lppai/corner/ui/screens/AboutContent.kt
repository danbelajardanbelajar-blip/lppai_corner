package id.my.lppai.corner.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LiveHelp
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.PortalUrl
import id.my.lppai.corner.R
import id.my.lppai.corner.theme.EmeraldPrimary
import java.util.Calendar

private const val CONTACT_EMAIL = "zenhkm@gmail.com"
private const val CONTACT_WA = "6285743399595"
private const val CONTACT_WEB = "https://hakimz.site"
private const val CONTACT_IG = "zainul.hakim"

private data class Feature(val icon: ImageVector, val title: String, val desc: String)

private val FEATURES = listOf(
    Feature(Icons.Default.AccessTime, "Jadwal Shalat", "Waktu shalat & kiblat sesuai lokasi, standar Kemenag RI"),
    Feature(Icons.AutoMirrored.Filled.MenuBook, "Al-Qur'an", "Mushaf Madinah, Kemenag & per ayat dengan terjemahan"),
    Feature(Icons.AutoMirrored.Filled.LiveHelp, "Tanya Ustadz", "Konsultasi keislaman, bisa tanpa login"),
    Feature(Icons.Default.Mosque, "Takmir Masjid", "Jadwal imam Dzuhur, Ashar & khotib Jum'at"),
    Feature(Icons.Default.NotificationsActive, "Panggilan Jamaah", "Pengingat jamaah Dzuhur saat di kampus"),
    Feature(Icons.Default.Newspaper, "Berita UNISDA", "Kabar terbaru langsung dari unisda.ac.id"),
    Feature(Icons.Default.School, "Portal LPPAI", "Pretes, tutorial, nilai & absensi Al-Khidmah"),
    Feature(Icons.Default.PrivacyTip, "Privasi Terjaga", "Tanpa iklan; data lokasi diproses di HP"),
)

/** Halaman "Tentang Aplikasi": identitas, fitur, kontak, dan tautan penting. */
@Composable
internal fun AboutContent(onOpenPrivacy: () -> Unit) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HeroCard(version)

        // Aksi cepat
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            QuickAction(Icons.AutoMirrored.Filled.Chat, "WhatsApp", Color(0xFF16A34A), Modifier.weight(1f)) {
                context.openUrl("https://wa.me/$CONTACT_WA")
            }
            QuickAction(Icons.Default.Email, "Email", Color(0xFF0369A1), Modifier.weight(1f)) {
                context.openIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL")))
            }
            QuickAction(Icons.Default.Share, "Bagikan", Color(0xFFB45309), Modifier.weight(1f)) {
                context.shareApp()
            }
            QuickAction(Icons.Default.Star, "Nilai", Color(0xFFCA8A04), Modifier.weight(1f)) {
                context.openUrl("https://play.google.com/store/apps/details?id=${context.packageName}")
            }
        }

        Section("Tentang LPPAI") {
            Text(
                "LPPAI Corner adalah aplikasi resmi Lembaga Pembinaan dan Pengembangan Agama Islam (LPPAI) " +
                    "Universitas Islam Darul 'Ulum (UNISDA) Lamongan. Aplikasi ini menghadirkan layanan ibadah, " +
                    "kajian, dan administrasi keislaman kampus dalam satu genggaman bagi mahasiswa, dosen, " +
                    "dan masyarakat umum.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Section("Fitur Unggulan") {
            FEATURES.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { FeatureTile(it, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Section("Kontak Kami") {
            ContactItem(Icons.Default.Email, "Email", CONTACT_EMAIL) {
                context.openIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL")))
            }
            ContactItem(Icons.AutoMirrored.Filled.Chat, "WhatsApp", "0857-4339-9595") {
                context.openUrl("https://wa.me/$CONTACT_WA")
            }
            ContactItem(Icons.Default.Language, "Web", "hakimz.site") { context.openUrl(CONTACT_WEB) }
            ContactItem(Icons.Default.PhotoCamera, "Instagram", "@$CONTACT_IG") {
                context.openUrl("https://instagram.com/$CONTACT_IG")
            }
            ContactItem(Icons.Default.LocationOn, "Alamat Kantor", "Gedung lantai 2, timur kantin\nUNISDA Lamongan", null)
        }

        Section("Tautan") {
            ContactItem(Icons.Default.PrivacyTip, "Kebijakan Privasi", "Data apa yang dipakai aplikasi", onOpenPrivacy)
            ContactItem(Icons.Default.School, "Portal LPPAI", "lppai.quizb.my.id") { context.openUrl(PortalUrl.HOME) }
            ContactItem(Icons.Default.Newspaper, "Situs UNISDA", "unisda.ac.id") { context.openUrl("https://unisda.ac.id") }
        }

        Section("Sumber Data & Kredit") {
            listOf(
                "Teks & terjemahan ayat" to "equran.id (Kemenag RI)",
                "Mushaf Madinah & font Uthmanic Hafs" to "Quran Foundation · King Fahd Glorious Qur'an Printing Complex",
                "Mushaf Standar Indonesia" to "Kementerian Agama RI",
                "Berita" to "unisda.ac.id",
            ).forEachIndexed { i, (label, source) ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Footer(version)
    }
}

@Composable
private fun HeroCard(version: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F7B4D), Color(0xFF0B5A3A), Color(0xFF08432B))))
            .padding(horizontal = 20.dp, vertical = 26.dp)
    ) {
        // Lingkaran dekoratif lembut di pojok
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(120.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
        )
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.logo_unisda),
                contentDescription = "Logo UNISDA",
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White)
                    .padding(10.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "LPPAI Corner",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                "Layanan keislaman UNISDA Lamongan dalam satu aplikasi",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Versi $version")
                Pill("Android")
            }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF2CF63),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(EmeraldPrimary)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
            }
            content()
        }
    }
}

@Composable
private fun FeatureTile(feature: Feature, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(EmeraldPrimary.copy(alpha = 0.07f))
            .padding(12.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(feature.icon, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
        Text(feature.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(
            feature.desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun ContactItem(icon: ImageVector, label: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Buka $label", onClick = onClick)
                else Modifier
            )
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (onClick != null) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Footer(version: String) {
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "© $year LPPAI UNISDA Lamongan",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "LPPAI Corner v$version · Dikembangkan oleh Zainul Hakim",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun appVersion(context: Context): String = runCatching {
    val info = if (Build.VERSION.SDK_INT >= 33) {
        context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    info.versionName ?: "-"
}.getOrDefault("-")

private fun Context.openIntent(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Tidak ada aplikasi untuk membuka tautan ini", Toast.LENGTH_SHORT).show()
    }
}

private fun Context.openUrl(url: String) = openIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

private fun Context.shareApp() {
    val text = "LPPAI Corner – jadwal shalat, Al-Qur'an, Tanya Ustadz & layanan LPPAI UNISDA Lamongan.\n" +
        "https://play.google.com/store/apps/details?id=$packageName"
    openIntent(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Bagikan LPPAI Corner"
        )
    )
}
