package id.my.lppai.corner.prayer

import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class PrayerEntry(
    val name: String,
    val minutesFromMidnight: Int,
    val formattedTime: String,
    val isMainPrayer: Boolean = true,
)

data class DailyPrayerSchedule(
    val entries: List<PrayerEntry>,
    val nextPrayer: PrayerEntry,
    val countdownText: String,
    val qiblaDegrees: Double,
    val timeZoneLabel: String,
)

/**
 * Offline astronomical prayer time calculator using Kemenag RI parameters
 * (Fajr 20°, Isha 18°, Shafi'i Asr, +2 min ihtiyat).
 */
object PrayerTimeCalculator {

    private const val FAJR_ANGLE = 20.0
    private const val ISHA_ANGLE = 18.0
    private const val IHTIYAT_MINUTES = 2
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    const val DEFAULT_LAT = -7.1195
    const val DEFAULT_LNG = 112.4167
    const val DEFAULT_CITY = "Lamongan, Jawa Timur"

    fun calculateForNow(latitude: Double, longitude: Double): DailyPrayerSchedule {
        val now = Calendar.getInstance()
        val tzOffsetHours = (now.get(Calendar.ZONE_OFFSET) + now.get(Calendar.DST_OFFSET)) / 3600000.0
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH) + 1
        val day = now.get(Calendar.DAY_OF_MONTH)

        val entries = computeEntries(year, month, day, latitude, longitude, tzOffsetHours)
        val currentSeconds = now.get(Calendar.HOUR_OF_DAY) * 3600 +
            now.get(Calendar.MINUTE) * 60 +
            now.get(Calendar.SECOND)

        val mainPrayers = entries.filter { it.isMainPrayer }
        var next = mainPrayers.firstOrNull { it.minutesFromMidnight * 60 > currentSeconds }
        val secondsUntilNext = if (next != null) {
            next.minutesFromMidnight * 60 - currentSeconds
        } else {
            // Next prayer is tomorrow's Subuh
            val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
            val tomorrowEntries = computeEntries(
                tomorrow.get(Calendar.YEAR),
                tomorrow.get(Calendar.MONTH) + 1,
                tomorrow.get(Calendar.DAY_OF_MONTH),
                latitude,
                longitude,
                tzOffsetHours
            )
            next = tomorrowEntries.first { it.isMainPrayer }
            (24 * 3600 - currentSeconds) + next.minutesFromMidnight * 60
        }

        val hrs = secondsUntilNext / 3600
        val mins = (secondsUntilNext % 3600) / 60
        val secs = secondsUntilNext % 60
        // j = jam, m = menit, d = detik (detik selalu tampil agar hitung mundur terasa hidup)
        val countdown = if (hrs > 0) "$hrs j $mins m $secs d" else "$mins m $secs d"

