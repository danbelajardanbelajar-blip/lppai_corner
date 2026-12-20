package id.my.lppai.corner.quran

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MushafPageValidationTest {
    private val webpHeader = "RIFF0000WEBP".toByteArray()
    private val fontHeader = byteArrayOf(0, 1, 0, 0)
    private val errorPage = "<html>502</html>".toByteArray().copyOf(200_000)

    @Test
    fun acceptsOnlyCompleteImages() {
        assertTrue(KemenagImageStore.isWebp(webpHeader.copyOf(200_000)))
        assertFalse(KemenagImageStore.isWebp(webpHeader))
        assertFalse(KemenagImageStore.isWebp(ByteArray(0)))
        assertFalse(KemenagImageStore.isWebp(errorPage))
    }

    @Test
    fun acceptsOnlyCompleteFonts() {
        assertTrue(MushafFontStore.isTrueType(fontHeader.copyOf(30_000)))
        assertFalse(MushafFontStore.isTrueType(fontHeader))
        assertFalse(MushafFontStore.isTrueType(errorPage))
    }
}
