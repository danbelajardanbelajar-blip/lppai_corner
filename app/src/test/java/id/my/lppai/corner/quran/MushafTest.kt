package id.my.lppai.corner.quran

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MushafTest {
    private val mushaf =
        File("src/main/assets/${MushafRepository.ASSET_NAME}").useLines { Mushaf.parse(it) }

    @Test
    fun everyPageHasTheSameLineCountAsThePrintedMushaf() {
        assertEquals(604, mushaf.pageCount)
        (1..604).forEach { page ->
            assertEquals("halaman $page", if (page <= 2) 8 else 15, mushaf.page(page).size)
        }
    }

    @Test
    fun everyAyahAppearsOnceInOrder() {
        val shown = (1..604).flatMap { mushaf.page(it) }
            .filterIsInstance<MushafLine.Text>()
            .flatMap { it.ayahEnds }
        val expected = ALL_SURAHS.flatMap { surah -> (1..surah.verseCount).map { AyahRef(surah.number, it) } }
        assertEquals(6236, shown.size)
        assertEquals(expected, shown)
    }

    @Test
    fun surahHeadersAndBasmalaAreComplete() {
        val lines = (1..604).flatMap { mushaf.page(it) }
        assertEquals((1..114).toList(), lines.filterIsInstance<MushafLine.SurahHeader>().map { it.surah })
        // Al-Fatihah memuat basmalah sebagai ayat 1 dan At-Taubah tidak memakai basmalah
        assertEquals(112, lines.count { it is MushafLine.Basmala })
    }

    @Test
    fun everyPageUsesItsFontGlyphsInOrderWithoutGaps() {
        // Font mushaf memberi nomor kata berurutan mulai U+FB51, melompati U+FBB2..U+FBD2
        (1..604).forEach { page ->
            val glyphs = mushaf.page(page).filterIsInstance<MushafLine.Text>().joinToString("") { it.glyphs }
            val expected = generateSequence(0xFB51) { if (it == 0xFBB1) 0xFBD3 else it + 1 }.take(glyphs.length).toList()
            assertEquals("halaman $page", expected, glyphs.map { it.code })
        }
    }

    @Test
    fun knownPositions() {
        assertEquals(1, mushaf.pageOf(AyahRef(1, 1)))
        assertEquals(42, mushaf.pageOf(AyahRef(2, 255)))
        assertEquals(293, mushaf.pageOf(AyahRef(18, 1)))
        assertEquals(440, mushaf.pageOf(AyahRef(36, 1)))
        assertEquals(604, mushaf.pageOf(AyahRef(114, 6)))
        assertEquals(AyahRef(112, 1), mushaf.firstAyahOf(604))
        assertEquals(1, juzOfPage(1))
        assertEquals(30, juzOfPage(604))
    }
}
