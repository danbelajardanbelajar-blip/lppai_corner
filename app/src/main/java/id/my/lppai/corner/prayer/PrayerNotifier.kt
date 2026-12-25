package id.my.lppai.corner.prayer

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.my.lppai.corner.MainActivity
import id.my.lppai.corner.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Notifikasi masuk waktu shalat (Subuh, Dzuhur, Ashar, Maghrib, Isya), bisa dinyalakan per waktu.
 * Waktu dihitung dari lokasi terakhir yang terdeteksi di Beranda; alarm dijadwalkan ulang setiap kali berbunyi,
 * saat lokasi berubah, saat HP menyala ulang, dan saat aplikasi dibuka.
 */
object PrayerNotifier {

    val PRAYERS = listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")

    const val CHANNEL_ID = "waktu_shalat"
    private const val PREFS = "prayer_notifications"
    private const val KEY_LAT = "lat"
    private const val KEY_LNG = "lng"
    private const val KEY_CITY = "city"

    /** Tanpa izin "Alarm & pengingat", Android 12+ bisa menunda alarm sampai 10 menit. */
    private const val INEXACT_WINDOW_MS = 10 * 60_000L
    internal const val EXTRA_PRAYER = "prayer"
    internal const val ACTION_ALARM = "id.my.lppai.corner.prayer.ALARM"

    /** Status toggle yang diamati Compose. */
    private val state = mutableStateMapOf<String, Boolean>()

    fun isEnabled(context: Context, prayer: String): Boolean =
        state[prayer] ?: prefs(context).getBoolean("on_$prayer", false)

    fun setEnabled(context: Context, prayer: String, enabled: Boolean) {
        state[prayer] = enabled
        prefs(context).edit().putBoolean("on_$prayer", enabled).apply()
        // Baru dinyalakan: waktu yang sudah lewat tidak perlu disusulkan
        if (enabled) schedule(context, prayer, catchUpLate = false) else cancel(context, prayer)
    }

    /** Lokasi GPS terakhir yang tersimpan; null bila belum pernah ada. */
    fun savedLocation(context: Context): DetectedLocation? {
        val p = prefs(context)
        if (!p.contains(KEY_LAT) || !p.contains(KEY_LNG)) return null
        return DetectedLocation(
            latitude = p.getFloat(KEY_LAT, 0f).toDouble(),
            longitude = p.getFloat(KEY_LNG, 0f).toDouble(),
            cityName = p.getString(KEY_CITY, null) ?: PrayerTimeCalculator.DEFAULT_CITY,
            isGpsDetected = false
        )
    }

    /** Simpan lokasi GPS terbaru dari Beranda; jadwal ulang bila berpindah cukup jauh (> ~1 km). */
    fun updateLocation(context: Context, latitude: Double, longitude: Double, city: String) {
        val p = prefs(context)
        val oldLat = p.getFloat(KEY_LAT, Float.NaN)
        val oldLng = p.getFloat(KEY_LNG, Float.NaN)
        p.edit().putFloat(KEY_LAT, latitude.toFloat()).putFloat(KEY_LNG, longitude.toFloat()).putString(KEY_CITY, city).apply()
        val moved = oldLat.isNaN() || kotlin.math.abs(oldLat - latitude) > 0.01 || kotlin.math.abs(oldLng - longitude) > 0.01
        if (moved) scheduleAll(context)
    }

