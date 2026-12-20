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

        // Balasan admin pada percakapan Tanya Ustadz / Pesan portal
        if (remoteMessage.data["type"] == "message") {
            PortalMessageEvents.notifyIncoming()
            if (PortalMessageEvents.chatVisible) return // pesan langsung tampil di layar chat
            NotificationHelper.showNotification(
                context = applicationContext,
                title = title,
                body = body,
                openScreen = NotificationHelper.SCREEN_TANYA_USTADZ,
                notificationId = NotificationHelper.MESSAGE_NOTIFICATION_ID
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
