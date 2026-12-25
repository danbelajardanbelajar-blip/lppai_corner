package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background

import androidx.compose.ui.draw.clip

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.MaktabQaBook
import id.my.lppai.corner.MaktabQaClient
import id.my.lppai.corner.MaktabQaPage
import id.my.lppai.corner.MaktabQuestion
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val idNumber = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))

private data class QaSelection(val book: MaktabQaBook, val question: MaktabQuestion)

/**
 * Tab "Tanya Jawab": daftar kitab di al Maktabah as Sunniyyah (maktab.my.id) yang memuat
 * tanya jawab, dengan pencarian dan pembaca jawaban.
 */
@Composable
fun MaktabQaArchive(modifier: Modifier = Modifier, onReadingChange: (Boolean) -> Unit = {}) {
    var selection by remember { mutableStateOf<QaSelection?>(null) }
    LaunchedEffect(selection != null) { onReadingChange(selection != null) }
    // Daftar tetap tersimpan saat membuka jawaban, agar posisi gulir tidak hilang
    Box(modifier = modifier) {
        QaBookList(onOpen = { book, q -> selection = QaSelection(book, q) })
        selection?.let { sel ->
            BackHandler { selection = null }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                QaAnswer(sel, onBack = { selection = null })
            }
        }
    }
}

