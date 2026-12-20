package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft

private data class TakmirProgram(
    val title: String,
    val schedule: String,
    val location: String,
    val description: String,
    val icon: ImageVector,
)

private val TAKMIR_PROGRAMS = listOf(
    TakmirProgram(
        title = "Shalat Jumat & Khutbah Kampus",
        schedule = "Setiap Hari Jumat • 11:45 WIB",
        location = "Masjid Kampus UNISDA Lamongan",
        description = "Pelaksanaan shalat Jumat berjamaah bersama sivitas akademika dan masyarakat sekitar.",
        icon = Icons.Default.Mosque
    ),
    TakmirProgram(
        title = "Majelis Al-Khidmah & Istighotsah",
        schedule = "Jadwal Berkala Bulanan",
        location = "Aula / Masjid Kampus UNISDA",
        description = "Kegiatan dzikir, doa bersama, dan absensi kehadiran mahasiswa melalui Portal LPPAI.",
        icon = Icons.Default.EventAvailable
    ),
    TakmirProgram(
        title = "Kelas Tutorial & Pengkajian Islam",
        schedule = "Sesuai Jadwal Kelompok",
        location = "Gedung Perkuliahan UNISDA",
        description = "Pembinaan baca tulis Al-Qur'an, ibadah praktis, dan pendampingan keislaman mahasiswa.",
        icon = Icons.Default.CalendarMonth
    ),
)

@Composable
fun KetakmiranScreen(
    onOpenPortal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Ketakmiran & Program",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Informasi kegiatan masjid, kajian & layanan LPPAI UNISDA",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(TAKMIR_PROGRAMS) { program ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSoft,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = program.icon,
                                contentDescription = program.title,
                                tint = EmeraldPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = program.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = program.schedule,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = program.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lokasi: ${program.location}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldSoft)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Absensi & Administrasi Kegiatan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldDark
                    )
                    Text(
                        text = "Untuk melakukan absensi Al-Khidmah, pendaftaran pretes, atau cek jadwal kelas tutorial, silakan buka Portal LPPAI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDark.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = onOpenPortal,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Buka Portal LPPAI", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
