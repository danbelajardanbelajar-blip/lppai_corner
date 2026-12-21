package id.my.lppai.corner.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PortalChatHelpersTest {

    @Test
    fun initialsTakeFirstTwoWords() {
        assertEquals("SM", initials("Siti Mahasiswa"))
        assertEquals("AA", initials("  ahmad   al farisi "))
        assertEquals("D", initials("Dosen"))
        assertEquals("?", initials("   "))
    }

    @Test
    fun pollDelayBacksOffAndCaps() {
        assertEquals(POLL_INTERVAL_MS, pollDelay(0))
        assertEquals(8_000L, pollDelay(0, 8_000L))
        assertEquals(10_000L, pollDelay(1))
        assertEquals(20_000L, pollDelay(2))
        assertEquals(MAX_BACKOFF_MS, pollDelay(5))
        assertEquals(MAX_BACKOFF_MS, pollDelay(50))
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply { set(year, month - 1, day, hour, minute, 0) }.timeInMillis / 1000

    @Test
    fun listTimeShowsClockYesterdayOrDate() {
        val now = epoch(2026, 12, 21, 10, 0)
        assertEquals("08:05", formatListTime(epoch(2026, 12, 21, 8, 5), now))
        assertEquals("Kemarin", formatListTime(epoch(2026, 12, 20, 23, 59), now))
        assertTrue(formatListTime(epoch(2026, 12, 1, 9, 0), now).startsWith("1 "))
        assertEquals("", formatListTime(0, now))
    }

    @Test
    fun dayLabelsAndSameDay() {
        val now = epoch(2026, 12, 21, 10, 0)
        assertEquals("Hari ini", formatDay(epoch(2026, 12, 21, 0, 1), now))
        assertEquals("Kemarin", formatDay(epoch(2026, 12, 20, 12, 0), now))
        assertTrue(sameDay(epoch(2026, 12, 21, 0, 0), epoch(2026, 12, 21, 23, 59)))
        assertFalse(sameDay(epoch(2026, 12, 21, 0, 0), epoch(2026, 12, 20, 23, 59)))
    }
}
