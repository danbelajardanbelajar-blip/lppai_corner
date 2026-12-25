package id.my.lppai.corner.jamaah

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Menerima jawaban dari tombol notifikasi panggilan jamaah. */
class JamaahResponseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val response = intent.getStringExtra(EXTRA_RESPONSE)
            ?.let { runCatching { JamaahResponse.valueOf(it) }.getOrNull() } ?: return
        respond(context, response)
    }

    companion object {
        private const val ACTION = "id.my.lppai.corner.jamaah.RESPONSE"
        private const val EXTRA_RESPONSE = "response"

        fun respond(context: Context, response: JamaahResponse) {
            JamaahAttendanceStore.record(context, response)
            JamaahCallNotifier.dismiss(context)
            Toast.makeText(
                context,
                if (response == JamaahResponse.HADIR) "Kehadiran jamaah Dzuhur dicatat. Jazakumullah khairan."
                else "Tercatat tidak hadir jamaah Dzuhur hari ini.",
                Toast.LENGTH_SHORT
            ).show()
        }

        fun pendingIntent(context: Context, response: JamaahResponse): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                if (response == JamaahResponse.HADIR) 4511 else 4512,
                Intent(context, JamaahResponseReceiver::class.java)
                    .setAction(ACTION)
                    .putExtra(EXTRA_RESPONSE, response.name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