    fun scheduleAll(context: Context) {
        PRAYERS.forEach { if (prefs(context).getBoolean("on_$it", false)) schedule(context, it) }
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun dayKey(date: Date = Date()): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    internal fun alarmDoneToday(context: Context, prayer: String): Boolean =
        prefs(context).getString("done_$prayer", null) == dayKey()

    internal fun markAlarmDone(context: Context, prayer: String) {
        prefs(context).edit().putString("done_$prayer", dayKey()).apply()
    }

    /**
     * Waktu [prayer] terdekat. Hari ini dilewati bila alarmnya sudah berbunyi ([doneToday]) atau sudah lewat lebih
     * dari [latenessMs], sehingga alarm yang sedang ditunda Android tidak terhapus saat aplikasi dibuka.
     */
    internal fun nextTrigger(
        now: Calendar,
        prayer: String,
        lat: Double,
        lng: Double,
        doneToday: Boolean,
        latenessMs: Long,
    ): Long? {
        for (offset in (if (doneToday) 1 else 0)..1) {
            val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val minutes = PrayerTimeCalculator.entriesForDate(day, lat, lng).first { it.name == prayer }.minutesFromMidnight
            val at = (day.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, minutes / 60)
                set(Calendar.MINUTE, minutes % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (at + latenessMs > now.timeInMillis) return at
        }
        return null
    }

    private fun schedule(context: Context, prayer: String, catchUpLate: Boolean = true) {
        val p = prefs(context)
        val lat = p.getFloat(KEY_LAT, PrayerTimeCalculator.DEFAULT_LAT.toFloat()).toDouble()
        val lng = p.getFloat(KEY_LNG, PrayerTimeCalculator.DEFAULT_LNG.toFloat()).toDouble()
        val exact = canScheduleExact(context)
        val at = nextTrigger(
            now = Calendar.getInstance(),
            prayer = prayer,
            lat = lat,
            lng = lng,
            doneToday = alarmDoneToday(context, prayer),
            latenessMs = if (exact || !catchUpLate) 0L else INEXACT_WINDOW_MS
        ) ?: return
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(context, prayer)
        if (exact) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            alarm.setWindow(AlarmManager.RTC_WAKEUP, at, INEXACT_WINDOW_MS, pi)
        }
    }

    private fun cancel(context: Context, prayer: String) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, prayer))
    }

    private fun alarmIntent(context: Context, prayer: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            4600 + PRAYERS.indexOf(prayer),
            Intent(context, PrayerAlarmReceiver::class.java).setAction(ACTION_ALARM).putExtra(EXTRA_PRAYER, prayer),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    internal fun showNotification(context: Context, prayer: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Waktu Shalat", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Pemberitahuan saat masuk waktu shalat"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                )
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val p = prefs(context)
        val city = p.getString(KEY_CITY, null)
        val lat = p.getFloat(KEY_LAT, PrayerTimeCalculator.DEFAULT_LAT.toFloat()).toDouble()
        val lng = p.getFloat(KEY_LNG, PrayerTimeCalculator.DEFAULT_LNG.toFloat()).toDouble()
        val time = PrayerTimeCalculator.entriesForDate(Calendar.getInstance(), lat, lng)
            .firstOrNull { it.name == prayer }?.formattedTime.orEmpty()
        val tz = PrayerTimeCalculator.currentTimeZoneLabel()

        val open = PendingIntent.getActivity(
            context,
            4610 + PRAYERS.indexOf(prayer),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle("Waktu Shalat $prayer • $time $tz")
            .setContentText("Telah masuk waktu shalat $prayer" + (city?.let { " untuk $it" } ?: "") + ". Mari tunaikan shalat.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Telah masuk waktu shalat $prayer" + (city?.let { " untuk $it" } ?: "") + ". Mari tunaikan shalat."
                )
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(4620 + PRAYERS.indexOf(prayer), notification)
        } catch (_: SecurityException) {
        }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Alarm waktu shalat + penjadwalan ulang setelah HP menyala / aplikasi diperbarui / zona waktu berubah. */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            PrayerNotifier.ACTION_ALARM -> {
                val prayer = intent.getStringExtra(PrayerNotifier.EXTRA_PRAYER) ?: return
                if (!PrayerNotifier.isEnabled(app, prayer)) return
                val alreadyDone = PrayerNotifier.alarmDoneToday(app, prayer)
                PrayerNotifier.markAlarmDone(app, prayer)
                if (!alreadyDone) PrayerNotifier.showNotification(app, prayer)
                PrayerNotifier.scheduleAll(app)
            }
            else -> PrayerNotifier.scheduleAll(app)
        }
    }
}
