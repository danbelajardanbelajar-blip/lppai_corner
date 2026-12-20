package id.my.lppai.corner

/**
 * Aturan URL yang boleh dibuka di dalam WebView portal.
 * Host dicocokkan secara utuh, jadi `lppai.quizb.my.id.contoh.com` atau
 * `lppai.quizb.my.id@contoh.com` ditolak.
 */
object PortalUrl {

    const val HOME = "https://lppai.quizb.my.id/"

    private val PORTAL_PATTERN =
        Regex("""^(https?)://lppai\.quizb\.my\.id(?::(\d+))?(?=[/?#]|$)""", RegexOption.IGNORE_CASE)

    /** True hanya untuk halaman portal melalui HTTPS. */
    fun isTrusted(url: String?): Boolean {
        val match = PORTAL_PATTERN.find(url ?: return false) ?: return false
        return match.groupValues[1].equals("https", ignoreCase = true) &&
            match.groupValues[2] in listOf("", "443")
    }

    /** Mengembalikan URL portal dalam bentuk HTTPS, atau null bila bukan alamat portal. */
    fun toTrustedOrNull(url: String?): String? {
        val candidate = url?.trim() ?: return null
        if (isTrusted(candidate)) return candidate
        val match = PORTAL_PATTERN.find(candidate) ?: return null
        val isPlainHttp = match.groupValues[1].equals("http", ignoreCase = true) &&
            match.groupValues[2] in listOf("", "80")
        if (!isPlainHttp) return null
        return "https://lppai.quizb.my.id" + candidate.substring(match.range.last + 1)
    }
}
