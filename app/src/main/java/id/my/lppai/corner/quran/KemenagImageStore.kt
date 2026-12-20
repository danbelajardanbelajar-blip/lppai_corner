package id.my.lppai.corner.quran

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Halaman Mushaf Standar Indonesia (khat dan tajwid warna Kemenag) dalam bentuk gambar.
 *
 * Gambar berasal dari server media Qur'an Kemenag dan disajikan lewat server LPPAI. Salinan di GitHub
 * menjadi cadangan; alamatnya dikunci ke satu commit agar isinya tidak berubah.
 */
object KemenagImageStore {

    private const val COMMIT = "8db32eb79bdc5a5b973ae375fa2c76eb2d1c5c2d"

    // jsDelivr kadang tidak merespons untuk halaman yang jarang diakses, jadi perlu cadangan
    private val SERVERS = listOf(
        "${MushafPageStore.LPPAI_SERVER}/kemenag",
        "https://cdn.jsdelivr.net/gh/agusibrahim/quran_marker@$COMMIT",
        "https://raw.githubusercontent.com/agusibrahim/quran_marker/$COMMIT"
    )
    private const val MIN_IMAGE_BYTES = 50_000

    val pages = MushafPageStore(
        directory = "mushaf_kemenag_khat2",
        extension = "webp",
        totalSizeMb = 112,
        urlsOf = { page -> SERVERS.map { "$it/${page.toString().padStart(3, '0')}.webp" } },
        isValid = ::isWebp
    )

    // Satu halaman sekitar 8 MB di memori; cukup untuk halaman yang dibaca dan tetangganya
    private val memory = LruCache<Int, Bitmap>(4)

    /** @throws IOException bila gambar belum tersimpan dan gagal diunduh, atau tidak bisa dibaca. */
    suspend fun load(context: Context, page: Int): Bitmap = memory.get(page) ?: run {
        val file = pages.file(context, page)
        withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
            ?.also { memory.put(page, it) }
            ?: throw IOException("Gambar halaman $page tidak bisa dibaca")
    }

    internal fun isWebp(bytes: ByteArray): Boolean =
        bytes.size >= MIN_IMAGE_BYTES &&
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
}
