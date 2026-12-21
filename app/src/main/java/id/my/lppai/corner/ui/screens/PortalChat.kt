package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalMessage
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.PortalMessageEvents
import id.my.lppai.corner.PortalMessageException
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.PortalThread
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Penanda di kotak masuk admin bahwa pesan berasal dari menu Tanya Ustadz aplikasi. */
internal const val QUESTION_PREFIX = "[Tanya Ustadz] "

/** Ambil pesan baru tiap 4 detik selama chat tampil (sama dengan widget Pesan web). */
internal const val POLL_INTERVAL_MS = 4_000L
internal const val MAX_BACKOFF_MS = 120_000L

internal enum class ChatState { LOADING, READY, NEED_LOGIN, ERROR }

/** Jeda polling berikutnya: normal 4 detik, diperlambat bertahap (10 s, 20 s, … maks. 2 menit) saat gagal. */
internal fun pollDelay(failures: Int, normal: Long = POLL_INTERVAL_MS): Long =
    if (failures <= 0) normal else minOf(MAX_BACKOFF_MS, 5_000L shl minOf(failures, 5))

internal fun chatStateFor(e: Exception): ChatState =
    if (e is PortalNotLoggedInException) ChatState.NEED_LOGIN else ChatState.ERROR

internal fun chatErrorText(e: Exception): String = when (e) {
    is PortalMessageException -> e.message.orEmpty()
    is IOException -> "Tidak dapat terhubung ke Portal LPPAI. Periksa koneksi internet Anda."
    else -> "Layanan pesan sedang bermasalah. Coba lagi sebentar lagi."
}

/**
 * Percakapan yang tersambung langsung ke fitur Pesan portal.
 * - Pengguna biasa ([adminView] false, [threadId] 0): percakapannya sendiri dengan Admin LPPAI.
 * - Ustadz/admin ([adminView] true): percakapan [threadId] milik seorang penanya; balasan dikirim ke penanya itu.
 */
