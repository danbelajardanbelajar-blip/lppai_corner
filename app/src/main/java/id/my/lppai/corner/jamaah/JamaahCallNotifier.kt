package id.my.lppai.corner.jamaah

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.my.lppai.corner.R
import id.my.lppai.corner.prayer.ImamSchedule
import java.util.Calendar
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Notifikasi berdering seperti telepon masuk untuk jamaah Dzuhur. */
object JamaahCallNotifier {

    const val CHANNEL_ID = "jamaah_call"
    const val NOTIFICATION_ID = 4502
    internal const val RING_TIMEOUT_MS = 3 * 60 * 1000L

    /** Batas dering (SystemClock.elapsedRealtime) untuk layar panggilan. */
    internal const val EXTRA_RING_UNTIL = "ring_until"

    private val endedFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Panggilan selesai (dijawab dari notifikasi atau layar): layar panggilan ikut menutup. */
    internal val ended: SharedFlow<Unit> = endedFlow

    fun todayImam(): String? =
        ImamSchedule.forDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))?.dzuhur

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Panggilan Jamaah Dzuhur",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Berdering seperti telepon saat jamaah Dzuhur di UNISDA"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 1000, 800, 1000, 800)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableLights(true)
            lightColor = Color.GREEN
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canUseFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun show(context: Context) {
        if (!canNotify(context)) return
        createChannel(context)

        val imam = todayImam()
        val fullScreen = PendingIntent.getActivity(
            context,
            4503,
            Intent(context, IncomingJamaahActivity::class.java)
                .putExtra(EXTRA_RING_UNTIL, SystemClock.elapsedRealtime() + RING_TIMEOUT_MS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle("Panggilan Jamaah Dzuhur • ${JamaahReminder.JAMAAH_TIME_LABEL}")
            .setContentText(
                listOfNotNull(imam?.let { "Imam: $it" }, ImamSchedule.MOSQUE_NAME).joinToString(" • ")
            )
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
            .setVibrate(longArrayOf(0, 1000, 800, 1000, 800))
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(RING_TIMEOUT_MS)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, "Tidak hadir", JamaahResponseReceiver.pendingIntent(context, JamaahResponse.TIDAK_HADIR))
            .addAction(0, "Hadir berjamaah", JamaahResponseReceiver.pendingIntent(context, JamaahResponse.HADIR))
            .build()
            .apply { flags = flags or Notification.FLAG_INSISTENT } // terus berdering sampai dijawab

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    fun dismiss(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        endedFlow.tryEmit(Unit)
    }
}