@Composable
private fun QaBookList(onOpen: (MaktabQaBook, MaktabQuestion) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var input by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("pairs") }
    var reloadKey by remember { mutableIntStateOf(0) }

    val books = remember { mutableStateListOf<MaktabQaBook>() }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    var totalPairs by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }

    // Pertanyaan lengkap per kitab yang sudah dibuka ("Lihat semua")
    val allQuestions = remember { mutableStateMapOf<Long, List<MaktabQuestion>>() }
    val expanded = remember { mutableStateMapOf<Long, Boolean>() }
    val loadingBook = remember { mutableStateMapOf<Long, Boolean>() }
    val savedOffline = remember { mutableStateMapOf<Long, Boolean>() }
    val savingProgress = remember { mutableStateMapOf<Long, String>() }

    // Cari otomatis setelah berhenti mengetik
    LaunchedEffect(input) {
        if (input.trim() == query) return@LaunchedEffect
        delay(600)
        query = input.trim()
    }

    var loadingMore by remember { mutableStateOf(false) }
    // Naik setiap daftar diganti; halaman lanjutan milik daftar lama dibuang
    var listVersion by remember { mutableIntStateOf(0) }

    fun showFirstPage(result: MaktabQaPage) {
        listVersion++
        loadingMore = false
        loadMoreError = null
        books.clear()
        books.addAll(result.items)
        page = result.page
        hasMore = result.hasMore
        total = result.total
        totalPairs = result.totalPairs
        result.items.forEach { savedOffline[it.bookId] = MaktabQaClient.isBookSavedOffline(context, it.bookId) }
    }

    LaunchedEffect(query, sort, reloadKey) {
        error = null
        val cached = if (query.isBlank() && reloadKey == 0) {
            MaktabQaClient.loadCachedList(context, 1, sort)
        } else null
        if (cached != null) {
            showFirstPage(cached)
            loading = false
            // Perbarui diam-diam di latar belakang
            runCatching { MaktabQaClient.list(1, query, sort, context) }.onSuccess(::showFirstPage)
            return@LaunchedEffect
        }

        loading = true
        try {
            showFirstPage(MaktabQaClient.list(1, query, sort, context))
        } catch (e: Exception) {
            // Dibatalkan pencarian baru: tanda "memuat" sekarang milik pencarian baru itu
            if (e is CancellationException) throw e
            listVersion++
            loadingMore = false
            books.clear()
            error = e.message ?: "Daftar Tanya Jawab belum dapat dimuat."
        }
        loading = false
    }

    val loadMore: () -> Unit = {
        if (!loadingMore && hasMore) {
            loadingMore = true
            loadMoreError = null
            val version = listVersion
            scope.launch {
                try {
                    val result = MaktabQaClient.list(page + 1, query, sort, context)
                    if (version != listVersion) return@launch
                    val known = books.map { it.bookId }.toSet()
                    val added = result.items.filter { it.bookId !in known }
                    books.addAll(added)
                    added.forEach { savedOffline[it.bookId] = MaktabQaClient.isBookSavedOffline(context, it.bookId) }
                    page = result.page
                    hasMore = result.hasMore && result.items.isNotEmpty()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (version == listVersion) loadMoreError = "Gagal memuat halaman berikutnya."
                } finally {
                    if (version == listVersion) loadingMore = false
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Cari judul kitab atau isi pertanyaan…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { input = ""; query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { query = input.trim(); focus.clearFocus() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("pairs" to "Terbanyak", "title" to "Judul (A–Z)").forEach { (key, label) ->
                FilterChip(
                    selected = sort == key,
                    onClick = { sort = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        if (!loading && error == null) {
            Text(
                text = if (query.isBlank())
                    "${idNumber.format(total)} kitab memuat ${idNumber.format(totalPairs)} tanya jawab · sumber: maktab.my.id"
                else "${idNumber.format(total)} kitab cocok dengan \"$query\"",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPrimary)
            }
            error != null -> Column(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$error\nPeriksa koneksi internet Anda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { reloadKey++ }) { Text("Coba Lagi") }
            }
            books.isEmpty() -> Text(
                text = "Belum ada tanya jawab yang cocok. Tekan tombol Tanya untuk mengirim pertanyaan Anda.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp)
            ) {
                items(books, key = { it.bookId }) { book ->
                    val isExpanded = expanded[book.bookId] == true
                    // Saat mencari, daftar lengkap disaring dengan kata kunci yang sama
                    val full = allQuestions[book.bookId]?.let { all ->
                        if (query.isBlank()) all
                        else all.filter { it.question.contains(query, ignoreCase = true) }.ifEmpty { all }
                    }
                    QaBookCard(
                        book = book,
                        questions = if (isExpanded && full != null) full else book.questions,
                        isExpanded = isExpanded,
                        isLoading = loadingBook[book.bookId] == true,
                        isSavedOffline = savedOffline[book.bookId] == true,
                        savingLabel = savingProgress[book.bookId],
                        onSaveOffline = {
                            if (savingProgress[book.bookId] == null && savedOffline[book.bookId] != true) {
                                scope.launch {
                                    savingProgress[book.bookId] = "Menyiapkan…"
                                    try {
                                        MaktabQaClient.saveBookOffline(context, book.bookId) { done, tot ->
                                            savingProgress[book.bookId] = "$done/$tot"
                                        }
                                        savedOffline[book.bookId] = true
                                    } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                    } finally {
                                        savingProgress.remove(book.bookId)
                                    }
                                }
                            }
                        },
                        onOpen = { q -> onOpen(book, q) },
                        onToggle = {
                            when {
                                isExpanded -> expanded[book.bookId] = false
                                full != null -> expanded[book.bookId] = true
                                else -> scope.launch {
                                    loadingBook[book.bookId] = true
                                    try {
                                        allQuestions[book.bookId] = MaktabQaClient.questions(book.bookId, context)
                                        expanded[book.bookId] = true
                                    } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                    } finally {
                                        loadingBook[book.bookId] = false
                                    }
                                }
                            }
                        }
                    )
                }
                if (hasMore || loadMoreError != null) {
                    item(key = "more") {
                        LaunchedEffect(books.size, listVersion) { if (loadMoreError == null) loadMore() }
                        Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                            if (loadMoreError != null) {
                                TextButton(onClick = { loadMoreError = null; loadMore() }) {
                                    Text("$loadMoreError Coba lagi")
                                }
                            } else {
                                CircularProgressIndicator(color = EmeraldPrimary, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QaBookCard(
    book: MaktabQaBook,
    questions: List<MaktabQuestion>,
    isExpanded: Boolean,
    isLoading: Boolean,
    isSavedOffline: Boolean,
    savingLabel: String?,
    onSaveOffline: () -> Unit,
    onOpen: (MaktabQuestion) -> Unit,
    onToggle: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (book.category.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(6.dp), color = EmeraldSoft) {
                        Text(
                            text = book.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "${idNumber.format(book.pairs)} tanya jawab",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                when {
                    savingLabel != null -> Text(
                        text = "Unduh $savingLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    isSavedOffline -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Tersimpan offline", tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                        Text("Offline", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    else -> IconButton(onClick = onSaveOffline, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.DownloadForOffline, contentDescription = "Simpan offline", tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            book.author?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(6.dp))
            questions.forEachIndexed { i, q ->
                // Dua warna selang-seling agar antar pertanyaan mudah dibedakan
                val rowColor = if (i % 2 == 0) EmeraldPrimary.copy(alpha = 0.09f) else Color.Transparent
                Text(
                    text = q.question,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(rowColor)
                        .clickable { onOpen(q) }
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                )
            }
            if (book.pairs > book.questions.size || isExpanded) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    if (isLoading) {
                        CircularProgressIndicator(color = EmeraldPrimary, modifier = Modifier.padding(8.dp).size(20.dp))
                    } else {
                        TextButton(onClick = onToggle) {
                            Text(
                                if (isExpanded) "Ringkas"
                                else if (book.pairs > 200) "Lihat semua pertanyaan (200 pertama)"
                                else "Lihat semua pertanyaan",
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QaAnswer(selection: QaSelection, onBack: () -> Unit) {
    val context = LocalContext.current
    val book = selection.book
    val question = selection.question
    var text by remember(question) { mutableStateOf<String?>(null) }
    var error by remember(question) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val openWeb: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(MaktabQaClient.readerUrl(book.bookId, question.pageId)))
            )
        }
    }

    LaunchedEffect(book.bookId, question.pageId, retry) {
        error = null
        try {
            text = MaktabQaClient.pageText(book.bookId, question.pageId, context)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = e.message ?: "Jawaban belum dapat dimuat."
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = openWeb) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka di maktab.my.id", tint = EmeraldPrimary)
            }
        }
        HorizontalDivider()
        when {
            error != null -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { retry++ }) { Text("Coba Lagi") }
                Spacer(Modifier.height(4.dp))
                WebLink(openWeb)
            }
            text == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPrimary)
            }
            else -> SelectionContainer {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Text(text!!, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(4.dp))
                    WebLink(openWeb)
                    Text(
                        text = "Sumber: al Maktabah as Sunniyyah (maktab.my.id)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(84.dp))
                }
            }
        }
    }
}

/** Tautan ke halaman yang sama di pembaca maktab.my.id (dibuka di peramban). */
@Composable
private fun WebLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)) {
        Text(
            text = "Lanjutkan membaca di web maktab.my.id",
            color = EmeraldPrimary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = EmeraldPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}
