package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.R
import id.my.lppai.corner.prayer.DailyPrayerSchedule
import id.my.lppai.corner.prayer.DetectedLocation
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldMedium
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.delay
import java.util.Locale

enum class AppTab {
    HOME, QURAN, USTADZ, TAKMIR, PORTAL
}

private data class QuickMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
fun HomeScreen(
    detectedLocation: DetectedLocation,
    isLocating: Boolean,
    onRefreshLocation: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    var schedule by remember(detectedLocation) {
        mutableStateOf(
            PrayerTimeCalculator.calculateForNow(
                detectedLocation.latitude,
                detectedLocation.longitude
            )
        )
    }
    var showQiblaDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    var dates by remember { mutableStateOf(PrayerTimeCalculator.getGregorianAndHijriDate()) }
    val (gregorianDate, hijriDate) = dates

    LaunchedEffect(detectedLocation) {
        while (true) {
            dates = PrayerTimeCalculator.getGregorianAndHijriDate()
            schedule = PrayerTimeCalculator.calculateForNow(
                detectedLocation.latitude,
                detectedLocation.longitude
            )
            delay(1000L)
        }
    }

    val portalAccent = if (isSystemInDarkTheme()) EmeraldPrimary else EmeraldDark
    val menuItems = remember(onNavigateTab, portalAccent) {
        listOf(
            QuickMenuItem(
                title = "Al-Qur'an",
                subtitle = "114 Surah & Arti",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                accent = EmeraldPrimary,
                onClick = { onNavigateTab(AppTab.QURAN) }
            ),
            QuickMenuItem(
                title = "Tanya Ustadz",
                subtitle = "Konsultasi Islami",
                icon = Icons.Default.QuestionAnswer,
                accent = Color(0xFF0F766E),
                onClick = { onNavigateTab(AppTab.USTADZ) }
            ),
            QuickMenuItem(
                title = "Ketakmiran",
                subtitle = "Masjid & Kajian",
                icon = Icons.Default.Mosque,
                accent = Color(0xFF15803D),
                onClick = { onNavigateTab(AppTab.TAKMIR) }
            ),
            QuickMenuItem(
                title = "Arah Kiblat",
                subtitle = "Derajat dari Utara",
                icon = Icons.Default.Explore,
                accent = Color(0xFFB45309),
                onClick = { showQiblaDialog = true }
            ),
            QuickMenuItem(
                title = "Jadwal Shalat",
                subtitle = "Standar Kemenag",
                icon = Icons.Default.AccessTime,
                accent = Color(0xFF0369A1),
                onClick = { showScheduleDialog = true }
            ),
            QuickMenuItem(
                title = "Portal LPPAI",
                subtitle = "Pretes & Tutorial",
                icon = Icons.Default.School,
                accent = portalAccent,
                onClick = { onNavigateTab(AppTab.PORTAL) }
            ),
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeaderSection(
                gregorianDate = gregorianDate,
                hijriDate = hijriDate,
                detectedLocation = detectedLocation,
                isLocating = isLocating,
                onRefreshLocation = onRefreshLocation
            )
        }

        item {
            PrayerHeroCard(schedule = schedule)
        }

        item {
            Text(
                text = "Layanan & Menu Utama",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                menuItems.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            QuickMenuCard(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            PortalHighlightBanner(onOpenPortal = { onNavigateTab(AppTab.PORTAL) })
        }
    }

    if (showQiblaDialog) {
        AlertDialog(
            onDismissRequest = { showQiblaDialog = false },
            title = {
                Text("Arah Kiblat", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = String.format(Locale.US, "%.1f° dari Utara (Searah Jarum Jam)", schedule.qiblaDegrees),
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lokasi: ${detectedLocation.cityName}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Koordinat: %.4f, %.4f",
                            detectedLocation.latitude,
                            detectedLocation.longitude
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Gunakan kompas, lalu menghadap ke derajat di atas (dihitung dari utara searah jarum jam) untuk mengarah ke Ka'bah di Makkah.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showQiblaDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = {
                Text("Jadwal Shalat Hari Ini", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${detectedLocation.cityName} • Standar Kemenag RI",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    schedule.entries.forEach { entry ->
                        val isNext = entry.name == schedule.nextPrayer.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isNext) EmeraldSoft else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.name,
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                color = if (isNext) EmeraldDark else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${entry.formattedTime} ${schedule.timeZoneLabel}",
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                                color = if (isNext) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun HeaderSection(
    gregorianDate: String,
    hijriDate: String,
    detectedLocation: DetectedLocation,
    isLocating: Boolean,
    onRefreshLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_unisda),
                    contentDescription = "Logo LPPAI Corner",
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "LPPAI Corner",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "UNISDA Lamongan",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldSoft
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = hijriDate,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = gregorianDate.substringAfter(", "),
                        fontSize = 10.sp,
                        color = EmeraldDark.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldSoft,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRefreshLocation)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Lokasi",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLocating) "Mendeteksi lokasi GPS..." else detectedLocation.cityName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefreshLocation,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Perbarui Lokasi",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrayerHeroCard(schedule: DailyPrayerSchedule) {
    val mainPrayers = schedule.entries.filter { it.isMainPrayer }
    val imsak = schedule.entries.firstOrNull { it.name == "Imsak" }?.formattedTime ?: "--:--"
    val terbit = schedule.entries.firstOrNull { it.name == "Terbit" }?.formattedTime ?: "--:--"

    val cardShape = RoundedCornerShape(20.dp)
    val gold = Color(0xFFF2CF63)
    val mutedText = Color.White.copy(alpha = 0.62f)
    val lineColor = Color.White.copy(alpha = 0.18f)
    // Angka selebar sama agar teks tidak bergeser saat waktu berubah
    val baseStyle = TextStyle(letterSpacing = 0.sp, fontFeatureSettings = "tnum")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = cardShape,
                ambientColor = EmeraldDark,
                spotColor = EmeraldDark
            )
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F7B4D), Color(0xFF0B5A3A), Color(0xFF08432B))
                )
            )
    ) {
        val compact = maxWidth < 320.dp
        val titleSize = if (compact) 23.sp else 27.sp

        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 18.dp else 22.dp,
                vertical = 20.dp
            )
        ) {
            Text(
                text = "MENUJU WAKTU SHALAT",
                style = baseStyle,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = mutedText,
                letterSpacing = 1.2.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schedule.nextPrayer.name,
                        modifier = Modifier.alignByBaseline(),
                        style = baseStyle,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(if (compact) 6.dp else 9.dp))
                    Text(
                        text = schedule.nextPrayer.formattedTime,
                        modifier = Modifier.alignByBaseline(),
                        style = baseStyle,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Light,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = schedule.countdownText,
                        style = baseStyle,
                        fontSize = if (compact) 17.sp else 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = gold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "menuju adzan",
                        style = baseStyle,
                        fontSize = 10.sp,
                        color = mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = lineColor)
            Row(modifier = Modifier.fillMaxWidth()) {
                mainPrayers.forEach { prayer ->
                    val isNext = prayer.name == schedule.nextPrayer.name
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isNext) Color.White.copy(alpha = 0.10f)
                                else Color.Transparent
                            )
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.56f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(if (isNext) gold else Color.Transparent)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = prayer.name,
                            style = baseStyle,
                            fontSize = 11.sp,
                            fontWeight = if (isNext) FontWeight.Medium else FontWeight.Normal,
                            color = if (isNext) gold else mutedText,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = prayer.formattedTime,
                            style = baseStyle,
                            fontSize = 15.sp,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = lineColor)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrayerInfoText(label = "Imsak", value = imsak, style = baseStyle, labelColor = mutedText)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 9.dp)
                        .size(3.dp)
                        .background(Color.White.copy(alpha = 0.3f), CircleShape)
                )
                PrayerInfoText(label = "Terbit", value = terbit, style = baseStyle, labelColor = mutedText)
                Spacer(modifier = Modifier.weight(1f))
                PrayerInfoText(
                    label = "Kiblat",
                    value = String.format(Locale.US, "%.0f°", schedule.qiblaDegrees),
                    style = baseStyle,
                    labelColor = mutedText
                )
            }
        }
    }
}

@Composable
private fun PrayerInfoText(label: String, value: String, style: TextStyle, labelColor: Color) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = labelColor)) { append("$label ") }
            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) { append(value) }
        },
        style = style,
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun QuickMenuCard(
    item: QuickMenuItem,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .clickable(onClick = item.onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = item.subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PortalHighlightBanner(onOpenPortal: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPortal),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Portal Akademik LPPAI",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldDark
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pendaftaran Pretes, Kelas Tutorial, Nilai & Absensi Al-Khidmah UNISDA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldMedium
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldPrimary
            ) {
                Text(
                    text = "Buka",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
