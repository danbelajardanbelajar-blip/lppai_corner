package id.my.lppai.corner.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.quran.ALL_SURAHS
import id.my.lppai.corner.quran.MushafFontStore
import id.my.lppai.corner.quran.MushafLine
import id.my.lppai.corner.quran.juzOfPage
import id.my.lppai.corner.theme.EmeraldPrimary
import java.io.IOException

private class PageFonts(val page: Typeface, val basmala: Typeface)

private class PageColors(val paper: Color, val ink: Color, val ornament: Color, val ornamentFill: Color)

/** Jarak antarbaris minimum terhadap lebar baris, agar harakat antarbaris tidak bersentuhan. */
private const val MIN_PITCH = 0.104f
private const val OPENING_PITCH = 0.135f
private const val OPENING_WIDTH = 0.82f

/** Satu halaman Mushaf Madinah dengan bentuk huruf dan susunan baris yang sama dengan cetakan. */
@Composable
internal fun MadinahPage(
    pageNumber: Int,
    lines: List<MushafLine>,
    surahNumber: Int,
    isCurrent: Boolean,
    onTap: () -> Unit,
) {
    val context = LocalContext.current
    var fonts by remember(pageNumber) { mutableStateOf<PageFonts?>(null) }
    var failed by remember(pageNumber) { mutableStateOf(false) }
    var attempt by remember(pageNumber) { mutableIntStateOf(0) }

    LaunchedEffect(pageNumber, attempt) {
        failed = false
        try {
            val page = MushafFontStore.load(context, pageNumber)
            // Basmalah pembuka surah memakai bentuk huruf dari halaman 1
            val basmala = if (MushafLine.hasBasmala(lines)) MushafFontStore.load(context, 1) else page
            fonts = PageFonts(page, basmala)
        } catch (_: IOException) {
            failed = true
        }
    }

    val colors = if (id.my.lppai.corner.theme.isAppInDarkTheme()) {
        PageColors(Color(0xFF101C16), Color(0xFFF1EEE2), Color(0xFF4FB38A), Color(0xFF173126))
    } else {
        PageColors(Color(0xFFFFFCF0), Color(0xFF14110B), EmeraldPrimary, Color(0xFFE3F1E6))
    }

    ZoomableBox(isCurrent, onTap, Modifier.fillMaxSize()) { Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
            .background(colors.paper)
            .border(1.5.dp, colors.ornament)
            .padding(3.dp)
            .border(0.75.dp, colors.ornament)
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .semantics { contentDescription = "Mushaf Madinah halaman $pageNumber" }
    ) {
        // Tata letak pager kanan-ke-kiri: item pertama tampil di kanan
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PageLabel("سورة ${ALL_SURAHS[surahNumber - 1].arabicName}", colors.ornament)
            PageLabel("الجزء ${arabicDigits(juzOfPage(pageNumber))}", colors.ornament)
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val ready = fonts
            when {
                ready != null -> PageText(lines, isOpening = pageNumber <= 2, ready, colors)
                else -> MushafPageStatus(failed, colors.ink, colors.ornament, onRetry = { attempt++ })
            }
        }

        PageLabel(arabicDigits(pageNumber), colors.ornament, Modifier.align(Alignment.CenterHorizontally))
    } }
}

/** Tampilan selama halaman dimuat, atau bila halaman belum tersimpan dan gagal diunduh. */
@Composable
internal fun MushafPageStatus(failed: Boolean, ink: Color, accent: Color, onRetry: () -> Unit) {
    if (failed) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Halaman ini belum tersimpan di HP.\nSambungkan internet untuk mengunduhnya.",
                textAlign = TextAlign.Center,
                color = ink,
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onRetry) { Text("Coba Lagi", color = accent) }
        }
    } else {
        CircularProgressIndicator(color = accent)
    }
}

@Composable
private fun PageLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier, color = color, fontSize = 13.sp, maxLines = 1)
}

private fun arabicDigits(number: Int): String = number.toString().map { '٠' + (it - '0') }.joinToString("")

