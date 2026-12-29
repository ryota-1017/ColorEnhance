package app.colorenhance.oneplus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * Posts Android 16 / 17 Promoted Ongoing notifications (Live Updates) mapped to ColorOS 17 Fluid Cloud,
 * plus synchronizes with CapsuleOverlayController for guaranteed camera-cutout capsule rendering.
 */
object FluidLiveNotifier {
    const val CHANNEL_LIVE = "color_enhance_fluid_live"
    const val CHANNEL_OTP = "color_enhance_fluid_otp"
    const val OTP_NOTIFICATION_ID = 910001
    private const val OTP_AUTO_DISMISS_MS = 90_000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var otpDismissRunnable: Runnable? = null

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_LIVE) == null) {
            val liveCh = NotificationChannel(
                CHANNEL_LIVE,
                "流体雲・ライブ通知",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "選択したアプリや通話・ナビのライブ通知を流体雲カプセルに表示します"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(liveCh)
        }
        if (nm.getNotificationChannel(CHANNEL_OTP) == null) {
            val otpCh = NotificationChannel(
                CHANNEL_OTP,
                "確認コード（ワンタップコピー）",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "届いた確認コードを大きく表示してワンタップでコピーできるようにします"
                setShowBadge(false)
            }
            nm.createNotificationChannel(otpCh)
        }
    }

    fun postOtp(ctx: Context, code: String, sourceAppName: String, sourcePkg: String?) {
        ensureChannels(ctx)
        val spaced = OtpExtractor.formatSpaced(code)
        val copyIntent = Intent(ctx, CodeCopyReceiver::class.java).apply {
            action = CodeCopyReceiver.ACTION_COPY_CODE
            putExtra(CodeCopyReceiver.EXTRA_CODE, code)
            putExtra(CodeCopyReceiver.EXTRA_NOTIF_ID, OTP_NOTIFICATION_ID)
        }
        val copyPi = PendingIntent.getBroadcast(
            ctx,
            OTP_NOTIFICATION_ID,
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(ctx, CodeCopyReceiver::class.java).apply {
            action = CodeCopyReceiver.ACTION_DISMISS_ONLY
            putExtra(CodeCopyReceiver.EXTRA_NOTIF_ID, OTP_NOTIFICATION_ID)
        }
        val dismissPi = PendingIntent.getBroadcast(
            ctx,
            OTP_NOTIFICATION_ID + 1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val appBitmap = loadAppIconBitmap(ctx, sourcePkg)
        val copyAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_stat_live),
            "コードをコピー ($code)",
            copyPi
        ).build()
        val closeAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_stat_live),
            "閉じる",
            dismissPi
        ).build()

        val extras = Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
        }

        val builder = Notification.Builder(ctx, CHANNEL_OTP)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle("確認コード: $spaced")
            .setContentText("$sourceAppName · タップですぐにコピー")
            .setSubText(sourceAppName)
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(copyPi)
            .setDeleteIntent(dismissPi)
            .setColor(0xFF0A66FF.toInt())
            .addExtras(extras)
            .addAction(copyAction)
            .addAction(closeAction)

        if (appBitmap != null) {
            builder.setLargeIcon(appBitmap)
        }

        applyApi36PromotedOngoing(builder, code)

        try {
            ctx.getSystemService(NotificationManager::class.java)
                ?.notify(OTP_NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not yet granted
        }

        if (Prefs.getCapsuleOverlayEnabled(ctx)) {
            CapsuleOverlayController.showOtp(ctx, code, sourceAppName, appBitmap, copyPi)
        }

        otpDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { cancel(ctx, OTP_NOTIFICATION_ID) }
        otpDismissRunnable = r
        mainHandler.postDelayed(r, OTP_AUTO_DISMISS_MS)
    }

    fun postMirroredLive(
        ctx: Context,
        notifId: Int,
        title: String,
        text: String,
        chipText: String,
        sourceAppName: String,
        sourcePkg: String,
        sourceContentIntent: PendingIntent?,
        isOngoingSource: Boolean,
        progress: Int = -1,
        progressMax: Int = -1
    ) {
        ensureChannels(ctx)
        val appBitmap = loadAppIconBitmap(ctx, sourcePkg)

        val clickPi = if (sourceContentIntent != null) {
            NotificationTrampolineActivity.buildPendingIntent(ctx, notifId, sourceContentIntent, sourcePkg)
        } else {
            val launch = ctx.packageManager.getLaunchIntentForPackage(sourcePkg)
            if (launch != null) {
                PendingIntent.getActivity(
                    ctx,
                    notifId,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else null
        }

        val dismissIntent = Intent(ctx, CodeCopyReceiver::class.java).apply {
            action = CodeCopyReceiver.ACTION_DISMISS_ONLY
            putExtra(CodeCopyReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val dismissPi = PendingIntent.getBroadcast(
            ctx,
            notifId + 50000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extras = Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
        }

        val builder = Notification.Builder(ctx, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle(title.ifBlank { sourceAppName })
            .setContentText(text)
            .setSubText(sourceAppName)
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setColor(0xFF00A88F.toInt())
            .addExtras(extras)
            .setDeleteIntent(dismissPi)

        if (clickPi != null) {
            builder.setContentIntent(clickPi)
        }
        if (appBitmap != null) {
            builder.setLargeIcon(appBitmap)
        }
        if (progress >= 0 && progressMax > 0) {
            builder.setProgress(progressMax, progress.coerceAtMost(progressMax), false)
        }

        val closeAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_stat_live),
            "閉じる",
            dismissPi
        ).build()
        builder.addAction(closeAction)

        applyApi36PromotedOngoing(builder, chipText.take(12))

        try {
            ctx.getSystemService(NotificationManager::class.java)
                ?.notify(notifId, builder.build())
        } catch (_: SecurityException) {
        }

        if (Prefs.getCapsuleOverlayEnabled(ctx)) {
            CapsuleOverlayController.showAlert(
                ctx = ctx,
                notifId = notifId,
                title = title.ifBlank { sourceAppName },
                subtitle = text,
                appBitmap = appBitmap,
                clickIntent = clickPi,
                holdMs = if (isOngoingSource) 8_500L else 5_500L
            )
        }
    }

    fun cancel(ctx: Context, notifId: Int) {
        try {
            ctx.getSystemService(NotificationManager::class.java)?.cancel(notifId)
        } catch (_: Throwable) {
        }
        CapsuleOverlayController.dismissIfMatching(notifId)
    }

    private fun applyApi36PromotedOngoing(builder: Notification.Builder, shortChip: String) {
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                val mPromote = Notification.Builder::class.java.getMethod(
                    "setRequestPromotedOngoing",
                    Boolean::class.javaPrimitiveType
                )
                mPromote.invoke(builder, true)
            } catch (_: Throwable) {
            }
            if (shortChip.isNotBlank()) {
                try {
                    val mShort = Notification.Builder::class.java.getMethod(
                        "setShortCriticalText",
                        String::class.java
                    )
                    mShort.invoke(builder, shortChip)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun loadAppIconBitmap(ctx: Context, pkg: String?): Bitmap? {
        if (pkg.isNullOrBlank()) return null
        return try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            val size = 96
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            d.setBounds(0, 0, size, size)
            d.draw(canvas)
            bmp
        } catch (_: Throwable) {
            null
        }
    }
}
