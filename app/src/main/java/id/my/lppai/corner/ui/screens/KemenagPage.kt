package id.my.lppai.corner.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import id.my.lppai.corner.quran.KemenagImageStore
import id.my.lppai.corner.theme.EmeraldPrimary
import java.io.IOException

/**
 * Satu halaman Mushaf Standar Indonesia. Latarnya tetap putih di mode gelap, karena warna hurufnya
 * adalah penanda tajwid dan tidak boleh berubah.
 */
@Composable
internal fun KemenagPage(pageNumber: Int, isCurrent: Boolean, onTap: () -> Unit) {
    val context = LocalContext.current
    var image by remember(pageNumber) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(pageNumber) { mutableStateOf(false) }
    var attempt by remember(pageNumber) { mutableIntStateOf(0) }

    LaunchedEffect(pageNumber, attempt) {
        failed = false
        try {
            image = KemenagImageStore.load(context, pageNumber)
        } catch (_: IOException) {
            failed = true
        }
    }

    ZoomableBox(isCurrent, onTap, Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
            val ready = image
            if (ready == null) {
                MushafPageStatus(failed, ink = Color.Black, accent = EmeraldPrimary, onRetry = { attempt++ })
            } else {
                // Layar mendatar terlalu pendek untuk satu halaman, jadi ditampilkan selebar layar dan digulir
                val landscape = maxWidth > maxHeight
                Image(
                    bitmap = remember(ready) { ready.asImageBitmap() },
                    contentDescription = "Mushaf Standar Indonesia halaman $pageNumber",
                    modifier = if (landscape) Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    else Modifier.fillMaxSize(),
                    contentScale = if (landscape) ContentScale.FillWidth else ContentScale.Fit,
                    filterQuality = FilterQuality.High
                )
            }
        }
    }
}
