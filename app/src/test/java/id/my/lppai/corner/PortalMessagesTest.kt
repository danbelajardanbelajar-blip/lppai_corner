package id.my.lppai.corner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortalMessagesTest {

    @Test
    fun extractsWidgetConfigFromPortalPage() {
        // Bentuk persis keluaran includes/messages-widget.php (json_encode dengan JSON_HEX_*)
        val html = """<link rel="stylesheet" href="/assets/css/messages-widget.css?v=1">
<script>window.LPPAI_MSG = {"api":"https://lppai.quizb.my.id/pesan-api.php","csrf":"ab12","userId":7,"isAdmin":false,"icon":"x"};</script>
<script src="/assets/js/messages-widget.js?v=1" defer></script>"""
        assertEquals(
            """{"api":"https://lppai.quizb.my.id/pesan-api.php","csrf":"ab12","userId":7,"isAdmin":false,"icon":"x"}""",
            PortalMessageClient.extractConfigJson(html)
        )
    }

    @Test
    fun loginPageHasNoConfig() {
        assertNull(PortalMessageClient.extractConfigJson("<html><form action=\"/index.php\"></form></html>"))
    }
}
