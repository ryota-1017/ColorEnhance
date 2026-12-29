package app.colorenhance.oneplus

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlin.math.abs

class LiveNotificationService : NotificationListenerService() {

    private val mirroredIds = HashMap<String, Int>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (!Prefs.getLiveEnabled(this)) return

        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()

        // Exclude media transport sessions (ColorOS Fluid Cloud handles media natively)
        if (n.category == Notification.CATEGORY_TRANSPORT ||
            extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        ) {
            return
        }

        val appLabel = resolveAppLabel(pkg)

        // 1. One-time verification code (OTP) detection
        if (Prefs.getOtpEnabled(this)) {
            val code = OtpExtractor.extract(title, text, bigText, subText)
            if (code != null) {
                if (OtpExtractor.shouldDispatchRecently(code)) {
                    FluidLiveNotifier.postOtp(
                        ctx = this,
                        code = code,
                        sourceAppName = appLabel,
                        sourcePkg = pkg
                    )
                }
                return
            }
        }

        // 2. Ongoing Call / Navigation / Live Progress or Whitelisted App notifications
        val isCallOrNav = Prefs.getCallNavLiveEnabled(this) && (
            n.category == Notification.CATEGORY_CALL ||
                n.category == Notification.CATEGORY_NAVIGATION ||
                (sbn.isOngoing && n.category == Notification.CATEGORY_PROGRESS)
            )
        val isWhitelisted = Prefs.getLivePackages(this).contains(pkg)

        if (!isCallOrNav && !isWhitelisted) return
        val body = bigText.ifBlank { text }
        if (title.isBlank() && body.isBlank()) return

        val notifId = stableNotificationId(sbn.key)
        mirroredIds[sbn.key] = notifId

        val progress = extras?.getInt(Notification.EXTRA_PROGRESS, -1) ?: -1
        val progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, -1) ?: -1
        val indeterminate = extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false

        val chip = when {
            n.category == Notification.CATEGORY_CALL -> "通話中"
            n.category == Notification.CATEGORY_NAVIGATION -> title.ifBlank { appLabel }
            !indeterminate && progress >= 0 && progressMax > 0 ->
                "${(progress * 100L / progressMax).coerceIn(0, 100)}%"
            else -> appLabel
        }

        FluidLiveNotifier.postMirroredLive(
            ctx = this,
            notifId = notifId,
            title = title.ifBlank { appLabel },
            text = body.ifBlank { subText },
            chipText = chip,
            sourceAppName = appLabel,
            sourcePkg = pkg,
            sourceContentIntent = n.contentIntent,
            isOngoingSource = sbn.isOngoing,
            progress = if (indeterminate) -1 else progress,
            progressMax = if (indeterminate) -1 else progressMax
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        val mirroredId = mirroredIds.remove(key) ?: return
        CapsuleOverlayController.clearSuppression(mirroredId)
        FluidLiveNotifier.cancel(this, mirroredId)
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            pkg
        }
    }

    private fun stableNotificationId(key: String): Int {
        return 100_000 + (abs(key.hashCode()) % 700_000)
    }
}
