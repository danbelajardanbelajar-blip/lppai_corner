package id.my.lppai.corner

import android.content.Context
import android.webkit.CookieManager
import java.security.MessageDigest

/**
 * Pemilik chat terakhir di HP ini, dipakai untuk menampilkan riwayat tersimpan saat offline.
 * Hanya berlaku selama sesi portal masih sama: portal mengganti ID sesi pada setiap login, jadi riwayat
 * akun sebelumnya tidak pernah tampil setelah berganti akun.
 */
sealed interface LastChatSession {
    data class User(val userId: Long) : LastChatSession
    data object Guest : LastChatSession

    companion object {
        private const val PREFS = "last_chat_session"
        private const val KEY_OWNER = "owner"
        private const val KEY_SESSION = "session"
        private const val GUEST = "guest"

        fun save(context: Context, session: LastChatSession?) {
            val owner = when (session) {
                is User -> session.userId.takeIf { it > 0 }?.toString()
                Guest -> GUEST
                null -> null
            }
            prefs(context).edit()
                .putString(KEY_OWNER, owner)
                .putString(KEY_SESSION, currentSession())
                .apply()
        }

        fun forOffline(context: Context): LastChatSession? = resolve(
            owner = prefs(context).getString(KEY_OWNER, null),
            savedSession = prefs(context).getString(KEY_SESSION, null),
            currentSession = currentSession()
        )

        internal fun resolve(owner: String?, savedSession: String?, currentSession: String?): LastChatSession? = when {
            owner == null || savedSession != currentSession -> null
            owner == GUEST -> Guest
            // Tanpa cookie sesi tidak ada bukti bahwa akun itu masih login
            currentSession == null -> null
            else -> owner.toLongOrNull()?.takeIf { it > 0 }?.let(::User)
        }

        /** Sidik ID sesi, bukan ID aslinya: ID sesi adalah rahasia login. */
        internal fun fingerprint(cookies: String?): String? = cookies
            ?.split(';')
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("PHPSESSID=") }
            ?.substringAfter('=')
            ?.takeIf { it.isNotBlank() }
            ?.let { id ->
                MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString("") { "%02x".format(it) }
            }

        private fun currentSession(): String? =
            fingerprint(runCatching { CookieManager.getInstance().getCookie(PortalUrl.HOME) }.getOrNull())

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
