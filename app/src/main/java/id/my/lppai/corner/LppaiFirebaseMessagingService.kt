package id.my.lppai.corner

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class LppaiFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationHelper.saveToken(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["message"]
            ?: return
        val targetUrl = remoteMessage.data["url"]

        // Pesan portal: "message" = balasan admin untuk pengguna, "admin_message" = pertanyaan/pesan untuk ustadz/admin
        val type = remoteMessage.data["type"]
        if (type == "message" || type == "admin_message") {
            val threadId = remoteMessage.data["thread_id"]?.toLongOrNull() ?: 0
            PortalMessageEvents.notifyIncoming()
            // Percakapan itu sedang terbuka di layar: pesan langsung tampil, notifikasi tidak perlu
            if (threadId > 0 && PortalMessageEvents.visibleThreadId == threadId) return
            val forAdmin = type == "admin_message"
            NotificationHelper.showNotification(
                context = applicationContext,
                title = title,
                body = body,
                openScreen = NotificationHelper.SCREEN_TANYA_USTADZ,
                notificationId = if (forAdmin && threadId > 0) NotificationHelper.adminThreadNotificationId(threadId)
                else NotificationHelper.MESSAGE_NOTIFICATION_ID,
                threadId = if (forAdmin) threadId else 0
            )
            return
        }

        NotificationHelper.showNotification(
            context = applicationContext,
            title = title,
            body = body,
            targetUrl = targetUrl
        )
    }
}
