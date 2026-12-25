package id.my.lppai.corner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.PortalMessageEvents
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.PortalThread
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Daftar percakapan diperbarui tiap 8 detik (lebih jarang dari chat karena tiap panggilan memuat 40 ringkasan). */
private const val INBOX_POLL_MS = 8_000L

/**
 * Kotak masuk ustadz/admin: daftar percakapan semua penanya, lalu chat per penanya.
 * Memakai API Pesan portal yang sama dengan kotak masuk admin di web, jadi balasan dari aplikasi dan web saling terlihat.
 */
@Composable
internal fun UstadzInbox(
    client: PortalMessageClient,
    onOpenPortal: () -> Unit,
    onRetryLogin: () -> Unit,
    onUnreadChange: (Int) -> Unit,
    openThreadRequest: Int,
    openThreadId: Long,
    onOpenRequestHandled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedId by rememberSaveable { mutableLongStateOf(0L) }
    var selected by remember { mutableStateOf<PortalThread?>(null) }

    // Notifikasi "Tanya Ustadz: …" diketuk → langsung ke percakapan penanya itu
    LaunchedEffect(openThreadRequest) {
        if (openThreadRequest > 0 && openThreadId > 0) {
            selected = null
            selectedId = openThreadId
            onOpenRequestHandled()
        }
    }

    AnimatedContent(
        targetState = selectedId > 0,
        transitionSpec = {
            val opening = targetState
            val enter = slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) {
                if (opening) it else -it / 3
            } + fadeIn(tween(200))
            val exit = slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) {
                if (opening) -it / 3 else it
            } + fadeOut(tween(200))
            enter togetherWith exit
        },
        modifier = modifier.fillMaxWidth(),
        label = "inboxChatTransition"
    ) { inChat ->
    if (inChat) {
        BackHandler { selectedId = 0 }
        Column(modifier = Modifier.fillMaxWidth()) {
            ThreadHeader(thread = selected, onBack = { selectedId = 0 })
            HorizontalDivider()
            PortalChatPane(
                client = client,
                threadId = selectedId,
                adminView = true,
                onOpenPortal = onOpenPortal,
                onRetryLogin = onRetryLogin,
                emptyText = "Belum ada pesan di percakapan ini.",
                placeholder = "Tulis jawaban…",
                onThreadLoaded = { selected = it },
                modifier = Modifier.weight(1f)
            )
        }
    } else {
        InboxList(
            client = client,
            onOpenPortal = onOpenPortal,
            onRetryLogin = onRetryLogin,
            onUnreadChange = onUnreadChange,
            onOpen = { thread ->
                selected = thread
                selectedId = thread.id
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
    }
}

@Composable
private fun ThreadHeader(thread: PortalThread?, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke kotak masuk")
        }
        InitialsAvatar(thread?.title.orEmpty())
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = thread?.title ?: "Memuat…",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!thread?.subtitle.isNullOrBlank()) {
                Text(
                    text = thread.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InboxList(
    client: PortalMessageClient,
    onOpenPortal: () -> Unit,
    onRetryLogin: () -> Unit,
    onUnreadChange: (Int) -> Unit,
    onOpen: (PortalThread) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var query by rememberSaveable { mutableStateOf("") }
    var threads by remember { mutableStateOf<List<PortalThread>?>(null) }
    var state by remember { mutableStateOf(ChatState.LOADING) }
    var errorText by remember { mutableStateOf("") }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, reloadKey) {
        if (threads == null) state = ChatState.LOADING
        delay(if (query.isBlank()) 0 else 300) // tunggu pengguna selesai mengetik
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val wakeUp = Channel<Unit>(Channel.CONFLATED)
            val listener = launch { PortalMessageEvents.incoming.collect { wakeUp.trySend(Unit) } }
            try {
                var failures = 0
                while (true) {
                    try {
                        val list = client.threads(query.trim())
                        threads = list
                        if (query.isBlank()) onUnreadChange(list.sumOf { it.unread })
                        state = ChatState.READY
                        failures = 0
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (e is PortalNotLoggedInException) {
                            state = ChatState.NEED_LOGIN
                            break
                        }
                        failures++
                        // Gangguan sesaat tidak menghapus daftar yang sudah tampil
                        if (threads == null) {
                            errorText = chatErrorText(e)
                            state = ChatState.ERROR
                            break
                        }
                    }
                    withTimeoutOrNull(pollDelay(failures, INBOX_POLL_MS)) { wakeUp.receive() }
                }
            } finally {
                listener.cancel()
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari nama atau NIM penanya…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Hapus pencarian") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )
        when (state) {
            ChatState.LOADING -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                BouncingDotsLoader(label = "Memuat kotak masuk...")
            }
            ChatState.NEED_LOGIN -> InfoPane(
                modifier = Modifier.weight(1f),
                message = "Sesi login Portal berakhir. Login lagi untuk membaca dan menjawab pertanyaan.",
                primaryLabel = "Login di Portal",
                onPrimary = onOpenPortal,
                secondaryLabel = "Sudah login, muat ulang",
                onSecondary = onRetryLogin
            )
            ChatState.ERROR -> InfoPane(
                modifier = Modifier.weight(1f),
                message = errorText,
                primaryLabel = "Coba Lagi",
                onPrimary = { reloadKey++ }
            )
            ChatState.READY -> {
                val list = threads.orEmpty()
                if (list.isEmpty()) {
                    Text(
                        text = if (query.isBlank()) "Belum ada pertanyaan atau pesan masuk."
                        else "Tidak ada penanya yang cocok dengan \"${query.trim()}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(list, key = { it.id }) { thread ->
                            ThreadRow(thread = thread, onClick = { onOpen(thread) })
                            HorizontalDivider(modifier = Modifier.padding(start = 66.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadRow(thread: PortalThread, onClick: () -> Unit) {
    val unread = thread.unread > 0
    val isQuestion = thread.preview.startsWith(QUESTION_PREFIX.trim())
    val preview = thread.preview.removePrefix(QUESTION_PREFIX.trim()).trim()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialsAvatar(thread.title)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isQuestion) {
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(6.dp), color = EmeraldSoft) {
                        Text(
                            text = "Tanya Ustadz",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (thread.subtitle.isNotBlank()) {
                Text(
                    text = thread.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = (if (thread.lastSenderRole == "admin") "Admin: " else "") + preview,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatListTime(thread.lastMessageAt),
                style = MaterialTheme.typography.labelSmall,
                color = if (unread) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (unread) {
                Spacer(Modifier.size(4.dp))
                Box(
                    modifier = Modifier.widthIn(min = 20.dp).background(EmeraldPrimary, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (thread.unread > 99) "99+" else thread.unread.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
