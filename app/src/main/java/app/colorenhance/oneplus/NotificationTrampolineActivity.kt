package app.colorenhance.oneplus

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle

/**
 * Transparent user-initiated activity trampoline so tapping a Fluid Cloud capsule
 * launches the source notification's PendingIntent cleanly under Android 15-17 BAL rules.
 */
class NotificationTrampolineActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val notifId = intent?.getIntExtra(EXTRA_NOTIF_ID, -1) ?: -1
        val target = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_TARGET_PI, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_TARGET_PI)
        }
        val fallbackPkg = intent?.getStringExtra(EXTRA_FALLBACK_PKG)

        var launched = false
        if (target != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val opts = ActivityOptions.makeBasic().apply {
                        setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        )
                    }
                    target.send(this, 0, null, null, null, null, opts.toBundle())
                } else {
                    target.send()
                }
                launched = true
            } catch (_: Throwable) {
            }
        }
        if (!launched && !fallbackPkg.isNullOrBlank()) {
            val launch = packageManager.getLaunchIntentForPackage(fallbackPkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(launch)
                } catch (_: Throwable) {
                }
            }
        }
        if (notifId > 0) {
            FluidLiveNotifier.cancel(this, notifId)
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val EXTRA_NOTIF_ID = "extra_notif_id"
        private const val EXTRA_TARGET_PI = "extra_target_pi"
        private const val EXTRA_FALLBACK_PKG = "extra_fallback_pkg"

        fun buildPendingIntent(
            ctx: Context,
            notifId: Int,
            targetPi: PendingIntent,
            fallbackPkg: String
        ): PendingIntent {
            val i = Intent(ctx, NotificationTrampolineActivity::class.java).apply {
                putExtra(EXTRA_NOTIF_ID, notifId)
                putExtra(EXTRA_TARGET_PI, targetPi)
                putExtra(EXTRA_FALLBACK_PKG, fallbackPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                ctx,
                notifId,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
