package id.my.lppai.corner

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

object NotificationHelper {

    const val CHANNEL_ID = "lppai_notifications"
    const val DEFAULT_TOPIC = "all"
    const val EXTRA_TARGET_URL = "target_url"
    const val EXTRA_OPEN_SCREEN = "open_screen"
    const val SCREEN_TANYA_USTADZ = "tanya_ustadz"
    const val SCREEN_QURAN = "quran"
    const val QURAN_NOTIFICATION_ID = 7002

    const val EXTRA_THREAD_ID = "thread_id"

    /** Satu notifikasi untuk percakapan Tanya Ustadz: balasan baru menggantikan yang lama. */
    const val MESSAGE_NOTIFICATION_ID = 7001

    /** Ustadz/admin: satu notifikasi per penanya, pesan baru dari penanya yang sama menggantikan yang lama. */
    fun adminThreadNotificationId(threadId: Long): Int = 100_000 + (threadId % 1_000_000).toInt()
    private const val PREFS_NAME = "lppai_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"

    /**
     * Create the default high-importance notification channel for Android 8.0+.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val descriptionText = context.getString(R.string.notification_channel_description)
            val channel = NotificationChannel(
                CHANNEL_ID,
                name,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = descriptionText
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Initialize FCM token retrieval and subscribe to the broadcast topic when Firebase is configured.
     */
    fun initFirebaseMessaging(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            return
        }
        val messaging = FirebaseMessaging.getInstance()
        messaging.subscribeToTopic(DEFAULT_TOPIC)
        messaging.token.addOnSuccessListener { token ->
            saveToken(context, token)
        }
    }

    fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getSavedToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
    }

    /**
     * Display a push notification and route taps to MainActivity (optionally opening [targetUrl]).
     */
    fun showNotification(
        context: Context,
        title: String,
        body: String,
        targetUrl: String? = null,
        openScreen: String? = null,
        notificationId: Int? = null,
        threadId: Long = 0,
    ) {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetUrl.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_URL, targetUrl)
            }
            if (!openScreen.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_SCREEN, openScreen)
            }
            if (threadId > 0) {
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        }

        val pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val requestCode = notificationId ?: (System.currentTimeMillis() and 0xFFFFFFF).toInt()
        val pendingIntent = PendingIntent.getActivity(context, requestCode, intent, pendingIntentFlags)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }
}
