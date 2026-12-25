package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.prayer.ImamSchedule
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.delay
import java.util.Calendar

/** Satu kartu: imam shalat terdekat (disorot) + tabel jadwal imam sepekan. */
@Composable
fun ImamScheduleSection(modifier: Modifier = Modifier) {
    var slot by remember { mutableStateOf(ImamSchedule.nextSlot()) }
    var today by remember { mutableStateOf(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) }

    LaunchedEffect(Unit) {
        while (true) {
            slot = ImamSchedule.nextSlot()
            today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            delay(1000L)
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Imam Shalat Dzuhur & Ashar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${ImamSchedule.MOSQUE_NAME}, UNISDA Lamongan",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            slot?.let {
                NextImamBox(it)
                Spacer(modifier = Modifier.height(14.dp))
            }

            ImamTableRow(day = "Hari", dzuhur = "Dzuhur", ashar = "Ashar", isHeader = true)
            ImamSchedule.WEEK.forEach { day ->
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                val isNextDay = slot?.day?.dayOfWeek == day.dayOfWeek
                ImamTableRow(
                    day = day.dayName,
                    dzuhur = day.dzuhur ?: "-",
                    ashar = day.ashar ?: "-",
                    isToday = day.dayOfWeek == today,
                    highlight = when {
                        isNextDay && slot?.prayerName == "Dzuhur" -> 1
                        isNextDay && slot?.prayerName == "Ashar" -> 2
                        else -> 0
                    }
                )
            }
        }
    }
}

@Composable
private fun NextImamBox(slot: ImamSchedule.Slot) {
    val tz = PrayerTimeCalculator.currentTimeZoneLabel()
    val tnum = TextStyle(fontFeatureSettings = "tnum")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EmeraldSoft)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (slot.isOngoing) "IMAM SHALAT SAAT INI" else "IMAM SHALAT BERIKUTNYA",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (slot.isOngoing) "Berlangsung" else slot.countdownText,
                style = tnum,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = EmeraldPrimary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = slot.imam,
            fontSize = 18.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Bold,
            color = EmeraldDark
        )
        Text(
            text = "${slot.prayerName} ${slot.time} $tz • ${slot.dayLabel}",
            style = tnum,
            fontSize = 12.sp,
            color = EmeraldDark.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun ImamTableRow(
    day: String,
    dzuhur: String,
    ashar: String,
    isHeader: Boolean = false,
    isToday: Boolean = false,
    highlight: Int = 0, // 1 = Dzuhur, 2 = Ashar
) {
    val rowBg = if (isToday) EmeraldSoft else Color.Transparent
    val baseColor = when {
        isHeader -> MaterialTheme.colorScheme.onSurfaceVariant
        isToday -> EmeraldDark
        else -> MaterialTheme.colorScheme.onSurface
    }

    @Composable
    fun Cell(text: String, modifier: Modifier, emphasized: Boolean, bold: Boolean = false) {
        Text(
            text = text,
            modifier = modifier.padding(horizontal = 4.dp),
            fontSize = if (isHeader) 11.sp else 12.sp,
            lineHeight = 15.sp,
            fontWeight = if (emphasized || bold || isHeader) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) EmeraldPrimary else baseColor
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Cell(day, Modifier.weight(0.8f), emphasized = false, bold = isToday)
        Spacer(modifier = Modifier.width(2.dp))
        Cell(dzuhur, Modifier.weight(1.6f), emphasized = highlight == 1)
        Cell(ashar, Modifier.weight(1.6f), emphasized = highlight == 2)
    }
}
