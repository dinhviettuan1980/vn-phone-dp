package vn.tuandv.phoneintel

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.provider.Telephony

/**
 * Android gives non-default SMS apps no way to filter messages (unlike iOS's
 * Message Filter Extension). What we CAN do: see the default SMS app's
 * notifications, and for one from an unknown sender, tap its own
 * "Mark as read" action and dismiss it. The message itself stays in the SMS
 * app's inbox -- only the default SMS app can move or delete messages.
 */
class SmsNotificationFilter : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val settings = Settings(this)
        if (!settings.filterUnknownSms) return
        if (!isSmsApp(sbn.packageName)) return

        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 || sbn.isOngoing) return
        if (n.category != null && n.category != Notification.CATEGORY_MESSAGE) return
        if (n.extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)) return

        // For a 1:1 SMS the title is the contact's name, or the raw number /
        // brandname when the sender isn't in Contacts.
        val sender = (n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: n.extras.getCharSequence(Notification.EXTRA_TITLE))?.toString()?.trim()
        if (sender.isNullOrEmpty()) return

        val allow = when {
            !Brandnames.isBrandname(sender) -> Contacts.hasNumber(this, sender)
            Contacts.hasName(this, sender) -> true
            else -> settings.isAllowedBrandname(sender)
        }
        if (allow) {
            if (Brandnames.isBrandname(sender) && !Contacts.hasName(this, sender)) {
                settings.recordSms(sender, "Cho qua (brandname)")
            }
            return
        }

        markAsRead(n)
        cancelNotification(sbn.key)
        settings.recordSms(sender, "Ẩn thông báo + đánh dấu đã đọc")
    }

    /** The default SMS app, or a well-known one (some phones report no default). */
    private fun isSmsApp(pkg: String) = pkg == Telephony.Sms.getDefaultSmsPackage(this) || pkg in KNOWN_SMS_APPS

    private companion object {
        val KNOWN_SMS_APPS = setOf(
            "com.google.android.apps.messaging",  // Google Messages
            "com.samsung.android.messaging",      // Samsung
            "com.android.mms",                    // Xiaomi/MIUI, many AOSP-based
            "com.android.messaging",              // AOSP
            "com.oneplus.mms", "com.coloros.mms", // OnePlus, Oppo/Realme
            "com.vivo.message", "com.huawei.message",
        )
    }

    private fun markAsRead(n: Notification) {
        val action = n.actions?.firstOrNull {
            it.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ
        } ?: return
        runCatching { action.actionIntent.send() }
    }
}
