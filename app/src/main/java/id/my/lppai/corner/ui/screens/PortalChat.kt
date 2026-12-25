package id.my.lppai.corner.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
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
import androidx.compose.runtime.mutableLongStateOf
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
import id.my.lppai.corner.ChatClient
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.PortalThread
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
    client: ChatClient,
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
    loginMessage: String = "Untuk memakai fitur ini, login dulu di Portal LPPAI. Setelah login, kembali ke menu ini.",
    loginPrimaryLabel: String = "Login di Portal",
    loginSecondaryLabel: String? = "Sudah login, muat ulang",
    onLoginPrimary: () -> Unit = onOpenPortal,
    header: @Composable () -> Unit = {},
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
    // Kirim ulang teks yang sama memakai ID yang sama, agar server mengenalinya sebagai pesan yang sama
    var pendingText by rememberSaveable(threadId) { mutableStateOf("") }
    var pendingId by rememberSaveable(threadId) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    var partnerTyping by remember(threadId) { mutableStateOf(false) }
    var lastTypingSentMs by remember(threadId) { mutableLongStateOf(0L) }
    var offlineNotice by remember(threadId) { mutableStateOf<String?>(null) }
    val snapshotKey = remember(client, adminView, threadId) {
        chatSnapshotKey(client.accountKey, adminView, threadId)
    }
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
        val cached = loadChatSnapshot(context, snapshotKey)
        if (cached.isNotEmpty()) {
            messages.clear()
            messages.addAll(cached)
            state = ChatState.READY
        } else {
            state = ChatState.LOADING
            messages.clear()
        }
        offlineNotice = null
        state = try {
            val page = client.fetch(threadId)
            messages.clear()
            messages.addAll(page.messages)
            hasMore = page.hasMore
            partnerTyping = page.partnerTyping
            applyThread(page.thread)
            saveChatSnapshot(context, snapshotKey, messages)
            ChatState.READY
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (e is PortalNotLoggedInException) {
                clearChatSnapshot(context, snapshotKey)
                messages.clear()
                errorText = chatErrorText(e)
                ChatState.NEED_LOGIN
            } else if (messages.isNotEmpty()) {
                offlineNotice = "Offline · menampilkan riwayat tersimpan"
                ChatState.READY
            } else {
                errorText = chatErrorText(e)
                chatStateFor(e)
            }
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
                        // Baru tersambung lagi: muat ulang utuh, riwayat tersimpan bisa tertinggal jauh
                        val resync = offlineNotice != null
                        val page = client.fetch(threadId, afterId = if (resync) 0 else messages.lastOrNull()?.id ?: 0)
                        if (resync) {
                            messages.clear()
                            hasMore = page.hasMore
                        }
                        merge(page.messages)
                        partnerTyping = page.partnerTyping
                        applyThread(page.thread)
                        offlineNotice = null
                        if (page.messages.isNotEmpty()) saveChatSnapshot(context, snapshotKey, messages)
                        failures = 0
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (e is PortalNotLoggedInException) {
                            state = ChatState.NEED_LOGIN
                            break
                        }
                        failures++
                    }
                    withTimeoutOrNull(pollDelay(failures, if (partnerTyping) 2_000L else 2_500L)) { wakeUp.receive() }
                }
            } finally {
                listener.cancel()
                PortalMessageEvents.visibleThreadId = 0
            }
        }
    }

    // Gulir ke pesan terbaru / indikator mengetik saat ada pesan baru atau status mengetik aktif
    val lastId = messages.lastOrNull()?.id
    LaunchedEffect(lastId, partnerTyping, sending) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    when (state) {
        ChatState.LOADING -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BouncingDotsLoader()
        }
        ChatState.NEED_LOGIN -> InfoPane(
            modifier = modifier,
            message = loginMessage,
            primaryLabel = loginPrimaryLabel,
            onPrimary = onLoginPrimary,
            secondaryLabel = loginSecondaryLabel,
            onSecondary = onRetryLogin
        )
        ChatState.ERROR -> InfoPane(
            modifier = modifier,
            message = errorText,
            primaryLabel = "Coba Lagi",
            onPrimary = { reloadKey++ }
        )
        ChatState.READY -> Column(modifier = modifier.fillMaxWidth()) {
            header()
            offlineNotice?.let { notice ->
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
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
                    val msgAlpha = remember(message.id) { Animatable(0f) }
                    val msgOffsetY = remember(message.id) { Animatable(24f) }
                    val msgOffsetX = remember(message.id) {
                        val isIncoming = if (adminView) !message.fromAdmin else message.fromAdmin
                        Animatable(if (isIncoming) -32f else 32f)
                    }
                    LaunchedEffect(message.id) {
                        delay(140)
                        launch { msgAlpha.animateTo(1f, tween(340)) }
                        launch { msgOffsetY.animateTo(0f, tween(360, easing = FastOutSlowInEasing)) }
                        launch { msgOffsetX.animateTo(0f, tween(360, easing = FastOutSlowInEasing)) }
                    }
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .graphicsLayer {
                                alpha = msgAlpha.value
                                translationX = msgOffsetX.value
                                translationY = msgOffsetY.value
                            }
                    ) {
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
                if (partnerTyping) {
                    item(key = "partner_typing") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (adminView) "Penanya sedang mengetik" else "Ustadz sedang mengetik",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    BouncingDotsRow(dotSize = 5.dp)
                                }
                            }
                        }
                    }
                }
                if (sending) {
                    item(key = "sending_typing") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                                color = EmeraldPrimary.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Mengirim",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                    BouncingDotsRow(dotSize = 5.dp)
                                }
                            }
                        }
                    }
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
                    onValueChange = { next ->
                        if (next.length <= maxLength) {
                            draft = next
                            if (next.isNotBlank()) {
                                val now = System.currentTimeMillis()
                                if (now - lastTypingSentMs >= 2500L) {
                                    lastTypingSentMs = now
                                    scope.launch { client.sendTyping(threadId) }
                                }
                            }
                        }
                        sendError = null
                    },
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
                        if (pendingId.isEmpty() || pendingText != text) {
                            pendingText = text
                            pendingId = UUID.randomUUID().toString()
                        }
                        val clientId = pendingId
                        scope.launch {
                            val sendStarted = System.currentTimeMillis()
                            try {
                                val sent = client.send(sendPrefix + text, clientId, threadId)
                                val elapsed = System.currentTimeMillis() - sendStarted
                                if (elapsed < 600L) delay(600L - elapsed)
                                merge(listOf(sent))
                                saveChatSnapshot(context, snapshotKey, messages)
                                pendingText = ""
                                pendingId = ""
                                draft = draftAfterSent(draft, text)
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

/** Isi kotak pesan setelah [sent] terkirim: teks yang diketik selama pengiriman tidak boleh hilang. */
internal fun draftAfterSent(draft: String, sent: String): String {
    val current = draft.trimStart()
    return if (current.startsWith(sent)) current.removePrefix(sent).trimStart() else draft
}

/** Riwayat tersimpan terpisah per akun, supaya tidak terlihat akun lain di HP yang sama. */
internal fun chatSnapshotKey(accountKey: String?, adminView: Boolean, threadId: Long): String? =
    accountKey?.let { "${it}_${if (adminView) "admin" else "user"}_$threadId" }

private fun chatSnapshotFile(context: android.content.Context, key: String): File {
    val base = context.applicationContext.filesDir
    // Versi lama tidak mencatat pemilik riwayat; isinya hanya salinan dari server, jadi aman dihapus
    File(base, "chat_snapshots").takeIf { it.exists() }?.deleteRecursively()
    val dir = File(base, "chat_snapshots_v2").apply { mkdirs() }
    val safe = key.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return File(dir, "$safe.json")
}

private suspend fun loadChatSnapshot(context: android.content.Context, key: String?): List<PortalMessage> =
    withContext(Dispatchers.IO) {
        runCatching {
            if (key == null) return@runCatching emptyList()
            val f = chatSnapshotFile(context, key)
            if (!f.isFile) return@runCatching emptyList()
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PortalMessage(
                    id = o.optLong("id"),
                    mine = o.optBoolean("mine"),
                    fromAdmin = o.optBoolean("fromAdmin"),
                    senderName = o.optString("senderName"),
                    body = o.optString("body"),
                    createdAt = o.optLong("createdAt"),
                )
            }
        }.getOrDefault(emptyList())
    }

private suspend fun saveChatSnapshot(context: android.content.Context, key: String?, items: List<PortalMessage>) {
    if (key == null) return
    withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            items.takeLast(50).forEach { m ->
                arr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("mine", m.mine)
                        .put("fromAdmin", m.fromAdmin)
                        .put("senderName", m.senderName)
                        .put("body", m.body)
                        .put("createdAt", m.createdAt)
                )
            }
            chatSnapshotFile(context, key).writeText(arr.toString())
        }
    }
}

private suspend fun clearChatSnapshot(context: android.content.Context, key: String?) {
    if (key == null) return
    withContext(Dispatchers.IO) {
        runCatching { chatSnapshotFile(context, key).delete() }
    }
}

@Composable
internal fun BouncingDotsLoader(label: String = "Memuat percakapan...") {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BouncingDotsRow(dotSize = 8.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun BouncingDotsRow(dotSize: androidx.compose.ui.unit.Dp = 8.dp) {
    val transition = rememberInfiniteTransition(label = "chatDots")
    val delays = listOf(0, 150, 300)
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        delays.forEachIndexed { idx, delayMs ->
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = -6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(420, delayMillis = delayMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$idx"
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer { translationY = offsetY }
                    .background(EmeraldPrimary, CircleShape)
            )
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
