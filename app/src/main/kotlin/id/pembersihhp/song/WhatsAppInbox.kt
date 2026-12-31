package id.pembersihhp.song

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

data class ChatMessage(val sender: String, val text: String, val time: Long)

/**
 * Pesan dari notifikasi WhatsApp. Hanya di memori: tidak disimpan ke berkas,
 * tidak dikirim ke AI, dan hilang saat aplikasi ditutup sistem.
 */
object WhatsAppInbox {
    private const val LIMIT = 50
    private val messages = ArrayDeque<ChatMessage>()

    @Synchronized
    fun add(message: ChatMessage) {
        // WhatsApp mengirim ulang pesan lama setiap notifikasinya diperbarui.
        if (message in messages) return
        messages.addLast(message)
        if (messages.size > LIMIT) messages.removeFirst()
    }

    @Synchronized
    fun latest(count: Int): List<ChatMessage> = messages.sortedBy { it.time }.takeLast(count)

    @Synchronized
    fun clear() = messages.clear()

    fun isAllowed(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun listenerComponent(context: Context) =
        ComponentName(context, WhatsAppListenerService::class.java)
}

class WhatsAppListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in whatsappPackages) return
        val notification = sbn.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 || sbn.isOngoing) return

        val style = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)
        if (style != null) {
            val group = style.conversationTitle?.toString()
            style.messages.forEach { message ->
                // Pengirim kosong berarti balasan dari pemilik HP sendiri.
                val person = message.person?.name?.toString() ?: return@forEach
                val text = message.text?.toString()?.takeIf { it.isNotBlank() } ?: return@forEach
                val sender = if (group.isNullOrBlank()) person else "$person, $group"
                WhatsAppInbox.add(ChatMessage(sender, text, message.timestamp))
            }
        } else {
            val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            if (!title.isNullOrBlank() && !text.isNullOrBlank()) {
                WhatsAppInbox.add(ChatMessage(title, text, sbn.postTime))
            }
        }
    }

    override fun onListenerDisconnected() = WhatsAppInbox.clear()

    private companion object {
        val whatsappPackages = setOf("com.whatsapp", "com.whatsapp.w4b")
    }
}