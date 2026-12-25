package id.my.lppai.corner.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import id.my.lppai.corner.jamaah.JamaahCallNotifier
import id.my.lppai.corner.jamaah.JamaahReminder

/**
 * Sakelar kecil "Panggilan jamaah Dzuhur" untuk kartu shalat di Beranda (latar hijau gelap).
 * Saat dinyalakan, pengungkapan lokasi latar belakang tampil lebih dulu; fitur baru aktif dan
 * izin baru diminta (berurutan) setelah pengguna menekan "Setuju".
 */
@Composable
fun JamaahCallToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(JamaahReminder.isEnabled(context)) }
    var showDisclosure by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) {
        refreshTick++
        onPauseOrDispose { }
    }
    val status = remember(refreshTick, enabled) { PermissionStatus.read(context) }

    // Lanjutan setelah izin dasar: alarm tepat waktu, lalu layar penuh (satu per satu).
    fun continueSetup(ctx: Context) {
        val s = PermissionStatus.read(ctx)
        if (!s.exactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Toast.makeText(ctx, "Izinkan \"Alarm & pengingat\" agar panggilan tepat pukul ${JamaahReminder.JAMAAH_TIME_LABEL}", Toast.LENGTH_LONG).show()
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                )
            }
        } else if (s.location && !s.fullScreen && s.backgroundLocation) {
            Toast.makeText(ctx, "Izinkan tampilan layar penuh agar panggilan muncul saat HP terkunci", Toast.LENGTH_LONG).show()
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
            )
        }
    }

    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTick++
        continueSetup(context)
    }
    val basicLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick++
        val s = PermissionStatus.read(context)
        if (s.location && !s.backgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            continueSetup(context)
        }
    }

    fun requestMissing() {
        val s = PermissionStatus.read(context)
        val needed = buildList {
            if (!s.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!s.location) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        when {
            needed.isNotEmpty() -> basicLauncher.launch(needed.toTypedArray())
            !s.backgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
            else -> continueSetup(context)
        }
    }

    if (showDisclosure) {
        LocationDisclosureDialog(
            purpose = LocationPurpose.JAMAAH_CALL,
            onAccept = {
                showDisclosure = false
                enabled = true
                JamaahReminder.setEnabled(context, true)
                requestMissing()
            },
            onDecline = {
                showDisclosure = false
                enabled = false
                JamaahReminder.setEnabled(context, false)
            }
        )
    }

    val gold = Color(0xFFF2CF63)
    val bellAngle = remember { Animatable(0f) }
    var prevEnabled by remember { mutableStateOf(enabled) }
    LaunchedEffect(enabled) {
        if (enabled && !prevEnabled) {
            for (angle in listOf(18f, -16f, 12f, -8f, 0f)) {
                bellAngle.animateTo(angle, tween(75))
            }
        }
        prevEnabled = enabled
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (enabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
            contentDescription = null,
            tint = if (enabled) gold else Color.White.copy(alpha = 0.62f),
            modifier = Modifier
                .size(13.dp)
                .graphicsLayer {
                    rotationZ = bellAngle.value
                    transformOrigin = TransformOrigin(0.5f, 0.1f)
                }
        )
        Spacer(modifier = Modifier.width(4.dp))
        if (enabled && !status.complete) {
            Text(
                text = "Lengkapi izin",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = gold,
                modifier = Modifier.clickable {
                    if (status.backgroundLocation) requestMissing() else showDisclosure = true
                }
            )
        } else {
            Text(
                text = if (enabled) "Panggilan aktif" else "Panggilan",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.62f)
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Switch(
            checked = enabled,
            onCheckedChange = { on ->
                if (on) {
                    showDisclosure = true
                } else {
                    enabled = false
                    JamaahReminder.setEnabled(context, false)
                }
            },
            modifier = Modifier
                .height(24.dp)
                .scale(0.7f),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF08432B),
                checkedTrackColor = gold,
                checkedBorderColor = gold,
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.15f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.5f),
            )
        )
    }
}

private data class PermissionStatus(
    val notifications: Boolean,
    val location: Boolean,
    val backgroundLocation: Boolean,
    val fullScreen: Boolean,
    val exactAlarm: Boolean,
) {
    val complete: Boolean get() = notifications && location && backgroundLocation && fullScreen && exactAlarm

    companion object {
        fun read(context: Context): PermissionStatus {
            fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
            val location = has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)
            return PermissionStatus(
                notifications = JamaahCallNotifier.canNotify(context),
                location = location,
                backgroundLocation = location &&
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)),
                fullScreen = JamaahCallNotifier.canUseFullScreen(context),
                exactAlarm = JamaahReminder.canScheduleExact(context),
            )
        }
    }
}
