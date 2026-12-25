package id.my.lppai.corner.jamaah

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.prayer.ImamSchedule
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Layar penuh bergaya telepon masuk untuk panggilan jamaah Dzuhur. */
class IncomingJamaahActivity : ComponentActivity() {

    private var timeoutJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        lifecycleScope.launch { JamaahCallNotifier.ended.collect { finish() } }
        closeWhenRingingEnds(intent)

        val imam = JamaahCallNotifier.todayImam()
        val tz = PrayerTimeCalculator.currentTimeZoneLabel()
        setContent {
            IncomingCallScreen(
                imam = imam,
                timeLabel = "${JamaahReminder.JAMAAH_TIME_LABEL} $tz",
                onAnswer = { answer(JamaahResponse.HADIR) },
                onDecline = { answer(JamaahResponse.TIDAK_HADIR) }
            )
        }
    }

    /** Panggilan baru saat layar ini masih terbuka: hitung ulang batas waktunya. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        closeWhenRingingEnds(intent)
    }

    /** Tanpa ini layar terus menyala (FLAG_KEEP_SCREEN_ON) setelah dering berhenti. */
    private fun closeWhenRingingEnds(intent: Intent) {
        val now = SystemClock.elapsedRealtime()
        val until = intent.getLongExtra(JamaahCallNotifier.EXTRA_RING_UNTIL, now + JamaahCallNotifier.RING_TIMEOUT_MS)
        timeoutJob?.cancel()
        timeoutJob = lifecycleScope.launch {
            delay((until - now).coerceIn(0L, JamaahCallNotifier.RING_TIMEOUT_MS))
            JamaahCallNotifier.dismiss(this@IncomingJamaahActivity)
            finish()
        }
    }

    private fun answer(response: JamaahResponse) {
        JamaahResponseReceiver.respond(this, response)
        finish()
    }
}

@Composable
private fun IncomingCallScreen(
    imam: String?,
    timeLabel: String,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val ring by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ring"
    )
    val muted = Color.White.copy(alpha = 0.7f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0F7B4D), Color(0xFF08432B), Color(0xFF041F14))))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Panggilan masuk…", color = muted, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(28.dp))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(ring)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                )
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Mosque, contentDescription = null, tint = Color(0xFFF2CF63), modifier = Modifier.size(56.dp))
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Jamaah Shalat Dzuhur",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(timeLabel, color = Color(0xFFF2CF63), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(14.dp))
            if (imam != null) {
                Text("Imam: $imam", color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            Text(
                text = "${ImamSchedule.MOSQUE_NAME}, UNISDA",
                color = muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CallButton(
                    label = "Tidak hadir",
                    icon = Icons.Default.CallEnd,
                    color = Color(0xFFE53935),
                    onClick = onDecline
                )
                CallButton(
                    label = "Hadir berjamaah",
                    icon = Icons.Default.Call,
                    color = Color(0xFF22C55E),
                    onClick = onAnswer
                )
            }
        }
    }
}

@Composable
private fun CallButton(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(color)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