@Composable
private fun PageText(lines: List<MushafLine>, isOpening: Boolean, fonts: PageFonts, colors: PageColors) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Sedikit dikecilkan bila perlu supaya satu halaman penuh terlihat; layar mendatar digulir
        val fittingWidth = maxHeight / lines.size / MIN_PITCH
        val width = when {
            isOpening -> minOf(maxWidth * OPENING_WIDTH, maxHeight / lines.size / OPENING_PITCH)
            fittingWidth >= maxWidth * 0.8f -> minOf(maxWidth, fittingWidth)
            else -> maxWidth
        }
        val pitch = if (isOpening) width * OPENING_PITCH else maxOf(width * MIN_PITCH, maxHeight / lines.size)
        val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(Modifier.width(width).height(pitch * lines.size)) {
                paint.color = colors.ink.toArgb()
                val pitchPx = size.height / lines.size
                val textSize = fittingTextSize(paint, fonts.page, lines, size.width)
                lines.forEachIndexed { index, line ->
                    val top = index * pitchPx
                    when (line) {
                        is MushafLine.SurahHeader -> drawSurahHeader(line.surah, top, pitchPx, paint, colors)
                        is MushafLine.Basmala ->
                            drawGlyphs(line.glyphs, fonts.basmala, pitchPx * 0.95f, top, pitchPx, paint, justify = false)
                        is MushafLine.Text ->
                            drawGlyphs(line.glyphs, fonts.page, textSize, top, pitchPx, paint, justify = !isOpening)
                    }
                }
            }
        }
    }
}

/** Ukuran huruf yang membuat baris terlebar di halaman pas selebar [width]. */
private fun fittingTextSize(paint: Paint, font: Typeface, lines: List<MushafLine>, width: Float): Float {
    paint.typeface = font
    paint.textScaleX = 1f
    paint.textSize = 100f
    val widest = lines.filterIsInstance<MushafLine.Text>().maxOf { paint.measureText(it.glyphs) }
    return 100f * width / widest
}

private fun DrawScope.drawGlyphs(
    glyphs: String,
    font: Typeface,
    textSize: Float,
    top: Float,
    pitch: Float,
    paint: Paint,
    justify: Boolean,
) {
    paint.typeface = font
    paint.textSize = textSize
    paint.textScaleX = 1f
    val natural = paint.measureText(glyphs)
    // Baris penuh di cetakan sama lebar; selisihnya hanya pembulatan 1-3 persen. Baris pendek ditaruh di tengah.
    if (justify && natural > size.width * 0.95f) paint.textScaleX = size.width / natural
    paint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText(glyphs, size.width / 2, top + pitch / 2 + textSize * 0.33f, paint)
    paint.textScaleX = 1f
}

private fun DrawScope.drawSurahHeader(surah: Int, top: Float, pitch: Float, paint: Paint, colors: PageColors) {
    val inset = pitch * 0.1f
    val boxTop = top + inset
    val boxHeight = pitch - inset * 2
    val middle = boxTop + boxHeight / 2
    val thin = Stroke(width = pitch * 0.016f)

    drawRect(colors.ornamentFill, Offset(0f, boxTop), Size(size.width, boxHeight))
    drawRect(colors.ornament, Offset(0f, boxTop), Size(size.width, boxHeight), style = Stroke(pitch * 0.035f))
    val gap = pitch * 0.07f
    drawRect(
        colors.ornament,
        Offset(gap, boxTop + gap),
        Size(size.width - gap * 2, boxHeight - gap * 2),
        style = thin
    )

    // Medali di kedua ujung dan bidang nama di tengah
    val radius = boxHeight * 0.3f
    for (centerX in listOf(boxHeight * 0.75f, size.width - boxHeight * 0.75f)) {
        for (scale in listOf(1f, 0.55f)) {
            drawPath(diamond(centerX, middle, radius * scale * 1.5f, radius * scale), colors.ornament, style = thin)
        }
        drawCircle(colors.ornament, radius * 0.16f, Offset(centerX, middle))
    }
    val half = size.width * 0.3f
    val cartouche = Path().apply {
        moveTo(size.width / 2 - half - radius, middle)
        lineTo(size.width / 2 - half, boxTop + gap)
        lineTo(size.width / 2 + half, boxTop + gap)
        lineTo(size.width / 2 + half + radius, middle)
        lineTo(size.width / 2 + half, boxTop + boxHeight - gap)
        lineTo(size.width / 2 - half, boxTop + boxHeight - gap)
        close()
    }
    drawPath(cartouche, colors.paper)
    drawPath(cartouche, colors.ornament, style = thin)

    paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = boxHeight * 0.46f
    paint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText(
        "سورة ${ALL_SURAHS[surah - 1].arabicName}", size.width / 2, middle + paint.textSize * 0.3f, paint
    )
}

private fun diamond(x: Float, y: Float, halfWidth: Float, halfHeight: Float) = Path().apply {
    moveTo(x - halfWidth, y)
    lineTo(x, y - halfHeight)
    lineTo(x + halfWidth, y)
    lineTo(x, y + halfHeight)
    close()
}
