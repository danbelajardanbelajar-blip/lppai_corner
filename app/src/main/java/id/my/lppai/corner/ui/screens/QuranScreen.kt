package id.my.lppai.corner.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import id.my.lppai.corner.R
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.quran.ALL_SURAHS
import id.my.lppai.corner.quran.AyahRef
import id.my.lppai.corner.quran.AyahTextStore
import id.my.lppai.corner.quran.AyatItem
import id.my.lppai.corner.quran.MushafRepository
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import java.io.IOException

@Composable
fun QuranScreen(
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lppai_quran_prefs", Context.MODE_PRIVATE) }

    var searchQuery by remember { mutableStateOf("") }
    var openPosition by remember { mutableStateOf<AyahRef?>(null) }
    var lastRead by remember {
        mutableStateOf(
            prefs.getInt("last_surah_num", 0).takeIf { it in 1..114 }
                ?.let { AyahRef(it, prefs.getInt("last_ayah_num", 1)) }
        )
    }

    openPosition?.let { start ->
        BackHandler { openPosition = null }
        QuranReader(
            start = start,
            onBack = { openPosition = null },
            onPositionChange = { position ->
                lastRead = position
                prefs.edit()
                    .putInt("last_surah_num", position.surah)
                    .putInt("last_ayah_num", position.ayah)
                    .apply()
            },
            fullscreen = fullscreen,
            onFullscreenChange = onFullscreenChange,
            modifier = modifier
        )
        return
    }

    // Siapkan mushaf lebih awal agar langsung tampil saat surah dibuka
    LaunchedEffect(Unit) { MushafRepository.load(context) }

    val filtered = remember(searchQuery) {
        if (searchQuery.isBlank()) ALL_SURAHS
        else ALL_SURAHS.filter {
            it.latinName.contains(searchQuery, ignoreCase = true) ||
                it.meaning.contains(searchQuery, ignoreCase = true) ||
                it.number.toString() == searchQuery.trim()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Al-Qur'an Digital",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Mushaf 604 halaman & Per Ayat dengan terjemahan",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        lastRead?.let { position ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openPosition = position }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = "Terakhir Dibaca",
                        tint = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Terakhir Dibaca",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = "QS. ${ALL_SURAHS[position.surah - 1].latinName} ayat ${position.ayah}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDark
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari nama surah atau nomor...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(filtered, key = { it.number }) { surah ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openPosition = AyahRef(surah.number, 1) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${surah.number}",
                                fontWeight = FontWeight.Bold,
                                color = EmeraldDark
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = surah.latinName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${surah.meaning} • ${surah.verseCount} Ayat (${surah.revelationPlace})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = surah.arabicName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        }
    }
}

/** Mode per ayat: satu kartu untuk setiap ayat, lengkap dengan transliterasi dan terjemahan. */
private val MushafAyahFont = FontFamily(Font(R.font.uthmanic_hafs))

@Composable
internal fun AyahListView(
    start: AyahRef,
    onPositionChange: (AyahRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val surahNumber = start.surah
    var ayats by remember(surahNumber) { mutableStateOf<List<AyatItem>>(emptyList()) }
    var isLoading by remember(surahNumber) { mutableStateOf(true) }
    var errorMessage by remember(surahNumber) { mutableStateOf<String?>(null) }
    var attempt by remember(surahNumber) { mutableIntStateOf(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = start.ayah - 1)

    LaunchedEffect(surahNumber, attempt) {
        isLoading = true
        errorMessage = null
        try {
            ayats = AyahTextStore.load(context, surahNumber)
        } catch (_: IOException) {
            errorMessage = "Surah ini belum tersimpan di HP. Sambungkan internet untuk mengunduhnya, lalu coba lagi."
        }
        isLoading = false
    }

    // Posisi hanya dicatat saat pengguna menggulir, bukan saat daftar baru dibuka
    LaunchedEffect(listState, surahNumber) {
        snapshotFlow { listState.firstVisibleItemIndex.takeIf { listState.isScrollInProgress } }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { onPositionChange(AyahRef(surahNumber, it + 1)) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldPrimary)
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage!!,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { attempt++ }) { Text("Coba Lagi") }
                    }
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ayats, key = { it.number }) { ayat ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldSoft
                                ) {
                                    Text(
                                        text = "Ayat ${ayat.number}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = ayat.arabic,
                                    // Selalu memakai huruf mushaf (KFGQPC Uthmanic Hafs), bukan font bawaan HP
                                    fontFamily = MushafAyahFont,
                                    fontSize = 26.sp,
                                    lineHeight = 48.sp,
                                    textAlign = TextAlign.Right,
                                    // Tanpa ini tanda waqaf di akhir ayat pindah ke sisi kanan
                                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (ayat.latin.isNotBlank()) {
                                    Text(
                                        text = ayat.latin,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EmeraldPrimary
                                    )
                                }
                                Text(
                                    text = ayat.translation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
