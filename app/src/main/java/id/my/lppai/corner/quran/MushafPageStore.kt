package id.my.lppai.corner.quran

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Menyimpan satu berkas untuk setiap halaman (atau surah). Berkas diunduh saat pertama kali
 * dibuka, atau sekaligus lewat [downloadAll], lalu dipakai lagi tanpa internet.
 *
 * @param urlsOf alamat halaman, diurutkan dari server utama ke server cadangan.
 * @param isValid memeriksa isi berkas, supaya halaman galat dari server tidak ikut tersimpan.
 */
class MushafPageStore(
    private val directory: String,
    private val extension: String,
    val count: Int = PAGE_COUNT,
    val unit: String = "halaman",
    val totalSizeMb: Int,
    private val urlsOf: (page: Int) -> List<String>,
    private val isValid: (ByteArray) -> Boolean,
) {
    data class DownloadStatus(val saved: Int = 0, val running: Boolean = false, val failed: Boolean = false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val status = MutableStateFlow(DownloadStatus())
    private val locks = ConcurrentHashMap<Int, Mutex>()
    private var job: Job? = null

    /** Nomor unduhan yang berlaku; unduhan lama yang baru selesai berhenti tidak boleh mengubah status. */
    private var runId = 0

    val download: StateFlow<DownloadStatus> = status.asStateFlow()

    /** @throws IOException bila halaman belum tersimpan dan gagal diunduh. */
    suspend fun file(context: Context, page: Int): File = withContext(Dispatchers.IO) {
        locks.getOrPut(page) { Mutex() }.withLock {
            pageFile(context, page).also { if (!it.exists()) fetch(page, it) }
        }
    }

    /** Mengunduh semua halaman yang belum tersimpan; aman dipanggil lagi untuk melanjutkan. */
    @Synchronized
    fun downloadAll(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        val run = ++runId
        status.value = DownloadStatus(savedCount(app), running = true)
        job = scope.launch {
            var failed = false
            try {
                val slots = Semaphore(PARALLEL_DOWNLOADS)
                coroutineScope {
                    (1..count).filterNot { pageFile(app, it).exists() }.forEach { page ->
                        launch {
                            slots.withPermit { retrying { file(app, page) } }
                            updateIfCurrent(run) { it.copy(saved = it.saved + 1) }
                        }
                    }
                }
            } catch (_: IOException) {
                failed = true
            } finally {
                val saved = savedCount(app)
                updateIfCurrent(run) { DownloadStatus(saved, running = false, failed = failed) }
            }
        }
    }

    @Synchronized
    private fun updateIfCurrent(run: Int, change: (DownloadStatus) -> DownloadStatus) {
        if (run == runId) status.update(change)
    }

    /** Gangguan jaringan sesaat pada satu halaman tidak boleh menghentikan seluruh unduhan. */
    private suspend fun retrying(block: suspend () -> Unit) {
        for (waitMs in RETRY_WAITS_MS) {
            try {
                return block()
            } catch (_: IOException) {
                delay(waitMs)
            }
        }
        block()
    }

    @Synchronized
    fun stopDownload() {
        runId++
        job?.cancel()
        status.update { it.copy(running = false) }
    }

    suspend fun refreshSavedCount(context: Context) {
        val saved = withContext(Dispatchers.IO) { savedCount(context) }
        status.update { if (it.running) it else it.copy(saved = saved) }
    }

    private fun savedCount(context: Context): Int = (1..count).count { pageFile(context, it).exists() }

    // Tidak masuk cadangan Google: ukurannya melebihi batas cadangan otomatis
    private fun pageFile(context: Context, page: Int) =
        File(context.applicationContext.noBackupFilesDir, "$directory/p$page.$extension")

    private fun fetch(page: Int, target: File) {
        var lastError: IOException? = null
        for (url in urlsOf(page)) {
            try {
                return fetch(url, page, target)
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("$directory halaman $page tidak punya alamat")
    }

    private fun fetch(url: String, page: Int, target: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 12_000
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("$directory halaman $page: HTTP ${connection.responseCode}")
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            if (!isValid(bytes)) throw IOException("$directory halaman $page rusak")
            target.parentFile?.mkdirs()
            // Tulis ke berkas sementara dulu supaya unduhan yang terputus tidak pernah terpakai
            val partial = File(target.path + ".part")
            partial.writeBytes(bytes)
            if (!partial.renameTo(target)) throw IOException("$directory halaman $page gagal disimpan")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val PAGE_COUNT = 604

        /**
         * Folder berkas mushaf di server LPPAI. Server ini membalas "200 OK" berisi halaman web untuk
         * berkas yang tidak ada, jadi isi setiap berkas harus selalu diperiksa lewat isValid.
         */
        const val LPPAI_SERVER = "https://lppai.quizb.my.id/mushaf/v1"
        private const val PARALLEL_DOWNLOADS = 4
        private val RETRY_WAITS_MS = longArrayOf(1_000, 4_000, 10_000)
    }
}
