package id.my.lppai.corner.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.GuestMessageClient
import id.my.lppai.corner.LastChatSession
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.theme.EmeraldPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Peran akun portal yang login; menentukan isi tab kedua. */
private enum class UstadzRole { CHECKING, USER, ADMIN, GUEST, OFFLINE }

@Composable
fun TanyaUstadzScreen(
    onOpenPortal: () -> Unit,
    modifier: Modifier = Modifier,
    openChatRequest: Int = 0,
    openThreadId: Long = 0,
    onOpenRequestHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var sessionKey by remember { mutableIntStateOf(0) }
    // Klien baru tiap sesi dicek ulang (mis. setelah login/ganti akun di tab Portal)
    val client = remember(sessionKey) { PortalMessageClient() }
    val guestClient = remember(sessionKey) { GuestMessageClient(context) }
    var role by remember { mutableStateOf(UstadzRole.CHECKING) }
    var adminUnread by remember { mutableIntStateOf(0) }
    var readingAnswer by remember { mutableStateOf(false) }

    // Kenali peran akun (mahasiswa/dosen atau ustadz/admin) dan daftarkan HP ini untuk notifikasi
    LaunchedEffect(sessionKey) {
        role = UstadzRole.CHECKING
        val startedAt = System.currentTimeMillis()
        val resolved = try {
            if (client.connect()) UstadzRole.ADMIN else UstadzRole.USER
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Belum login portal → bertanya sebagai tamu (cukup nama). Gangguan jaringan → jangan menebak peran.
            if (e is PortalNotLoggedInException) UstadzRole.GUEST
            else when (val last = LastChatSession.forOffline(context)) {
                // Sesi terakhir masih sama: tampilkan riwayat tersimpan, chat tersambung lagi sendiri saat online
                is LastChatSession.User -> {
                    client.assumeAccount(last.userId)
                    UstadzRole.USER
                }
                LastChatSession.Guest -> if (guestClient.isRegistered) UstadzRole.GUEST else UstadzRole.OFFLINE
                null -> UstadzRole.OFFLINE
            }
        }
        when (resolved) {
            UstadzRole.USER -> LastChatSession.save(context, LastChatSession.User(client.userId))
            UstadzRole.GUEST -> LastChatSession.save(context, LastChatSession.Guest)
            UstadzRole.ADMIN -> LastChatSession.save(context, null)
            else -> Unit
        }
        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 420L) delay(420L - elapsed)
        role = resolved
        NotificationHelper.getSavedToken(context)?.let { token ->
            try {
                when (role) {
                    UstadzRole.GUEST -> if (guestClient.isRegistered) guestClient.registerDevice(token)
                    UstadzRole.USER, UstadzRole.ADMIN -> client.registerDevice(token)
                    else -> Unit
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e // gagal daftar tidak mengganggu menu
            }
        }
    }

    // Notifikasi diketuk → langsung ke percakapan. Permintaan dianggap selesai setelah dijalankan agar
    // tidak terbuka lagi saat menu ini dibuka kembali. Ustadz: diselesaikan kotak masuk setelah membuka percakapan.
    LaunchedEffect(openChatRequest, role) {
        if (openChatRequest <= 0 || role == UstadzRole.CHECKING) return@LaunchedEffect
        selectedTab = 1
        if (role != UstadzRole.ADMIN || openThreadId <= 0) onOpenRequestHandled()
    }

    val isAdmin = role == UstadzRole.ADMIN
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab == 0 && !isAdmin && !readingAnswer) {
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
                    text = if (isAdmin) "Masuk sebagai ustadz/admin: baca dan jawab pertanyaan jamaah"
                    else "Konsultasi keagamaan & arsip tanya jawab LPPAI UNISDA",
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
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        if (isAdmin && adminUnread > 0) {
                            BadgedBox(badge = { Badge { Text(if (adminUnread > 99) "99+" else adminUnread.toString()) } }) {
                                Text("Kotak Masuk")
                            }
                        } else {
                            Text(if (isAdmin) "Kotak Masuk" else "Pertanyaan Saya")
                        }
                    }
                )
            }
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) {
                        if (forward) it else -it
                    } + fadeIn(tween(240))
                    val exit = slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) {
                        if (forward) -it / 3 else it / 3
                    } + fadeOut(tween(240))
                    enter togetherWith exit
                },
                modifier = Modifier.weight(1f),
                label = "ustadzTabTransition"
            ) { tabIdx ->
            if (tabIdx == 0) {
                MaktabQaArchive(modifier = Modifier.fillMaxSize(), onReadingChange = { readingAnswer = it })
            } else key(sessionKey) {
                val retry: () -> Unit = { sessionKey++ }
                when (role) {
                    UstadzRole.CHECKING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BouncingDotsLoader(label = "Menghubungkan ke LPPAI...")
                    }
                    UstadzRole.OFFLINE -> InfoPane(
                        modifier = Modifier.fillMaxSize(),
                        message = "Tidak dapat terhubung ke Portal LPPAI. Periksa koneksi internet Anda.",
                        primaryLabel = "Coba Lagi",
                        onPrimary = retry
                    )
                    UstadzRole.ADMIN -> UstadzInbox(
                        client = client,
                        onOpenPortal = onOpenPortal,
                        onRetryLogin = retry,
                        onUnreadChange = { adminUnread = it },
                        openThreadRequest = openChatRequest,
                        openThreadId = openThreadId,
                        onOpenRequestHandled = onOpenRequestHandled,
                        modifier = Modifier.fillMaxSize()
                    )
                    UstadzRole.GUEST -> GuestQuestionPane(
                        client = guestClient,
                        onOpenPortal = onOpenPortal,
                        onRestart = retry,
                        modifier = Modifier.fillMaxSize()
                    )
                    UstadzRole.USER -> PortalChatPane(
                        client = client,
                        threadId = 0,
                        adminView = false,
                        onOpenPortal = onOpenPortal,
                        onRetryLogin = retry,
                        emptyText = "Tulis pertanyaan seputar ibadah, Al-Qur'an, akademik, atau muamalah. " +
                            "Ustadz/Admin LPPAI akan menjawab di sini. Percakapan ini sama dengan menu Pesan di Portal.",
                        placeholder = "Tulis pertanyaan…",
                        sendPrefix = QUESTION_PREFIX,
                        maxLength = PortalMessageClient.MAX_LENGTH - QUESTION_PREFIX.length,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            }
        }
    }
}

