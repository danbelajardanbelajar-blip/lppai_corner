package id.my.lppai.corner.prayer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import id.my.lppai.corner.PortalUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Jadwal khotib Jum'at dari portal (menu admin "Jadwal Khutbah"). Jawaban terakhir disimpan di HP agar
 * tetap tampil saat offline; sebelum pernah terbaca, dipakai [JumatSchedule.FALLBACK].
 */
object JumatScheduleStore {
    private const val API_URL = PortalUrl.HOME + "jadwal-khutbah-api.php"
    private const val PREFS = "jumat_schedule"
    private const val KEY_JSON = "json"

    var duties by mutableStateOf(JumatSchedule.FALLBACK)
        private set

    suspend fun refresh(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        withContext(Dispatchers.IO) { prefs.getString(KEY_JSON, null)?.let(::parse) }?.let { duties = it }
        val fresh = withContext(Dispatchers.IO) {
            runCatching {
                download()?.let { body -> parse(body)?.also { prefs.edit().putString(KEY_JSON, body).apply() } }
            }.getOrNull()
        }
        if (fresh != null) duties = fresh
    }

    private fun download(): String? {
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            conn.disconnect()
        }
    }

    /** null = bukan jawaban jadwal yang sah (mis. halaman galat), jadwal lama tetap dipakai. */
    private fun parse(body: String): List<JumatDuty>? = runCatching {
        val json = JSONObject(body)
        if (!json.optBoolean("success")) return null
        val items = json.getJSONArray("jadwal")
        (0 until items.length()).mapNotNull { index ->
            val item = items.getJSONObject(index)
            JumatSchedule.parse(item.optString("tanggal"), item.optString("pasaran"), item.optString("khotib"))
        }.sortedBy { it.dayKey }
    }.getOrNull()
}
