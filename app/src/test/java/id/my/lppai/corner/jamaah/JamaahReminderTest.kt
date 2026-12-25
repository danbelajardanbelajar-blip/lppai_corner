package id.my.lppai.corner.jamaah

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class JamaahReminderTest {
    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    private fun next(now: String, done: Boolean = false, latenessMs: Long = 0): String {
        val cal = Calendar.getInstance().apply { time = format.parse(now)!! }
        return format.format(JamaahReminder.nextTrigger(cal, done, latenessMs).time)
    }

    // 28 Desember 2026 = Senin
    @Test
    fun ringsExactlyAt1145OnTheSameDay() =
        assertEquals("2026-12-28 11:45:00", next("2026-12-28 11:33:00"))

    @Test
    fun doesNotRepeatOnTheSameDayAfterRinging() {
        assertEquals("2026-12-29 11:45:00", next("2026-12-28 11:45:00", done = true))
        assertEquals("2026-12-29 11:45:00", next("2026-12-28 11:50:00", done = true, latenessMs = 600_000))
    }

    @Test
    fun skipsFridayToSunday() =
        assertEquals("2027-01-04 11:45:00", next("2026-12-31 11:45:00", done = true))

    @Test
    fun delayedInexactAlarmSurvivesOpeningTheApp() {
        assertEquals("2026-12-28 11:45:00", next("2026-12-28 11:48:00", latenessMs = 600_000))
        assertEquals("2026-12-29 11:45:00", next("2026-12-28 11:56:00", latenessMs = 600_000))
    }
}
