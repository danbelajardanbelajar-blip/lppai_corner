package id.my.lppai.corner.jamaah

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import java.util.Calendar

/**
 * Pengingat jamaah Dzuhur UNISDA: setiap hari aktif tepat pukul 11.45, satu kali, HP
 * berdering seperti panggilan telepon, tetapi hanya bila pengguna berada di area kampus.
 */
object JamaahReminder {

    /** Jamaah Dzuhur di UNISDA memakai jam tetap. */
    const val JAMAAH_HOUR = 11
    const val JAMAAH_MINUTE = 45
    const val JAMAAH_TIME_LABEL = "11:45"

    /** Tanpa izin "Alarm & pengingat" Android tidak bisa tepat waktu; alarm boleh terlambat paling lama sekian. */
    private const val INEXACT_WINDOW_MS = 10 * 60 * 1000L

    /** Hari dengan jamaah Dzuhur (Jum'at diganti shalat Jum'at). */
    val ACTIVE_DAYS = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY)
    const val ACTIVE_DAYS_LABEL = "Senin–Kamis"

    /** Titik tengah kampus UNISDA (Jl. Airlangga, Sukodadi, Lamongan) dan radius area. */
    const val CAMPUS_LAT = -7.0952
    const val CAMPUS_LNG = 112.3321
    const val CAMPUS_RADIUS_M = 700f

    const val ACTION_ALARM = "id.my.lppai.corner.jamaah.ALARM"

    private const val PREFS = "jamaah_reminder"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_ALARM_DAY = "last_alarm_day"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) scheduleNext(context) else cancel(context)
    }

    fun isActiveDay(cal: Calendar = Calendar.getInstance()): Boolean =
        cal.get(Calendar.DAY_OF_WEEK) in ACTIVE_DAYS

    /** Jarak (meter) ke area kampus, dikurangi akurasi GPS agar tidak terlalu ketat. */
    fun isAtCampus(location: Location): Boolean {
        val result = FloatArray(1)
        Location.distanceBetween(location.latitude, location.longitude, CAMPUS_LAT, CAMPUS_LNG, result)
        val accuracy = if (location.hasAccuracy()) location.accuracy.coerceAtMost(300f) else 0f
        return result[0] - accuracy <= CAMPUS_RADIUS_M
    }

    fun scheduleNext(context: Context) {
        if (!isEnabled(context)) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val exact = canScheduleExact(context)
        val at = nextTrigger(
            now = Calendar.getInstance(),
            alarmDoneToday = alarmDoneToday(context),
            latenessMs = if (exact) 0L else INEXACT_WINDOW_MS
        ).timeInMillis
        if (exact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context))
        } else {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, at, INEXACT_WINDOW_MS, alarmIntent(context))
        }
    }

    /**
     * Pukul 11:45 pada hari aktif terdekat. Hari ini dilewati bila alarmnya sudah berbunyi ([alarmDoneToday])
     * atau waktunya sudah lewat. [latenessMs]: kelonggaran alarm tidak-pasti, agar alarm yang sedang ditunda
     * Android tidak ikut terhapus saat aplikasi dibuka.
     */
    internal fun nextTrigger(now: Calendar, alarmDoneToday: Boolean, latenessMs: Long): Calendar {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, JAMAAH_HOUR)
            set(Calendar.MINUTE, JAMAAH_MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (alarmDoneToday || next.timeInMillis + latenessMs <= now.timeInMillis) next.add(Calendar.DAY_OF_MONTH, 1)
        while (!isActiveDay(next)) next.add(Calendar.DAY_OF_MONTH, 1)
        return next
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Alarm hari ini sudah berbunyi; satu hari hanya satu panggilan. */
    fun alarmDoneToday(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ALARM_DAY, null) == JamaahAttendanceStore.todayKey()

    fun markAlarmDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_ALARM_DAY, JamaahAttendanceStore.todayKey())
            .apply()
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            4501,
            Intent(context, JamaahAlarmReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
