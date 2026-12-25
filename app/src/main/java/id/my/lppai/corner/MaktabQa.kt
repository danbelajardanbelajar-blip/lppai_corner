package id.my.lppai.corner

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Satu pertanyaan di sebuah kitab; jawabannya ada di halaman [pageId] kitab tersebut. */
data class MaktabQuestion(val pageId: Long, val question: String)

/** Kitab/dokumen di maktab.my.id yang memuat tanya jawab. */
data class MaktabQaBook(
    val bookId: Long,
    val title: String,
    val category: String,
    val author: String?,
    val pairs: Int,
    val firstPage: Long,
    val questions: List<MaktabQuestion>,
)

data class MaktabQaPage(
    val items: List<MaktabQaBook>,
    val total: Int,
    val page: Int,
    val pageSize: Int,
    val totalPairs: Int,
) {
    val hasMore: Boolean get() = page * pageSize < total
}

class MaktabQaException(message: String) : IOException(message)

/** Klien baca-saja untuk halaman "Tanya Jawab" al Maktabah as Sunniyyah (maktab.my.id). */
object MaktabQaClient {
    const val BASE_URL = "https://maktab.my.id"

    /** Daftar kitab bertanya jawab. [sort]: "pairs" (terbanyak) atau "title" (A–Z). */
    suspend fun list(page: Int, query: String = "", sort: String = "pairs", context: Context? = null): MaktabQaPage {
        val params = buildString {
            append("page=").append(page).append("&sort=").append(enc(sort))
            if (query.isNotBlank()) append("&q=").append(enc(query.trim()))
        }
        return try {
            val o = getJson("/api/tanya-jawab?$params")
            if (query.isBlank() && context != null) {
                withContext(Dispatchers.IO) {
                    runCatching { listFile(context, page, sort).writeText(o.toString()) }
                }
            }
            parsePageJson(o, page)
        } catch (e: Exception) {
            if (query.isBlank() && context != null) {
                loadCachedList(context, page, sort)?.let { return it }
            }
            throw e
        }
    }

    suspend fun loadCachedList(context: Context, page: Int, sort: String): MaktabQaPage? = withContext(Dispatchers.IO) {
        runCatching {
            val f = listFile(context, page, sort)
            if (!f.isFile) return@runCatching null
            parsePageJson(JSONObject(f.readText()), page)
        }.getOrNull()
    }

    private fun parsePageJson(o: JSONObject, fallbackPage: Int): MaktabQaPage {
        val arr = o.optJSONArray("items") ?: JSONArray()
        return MaktabQaPage(
            items = (0 until arr.length()).map { parseBook(arr.getJSONObject(it)) },
            total = o.optInt("total"),
            page = o.optInt("page", fallbackPage),
            pageSize = o.optInt("pageSize", 20).coerceAtLeast(1),
            totalPairs = o.optInt("totalPairs"),
        )
    }

    /** Semua pertanyaan dalam satu kitab (server membatasi 200 pertama). */
    suspend fun questions(bookId: Long, context: Context? = null): List<MaktabQuestion> {
        if (context != null) {
            val cached = withContext(Dispatchers.IO) {
                runCatching {
                    val f = questionsFile(context, bookId)
                    if (f.isFile) parseQuestions(JSONArray(f.readText())) else null
                }.getOrNull()
            }
            if (cached != null) return cached
        }
        val arr = getJson("/api/tanya-jawab/$bookId").optJSONArray("questions") ?: JSONArray()
        if (context != null) {
            withContext(Dispatchers.IO) {
                runCatching { questionsFile(context, bookId).writeText(arr.toString()) }
            }
        }
        return parseQuestions(arr)
    }

