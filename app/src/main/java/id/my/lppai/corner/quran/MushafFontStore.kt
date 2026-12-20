package id.my.lppai.corner.quran

import android.content.Context
import android.graphics.Typeface
import android.util.LruCache
import java.io.IOException

/** Huruf Mushaf Madinah: setiap halaman punya font sendiri yang berisi bentuk kata persis seperti cetakan. */
object MushafFontStore {

    /** Sumber asli, dipakai bila server LPPAI tidak bisa diakses. */
    private const val FALLBACK_URL = "https://verses.quran.foundation/fonts/quran/hafs/v1/ttf"
    private const val MIN_FONT_BYTES = 10_000

    val pages = MushafPageStore(
        directory = "mushaf_madinah_v1",
        extension = "ttf",
        totalSizeMb = 90,
        urlsOf = { listOf("${MushafPageStore.LPPAI_SERVER}/madinah/p$it.ttf", "$FALLBACK_URL/p$it.ttf") },
        isValid = ::isTrueType
    )

    private val memory = LruCache<Int, Typeface>(12)

    /** @throws IOException bila font belum tersimpan dan gagal diunduh. */
    suspend fun load(context: Context, page: Int): Typeface =
        memory.get(page) ?: Typeface.createFromFile(pages.file(context, page)).also { memory.put(page, it) }

    internal fun isTrueType(bytes: ByteArray): Boolean =
        bytes.size >= MIN_FONT_BYTES &&
            bytes[0] == 0.toByte() && bytes[1] == 1.toByte() &&
            bytes[2] == 0.toByte() && bytes[3] == 0.toByte()
}
