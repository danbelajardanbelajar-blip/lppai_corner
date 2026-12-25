package id.my.lppai.corner.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume

data class UnisdaNewsItem(
    val id: String,
    val title: String,
    val excerpt: String,
    val url: String,
    val imageUrl: String?,
    val publishedLabel: String,
)

sealed interface UnisdaNewsState {
    data object Loading : UnisdaNewsState
    data class Success(val items: List<UnisdaNewsItem>) : UnisdaNewsState
    data class Error(val message: String) : UnisdaNewsState
}

/**
 * Berita dari RSS resmi https://unisda.ac.id/feed/.
 *
 * Situs memakai Cloudflare challenge yang menolak klien HTTP biasa, tetapi lolos
 * otomatis di browser. Karena itu feed dimuat lewat WebView tersembunyi (Chromium
 * asli), lalu teks XML-nya dibaca dari halaman dan diurai di sini. Cookie izin
 * Cloudflare yang didapat WebView dipakai ulang untuk mengunduh gambar thumbnail.
 */
object UnisdaNewsRepository {

    const val FEED_URL = "https://unisda.ac.id/feed/"
    private const val SITE_HOST = "unisda.ac.id"
    private const val MAX_ITEMS = 8
    private const val FEED_TIMEOUT_MS = 30_000L
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val CACHE_FILE = "unisda_news_cache.json"
    private const val CACHE_TTL_MS = 2 * 60 * 60 * 1000L
    private const val THUMB_DIR = "unisda_thumbs"
    private val thumbnailCache = LruCache<String, ImageBitmap>(20)

    @Volatile
    private var webUserAgent: String? = null

