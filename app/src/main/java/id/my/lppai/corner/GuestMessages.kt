package id.my.lppai.corner

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Tanya Ustadz tanpa login portal: penanya cukup mengisi nama.
 * Server (`/tamu-pesan-api.php`) memberi token rahasia yang disimpan di HP ini; token itulah identitas
 * penanya, sehingga percakapan dan balasan ustadz tetap tersambung selama aplikasi tidak dihapus datanya.
 */
class GuestMessageClient(context: Context) : ChatClient {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val name: String? get() = prefs.getString(KEY_NAME, null)
    val isRegistered: Boolean get() = !prefs.getString(KEY_TOKEN, null).isNullOrBlank()

    /** Sidik token, bukan tokennya: token adalah rahasia dan tidak boleh menjadi nama berkas. */
    override val accountKey: String?
        get() = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }?.let { token ->
            "guest_" + MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
                .take(12).joinToString("") { "%02x".format(it) }
        }

    /** Daftar sebagai tamu baru, atau ganti nama bila sudah terdaftar. */
    suspend fun register(name: String) {
        val payload = JSONObject().put("action", "register").put("name", name.trim())
        prefs.getString(KEY_TOKEN, null)?.let { payload.put("guest_token", it) }
        val data = call(payload, requireToken = false)
        prefs.edit()
            .putString(KEY_NAME, data.optString("name").ifBlank { name.trim() })
            .apply {
                data.optString("guest_token").takeIf { it.isNotBlank() }?.let { putString(KEY_TOKEN, it) }
            }
            .apply()
    }

    override suspend fun fetch(threadId: Long, afterId: Long, beforeId: Long): PortalThreadPage {
        val data = call(JSONObject().put("action", "thread").put("after_id", afterId).put("before_id", beforeId))
        val arr = data.optJSONArray("messages")
        return PortalThreadPage(
            thread = data.optJSONObject("thread")?.let(PARSER::parseThread),
            messages = if (arr == null) emptyList() else (0 until arr.length()).map { PARSER.parseMessage(arr.getJSONObject(it)) },
            hasMore = data.optBoolean("has_more"),
            partnerTyping = data.optBoolean("partner_typing"),
        )
    }

    override suspend fun send(body: String, clientId: String, threadId: Long): PortalMessage =
        PARSER.parseMessage(
            call(JSONObject().put("action", "send").put("body", body).put("client_id", clientId))
                .getJSONObject("message")
        )

    override suspend fun sendTyping(threadId: Long) {
        runCatching { call(JSONObject().put("action", "typing")) }
    }

    /** Daftarkan token FCM agar balasan ustadz muncul sebagai notifikasi. */
    suspend fun registerDevice(fcmToken: String) {
        call(JSONObject().put("action", "push").put("token", fcmToken).put("platform", "android"))
    }

    private suspend fun call(payload: JSONObject, requireToken: Boolean = true): JSONObject = withContext(Dispatchers.IO) {
        if (requireToken) {
            val token = prefs.getString(KEY_TOKEN, null) ?: throw PortalNotLoggedInException()
            payload.put("guest_token", token)
        }
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            when {
                code == 401 -> {
                    // Token tidak dikenal server: minta nama lagi
                    prefs.edit().remove(KEY_TOKEN).apply()
                    throw PortalNotLoggedInException()
                }
                code in 200..299 && json.optBoolean("success") -> json
                else -> throw PortalMessageException(
                    json.optString("message").ifBlank { "Layanan pesan sedang bermasalah (kode $code)." }
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val API_URL = "https://lppai.quizb.my.id/tamu-pesan-api.php"
        const val PREFS = "tanya_tamu"
        const val KEY_TOKEN = "guest_token"
        const val KEY_NAME = "guest_name"
        val PARSER = PortalMessageClient()
    }
}
