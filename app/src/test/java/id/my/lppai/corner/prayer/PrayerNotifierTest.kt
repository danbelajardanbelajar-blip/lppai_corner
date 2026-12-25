package id.my.lppai.corner.prayer

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class PrayerNotifierTest {
    private val lat = PrayerTimeCalculator.DEFAULT_LAT
    private val lng = PrayerTimeCalculator.DEFAULT_LNG
    private val window = 10 * 60_000L

    private fun maghrib(day: Int): Long {
        val cal = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day) }
        val minutes = PrayerTimeCalculator.entriesForDate(cal, lat, lng).first { it.name == "Maghrib" }.minutesFromMidnight
        cal.add(Calendar.MINUTE, minutes)
        return cal.timeInMillis
    }

    private fun next(nowMs: Long, done: Boolean, latenessMs: Long): Long? = PrayerNotifier.nextTrigger(
        Calendar.getInstance().apply { timeInMillis = nowMs }, "Maghrib", lat, lng, done, latenessMs
    )

    @Test
    fun beforeTimeSchedulesToday() = assertEquals(maghrib(28), next(maghrib(28) - 60_000, false, 0))

    @Test
    fun delayedAlarmIsKeptWhenAppIsOpened() =
        assertEquals(maghrib(28), next(maghrib(28) + 3 * 60_000, false, window))

    @Test
    fun afterRingingOrAfterWindowSchedulesTomorrow() {
        assertEquals(maghrib(29), next(maghrib(28), true, window))
        assertEquals(maghrib(29), next(maghrib(28) + window, false, window))
        assertEquals(maghrib(29), next(maghrib(28), false, 0))
    }
}
