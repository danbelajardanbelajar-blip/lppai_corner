package id.my.lppai.corner.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class JumatScheduleTest {
    private val newYear = JumatDuty(2027, 1, 1, "Pon", "Dr. A")

    @Test
    fun readsPortalRowsAndSkipsBrokenOnes() {
        assertEquals(newYear, JumatSchedule.parse("2027-01-01", "Pon", " Dr. A "))
        assertNull(JumatSchedule.parse("01/01/2027", "Pon", "Dr. A"))
        assertNull(JumatSchedule.parse("2027-13-01", "Pon", "Dr. A"))
        assertNull(JumatSchedule.parse("2027-01-01", "Pon", " "))
    }

    @Test
    fun nextFridayContinuesIntoTheNewYear() {
        val duties = JumatSchedule.FALLBACK + newYear
        assertEquals(25, JumatSchedule.next(duties, GregorianCalendar(2026, Calendar.DECEMBER, 25))?.day)
        val saturday = GregorianCalendar(2026, Calendar.DECEMBER, 26)
        assertEquals(newYear, JumatSchedule.next(duties, saturday))
        assertEquals(6, JumatSchedule.daysUntil(newYear, saturday))
        assertNull(JumatSchedule.next(JumatSchedule.FALLBACK, saturday))
        assertNull(JumatSchedule.next(emptyList(), saturday))
    }

    @Test
    fun labelsFollowTheData() {
        val duties = JumatSchedule.FALLBACK + newYear
        assertEquals("2026", JumatSchedule.yearsLabel(JumatSchedule.FALLBACK))
        assertEquals("2026 – 2027", JumatSchedule.yearsLabel(duties))
        assertEquals("Juli – Desember 2026", JumatSchedule.rangeLabel(JumatSchedule.FALLBACK))
        assertEquals("Juli 2026 – Januari 2027", JumatSchedule.rangeLabel(duties))
        assertEquals("Januari 2027", JumatSchedule.rangeLabel(listOf(newYear)))
        assertNull(JumatSchedule.yearsLabel(emptyList()))
        assertNull(JumatSchedule.rangeLabel(emptyList()))
    }
}
