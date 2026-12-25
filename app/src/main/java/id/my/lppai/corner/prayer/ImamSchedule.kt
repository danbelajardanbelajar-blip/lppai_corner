package id.my.lppai.corner.prayer

import java.util.Calendar

/** Jadwal imam shalat Dzuhur & Ashar Masjid KH Soefyan Abdul Wahab, UNISDA Lamongan. */
data class ImamDay(
    val dayOfWeek: Int, // Calendar.MONDAY, dst.
    val dayName: String,
    val dzuhur: String?, // null = tidak ada (mis. Jum'at diganti shalat Jumat)
    val ashar: String?,
)

object ImamSchedule {
    const val MOSQUE_NAME = "Masjid KH Soefyan Abdul Wahab"

    val WEEK = listOf(
        ImamDay(Calendar.MONDAY, "Senin", "Ust Ali Musyaffa'", "Ust Syuhada"),
        ImamDay(Calendar.TUESDAY, "Selasa", "Ust Ali Musyaffa'", "Ust Zainul Hakim"),
        ImamDay(Calendar.WEDNESDAY, "Rabu", "Ust M. Naqouib Ashrofun Nashr", "Ust Ata Amrullah"),
        ImamDay(Calendar.THURSDAY, "Kamis", "Ust Ata Amrullah", "Ust Syuhada"),
        ImamDay(Calendar.FRIDAY, "Jum'at", null, "Ust M. Naqouib Ashrofun Nashr"),
    )

    /** Shalat masih dianggap "sedang berlangsung" sampai sekian menit setelah adzan. */
    private const val ONGOING_MINUTES = 20

    data class Slot(
        val day: ImamDay,
        val prayerName: String, // "Dzuhur" / "Ashar"
        val imam: String,
        val time: String,
        val dayOffset: Int, // 0 = hari ini, 1 = besok, ...
        val secondsUntil: Int, // negatif = sedang berlangsung
        val dzuhurTime: String,
        val asharTime: String,
    ) {
        val isOngoing: Boolean get() = secondsUntil <= 0

        val countdownText: String
            get() {
                if (isOngoing) return "Berlangsung"
                val hrs = secondsUntil / 3600
                val mins = (secondsUntil % 3600) / 60
                val secs = secondsUntil % 60
                return when {
                    hrs >= 24 -> "${hrs / 24} hr ${hrs % 24} j"
                    hrs > 0 -> "$hrs j $mins m"
                    else -> "$mins m $secs d"
                }
            }

        val dayLabel: String
            get() = when (dayOffset) {
                0 -> "Hari ini, ${day.dayName}"
                1 -> "Besok, ${day.dayName}"
                else -> day.dayName
            }
    }

    fun forDay(dayOfWeek: Int): ImamDay? = WEEK.firstOrNull { it.dayOfWeek == dayOfWeek }

    /** Imam untuk shalat Dzuhur/Ashar terdekat (yang sedang berlangsung atau berikutnya). */
    fun nextSlot(
        now: Calendar = Calendar.getInstance(),
        latitude: Double = PrayerTimeCalculator.DEFAULT_LAT,
        longitude: Double = PrayerTimeCalculator.DEFAULT_LNG,
    ): Slot? {
        val nowSeconds = now.get(Calendar.HOUR_OF_DAY) * 3600 +
            now.get(Calendar.MINUTE) * 60 +
            now.get(Calendar.SECOND)

        for (offset in 0..7) {
            val date = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val day = forDay(date.get(Calendar.DAY_OF_WEEK)) ?: continue
            val entries = PrayerTimeCalculator.entriesForDate(date, latitude, longitude)
            val dzuhur = entries.first { it.name == "Dzuhur" }
            val ashar = entries.first { it.name == "Ashar" }

            for ((entry, imam) in listOf(dzuhur to day.dzuhur, ashar to day.ashar)) {
                if (imam == null) continue
                val secondsUntil = offset * 86400 + entry.minutesFromMidnight * 60 - nowSeconds
                if (secondsUntil > -ONGOING_MINUTES * 60) {
                    return Slot(
                        day = day,
                        prayerName = entry.name,
                        imam = imam,
                        time = entry.formattedTime,
                        dayOffset = offset,
                        secondsUntil = secondsUntil,
                        dzuhurTime = dzuhur.formattedTime,
                        asharTime = ashar.formattedTime,
                    )
                }
            }
        }
        return null
    }
}
