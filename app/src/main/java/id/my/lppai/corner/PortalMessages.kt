package id.my.lppai.corner

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Satu pesan dalam percakapan pengguna dengan Admin LPPAI (fitur Pesan portal). */
data class PortalMessage(
    val id: Long,
    val mine: Boolean,
    val fromAdmin: Boolean,
    val senderName: String,
    val body: String,
    val createdAt: Long,
)

/** Penghubung notifikasi FCM dengan layar chat Tanya Ustadz yang sedang terbuka. */
object PortalMessageEvents {
    /** True selama percakapan Tanya Ustadz tampil di layar: notifikasi balasan tidak perlu ditampilkan. */
    @Volatile
    var chatVisible: Boolean = false

    private val incomingFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val incoming: SharedFlow<Unit> = incomingFlow

    /** Dipanggil saat notifikasi pesan masuk: layar chat langsung mengambil pesan baru. */
    fun notifyIncoming() {
        incomingFlow.tryEmit(Unit)
    }
}

/** Belum login di portal (atau sesi berakhir). */
class PortalNotLoggedInException : IOException("Belum login di Portal LPPAI.")

/** Akun admin membalas dari kotak masuk Pesan di portal, bukan dari menu ini. */
class PortalAdminAccountException : IOException("Akun admin membalas pertanyaan lewat Portal.")

/** Pesan dari server yang boleh ditampilkan apa adanya (mis. batas kirim per menit). */
class PortalMessageException(message: String) : IOException(message)

/**
 * Klien API Pesan portal (`/pesan-api.php`, sama dengan widget Pesan di web).
 * Memakai sesi login portal yang tersimpan di WebView (cookie PHPSESSID), jadi pengguna cukup login sekali di tab Portal.
 * Token CSRF diambil dari halaman portal (`window.LPPAI_MSG`) seperti yang dilakukan widget web.
 */
class PortalMessageClient {

    private var csrfToken: String? = null

    /** Mengambil semua pesan (atau hanya yang lebih baru dari [afterId]) dan menandainya sudah dibaca. */
    suspend fun fetch(afterId: Long = 0): List<PortalMessage> {
        val data = call(JSONObject().put("action", "thread").put("after_id", afterId))
        val arr = data.optJSONArray("messages") ?: return emptyList()
        return (0 until arr.length()).map { parseMessage(arr.getJSONObject(it)) }
    }

    suspend fun send(body: String, clientId: String): PortalMessage {
        val data = call(JSONObject().put("action", "send").put("body", body).put("client_id", clientId))
        return parseMessage(data.getJSONObject("message"))
    }

    /** Daftarkan token FCM HP ini ke akun yang login agar balasan admin muncul sebagai notifikasi. */
    suspend fun registerDevice(fcmToken: String) {
        call(JSONObject().put("action", "register").put("token", fcmToken).put("platform", "android"), PUSH_API_URL)
    }

    private suspend fun call(payload: JSONObject, url: String = API_URL): JSONObject = withContext(Dispatchers.IO) {
        val first = post(url, payload.put("csrf_token", token(refresh = false)))
        // Token kedaluwarsa (mis. login ulang di portal): ambil token baru lalu ulangi sekali
        val (status, json) = if (first.first == 403) post(url, payload.put("csrf_token", token(refresh = true))) else first
        when {
            status == 401 -> { csrfToken = null; throw PortalNotLoggedInException() }
            status in 200..299 && json.optBoolean("success") -> json
            else -> throw PortalMessageException(
                json.optString("message").ifBlank { "Layanan pesan sedang bermasalah (kode $status)." }
            )
        }
    }

    private fun token(refresh: Boolean): String {
        if (!refresh) csrfToken?.let { return it }
        csrfToken = null
        val html = getPortalPage()
        val config = parseConfig(html) ?: throw PortalNotLoggedInException()
        if (config.optBoolean("isAdmin")) throw PortalAdminAccountException()
        return config.optString("csrf").takeIf { it.isNotBlank() }?.also { csrfToken = it }
            ?: throw PortalNotLoggedInException()
    }

    /** Membuka beranda portal (mengikuti pengalihan ke dasbor) dan mengembalikan HTML-nya. */
    private fun getPortalPage(): String {
        var url = PortalUrl.HOME
        repeat(5) {
            val conn = open(url, "GET")
            try {
                val code = conn.responseCode
                storeCookies(url, conn)
                if (code in 300..399) {
                    val next = conn.getHeaderField("Location") ?: throw IOException("Pengalihan tanpa alamat.")
                    url = PortalUrl.toTrustedOrNull(URL(URL(url), next).toString())
                        ?: throw IOException("Pengalihan ke luar portal ditolak.")
                    return@repeat
                }
                if (code !in 200..299) throw IOException("Portal membalas kode $code.")
                return conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Terlalu banyak pengalihan.")
    }

    private fun post(url: String, payload: JSONObject): Pair<Int, JSONObject> {
        val conn = open(url, "POST")
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            storeCookies(url, conn)
            val text = (if (code < 400) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            return code to json
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 20_000
            useCaches = false
            setRequestProperty("Accept", if (method == "GET") "text/html" else "application/json")
            CookieManager.getInstance().getCookie(url)?.let { setRequestProperty("Cookie", it) }
        }

    /** Simpan cookie baru (mis. sesi diperbarui) agar WebView portal tetap memakai sesi yang sama. */
    private fun storeCookies(url: String, conn: HttpURLConnection) {
        val cookies = conn.headerFields["Set-Cookie"] ?: conn.headerFields["set-cookie"] ?: return
        val manager = CookieManager.getInstance()
        cookies.forEach { manager.setCookie(url, it) }
        manager.flush()
    }

    private fun parseMessage(o: JSONObject) = PortalMessage(
        id = o.optLong("id"),
        mine = o.optBoolean("mine"),
        fromAdmin = o.optBoolean("from_admin"),
        senderName = o.optString("sender_name"),
        body = o.optString("body"),
        createdAt = o.optLong("created_at"),
    )

    companion object {
        private const val API_URL = "https://lppai.quizb.my.id/pesan-api.php"
        private const val PUSH_API_URL = "https://lppai.quizb.my.id/push-token-api.php"

        /** Sama dengan batas kotak pesan di portal (MSG_MAX_LENGTH / maxLength textarea). */
        const val MAX_LENGTH = 2000

        private val CONFIG_PATTERN = Regex("""window\.LPPAI_MSG\s*=\s*(\{.*?\});\s*</script>""")

        /** Ambil isi `window.LPPAI_MSG = {...}` dari HTML portal; null bila tidak ada (belum login). */
        internal fun parseConfig(html: String): JSONObject? =
            extractConfigJson(html)?.let { runCatching { JSONObject(it) }.getOrNull() }

        internal fun extractConfigJson(html: String): String? = CONFIG_PATTERN.find(html)?.groupValues?.get(1)
    }
}
