package id.my.lppai.corner.quran

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

data class AyahRef(val surah: Int, val ayah: Int) {
    companion object {
        /** Mengurai `surah:ayat`. */
        fun parse(raw: String): AyahRef {
            val separator = raw.indexOf(':')
            return AyahRef(raw.substring(0, separator).toInt(), raw.substring(separator + 1).toInt())
        }
    }
}

sealed interface MushafLine {
    data class SurahHeader(val surah: Int) : MushafLine

    /** Basmalah pembuka surah, memakai kode huruf dari font halaman 1. */
    data class Basmala(val glyphs: String) : MushafLine

    /** [glyphs] adalah kode bentuk kata pada font halamannya, bukan teks Arab biasa. */
    data class Text(val glyphs: String, val ayahEnds: List<AyahRef>) : MushafLine

    companion object {
        fun hasBasmala(lines: List<MushafLine>): Boolean = lines.any { it is Basmala }
    }
}

/** Mushaf Madinah 604 halaman; pembagian halaman dan barisnya mengikuti mushaf cetak. */
class Mushaf(private val pages: List<List<MushafLine>>) {

    private val pageByAyah: Map<AyahRef, Int> = buildMap {
        pages.forEachIndexed { index, lines ->
            ayahsIn(lines).forEach { put(it, index + 1) }
        }
    }

    val pageCount: Int get() = pages.size

    fun page(number: Int): List<MushafLine> = pages[number - 1]

    fun pageOf(ref: AyahRef): Int = pageByAyah[ref] ?: 1

    fun firstAyahOf(page: Int): AyahRef = ayahsIn(page(page)).first()

    private fun ayahsIn(lines: List<MushafLine>): List<AyahRef> =
        lines.flatMap { (it as? MushafLine.Text)?.ayahEnds.orEmpty() }

    companion object {
        /** Format baris: `halaman TAB jenis TAB isi`; jenis H = judul surah, B = basmalah, T = teks + daftar akhir ayat. */
        fun parse(rows: Sequence<String>): Mushaf {
            val pages = mutableListOf<MutableList<MushafLine>>()
            rows.filter { it.isNotBlank() }.forEach { row ->
                val columns = row.split('\t')
                val (page, type, content) = columns
                while (pages.size < page.toInt()) pages.add(mutableListOf())
                pages[page.toInt() - 1] += when (type) {
                    "H" -> MushafLine.SurahHeader(content.toInt())
                    "B" -> MushafLine.Basmala(content)
                    "T" -> MushafLine.Text(
                        glyphs = content,
                        ayahEnds = columns[3].split(',').filter { it.isNotEmpty() }.map(AyahRef::parse)
                    )
                    else -> error("Jenis baris mushaf tidak dikenal: $type")
                }
            }
            return Mushaf(pages)
        }
    }
}

object MushafRepository {
    const val ASSET_NAME = "mushaf_madinah_v1.txt"

    // Tidak terikat ke layar mana pun, supaya pemuatan tidak diulang saat pengguna berpindah layar
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loading: Deferred<Mushaf>? = null

    suspend fun load(context: Context): Mushaf {
        val assets = context.applicationContext.assets
        val job = synchronized(this) {
            loading?.takeUnless { it.isCancelled } ?: scope.async {
                assets.open(ASSET_NAME).bufferedReader().useLines { Mushaf.parse(it) }
            }.also { loading = it }
        }
        return job.await()
    }
}
