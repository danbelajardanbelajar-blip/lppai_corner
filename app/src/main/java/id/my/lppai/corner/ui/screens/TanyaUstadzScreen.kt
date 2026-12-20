package id.my.lppai.corner.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalMessageEvents
import id.my.lppai.corner.PortalAdminAccountException
import id.my.lppai.corner.PortalMessage
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.PortalMessageException
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class UstadzQaItem(
    val id: Int,
    val category: String,
    val question: String,
    val answer: String,
    val ustadzName: String,
)

private val SAMPLE_QA_LIST = listOf(
    UstadzQaItem(
        id = 1,
        category = "Ibadah",
        question = "Bagaimana hukum menjamak shalat bagi mahasiswa yang sedang kuliah praktikum seharian penuh?",
        answer = "Pada dasarnya shalat wajib dikerjakan pada waktunya masing-masing. Namun apabila terdapat uzur syar'i yang benar-benar mendesak (bukan kebiasaan harian) atau sedang dalam perjalanan safar minimal ~80 km, maka diperbolehkan menjamak shalat sesuai ketentuan fikih.",
        ustadzName = "Tim Kajian LPPAI UNISDA"
    ),
    UstadzQaItem(
        id = 2,
        category = "Al-Qur'an",
        question = "Apakah boleh membaca Al-Qur'an di HP tanpa berwudhu terlebih dahulu?",
        answer = "Mayoritas ulama memperbolehkan membaca Al-Qur'an melalui aplikasi ponsel tanpa wudhu karena perangkat elektronik tidak dihukumi sebagai mushaf fisik. Meski demikian, berwudhu tetap lebih utama sebagai bentuk adab memuliakan kalam Allah.",
        ustadzName = "Tim Kajian LPPAI UNISDA"
    ),
    UstadzQaItem(
        id = 3,
        category = "Akademik",
        question = "Apa tujuan program Tutorial PAI dan Al-Khidmah bagi mahasiswa UNISDA?",
        answer = "Program Tutorial PAI dan kegiatan keagamaan seperti Al-Khidmah bertujuan memperkuat pemahaman dasar keislaman, kemampuan baca tulis Al-Qur'an, serta membentuk karakter mahasiswa yang berakhlakul karimah.",
        ustadzName = "Pengurus LPPAI UNISDA"
    ),
    UstadzQaItem(
        id = 4,
        category = "Muamalah",
        question = "Bagaimana adab berinteraksi dengan dosen dan sesama mahasiswa menurut Islam?",
        answer = "Islam mengajarkan tawadhu' (rendah hati), menjaga lisan, menghormati guru/dosen yang mengajarkan ilmu, serta amanah dalam menuntut ilmu dan mengerjakan tugas akademik tanpa kecurangan.",
        ustadzName = "Tim Kajian LPPAI UNISDA"
    ),
)

