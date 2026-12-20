package id.my.lppai.corner.quran

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

data class AyatItem(
    val number: Int,
    val arabic: String,
    val latin: String,
    val translation: String,
)

/** Teks, transliterasi, dan terjemahan per surah; tersimpan di HP setelah surah pertama kali dibuka. */
object AyahTextStore {

    val surahs = MushafPageStore(
        directory = "ayat_v1",
        extension = "json",
        count = 114,
        unit = "surah",
        totalSizeMb = 4,
        urlsOf = { listOf("${MushafPageStore.LPPAI_SERVER}/ayat/$it.json", "https://equran.id/api/v2/surat/$it") },
        isValid = { bytes ->
            try {
                parse(bytes.decodeToString()).isNotEmpty()
            } catch (_: JSONException) {
                false
            }
        }
    )

    /** @throws IOException bila surah belum tersimpan dan gagal diunduh. */
    suspend fun load(context: Context, surah: Int): List<AyatItem> {
        val file = surahs.file(context, surah)
        return withContext(Dispatchers.IO) { parse(file.readText()) }
    }

    private fun parse(json: String): List<AyatItem> {
        val ayat = JSONObject(json).getJSONObject("data").getJSONArray("ayat")
        return List(ayat.length()) { index ->
            val item = ayat.getJSONObject(index)
            AyatItem(
                number = item.getInt("nomorAyat"),
                arabic = item.getString("teksArab"),
                latin = item.optString("teksLatin", ""),
                translation = item.getString("teksIndonesia")
            )
        }
    }
}
