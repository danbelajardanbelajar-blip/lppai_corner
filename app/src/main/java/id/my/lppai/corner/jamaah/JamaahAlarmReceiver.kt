package id.my.lppai.corner.jamaah

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Dipicu alarm harian (dan saat HP baru menyala / aplikasi diperbarui untuk menjadwal ulang).
 * Saat alarm: cek lokasi, lalu bunyikan panggilan jamaah bila berada di area UNISDA.
 */
class JamaahAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                JamaahReminder.scheduleNext(appContext)
                return
            }
            JamaahReminder.ACTION_ALARM -> Unit
            else -> return
        }

        // Satu hari satu panggilan: tandai selesai dulu, lalu jadwalkan hari aktif berikutnya.
        val alreadyDone = JamaahReminder.alarmDoneToday(appContext)
        JamaahReminder.markAlarmDone(appContext)
        JamaahReminder.scheduleNext(appContext)
        if (alreadyDone || !JamaahReminder.isEnabled(appContext) || !JamaahReminder.isActiveDay()) return
        if (JamaahAttendanceStore.responseFor(appContext) != null) return // sudah menjawab hari ini

        val pending = goAsync()
        locate(appContext) { location ->
            try {
                if (location != null && JamaahReminder.isAtCampus(location)) {
                    JamaahCallNotifier.show(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun locate(context: Context, onResult: (Location?) -> Unit) {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) {
            onResult(null)
            return
        }

        val delivered = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        fun deliver(location: Location?) {
            if (delivered.compareAndSet(false, true)) {
                handler.removeCallbacksAndMessages(null)
                onResult(location)
            }
        }
        handler.postDelayed({ deliver(null) }, LOCATION_TIMEOUT_MS)

        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        try {
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        deliver(location)
                    } else {
                        client.lastLocation
                            .addOnSuccessListener { last ->
                                val fresh = last != null &&
                                    System.currentTimeMillis() - last.time < LAST_LOCATION_MAX_AGE_MS
                                deliver(if (fresh) last else null)
                            }
                            .addOnFailureListener { deliver(null) }
                    }
                }
                .addOnFailureListener { deliver(null) }
        } catch (_: SecurityException) {
            deliver(null)
        }
    }

    private companion object {
        const val LOCATION_TIMEOUT_MS = 25_000L
        const val LAST_LOCATION_MAX_AGE_MS = 20 * 60 * 1000L
    }
}
