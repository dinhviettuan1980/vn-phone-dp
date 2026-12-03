package vn.tuandv.phoneintel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.telecom.Call
import android.telecom.CallScreeningService

/**
 * Android calls this for every incoming call from a number that is NOT in
 * Contacts (contacts are never screened by a non-dialer app), before it
 * rings -- only while this app holds the "Caller ID & spam" role.
 */
class CallScreener : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        val settings = Settings(this)
        val raw = details.handle?.schemeSpecificPart.orEmpty()
        val digits = Phones.toDigits84(raw)
        val response = CallResponse.Builder()
        var decision = "Đổ chuông"
        var decided = false

        if (settings.callListEnabled && raw.isNotBlank()) {
            val snapshot = Directory.load(this)
            val label = snapshot?.label(digits)
            when {
                snapshot != null && digits in snapshot.blocked -> {
                    reject(response)
                    decision = "Chặn (số lừa đảo trong danh sách)"
                    decided = true
                }
                label != null && !label.startsWith("⚠️") -> {
                    // A known organisation (bank...) -- let it ring with its name,
                    // even if unknown callers are being silenced/rejected.
                    showCallerLabel(raw, label)
                    decision = "Đổ chuông · $label"
                    decided = true
                }
                label != null -> showCallerLabel(raw, label)
            }
        }

        // Withheld number (raw blank) counts as unknown too.
        if (!decided && (raw.isBlank() || !Contacts.hasNumber(this, raw))) {
            when (settings.unknownCallMode) {
                Settings.UnknownCallMode.RING -> {}
                Settings.UnknownCallMode.SILENCE -> {
                    response.setSilenceCall(true)
                    decision = "Im lặng (số lạ)"
                }
                Settings.UnknownCallMode.REJECT -> {
                    reject(response)
                    decision = "Chặn hẳn (số lạ)"
                }
            }
        }

        settings.recordCall(if (raw.isBlank()) "Số ẩn" else Phones.display(digits), decision)
        respondToCall(details, response.build())
    }

    /** Never rings, no missed-call notification -- but stays in the call log. */
    private fun reject(b: CallResponse.Builder) {
        b.setDisallowCall(true).setRejectCall(true).setSkipNotification(true).setSkipCallLog(false)
    }

    private fun showCallerLabel(number: String, label: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Nhận diện cuộc gọi", NotificationManager.IMPORTANCE_HIGH)
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle("Tra Số VN: $label")
            .setContentText(Phones.display(Phones.toDigits84(number)))
            .setCategory(Notification.CATEGORY_CALL)
            .setTimeoutAfter(60_000)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, n)
    }

    private companion object {
        const val CHANNEL = "caller_id"
        const val NOTIFICATION_ID = 1001
    }
}