    /** Teks halaman kitab yang memuat pertanyaan beserta jawabannya. */
    suspend fun pageText(bookId: Long, pageId: Long, context: Context? = null): String {
        if (context != null) {
            val cached = withContext(Dispatchers.IO) {
                runCatching {
                    val f = pageFile(context, bookId, pageId)
                    if (f.isFile) f.readText() else null
                }.getOrNull()
            }
            if (cached != null) return cached
        }
        val o = getJson("/api/book/$bookId/page/$pageId", requireSuccess = false)
        val data = o.optJSONObject("data")
            ?: throw MaktabQaException(o.optString("error").ifBlank { "Halaman tidak ditemukan." })
        val text = cleanText(data.optString("text"))
        if (context != null) {
            withContext(Dispatchers.IO) {
                runCatching { pageFile(context, bookId, pageId).writeText(text) }
            }
        }
        return text
    }

    fun isBookSavedOffline(context: Context, bookId: Long): Boolean =
        markerFile(context, bookId).isFile

    /** Unduh semua pertanyaan dan halaman jawaban satu kitab agar bisa dibaca 100% offline. */
    suspend fun saveBookOffline(
        context: Context,
        bookId: Long,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int {
        val qs = questions(bookId, context)
        val pageIds = qs.map { it.pageId }.distinct()
        var done = 0
        onProgress(0, pageIds.size)
        for (pid in pageIds) {
            pageText(bookId, pid, context)
            done++
            onProgress(done, pageIds.size)
        }
        withContext(Dispatchers.IO) {
            runCatching { markerFile(context, bookId).writeText(done.toString()) }
        }
        return done
    }

    private fun storeDir(context: Context): File =
        File(context.applicationContext.noBackupFilesDir, "maktab_qa").apply { mkdirs() }

    private fun listFile(context: Context, page: Int, sort: String): File =
        File(storeDir(context), "list_${sort.replace(Regex("[^a-zA-Z0-9_]"), "")}_p$page.json")

    private fun questionsFile(context: Context, bookId: Long): File =
        File(storeDir(context), "book_${bookId}_questions.json")

    private fun pageFile(context: Context, bookId: Long, pageId: Long): File =
        File(storeDir(context), "page_${bookId}_$pageId.txt")

    private fun markerFile(context: Context, bookId: Long): File =
        File(storeDir(context), "book_${bookId}_offline.ok")

    /** Rapikan baris: sebagian arsip memakai baris kosong di setiap pergantian baris. */
    internal fun cleanText(raw: String): String {
        var t = raw.replace("\r\n", "\n").replace('\r', '\n').replace(Regex("[ \t]+\n"), "\n").trim()
        if (!Regex("[^\n]\n[^\n]").containsMatchIn(t)) t = t.replace(Regex("\n\n+"), "\n")
        // Kalimat Latin yang terpotong ke paragraf baru (huruf kecil di awal baris berikutnya) disambung lagi
        t = t.replace(Regex("([^\n.?!:;])\n\n?(?=[a-z])"), "$1 ")
        return t.replace(Regex("\n{3,}"), "\n\n")
    }

    fun readerUrl(bookId: Long, pageId: Long) = "$BASE_URL/#/read/$bookId/$pageId"

    private suspend fun getJson(path: String, requireSuccess: Boolean = true): JSONObject =
        withContext(Dispatchers.IO) {
            val conn = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                val text = (if (code < 400) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                    ?: throw MaktabQaException("Respons maktab.my.id tidak valid (HTTP $code).")
                if (requireSuccess && json.optString("status") != "success") {
                    throw MaktabQaException(json.optString("message").ifBlank { "Data belum dapat dimuat." })
                }
                json
            } finally {
                conn.disconnect()
            }
        }

    private fun parseBook(o: JSONObject) = MaktabQaBook(
        bookId = o.optLong("bookId"),
        title = o.optString("title"),
        category = o.optString("category").takeUnless { o.isNull("category") }.orEmpty(),
        author = o.optString("author").takeUnless { o.isNull("author") || it.isBlank() },
        pairs = o.optInt("pairs"),
        firstPage = o.optLong("firstPage"),
        questions = parseQuestions(o.optJSONArray("questions")),
    )

    private fun parseQuestions(arr: JSONArray?): List<MaktabQuestion> =
        if (arr == null) emptyList()
        else (0 until arr.length()).map {
            val q = arr.getJSONObject(it)
            MaktabQuestion(q.optLong("pageId"), q.optString("question").trim())
        }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
