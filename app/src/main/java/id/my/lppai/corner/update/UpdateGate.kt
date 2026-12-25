package id.my.lppai.corner.update

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Aplikasi wajib diperbarui; [message] dan [updateUrl] berasal dari server. */
data class ForcedUpdate(val message: String, val updateUrl: String, val latestVersionName: String?)

/**
 * Pembaruan wajib: server portal menentukan versi minimum (`/app-version.php`).
 * Bila versi terpasang di bawahnya, aplikasi dikunci dengan layar "Perbarui".
 * Nilai terakhir disimpan di HP, sehingga penguncian tetap berlaku walau sedang offline.
 */
object UpdateGate {
    const val CONFIG_URL = "https://lppai.quizb.my.id/app-version.php"
    private const val PREFS = "update_gate"
    private const val DEFAULT_MESSAGE =
        "Versi aplikasi LPPAI Corner Anda sudah tidak didukung. Silakan perbarui ke versi terbaru untuk melanjutkan."

    /** null = boleh dipakai; selain itu layar penghalang ditampilkan. */
    var forced by mutableStateOf<ForcedUpdate?>(null)
        private set

    fun installedVersionCode(context: Context): Long = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(Long.MAX_VALUE)

    fun defaultUpdateUrl(context: Context) = "https://play.google.com/store/apps/details?id=${context.packageName}"

    /** Terapkan nilai tersimpan dulu (cepat & offline), lalu perbarui dari server. */
    suspend fun refresh(context: Context) {
        applyCached(context)
        val json = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("$CONFIG_URL?t=${System.currentTimeMillis() / 60_000}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode !in 200..299) null
                    else JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONObject("android")
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        } ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("min", json.optLong("min_version_code", 0))
            .putString("message", json.optString("message").ifBlank { DEFAULT_MESSAGE })
            .putString("url", json.optString("update_url").ifBlank { defaultUpdateUrl(context) })
            .putString("latest", json.optString("latest_version_name").ifBlank { null })
            .apply()
        applyCached(context)
    }

    private fun applyCached(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val min = p.getLong("min", 0)
        forced = if (installedVersionCode(context) < min) {
            ForcedUpdate(
                message = p.getString("message", null) ?: DEFAULT_MESSAGE,
                updateUrl = p.getString("url", null) ?: defaultUpdateUrl(context),
                latestVersionName = p.getString("latest", null)
            )
        } else null
    }
}
