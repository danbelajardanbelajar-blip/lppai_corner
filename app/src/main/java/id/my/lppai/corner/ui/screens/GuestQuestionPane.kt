package id.my.lppai.corner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.my.lppai.corner.GuestMessageClient
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalMessageClient
import id.my.lppai.corner.theme.EmeraldPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Tanya Ustadz untuk pengguna yang belum login portal: isi nama sekali, lalu langsung bertanya.
 * Bila nanti login portal, menu ini otomatis memakai identitas akun portal.
 */
@Composable
internal fun GuestQuestionPane(
    client: GuestMessageClient,
    onOpenPortal: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingName by remember { mutableStateOf(!client.isRegistered) }
    var chatKey by remember { mutableIntStateOf(0) }

    if (editingName) {
        GuestNameForm(
            client = client,
            onDone = {
                editingName = false
                chatKey++
            },
            onCancel = if (client.isRegistered) ({ editingName = false }) else null,
            onOpenPortal = onOpenPortal,
            modifier = modifier
        )
    } else {
        androidx.compose.runtime.key(chatKey) {
            PortalChatPane(
                client = client,
                threadId = 0,
                adminView = false,
                onOpenPortal = onOpenPortal,
                onRetryLogin = onRestart,
                emptyText = "Tulis pertanyaan seputar ibadah, Al-Qur'an, akademik, atau muamalah. " +
                    "Ustadz/Admin LPPAI akan menjawab di sini.",
                placeholder = "Tulis pertanyaan…",
                sendPrefix = QUESTION_PREFIX,
                maxLength = PortalMessageClient.MAX_LENGTH - QUESTION_PREFIX.length,
                loginMessage = "Identitas penanya tidak ditemukan di server. Isi nama Anda lagi untuk melanjutkan.",
                loginPrimaryLabel = "Isi Nama",
                loginSecondaryLabel = null,
                onLoginPrimary = { editingName = true },
                header = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EmeraldPrimary.copy(alpha = 0.08f))
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bertanya sebagai ${client.name ?: "Tamu"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { editingName = true }) {
                            Text("Ganti nama", color = EmeraldPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = onOpenPortal) {
                            Text("Login portal", color = EmeraldPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                modifier = modifier
            )
        }
    }
}

@Composable
private fun GuestNameForm(
    client: GuestMessageClient,
    onDone: () -> Unit,
    onCancel: (() -> Unit)?,
    onOpenPortal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(client.name.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val valid = name.trim().length >= 2

    fun submit() {
        if (!valid || saving) return
        saving = true
        error = null
        scope.launch {
            try {
                client.register(name)
                NotificationHelper.getSavedToken(context)?.let { token ->
                    runCatching { client.registerDevice(token) }
                }
                onDone()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = chatErrorText(e)
            } finally {
                saving = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (onCancel != null) "Ganti nama penanya" else "Siapa nama Anda?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tidak perlu login. Cukup isi nama agar ustadz tahu siapa yang bertanya. " +
                "Jawaban akan muncul di sini dan sebagai notifikasi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = { Text("Nama") },
            singleLine = true,
            enabled = !saving,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = ::submit,
            enabled = valid && !saving,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (saving) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Text(if (onCancel != null) "Simpan" else "Mulai Bertanya", fontWeight = FontWeight.Bold)
            }
        }
        if (onCancel != null) {
            TextButton(onClick = onCancel) { Text("Batal", color = EmeraldPrimary) }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Punya akun Portal LPPAI? Login agar pertanyaan tercatat di akun Anda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onOpenPortal) { Text("Login di Portal", color = EmeraldPrimary) }
    }
}
