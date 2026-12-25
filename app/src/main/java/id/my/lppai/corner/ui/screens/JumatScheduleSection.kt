package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.prayer.JumatDuty
import id.my.lppai.corner.prayer.JumatSchedule
import id.my.lppai.corner.prayer.JumatScheduleStore
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft

/** Daftar petugas khotib & imam shalat Jum'at, dengan Jum'at terdekat disorot. */
@Composable
fun JumatScheduleSection(modifier: Modifier = Modifier) {
    val today = JumatSchedule.todayKey()
    val context = LocalContext.current
    // Tampilkan jadwal tersimpan dulu, lalu perbarui dari portal
    LaunchedEffect(Unit) { JumatScheduleStore.refresh(context) }
    val duties = JumatScheduleStore.duties
    val next = JumatSchedule.next(duties)
    var showAll by rememberSaveable { mutableStateOf(false) }

    val focusMonth = (next ?: duties.lastOrNull())?.let { it.year * 100 + it.month }
    val grouped = duties.groupBy { it.year * 100 + it.month }
    val visible = if (showAll) grouped else grouped.filterKeys { it == focusMonth }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Khotib & Imam Shalat Jum'at",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = listOfNotNull("Masjid KH. Shoefyan AW.", JumatSchedule.yearsLabel(duties)?.let { "Tahun $it" }).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (next != null) {
                NextJumatBox(next)
            } else {
                Text(
                    text = "Jadwal petugas Jum'at berikutnya belum tersedia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            visible.forEach { (_, monthDuties) ->
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = monthDuties.first().monthLabel.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldPrimary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                monthDuties.forEachIndexed { index, duty ->
                    if (index > 0) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    JumatRow(
                        duty = duty,
                        isNext = duty == next,
                        isPast = duty.dayKey < today
                    )
                }
            }

            if (grouped.size > 1) TextButton(
                onClick = { showAll = !showAll },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = if (showAll) "Tampilkan bulan ini saja" else "Lihat semua (${JumatSchedule.rangeLabel(duties)})",
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun NextJumatBox(duty: JumatDuty) {
    val days = JumatSchedule.daysUntil(duty)
    val whenLabel = when (days) {
        0 -> "Hari ini"
        1 -> "Besok"
        else -> "$days hari lagi"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EmeraldSoft)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "JUM'AT BERIKUTNYA",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = whenLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = EmeraldPrimary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = duty.khotib,
            fontSize = 18.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Bold,
            color = EmeraldDark
        )
        Text(
            text = "Jum'at ${duty.pasaran}, ${duty.dateLabel}",
            fontSize = 12.sp,
            color = EmeraldDark.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun JumatRow(duty: JumatDuty, isNext: Boolean, isPast: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isPast) 0.5f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isNext) EmeraldSoft else androidx.compose.ui.graphics.Color.Transparent)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Column(modifier = Modifier.width(64.dp)) {
            Text(
                text = "${duty.day} ${JumatSchedule.MONTHS[duty.month - 1]}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isNext) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = duty.pasaran,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = duty.khotib,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
            color = if (isNext) EmeraldDark else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