@Composable
fun TanyaUstadzScreen(
    onOpenPortal: () -> Unit,
    modifier: Modifier = Modifier,
    openChatRequest: Int = 0,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    // Notifikasi balasan diketuk → langsung ke percakapan
    LaunchedEffect(openChatRequest) {
        if (openChatRequest > 0) selectedTab = 1
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { selectedTab = 1 },
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.EditNote, contentDescription = null) },
                    text = { Text("Tanya", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Tanya Ustadz",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Konsultasi keagamaan & arsip tanya jawab LPPAI UNISDA",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = EmeraldPrimary
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tanya Jawab") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Pertanyaan Saya") })
            }
            if (selectedTab == 0) {
                QaArchive(modifier = Modifier.weight(1f))
            } else {
                MyQuestions(onOpenPortal = onOpenPortal, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QaArchive(modifier: Modifier = Modifier) {
    val categories = listOf("Semua", "Ibadah", "Al-Qur'an", "Akademik", "Muamalah")
    var selectedCategory by remember { mutableStateOf("Semua") }
    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<Int?>(1) }

    val filtered = remember(selectedCategory, searchQuery) {
        SAMPLE_QA_LIST.filter { item ->
            val matchCat = selectedCategory == "Semua" || item.category == selectedCategory
            val matchQuery = searchQuery.isBlank() ||
                item.question.contains(searchQuery, ignoreCase = true) ||
                item.answer.contains(searchQuery, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari topik atau pertanyaan...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Text(
                text = "Belum ada tanya jawab yang cocok. Tekan tombol Tanya untuk mengirim pertanyaan Anda.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            items(filtered, key = { it.id }) { item ->
                val isExpanded = expandedId == item.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedId = if (isExpanded) null else item.id },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = EmeraldSoft) {
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = EmeraldPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = item.question,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(
                                    text = item.answer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Dijawab oleh: ${item.ustadzName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class ChatState { LOADING, READY, NEED_LOGIN, ADMIN, ERROR }

/** Percakapan dengan Admin LPPAI, tersambung langsung ke fitur Pesan portal (data yang sama dengan widget Pesan di web). */
@Composable
private fun MyQuestions(onOpenPortal: () -> Unit, modifier: Modifier = Modifier) {
    val client = remember { PortalMessageClient() }
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<PortalMessage>() }
    var state by remember { mutableStateOf(ChatState.LOADING) }
    var errorText by remember { mutableStateOf("") }
    var reloadKey by remember { mutableIntStateOf(0) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun merge(incoming: List<PortalMessage>) {
        val known = messages.mapTo(HashSet()) { it.id }
        incoming.filter { it.id !in known }.let { if (it.isNotEmpty()) messages.addAll(it) }
        messages.sortBy { it.id }
    }

    LaunchedEffect(reloadKey) {
        state = ChatState.LOADING
        messages.clear()
        state = try {
            merge(client.fetch())
            ChatState.READY
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorText = chatErrorText(e)
            chatStateFor(e)
        }
        if (state != ChatState.READY) return@LaunchedEffect

        // Daftarkan HP ini agar balasan muncul sebagai notifikasi saat aplikasi ditutup
        NotificationHelper.getSavedToken(context)?.let { token ->
            try {
                client.registerDevice(token)
            } catch (e: Exception) {
                if (e is CancellationException) throw e // gagal daftar tidak mengganggu chat
            }
        }

        // Ambil pesan baru hanya selama layar ini terlihat: tiap 4 detik (sama dengan widget Pesan web),
        // langsung saat notifikasi masuk, dan diperlambat bertahap bila koneksi gagal.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (state != ChatState.READY) return@repeatOnLifecycle
            PortalMessageEvents.chatVisible = true
            NotificationManagerCompat.from(context).cancel(NotificationHelper.MESSAGE_NOTIFICATION_ID)
            val wakeUp = Channel<Unit>(Channel.CONFLATED)
            val listener = launch { PortalMessageEvents.incoming.collect { wakeUp.trySend(Unit) } }
            try {
                var failures = 0
                while (state == ChatState.READY) {
                    try {
                        merge(client.fetch(afterId = messages.lastOrNull()?.id ?: 0))
                        failures = 0
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (e is PortalNotLoggedInException) {
                            state = ChatState.NEED_LOGIN
                            break
                        }
                        failures++
                    }
                    val wait = if (failures == 0) POLL_INTERVAL_MS
                    else minOf(MAX_BACKOFF_MS, 5_000L shl minOf(failures, 5))
                    withTimeoutOrNull(wait) { wakeUp.receive() }
                }
            } finally {
                listener.cancel()
                PortalMessageEvents.chatVisible = false
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    when (state) {
        ChatState.LOADING -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = EmeraldPrimary)
        }
        ChatState.NEED_LOGIN -> InfoPane(
            modifier = modifier,
            message = "Untuk bertanya, login dulu di Portal LPPAI. Setelah login, kembali ke menu ini.",
            primaryLabel = "Login di Portal",
            onPrimary = onOpenPortal,
            secondaryLabel = "Sudah login, muat ulang",
            onSecondary = { reloadKey++ }
        )
        ChatState.ADMIN -> InfoPane(
            modifier = modifier,
            message = "Anda login sebagai admin. Pertanyaan mahasiswa dijawab dari kotak masuk Pesan di Portal.",
            primaryLabel = "Buka Portal",
            onPrimary = onOpenPortal
        )
        ChatState.ERROR -> InfoPane(
            modifier = modifier,
            message = errorText,
            primaryLabel = "Coba Lagi",
            onPrimary = { reloadKey++ }
        )
        ChatState.READY -> Column(modifier = modifier.fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "Tulis pertanyaan seputar ibadah, Al-Qur'an, akademik, atau muamalah. " +
                                "Ustadz/Admin LPPAI akan menjawab di sini. Percakapan ini sama dengan menu Pesan di Portal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                        )
                    }
                }
                items(messages, key = { it.id }) { MessageBubble(it) }
            }
            sendError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= MAX_QUESTION_LENGTH) draft = it; sendError = null },
                    placeholder = { Text("Tulis pertanyaan...") },
                    maxLines = 5,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledIconButton(
                    onClick = {
                        val text = draft.trim()
                        if (text.isEmpty() || sending) return@FilledIconButton
                        sending = true
                        sendError = null
                        scope.launch {
                            try {
                                merge(listOf(client.send(QUESTION_PREFIX + text, UUID.randomUUID().toString())))
                                draft = ""
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: PortalNotLoggedInException) {
                                state = ChatState.NEED_LOGIN
                            } catch (e: PortalMessageException) {
                                sendError = e.message
                            } catch (_: Exception) {
                                sendError = "Gagal mengirim. Periksa koneksi lalu coba lagi."
                            } finally {
                                sending = false
                            }
                        }
                    },
                    enabled = draft.isNotBlank() && !sending,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.padding(start = 8.dp).size(48.dp)
                ) {
                    if (sending) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim pertanyaan", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: PortalMessage) {
    val mine = message.mine
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (mine) 16.dp else 4.dp,
                bottomEnd = if (mine) 4.dp else 16.dp
            ),
            color = if (mine) EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!mine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                }
                Text(
                    text = message.body.removePrefix(QUESTION_PREFIX),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (mine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = formatTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun InfoPane(
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onPrimary, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
            Text(primaryLabel)
        }
        if (secondaryLabel != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onSecondary) { Text(secondaryLabel, color = EmeraldPrimary) }
        }
    }
}

private fun chatStateFor(e: Exception): ChatState = when (e) {
    is PortalNotLoggedInException -> ChatState.NEED_LOGIN
    is PortalAdminAccountException -> ChatState.ADMIN
    else -> ChatState.ERROR
}

private fun chatErrorText(e: Exception): String = when (e) {
    is PortalMessageException -> e.message.orEmpty()
    is IOException -> "Tidak dapat terhubung ke Portal LPPAI. Periksa koneksi internet Anda."
    else -> "Layanan pesan sedang bermasalah. Coba lagi sebentar lagi."
}

private fun formatTime(epochSeconds: Long): String =
    if (epochSeconds <= 0) "" else SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(epochSeconds * 1000))

/** Penanda di kotak masuk admin bahwa pesan berasal dari menu Tanya Ustadz aplikasi. */
private const val QUESTION_PREFIX = "[Tanya Ustadz] "
private const val MAX_QUESTION_LENGTH = PortalMessageClient.MAX_LENGTH - 15 // panjang QUESTION_PREFIX
private const val POLL_INTERVAL_MS = 4_000L
private const val MAX_BACKOFF_MS = 120_000L
