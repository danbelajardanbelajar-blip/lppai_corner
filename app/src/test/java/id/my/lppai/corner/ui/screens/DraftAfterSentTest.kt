package id.my.lppai.corner.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class DraftAfterSentTest {
    @Test
    fun clearsSentTextButKeepsWhatWasTypedMeanwhile() {
        assertEquals("", draftAfterSent("  Assalamualaikum ", "Assalamualaikum"))
        assertEquals("ustadz", draftAfterSent("Assalamualaikum ustadz", "Assalamualaikum"))
        assertEquals("pesan lain", draftAfterSent("pesan lain", "Assalamualaikum"))
    }
}
