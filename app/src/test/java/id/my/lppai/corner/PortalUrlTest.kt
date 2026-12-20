package id.my.lppai.corner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalUrlTest {
    @Test
    fun acceptsPortalPages() {
        listOf(
            "https://lppai.quizb.my.id",
            "https://lppai.quizb.my.id/",
            "https://LPPAI.quizb.my.id:443/nilai.php?id=1#atas",
            "https://lppai.quizb.my.id?x=1",
        ).forEach { assertTrue(it, PortalUrl.isTrusted(it)) }
    }

    @Test
    fun rejectsLookalikes() {
        listOf(
            null,
            "",
            "https://lppai.quizb.my.id.evil.com/",
            "https://lppai.quizb.my.id@evil.com/",
            "https://lppai.quizb.my.id:443@evil.com/",
            "https://lppai.quizb.my.id:8443/",
            "https://lppai.quizb.my.id\\@evil.com/",
            "https://evil.com/https://lppai.quizb.my.id/",
            "https://evil.com\\@lppai.quizb.my.id/",
            "javascript:alert(1)//https://lppai.quizb.my.id/",
            "file:///sdcard/a.html",
        ).forEach {
            assertFalse("$it", PortalUrl.isTrusted(it))
            assertNull("$it", PortalUrl.toTrustedOrNull(it))
        }
    }

    @Test
    fun upgradesPlainHttp() {
        assertFalse(PortalUrl.isTrusted("http://lppai.quizb.my.id/a"))
        assertEquals("https://lppai.quizb.my.id/a?b=1", PortalUrl.toTrustedOrNull("http://lppai.quizb.my.id/a?b=1"))
        assertEquals("https://lppai.quizb.my.id/a", PortalUrl.toTrustedOrNull("http://lppai.quizb.my.id:80/a"))
    }
}