    /** Baca cache berita terakhir di cacheDir; mengembalikan pasangan (daftar berita, masih segar). */
    suspend fun loadCachedNews(context: Context): Pair<List<UnisdaNewsItem>, Boolean>? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.applicationContext.cacheDir, CACHE_FILE)
            if (!file.isFile) return@runCatching null
            val obj = JSONObject(file.readText())
            val savedAt = obj.optLong("savedAt", 0L)
            val arr = obj.optJSONArray("items") ?: return@runCatching null
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                UnisdaNewsItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    excerpt = o.optString("excerpt"),
                    url = o.optString("url"),
                    imageUrl = o.optString("imageUrl").takeIf { it.isNotBlank() && it != "null" },
                    publishedLabel = o.optString("publishedLabel"),
                )
            }
            if (list.isEmpty()) null
            else list to ((System.currentTimeMillis() - savedAt) in 0 until CACHE_TTL_MS)
        }.getOrNull()
    }

    private fun saveCachedNews(context: Context, items: List<UnisdaNewsItem>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("title", item.title)
                        .put("excerpt", item.excerpt)
                        .put("url", item.url)
                        .put("imageUrl", item.imageUrl ?: "")
                        .put("publishedLabel", item.publishedLabel)
                )
            }
            val payload = JSONObject()
                .put("savedAt", System.currentTimeMillis())
                .put("items", arr)
            File(context.applicationContext.cacheDir, CACHE_FILE).writeText(payload.toString())
        }
    }

    suspend fun fetchNews(context: Context): Result<List<UnisdaNewsItem>> {
        val appContext = context.applicationContext
        val xml = withTimeoutOrNull(FEED_TIMEOUT_MS) { loadFeedViaWebView(appContext) }
            ?: return Result.failure(IllegalStateException("Gagal memuat berita UNISDA (waktu habis)"))
        if (xml.isBlank()) return Result.failure(IllegalStateException("Gagal memuat berita UNISDA"))
        return withContext(Dispatchers.Default) {
            runCatching {
                val items = parseRss(xml)
                if (items.isEmpty()) throw IllegalStateException("Belum ada berita")
                saveCachedNews(appContext, items)
                items
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun loadFeedViaWebView(context: Context): String =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val webView = WebView(context)
                val handler = Handler(Looper.getMainLooper())
                var finished = false

                fun finish(result: String) {
                    if (finished) return
                    finished = true
                    handler.removeCallbacksAndMessages(null)
                    webView.stopLoading()
                    webView.destroy()
                    if (cont.isActive) cont.resume(result)
                }

                fun poll() {
                    if (finished) return
                    // Feed tampil sebagai teks polos; halaman challenge Cloudflare berupa HTML biasa.
                    webView.evaluateJavascript(
                        "(function(){var b=document.body;return b?b.innerText:'';})()"
                    ) { raw ->
                        val text = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
                        if (text.contains("<rss") && text.contains("</channel>")) {
                            finish(text)
                        } else {
                            handler.postDelayed({ poll() }, 700)
                        }
                    }
                }

                webView.settings.javaScriptEnabled = true
                webView.settings.domStorageEnabled = true
                webUserAgent = webView.settings.userAgentString
                CookieManager.getInstance().setAcceptCookie(true)
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        poll()
                    }

                    // Tanpa ini Android ikut menutup seluruh aplikasi saat proses WebView mati
                    @RequiresApi(Build.VERSION_CODES.O)
                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        finish("")
                        return true
                    }
                }
                cont.invokeOnCancellation {
                    handler.post { finish("") }
                }
                webView.loadUrl(FEED_URL)
            }
        }

    private fun parseRss(xml: String): List<UnisdaNewsItem> {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(StringReader(xml.substring(xml.indexOf('<'))))

        val items = mutableListOf<UnisdaNewsItem>()
        var inItem = false
        var title = ""
        var link = ""
        var description = ""
        var content = ""
        var pubDate = ""
        var guid = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> {
                        inItem = true
                        title = ""; link = ""; description = ""; content = ""; pubDate = ""; guid = ""
                    }
                    "title" -> if (inItem) title = parser.nextText()
                    "link" -> if (inItem) link = parser.nextText()
                    "description" -> if (inItem) description = parser.nextText()
                    "content:encoded" -> if (inItem) content = parser.nextText()
                    "pubDate" -> if (inItem) pubDate = parser.nextText()
                    "guid" -> if (inItem) guid = parser.nextText()
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") {
                    inItem = false
                    val cleanTitle = cleanText(title)
                    val url = link.trim()
                    if (cleanTitle.isNotEmpty() && url.startsWith("http")) {
                        items += UnisdaNewsItem(
                            id = guid.trim().ifBlank { url },
                            title = cleanTitle,
                            excerpt = cleanText(description, 150),
                            url = url,
                            imageUrl = firstImage(content) ?: firstImage(description),
                            publishedLabel = formatDate(pubDate),
                        )
                    }
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun firstImage(html: String): String? =
        Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)
            ?.replace("&amp;", "&")
            ?.takeIf { it.startsWith("http") }

    private fun cleanText(html: String, maxLength: Int = 0): String {
        val text = android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace('\uFFFC', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .removeSuffix("[…]").removeSuffix("[...]").trim()
        return if (maxLength > 0 && text.length > maxLength) text.take(maxLength - 1).trimEnd() + "…" else text
    }

    private fun formatDate(pubDate: String): String = runCatching {
        val date = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(pubDate.trim())!!
        SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(date)
    }.getOrDefault("")

    suspend fun loadThumbnail(url: String, context: Context? = null): ImageBitmap? {
        thumbnailCache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            val thumbFile = context?.let {
                val dir = File(it.applicationContext.cacheDir, THUMB_DIR).apply { mkdirs() }
                File(dir, "${url.hashCode().toUInt()}.img")
            }
            if (thumbFile != null && thumbFile.isFile) {
                runCatching {
                    val bytes = thumbFile.readBytes()
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
                        ?.also { thumbnailCache.put(url, it) }
                }.getOrNull()?.let { return@withContext it }
            }
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    // Pakai identitas & cookie WebView agar lolos Cloudflare di unisda.ac.id
                    val isSite = this.url.host.equals(SITE_HOST, true) || this.url.host.endsWith(".$SITE_HOST", true)
                    setRequestProperty("User-Agent", webUserAgent ?: "LPPAICorner-Android/1.1")
                    if (isSite) {
                        CookieManager.getInstance().getCookie(url)?.let { setRequestProperty("Cookie", it) }
                    }
                }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val bytes = connection.inputStream.use { it.readBytes() }
                    runCatching { thumbFile?.writeBytes(bytes) }
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                        ?: return@runCatching null
                    bitmap.asImageBitmap().also { thumbnailCache.put(url, it) }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
    }
}
