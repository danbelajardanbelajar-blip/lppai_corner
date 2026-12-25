package id.my.lppai.corner.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.my.lppai.corner.prayer.PrayerNotifier

/** Sakelar mini (untuk kartu shalat hijau) yang menyalakan notifikasi satu waktu shalat. */
@Composable
fun PrayerNotifyToggle(prayer: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val on = PrayerNotifier.isEnabled(context, prayer)
    val gold = Color(0xFFF2CF63)

    fun ensureExactAlarm() {
        if (!PrayerNotifier.canScheduleExact(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Toast.makeText(context, "Izinkan \"Alarm & pengingat\" agar notifikasi tepat waktu", Toast.LENGTH_LONG).show()
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                )
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, "Izin notifikasi ditolak", Toast.LENGTH_SHORT).show()
        ensureExactAlarm()
    }

    val track by animateColorAsState(if (on) gold else Color.White.copy(alpha = 0.18f), label = "track")
    val thumbX by animateDpAsState(if (on) 13.dp else 0.dp, label = "thumb")
    val wiggleAngle = remember { Animatable(0f) }
    var prevOn by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !prevOn) {
            for (angle in listOf(16f, -14f, 10f, -6f, 0f)) {
                wiggleAngle.animateTo(angle, tween(75))
            }
        }
        prevOn = on
    }

    Box(
        modifier = modifier
            .padding(top = 6.dp)
            .size(width = 44.dp, height = 28.dp) // area sentuh lebih besar dari sakelarnya
            .graphicsLayer { rotationZ = wiggleAngle.value }
            .toggleable(value = on, role = Role.Switch) { checked ->
                PrayerNotifier.setEnabled(context, prayer, checked)
                if (checked) {
                    Toast.makeText(context, "Notifikasi $prayer aktif", Toast.LENGTH_SHORT).show()
                    val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsNotif) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else ensureExactAlarm()
                }
            }
            .semantics { contentDescription = "Notifikasi waktu $prayer" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 17.dp)
                .clip(RoundedCornerShape(50))
                .background(track)
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbX)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (on) Color(0xFF08432B) else Color.White.copy(alpha = 0.85f))
            )
        }
    }
}
