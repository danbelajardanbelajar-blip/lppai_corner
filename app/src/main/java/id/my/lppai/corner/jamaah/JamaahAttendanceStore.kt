package id.my.lppai.corner.jamaah

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class JamaahResponse { HADIR, TIDAK_HADIR }

/** Catatan kehadiran jamaah Dzuhur, disimpan di perangkat (satu jawaban per hari). */
object JamaahAttendanceStore {
    private const val PREFS = "jamaah_attendance"
    private val dayFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(date: Date = Date()): String = dayFormat.format(date)

    fun record(context: Context, response: JamaahResponse, date: Date = Date()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(todayKey(date), response.name)
            .apply()
    }

    fun responseFor(context: Context, date: Date = Date()): JamaahResponse? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(todayKey(date), null)
            ?.let { runCatching { JamaahResponse.valueOf(it) }.getOrNull() }

    /** Jumlah (hadir, tidak hadir) pada bulan berjalan. */
    fun monthSummary(context: Context, now: Calendar = Calendar.getInstance()): Pair<Int, Int> {
        val prefix = String.format(Locale.US, "%04d-%02d-", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1)
        val values = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            .filterKeys { it.startsWith(prefix) }
            .values
        return values.count { it == JamaahResponse.HADIR.name } to values.count { it == JamaahResponse.TIDAK_HADIR.name }
    }
}
