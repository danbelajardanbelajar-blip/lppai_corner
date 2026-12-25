package id.my.lppai.corner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastChatSessionTest {
    @Test
    fun sameSessionShowsItsOwnHistory() {
        assertEquals(LastChatSession.User(7), LastChatSession.resolve("7", "abc", "abc"))
        assertEquals(LastChatSession.Guest, LastChatSession.resolve("guest", null, null))
    }

    @Test
    fun changedOrMissingSessionShowsNothing() {
        assertNull(LastChatSession.resolve("7", "abc", "xyz"))
        assertNull(LastChatSession.resolve("7", "abc", null))
        assertNull(LastChatSession.resolve("7", null, null))
        assertNull(LastChatSession.resolve(null, "abc", "abc"))
    }

    @Test
    fun fingerprintFollowsOnlyTheSessionCookie() {
        val first = LastChatSession.fingerprint("a=1; PHPSESSID=s1; b=2")
        assertEquals(first, LastChatSession.fingerprint("PHPSESSID=s1"))
        assertNotEquals(first, LastChatSession.fingerprint("PHPSESSID=s2"))
        assertNull(LastChatSession.fingerprint("a=1"))
        assertNull(LastChatSession.fingerprint(null))
    }
}
