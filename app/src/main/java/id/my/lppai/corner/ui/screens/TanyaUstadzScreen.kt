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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.PortalNotLoggedInException
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.CancellationException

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

/** Peran akun portal yang login; menentukan isi tab kedua. */
private enum class UstadzRole { CHECKING, USER, ADMIN, OFFLINE }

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
    var role by remember { mutableStateOf(UstadzRole.CHECKING) }
    var adminUnread by remember { mutableIntStateOf(0) }

    // Kenali peran akun (mahasiswa/dosen atau ustadz/admin) dan daftarkan HP ini untuk notifikasi
    LaunchedEffect(sessionKey) {
        role = UstadzRole.CHECKING
        role = try {
            if (client.connect()) UstadzRole.ADMIN else UstadzRole.USER
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Belum login → tab kedua menampilkan ajakan login. Gangguan jaringan → jangan menebak peran.
            if (e is PortalNotLoggedInException) UstadzRole.USER else UstadzRole.OFFLINE
        }
        NotificationHelper.getSavedToken(context)?.let { token ->
            try {
                client.registerDevice(token)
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
            if (selectedTab == 0 && !isAdmin) {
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
            if (selectedTab == 0) {
                QaArchive(modifier = Modifier.weight(1f))
            } else key(sessionKey) {
                val retry: () -> Unit = { sessionKey++ }
                when (role) {
                    UstadzRole.CHECKING -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                    }
                    UstadzRole.OFFLINE -> InfoPane(
                        modifier = Modifier.weight(1f),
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
                        modifier = Modifier.weight(1f)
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
                        modifier = Modifier.weight(1f)
                    )
                }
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
