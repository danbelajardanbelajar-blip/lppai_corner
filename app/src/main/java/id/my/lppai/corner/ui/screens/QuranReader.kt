package id.my.lppai.corner.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.absoluteValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.quran.ALL_SURAHS
import id.my.lppai.corner.quran.AyahRef
import id.my.lppai.corner.quran.AyahTextStore
import id.my.lppai.corner.quran.KemenagImageStore
import id.my.lppai.corner.quran.Mushaf
import id.my.lppai.corner.quran.MushafFontStore
import id.my.lppai.corner.quran.MushafRepository
import id.my.lppai.corner.quran.juzOfPage
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft

private enum class ReaderMode(val label: String) {
    MADINAH("Madinah"),
    KEMENAG("Kemenag"),
    AYAH("Per Ayat"),
}

private const val PREF_READER_MODE = "reader_mode"

@Composable
internal fun QuranReader(
    start: AyahRef,
    onBack: () -> Unit,
    onPositionChange: (AyahRef) -> Unit,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lppai_quran_prefs", Context.MODE_PRIVATE) }
    var mode by remember {
        val saved = prefs.getString(PREF_READER_MODE, null)
        mutableStateOf(ReaderMode.entries.firstOrNull { it.name == saved } ?: ReaderMode.MADINAH)
    }
    var position by remember { mutableStateOf(start) }
    var jumpToPage by remember { mutableStateOf<Int?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    val mushaf by produceState<Mushaf?>(null) { value = MushafRepository.load(context) }

    fun moveTo(newPosition: AyahRef) {
        position = newPosition
        onPositionChange(newPosition)
    }

    LaunchedEffect(Unit) { onPositionChange(start) }

    BackHandler(enabled = fullscreen) { onFullscreenChange(false) }
    DisposableEffect(Unit) {
        onDispose { onFullscreenChange(false) }
    }

    val surah = ALL_SURAHS[position.surah - 1]
    val page = mushaf?.pageOf(position)

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!fullscreen) Surface(color = EmeraldPrimary, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${surah.number}. ${surah.latinName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (mode != ReaderMode.AYAH && page != null) "Juz ${juzOfPage(page)}"
                        else "${surah.meaning} • ${surah.verseCount} Ayat",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showDownloadDialog = true }) {
                    Icon(Icons.Default.Download, contentDescription = "Unduh untuk dibaca offline", tint = Color.White)
                }
                if (mode != ReaderMode.AYAH && page != null) {
                    TextButton(onClick = { showJumpDialog = true }) {
                        Text("Hal. $page", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (!fullscreen) SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ReaderMode.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = {
                        mode = item
                        prefs.edit().putString(PREF_READER_MODE, item.name).apply()
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, ReaderMode.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = EmeraldSoft,
                        activeContentColor = EmeraldDark
                    ),
                    icon = {},
                    label = { Text(item.label, maxLines = 1) }
                )
            }
        }

        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 18 }) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier.weight(1f),
            label = "readerModeTransition"
        ) { currentMode ->
        when (currentMode) {
            ReaderMode.AYAH -> AyahListView(
                start = position,
                onPositionChange = ::moveTo,
                modifier = Modifier.fillMaxSize()
            )

            ReaderMode.MADINAH, ReaderMode.KEMENAG -> {
                val loaded = mushaf
                if (loaded == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                    }
                } else {
                    MushafPager(
                        mushaf = loaded,
                        initialPage = loaded.pageOf(position),
                        jumpToPage = jumpToPage,
                        onJumped = { jumpToPage = null },
                        onPageChange = { newPage ->
                            if (loaded.pageOf(position) != newPage) moveTo(loaded.firstAyahOf(newPage))
                        },
                        modifier = Modifier.fillMaxSize()
                    ) { number, isCurrent ->
                        val toggleFullscreen = { onFullscreenChange(!fullscreen) }
                        if (currentMode == ReaderMode.KEMENAG) {
                            KemenagPage(number, isCurrent, onTap = toggleFullscreen)
                        } else {
                            MadinahPage(
                                pageNumber = number,
                                lines = loaded.page(number),
                                surahNumber = loaded.firstAyahOf(number).surah,
                                isCurrent = isCurrent,
                                onTap = toggleFullscreen
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showDownloadDialog) {
        MushafDownloadDialog(
            title = when (mode) {
                ReaderMode.MADINAH -> "Unduh Mushaf Madinah"
                ReaderMode.KEMENAG -> "Unduh Mushaf Kemenag"
                ReaderMode.AYAH -> "Unduh Per Ayat"
            },
            store = when (mode) {
                ReaderMode.MADINAH -> MushafFontStore.pages
                ReaderMode.KEMENAG -> KemenagImageStore.pages
                ReaderMode.AYAH -> AyahTextStore.surahs
            },
            onDismiss = { showDownloadDialog = false }
        )
    }

    if (showJumpDialog) {
        JumpToPageDialog(
            pageCount = mushaf?.pageCount ?: 1,
            onDismiss = { showJumpDialog = false },
            onConfirm = {
                jumpToPage = it
                showJumpDialog = false
            }
        )
    }
}

@Composable
private fun JumpToPageDialog(pageCount: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var input by remember { mutableStateOf("") }
    val target = input.toIntOrNull()?.takeIf { it in 1..pageCount }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buka Halaman", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { value -> input = value.filter(Char::isDigit).take(3) },
                label = { Text("Nomor halaman (1–$pageCount)") },
                singleLine = true,
                isError = input.isNotEmpty() && target == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            TextButton(onClick = { target?.let(onConfirm) }, enabled = target != null) { Text("Buka") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

/** Halaman berikutnya ada di sebelah kiri, seperti membuka mushaf. */
@Composable
private fun MushafPager(
    mushaf: Mushaf,
    initialPage: Int,
    jumpToPage: Int?,
    onJumped: () -> Unit,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pageContent: @Composable (pageNumber: Int, isCurrent: Boolean) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialPage - 1) { mushaf.pageCount }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { onPageChange(it + 1) }
    }
    LaunchedEffect(jumpToPage) {
        if (jumpToPage != null) {
            pagerState.scrollToPage(jumpToPage - 1)
            onJumped()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = pagerState,
            modifier = modifier.fillMaxWidth(),
            // Siapkan halaman sebelum dan sesudahnya agar langsung tampil saat digeser
            beyondViewportPageCount = 1
        ) { index ->
            val pageOffset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction).absoluteValue
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - (pageOffset.coerceIn(0f, 1f) * 0.06f)
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - (pageOffset.coerceIn(0f, 1f) * 0.35f)
                    }
            ) {
                pageContent(index + 1, pagerState.settledPage == index)
            }
        }
    }
}
