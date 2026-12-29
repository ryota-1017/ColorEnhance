package app.colorenhance.oneplus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Parses incoming SMS directly on-device when RECEIVE_SMS is granted,
 * bypassing Android 15-17 sensitive notification redaction without needing Shizuku.
 */
class SmsOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs.getLiveEnabled(context) || !Prefs.getOtpEnabled(context) || !Prefs.getSmsDirectEnabled(context)) {
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val fullBody = buildString {
            for (msg in messages) {
                msg?.displayMessageBody?.let { append(it) }
            }
        }
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: "SMS"
        val code = OtpExtractor.extract(fullBody) ?: return
        if (!OtpExtractor.shouldDispatchRecently(code)) return

        FluidLiveNotifier.postOtp(
            ctx = context,
            code = code,
            sourceAppName = "SMS ($sender)",
            sourcePkg = Telephony.Sms.getDefaultSmsPackage(context)
        )
    }
}