@Composable
internal fun PortalChatPane(
    client: PortalMessageClient,
    threadId: Long,
    adminView: Boolean,
    onOpenPortal: () -> Unit,
    onRetryLogin: () -> Unit,
    emptyText: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    sendPrefix: String = "",
    maxLength: Int = PortalMessageClient.MAX_LENGTH,
    onThreadLoaded: (PortalThread) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val messages = remember(threadId) { mutableStateListOf<PortalMessage>() }
    var thread by remember(threadId) { mutableStateOf<PortalThread?>(null) }
    var hasMore by remember(threadId) { mutableStateOf(false) }
    var loadingOlder by remember(threadId) { mutableStateOf(false) }
    var state by remember(threadId) { mutableStateOf(ChatState.LOADING) }
    var errorText by remember { mutableStateOf("") }
    var reloadKey by remember { mutableIntStateOf(0) }
    var draft by rememberSaveable(threadId) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    fun merge(incoming: List<PortalMessage>) {
        if (incoming.isEmpty()) return
        val known = messages.mapTo(HashSet()) { it.id }
        val fresh = incoming.filter { it.id !in known }
        if (fresh.isNotEmpty()) {
            messages.addAll(fresh)
            messages.sortBy { it.id }
        }
    }

    fun applyThread(summary: PortalThread?) {
        if (summary == null) return
        thread = summary
        onThreadLoaded(summary)
    }

    LaunchedEffect(threadId, reloadKey) {
        state = ChatState.LOADING
        messages.clear()
        state = try {
            val page = client.fetch(threadId)
            merge(page.messages)
            hasMore = page.hasMore
            applyThread(page.thread)
            ChatState.READY
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorText = chatErrorText(e)
            chatStateFor(e)
        }
        if (state != ChatState.READY) return@LaunchedEffect

        // Ambil pesan baru hanya selama layar ini terlihat: tiap 4 detik, langsung saat notifikasi
        // masuk, dan diperlambat bertahap bila koneksi gagal.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (state != ChatState.READY) return@repeatOnLifecycle
            val notificationId = if (adminView) NotificationHelper.adminThreadNotificationId(threadId)
            else NotificationHelper.MESSAGE_NOTIFICATION_ID
            val wakeUp = Channel<Unit>(Channel.CONFLATED)
            val listener = launch { PortalMessageEvents.incoming.collect { wakeUp.trySend(Unit) } }
            try {
                var failures = 0
                while (state == ChatState.READY) {
                    PortalMessageEvents.visibleThreadId = thread?.id ?: threadId
                    NotificationManagerCompat.from(context).cancel(notificationId)
                    try {
                        val page = client.fetch(threadId, afterId = messages.lastOrNull()?.id ?: 0)
                        merge(page.messages)
                        applyThread(page.thread)
                        failures = 0
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (e is PortalNotLoggedInException) {
                            state = ChatState.NEED_LOGIN
                            break
                        }
                        failures++
                    }
                    withTimeoutOrNull(pollDelay(failures)) { wakeUp.receive() }
                }
            } finally {
                listener.cancel()
                PortalMessageEvents.visibleThreadId = 0
            }
        }
    }

    // Gulir ke pesan terbaru hanya saat pesan baru datang (bukan saat memuat pesan lama)
    val lastId = messages.lastOrNull()?.id
    LaunchedEffect(lastId) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex + if (hasMore) 1 else 0)
    }

    when (state) {
        ChatState.LOADING -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = EmeraldPrimary)
        }
        ChatState.NEED_LOGIN -> InfoPane(
            modifier = modifier,
            message = "Untuk memakai fitur ini, login dulu di Portal LPPAI. Setelah login, kembali ke menu ini.",
            primaryLabel = "Login di Portal",
            onPrimary = onOpenPortal,
            secondaryLabel = "Sudah login, muat ulang",
            onSecondary = onRetryLogin
        )
        ChatState.ERROR -> InfoPane(
            modifier = modifier,
            message = errorText,
            primaryLabel = "Coba Lagi",
            onPrimary = { reloadKey++ }
        )
        ChatState.READY -> Column(modifier = modifier.fillMaxWidth()) {
            val readThrough = thread?.userReadThroughId ?: 0
            // Tanda "Dibaca/Terkirim" hanya di balasan admin terakhir (sudut pandang ustadz)
            val lastAdminId = if (adminView) messages.lastOrNull { it.fromAdmin }?.id else null
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasMore) {
                    item(key = "older") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(
                                enabled = !loadingOlder,
                                onClick = {
                                    val first = messages.firstOrNull()?.id ?: return@TextButton
                                    loadingOlder = true
                                    scope.launch {
                                        try {
                                            val page = client.fetch(threadId, beforeId = first)
                                            merge(page.messages)
                                            hasMore = page.hasMore
                                        } catch (e: Exception) {
                                            if (e is CancellationException) throw e
                                        } finally {
                                            loadingOlder = false
                                        }
                                    }
                                }
                            ) { Text(if (loadingOlder) "Memuat…" else "Muat pesan sebelumnya", color = EmeraldPrimary) }
                        }
                    }
                }
                if (messages.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                        )
                    }
                }
                itemsIndexed(messages, key = { _, m -> m.id }) { index, message ->
                    val previous = messages.getOrNull(index - 1)
                    if (previous == null || !sameDay(previous.createdAt, message.createdAt)) {
                        DayDivider(message.createdAt)
                    }
                    MessageBubble(
                        message = message,
                        adminView = adminView,
                        receipt = when {
                            message.id != lastAdminId -> null
                            message.id <= readThrough -> "Dibaca"
                            else -> "Terkirim"
                        }
                    )
                }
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
                    onValueChange = { if (it.length <= maxLength) draft = it; sendError = null },
                    placeholder = { Text(placeholder) },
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
                                merge(listOf(client.send(sendPrefix + text, UUID.randomUUID().toString(), threadId)))
                                draft = ""
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                if (e is PortalNotLoggedInException) state = ChatState.NEED_LOGIN
                                else sendError = if (e is PortalMessageException) e.message
                                else "Gagal mengirim. Periksa koneksi lalu coba lagi."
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
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDivider(epochSeconds: Long) {
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = formatDay(epochSeconds),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun MessageBubble(message: PortalMessage, adminView: Boolean, receipt: String?) {
    // Pengguna: pesannya sendiri di kanan. Ustadz: semua balasan tim admin di kanan, penanya di kiri.
    val right = if (adminView) message.fromAdmin else message.mine
    val showName = !right || (adminView && !message.mine)
    val isQuestion = message.body.startsWith(QUESTION_PREFIX)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (right) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (right) 16.dp else 4.dp,
                bottomEnd = if (right) 4.dp else 16.dp
            ),
            color = if (right) EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (showName) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (right) Color.White.copy(alpha = 0.85f) else EmeraldPrimary
                    )
                }
                if (adminView && isQuestion) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EmeraldSoft,
                        modifier = Modifier.padding(vertical = 3.dp)
                    ) {
                        Text(
                            text = "Tanya Ustadz",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = message.body.removePrefix(QUESTION_PREFIX),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (right) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = listOfNotNull(formatClock(message.createdAt).ifBlank { null }, receipt).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun InfoPane(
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

/** Lingkaran berisi inisial nama (mis. "SM" untuk Siti Mahasiswa). */
@Composable
internal fun InitialsAvatar(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).background(EmeraldSoft, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(initials(name), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = EmeraldDark)
    }
}

internal fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifBlank { "?" }

private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

private fun calendarOf(epochSeconds: Long) = Calendar.getInstance().apply { timeInMillis = epochSeconds * 1000 }

internal fun sameDay(a: Long, b: Long): Boolean {
    val x = calendarOf(a)
    val y = calendarOf(b)
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

private fun formatClock(epochSeconds: Long): String =
    if (epochSeconds <= 0) "" else SimpleDateFormat("HH:mm", ID_LOCALE).format(Date(epochSeconds * 1000))

internal fun formatDay(epochSeconds: Long, now: Long = System.currentTimeMillis() / 1000): String = when {
    epochSeconds <= 0 -> ""
    sameDay(epochSeconds, now) -> "Hari ini"
    sameDay(epochSeconds, now - 86_400) -> "Kemarin"
    else -> SimpleDateFormat("d MMM yyyy", ID_LOCALE).format(Date(epochSeconds * 1000))
}

/** Waktu ringkas untuk daftar percakapan: jam (hari ini), "Kemarin", atau tanggal. */
internal fun formatListTime(epochSeconds: Long, now: Long = System.currentTimeMillis() / 1000): String = when {
    epochSeconds <= 0 -> ""
    sameDay(epochSeconds, now) -> formatClock(epochSeconds)
    sameDay(epochSeconds, now - 86_400) -> "Kemarin"
    else -> SimpleDateFormat("d MMM", ID_LOCALE).format(Date(epochSeconds * 1000))
}
