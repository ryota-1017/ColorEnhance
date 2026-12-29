package app.colorenhance.oneplus

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max

/**
 * Renders a Fluid Cloud-inspired 120Hz Dynamic Capsule positioned cleanly below the OnePlus 13T
 * top-center punch-hole camera cutout (never obscured by the lens), with in-place text updates
 * for ongoing notifications so progress updates never flicker.
 */
object CapsuleOverlayController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var currentTitleView: TextView? = null
    private var currentSubView: TextView? = null
    private var currentWm: WindowManager? = null
    private var currentNotifId: Int = -1
    private var autoHideRunnable: Runnable? = null

    // Tracks ongoing notifications manually dismissed by swiping up so 1s progress ticks don't re-pop them
    private val suppressedOngoingIds = HashSet<Int>()

    fun showOtp(
        ctx: Context,
        code: String,
        sourceAppName: String,
        appBitmap: Bitmap?,
        copyIntent: PendingIntent
    ) {
        mainHandler.post {
            suppressedOngoingIds.remove(FluidLiveNotifier.OTP_NOTIFICATION_ID)
            showInternal(
                appCtx = ctx.applicationContext,
                notifId = FluidLiveNotifier.OTP_NOTIFICATION_ID,
                title = OtpExtractor.formatSpaced(code),
                subtitle = "$sourceAppName · 確認コード",
                actionLabel = "コピー",
                appBitmap = appBitmap,
                primaryClick = copyIntent,
                actionClick = copyIntent,
                holdMs = 22_000L,
                isOtp = true
            )
        }
    }

    fun showAlert(
        ctx: Context,
        notifId: Int,
        title: String,
        subtitle: String,
        appBitmap: Bitmap?,
        clickIntent: PendingIntent?,
        holdMs: Long
    ) {
        mainHandler.post {
            if (suppressedOngoingIds.contains(notifId)) return@post
            showInternal(
                appCtx = ctx.applicationContext,
                notifId = notifId,
                title = title,
                subtitle = subtitle,
                actionLabel = if (clickIntent != null) "開く" else null,
                appBitmap = appBitmap,
                primaryClick = clickIntent,
                actionClick = clickIntent,
                holdMs = holdMs,
                isOtp = false
            )
        }
    }

    fun clearSuppression(notifId: Int) {
        mainHandler.post {
            suppressedOngoingIds.remove(notifId)
        }
    }

    fun dismissIfMatching(notifId: Int) {
        mainHandler.post {
            if (currentNotifId == notifId || notifId == -1) {
                removeImmediate()
            }
        }
    }

    private fun showInternal(
        appCtx: Context,
        notifId: Int,
        title: String,
        subtitle: String,
        actionLabel: String?,
        appBitmap: Bitmap?,
        primaryClick: PendingIntent?,
        actionClick: PendingIntent?,
        holdMs: Long,
        isOtp: Boolean
    ) {
        // In-place smooth text update if the exact same ongoing notification is already displayed
        if (currentNotifId == notifId && currentView != null && !isOtp) {
            currentTitleView?.text = title
            currentSubView?.apply {
                text = subtitle
                visibility = if (subtitle.isNotBlank()) View.VISIBLE else View.GONE
            }
            scheduleAutoHide(holdMs)
            return
        }

        val accService = EnhanceAccessibilityService.instance
        val windowCtx: Context
        val windowType: Int
        if (accService != null) {
            windowCtx = accService
            windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Settings.canDrawOverlays(appCtx)) {
            windowCtx = appCtx
            windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            return
        }

        removeImmediate()

        val wm = windowCtx.getSystemService(WindowManager::class.java) ?: return
        val dp = { v: Float ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v,
                windowCtx.resources.displayMetrics
            ).toInt()
        }

        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28f).toFloat()
            setColor(Color.parseColor("#F214161C"))
            setStroke(dp(1f), Color.parseColor("#38FFFFFF"))
        }

        val root = LinearLayout(windowCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            setPadding(dp(12f), dp(9f), dp(12f), dp(9f))
            elevation = dp(10f).toFloat()
        }

        val iconView = ImageView(windowCtx).apply {
            val iconSize = dp(32f)
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = dp(10f)
            }
            if (appBitmap != null) {
                setImageBitmap(appBitmap)
            } else {
                setImageResource(R.drawable.ic_stat_live)
            }
        }
        root.addView(iconView)

        val textCol = LinearLayout(windowCtx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val titleView = TextView(windowCtx).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isOtp) 17f else 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            if (isOtp) letterSpacing = 0.06f
        }
        textCol.addView(titleView)

        val subView = TextView(windowCtx).apply {
            text = subtitle
            setTextColor(Color.parseColor("#B8C0CC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            visibility = if (subtitle.isNotBlank()) View.VISIBLE else View.GONE
        }
        textCol.addView(subView)
        root.addView(textCol)

        if (!actionLabel.isNullOrBlank() && actionClick != null) {
            val btnBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18f).toFloat()
                setColor(if (isOtp) Color.parseColor("#0A66FF") else Color.parseColor("#00A88F"))
            }
            val actionBtn = TextView(windowCtx).apply {
                text = actionLabel
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                background = btnBg
                setPadding(dp(14f), dp(7f), dp(14f), dp(7f))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(10f)
                }
                setOnClickListener {
                    try {
                        actionClick.send()
                    } catch (_: Throwable) {
                    }
                    animateDismiss()
                }
            }
            root.addView(actionBtn)
        }

        var downY = 0f
        var moved = false
        root.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - downY
                    if (abs(dy) > dp(8f)) moved = true
                    if (dy < 0) {
                        v.translationY = dy * 0.6f
                        v.alpha = (1f + dy / dp(70f)).coerceIn(0.2f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = ev.rawY - downY
                    if (dy < -dp(20f)) {
                        if (!isOtp) {
                            suppressedOngoingIds.add(notifId)
                        }
                        FluidLiveNotifier.cancel(appCtx, notifId)
                        animateDismiss()
                    } else {
                        v.animate().translationY(0f).alpha(1f).setDuration(140).start()
                        if (!moved && primaryClick != null) {
                            try {
                                primaryClick.send()
                            } catch (_: Throwable) {
                            }
                            animateDismiss()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val screenWidth = windowCtx.resources.displayMetrics.widthPixels
        val targetWidth = (screenWidth - dp(28f)).coerceAtMost(dp(380f))
        val safeTopY = computeCutoutSafeTopY(windowCtx, wm, dp(Prefs.getCapsuleOffsetDp(appCtx).toFloat()), dp(38f))

        val lp = WindowManager.LayoutParams(
            targetWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = safeTopY
        }

        try {
            root.scaleX = 0.72f
            root.scaleY = 0.72f
            root.alpha = 0f
            wm.addView(root, lp)
            currentView = root
            currentTitleView = titleView
            currentSubView = subView
            currentWm = wm
            currentNotifId = notifId

            root.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(250)
                .setInterpolator(OvershootInterpolator(1.08f))
                .start()

            scheduleAutoHide(holdMs)
        } catch (_: Throwable) {
            currentView = null
            currentTitleView = null
            currentSubView = null
            currentWm = null
            currentNotifId = -1
        }
    }

    private fun computeCutoutSafeTopY(ctx: Context, wm: WindowManager, userOffsetPx: Int, minFallbackPx: Int): Int {
        var insetTop = 0
        try {
            val metrics = wm.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.displayCutout() or WindowInsets.Type.statusBars()
            )
            insetTop = insets.top
        } catch (_: Throwable) {
        }
        if (insetTop <= 0) {
            val resId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) {
                insetTop = ctx.resources.getDimensionPixelSize(resId)
            }
        }
        val base = max(insetTop, minFallbackPx)
        return (base + userOffsetPx).coerceAtLeast(0)
    }

    private fun scheduleAutoHide(holdMs: Long) {
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        val hide = Runnable { animateDismiss() }
        autoHideRunnable = hide
        mainHandler.postDelayed(hide, holdMs)
    }

    private fun animateDismiss() {
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        autoHideRunnable = null
        val v = currentView ?: return
        v.animate()
            .scaleX(0.8f)
            .scaleY(0.8f)
            .alpha(0f)
            .translationY(-30f)
            .setDuration(160)
            .withEndAction { removeImmediate() }
            .start()
    }

    private fun removeImmediate() {
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        autoHideRunnable = null
        val v = currentView
        val wm = currentWm
        currentView = null
        currentTitleView = null
        currentSubView = null
        currentWm = null
        currentNotifId = -1
        if (v != null && wm != null) {
            try {
                wm.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
    }
}