        return DailyPrayerSchedule(
            entries = entries,
            nextPrayer = next,
            countdownText = countdown,
            qiblaDegrees = calculateQiblaDirection(latitude, longitude),
            timeZoneLabel = timeZoneLabel(tzOffsetHours)
        )
    }

    /** Daftar waktu shalat untuk tanggal [date] (zona waktu ponsel). */
    fun entriesForDate(date: Calendar, latitude: Double, longitude: Double): List<PrayerEntry> {
        val tzOffsetHours = (date.get(Calendar.ZONE_OFFSET) + date.get(Calendar.DST_OFFSET)) / 3600000.0
        return computeEntries(
            date.get(Calendar.YEAR),
            date.get(Calendar.MONTH) + 1,
            date.get(Calendar.DAY_OF_MONTH),
            latitude,
            longitude,
            tzOffsetHours
        )
    }

    fun currentTimeZoneLabel(): String {
        val now = Calendar.getInstance()
        return timeZoneLabel((now.get(Calendar.ZONE_OFFSET) + now.get(Calendar.DST_OFFSET)) / 3600000.0)
    }

    /** Jadwal dihitung dengan zona waktu ponsel, jadi labelnya harus mengikuti zona yang sama. */
    internal fun timeZoneLabel(offsetHours: Double): String = when (offsetHours) {
        7.0 -> "WIB"
        8.0 -> "WITA"
        9.0 -> "WIT"
        else -> {
            val totalMinutes = Math.round(abs(offsetHours) * 60).toInt()
            val sign = if (offsetHours < 0) "-" else "+"
            val minutes = totalMinutes % 60
            "GMT$sign${totalMinutes / 60}" + if (minutes == 0) "" else String.format(Locale.US, ":%02d", minutes)
        }
    }

    private fun computeEntries(
        year: Int,
        month: Int,
        day: Int,
        latitude: Double,
        longitude: Double,
        tzOffset: Double,
    ): List<PrayerEntry> {
        val jd = julianDate(year, month, day) - longitude / (15.0 * 24.0)
        val (decl, eqt) = sunPosition(jd)

        val dhuhrHour = 12.0 + tzOffset - longitude / 15.0 - eqt
        val fajrHour = dhuhrHour - hourAngle(latitude, decl, FAJR_ANGLE)
        val sunriseHour = dhuhrHour - hourAngle(latitude, decl, 0.833)
        val asrHour = dhuhrHour + asrHourAngle(latitude, decl)
        val maghribHour = dhuhrHour + hourAngle(latitude, decl, 0.833)
        val ishaHour = dhuhrHour + hourAngle(latitude, decl, ISHA_ANGLE)

        val subuhMin = toMinutes(fajrHour) + IHTIYAT_MINUTES
        val imsakMin = subuhMin - 10
        val terbitMin = toMinutes(sunriseHour)
        val dzuhurMin = toMinutes(dhuhrHour) + IHTIYAT_MINUTES
        val asharMin = toMinutes(asrHour) + IHTIYAT_MINUTES
        val maghribMin = toMinutes(maghribHour) + IHTIYAT_MINUTES
        val isyaMin = toMinutes(ishaHour) + IHTIYAT_MINUTES

        return listOf(
            PrayerEntry("Imsak", imsakMin, formatMinutes(imsakMin), isMainPrayer = false),
            PrayerEntry("Subuh", subuhMin, formatMinutes(subuhMin), isMainPrayer = true),
            PrayerEntry("Terbit", terbitMin, formatMinutes(terbitMin), isMainPrayer = false),
            PrayerEntry("Dzuhur", dzuhurMin, formatMinutes(dzuhurMin), isMainPrayer = true),
            PrayerEntry("Ashar", asharMin, formatMinutes(asharMin), isMainPrayer = true),
            PrayerEntry("Maghrib", maghribMin, formatMinutes(maghribMin), isMainPrayer = true),
            PrayerEntry("Isya", isyaMin, formatMinutes(isyaMin), isMainPrayer = true),
        )
    }

    fun calculateQiblaDirection(latitude: Double, longitude: Double): Double {
        val phiK = Math.toRadians(KAABA_LAT)
        val lambdaK = Math.toRadians(KAABA_LNG)
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude)
        val deltaLambda = lambdaK - lambda

        val y = sin(deltaLambda)
        val x = cos(phi) * tan(phiK) - sin(phi) * cos(deltaLambda)
        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360.0) % 360.0
    }

    fun getGregorianAndHijriDate(): Pair<String, String> {
        val cal = Calendar.getInstance()
        val daysId = arrayOf("Ahad", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
        val monthsId = arrayOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )
        val dayName = daysId[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = monthsId[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        val gregorian = "$dayName, $day $month $year"

        val hijri = toHijriDate(year, cal.get(Calendar.MONTH) + 1, day)
        return gregorian to hijri
    }

    private fun toHijriDate(gYear: Int, gMonth: Int, gDay: Int): String {
        val jd = julianDateInt(gYear, gMonth, gDay)
        val l = jd - 1948440 + 10632
        val n = floor((l - 1) / 10631.0).toInt()
        val l2 = l - 10631 * n + 354
        val j = (floor((10985 - l2) / 5316.0).toInt() * floor((50 * l2) / 17719.0).toInt()) +
            (floor(l2 / 5670.0).toInt() * floor((43 * l2) / 15238.0).toInt())
        val l3 = l2 - (floor((30 - j) / 15.0).toInt() * floor((17719 * j) / 50.0).toInt()) -
            (floor(j / 16.0).toInt() * floor((15238 * j) / 43.0).toInt()) + 29
        val hMonth = floor((24 * l3) / 709.0).toInt()
        val hDay = l3 - floor((709 * hMonth) / 24.0).toInt()
        val hYear = 30 * n + j - 30

        val hijriMonths = arrayOf(
            "Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir",
            "Jumadil Awal", "Jumadil Akhir", "Rajab", "Syaban",
            "Ramadhan", "Syawal", "Dzulqaidah", "Dzulhijjah"
        )
        val monthName = hijriMonths[(hMonth - 1).coerceIn(0, 11)]
        return "$hDay $monthName $hYear H"
    }

    private fun julianDateInt(year: Int, month: Int, day: Int): Int {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return (365.25 * (y + 4716)).toInt() + (30.6001 * (m + 1)).toInt() + day + b - 1524
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = Math.toDegrees(atan2(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0
        val decl = Math.toDegrees(asin(sinDeg(e) * sinDeg(l)))
        val eqt = q / 15.0 - fixHour(ra)
        return decl to eqt
    }

    private fun hourAngle(lat: Double, decl: Double, angle: Double): Double {
        val num = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
        val den = cosDeg(lat) * cosDeg(decl)
        val cosVal = (num / den).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosVal)) / 15.0
    }

    private fun asrHourAngle(lat: Double, decl: Double): Double {
        val angle = -Math.toDegrees(atan(1.0 / (1.0 + tan(Math.toRadians(abs(lat - decl))))))
        return hourAngle(lat, decl, angle)
    }

    private fun toMinutes(hour: Double): Int {
        val total = Math.round(fixHour(hour) * 60.0).toInt()
        return ((total % 1440) + 1440) % 1440
    }

    private fun formatMinutes(totalMinutes: Int): String {
        val m = ((totalMinutes % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    private fun sinDeg(deg: Double) = sin(deg * PI / 180.0)
    private fun cosDeg(deg: Double) = cos(deg * PI / 180.0)
    private fun fixAngle(a: Double): Double {
        val res = a - 360.0 * floor(a / 360.0)
        return if (res < 0) res + 360.0 else res
    }
    private fun fixHour(h: Double): Double {
        val res = h - 24.0 * floor(h / 24.0)
        return if (res < 0) res + 24.0 else res
    }
}
