package app.colorenhance.oneplus

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import kotlin.math.abs

/**
 * Event-driven AccessibilityService for OnePlus 13T (ColorOS 17):
 * 1) Bottom gesture bar long-press -> Circle to Search (passes upward swipe to Home / Recents)
 * 2) Power long-press Breeno (小布助手) intercept (both Activity & floating overlay window) -> instant dismiss & launch Gemini
 * 3) Optional Volume-Up double-press -> launch Gemini & restore volume
 * 4) ColorOS stock launcher left-edge right-swipe -> slide in Google Discover (paused when notification shade is expanded)
 */
class EnhanceAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var bottomBarView: View? = null
    private var bottomBarParams: WindowManager.LayoutParams? = null
    private var leftEdgeView: View? = null
    private var leftEdgeParams: WindowManager.LayoutParams? = null

    private var currentForegroundPkg: String = ""
    private var resolvedHomePkg: String = "com.android.launcher"
    private var systemShadeExpanded: Boolean = false
    private var lastBreenoRedirectMs: Long = 0L

    // Volume-Up double press tracking
    private var lastVolUpDownMs: Long = 0L
    private var savedMusicVolume: Int = -1

    private val prefsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshDefaultHomePkg()
            syncOverlays()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            syncOverlays()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WindowManager::class.java)
        refreshDefaultHomePkg()
        seedCurrentForegroundPackage()

        val prefFilter = IntentFilter(Prefs.ACTION_PREFS_CHANGED)
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(prefsReceiver, prefFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(screenReceiver, screenFilter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(prefsReceiver, prefFilter)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, screenFilter)
        }

        syncOverlays()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncOverlays()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return

        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString().orEmpty()
            if (pkg.isNotEmpty() && pkg != packageName) {
                if (Prefs.getBreenoToGemini(this) && BREENO_PACKAGES.contains(pkg)) {
                    interceptBreenoAndLaunchGemini()
                    return
                }
                if (pkg != "com.android.systemui") {
                    currentForegroundPkg = pkg
                }
            }
        }

        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            inspectInteractiveWindows()
            updateLeftEdgeVisibility()
        }
    }

    private fun inspectInteractiveWindows() {
        val winList = try {
            windows
        } catch (_: Throwable) {
            null
        } ?: return

        var shadeOpen = false
        var topAppPkg: String? = null
        val screenH = resources.displayMetrics.heightPixels
        val bounds = Rect()

        for (w in winList) {
            val root = try {
                w.root
            } catch (_: Throwable) {
                null
            }
            val pkg = root?.packageName?.toString()
            try {
                w.getBoundsInScreen(bounds)
            } catch (_: Throwable) {
            }

            if (pkg != null) {
                // Detect Breeno even when opened as a floating non-activity overlay panel
                if (Prefs.getBreenoToGemini(this) && BREENO_PACKAGES.contains(pkg)) {
                    interceptBreenoAndLaunchGemini()
                    return
                }

                if (pkg == "com.android.systemui" &&
                    w.type == AccessibilityWindowInfo.TYPE_SYSTEM &&
                    bounds.height() > screenH / 2
                ) {
                    shadeOpen = true
                }

                if (topAppPkg == null &&
                    w.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                    pkg != packageName &&
                    pkg != "com.android.systemui"
                ) {
                    topAppPkg = pkg
                }
            }
        }

        systemShadeExpanded = shadeOpen
        if (!topAppPkg.isNullOrBlank()) {
            currentForegroundPkg = topAppPkg
        }
    }

    private fun interceptBreenoAndLaunchGemini() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBreenoRedirectMs <= 1_400L) return
        lastBreenoRedirectMs = now

        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({
            GeminiLauncher.launch(this@EnhanceAccessibilityService)
        }, 75L)
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null || !Prefs.getVolDoubleGemini(this)) return false
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP) return false
        if (isLocked()) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val now = SystemClock.elapsedRealtime()
            val am = getSystemService(AudioManager::class.java)
            if (now - lastVolUpDownMs in 45L..340L) {
                lastVolUpDownMs = 0L
                val restoreVol = savedMusicVolume
                handler.postDelayed({
                    if (restoreVol >= 0) {
                        try {
                            am?.setStreamVolume(AudioManager.STREAM_MUSIC, restoreVol, 0)
                        } catch (_: Throwable) {
                        }
                    }
                    vibrateTick()
                    GeminiLauncher.launch(this@EnhanceAccessibilityService)
                }, 50L)
                return true
            } else {
                lastVolUpDownMs = now
                savedMusicVolume = try {
                    am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
                } catch (_: Throwable) {
                    -1
                }
            }
        }
        return false
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        try {
            unregisterReceiver(prefsReceiver)
        } catch (_: Throwable) {
        }
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Throwable) {
        }
        removeBottomBar()
        removeLeftEdge()
        super.onDestroy()
    }

    private fun refreshDefaultHomePkg() {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val ri = packageManager.resolveActivity(homeIntent, 0)
            val pkg = ri?.activityInfo?.packageName
            if (!pkg.isNullOrBlank() && pkg != "android") {
                resolvedHomePkg = pkg
            }
        } catch (_: Throwable) {
        }
    }

    private fun seedCurrentForegroundPackage() {
        try {
            val activePkg = rootInActiveWindow?.packageName?.toString()
            if (!activePkg.isNullOrBlank() && activePkg != packageName) {
                currentForegroundPkg = activePkg
            } else {
                currentForegroundPkg = resolvedHomePkg
            }
        } catch (_: Throwable) {
            currentForegroundPkg = resolvedHomePkg
        }
    }

    private fun isPortrait(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    private fun isLocked(): Boolean =
        try {
            getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        } catch (_: Throwable) {
            false
        }

    private fun isHomeLauncherForeground(): Boolean =
        currentForegroundPkg == resolvedHomePkg || LAUNCHER_PACKAGES.contains(currentForegroundPkg)

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    fun syncOverlays() {
        handler.post {
            if (Prefs.getCircleEnabled(this) && isPortrait() && !isLocked()) {
                ensureBottomBar()
            } else {
                removeBottomBar()
            }

            if (Prefs.getDiscoverSwipe(this) && isPortrait() && !isLocked()) {
                ensureLeftEdge()
                updateLeftEdgeVisibility()
            } else {
                removeLeftEdge()
            }
        }
    }

    private fun ensureBottomBar() {
        val manager = wm ?: return
        val screenW = resources.displayMetrics.widthPixels
        val widthPct = Prefs.getCircleWidthPct(this)
        val barW = (screenW * widthPct / 100).coerceAtLeast(dp(80f))
        val barH = dp(18f)
        val zone = Prefs.getCircleZone(this)

        val gravity = when (zone) {
            1 -> Gravity.BOTTOM or Gravity.END
            2 -> Gravity.BOTTOM or Gravity.START
            else -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        val xOffset = if (zone == 0) 0 else dp(28f)

        val lp = WindowManager.LayoutParams(
            barW,
            barH,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            this.x = xOffset
            this.y = 0
        }

        val existing = bottomBarView
        if (existing != null) {
            bottomBarParams = lp
            try {
                manager.updateViewLayout(existing, lp)
                return
            } catch (_: Throwable) {
                removeBottomBar()
            }
        }

        val view = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }

        var downX = 0f
        var downY = 0f
        var downTime = 0L
        var triggeredCircle = false
        var triggeredNav = false
        val slop = dp(14f).toFloat()
        val swipeUpThreshold = dp(22f).toFloat()

        val longPressTask = Runnable {
            if (!triggeredNav && !isLocked()) {
                triggeredCircle = true
                vibrateTick()
                CircleToSearchTrigger.launchRelay(this@EnhanceAccessibilityService)
            }
        }

        val recentsHoldTask = Runnable {
            if (triggeredNav) {
                vibrateTick()
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            }
        }

        view.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    downTime = SystemClock.uptimeMillis()
                    triggeredCircle = false
                    triggeredNav = false
                    handler.removeCallbacks(longPressTask)
                    handler.removeCallbacks(recentsHoldTask)
                    handler.postDelayed(
                        longPressTask,
                        Prefs.getCircleHoldMs(this@EnhanceAccessibilityService).toLong()
                    )
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!triggeredCircle && !triggeredNav && (abs(dx) > slop || abs(dy) > slop)) {
                        handler.removeCallbacks(longPressTask)
                        if (dy < -swipeUpThreshold && abs(dy) > abs(dx)) {
                            triggeredNav = true
                            handler.postDelayed(recentsHoldTask, 230L)
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressTask)
                    handler.removeCallbacks(recentsHoldTask)
                    val elapsed = SystemClock.uptimeMillis() - downTime
                    val dy = ev.rawY - downY
                    val dx = ev.rawX - downX
                    if (!triggeredCircle) {
                        if (dy < -swipeUpThreshold && abs(dy) > abs(dx)) {
                            if (elapsed < 250L) {
                                performGlobalAction(GLOBAL_ACTION_HOME)
                            }
                        } else if (abs(dx) < slop && abs(dy) < slop && elapsed < 220L) {
                            temporarilyPassThroughBottomBar()
                        }
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressTask)
                    handler.removeCallbacks(recentsHoldTask)
                    true
                }

                else -> false
            }
        }

        try {
            manager.addView(view, lp)
            bottomBarView = view
            bottomBarParams = lp
        } catch (_: Throwable) {
        }
    }

    private fun temporarilyPassThroughBottomBar() {
        val manager = wm ?: return
        val v = bottomBarView ?: return
        val lp = bottomBarParams ?: return
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        try {
            manager.updateViewLayout(v, lp)
        } catch (_: Throwable) {
            return
        }
        handler.postDelayed({
            val curV = bottomBarView ?: return@postDelayed
            val curLp = bottomBarParams ?: return@postDelayed
            curLp.flags = curLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            try {
                manager.updateViewLayout(curV, curLp)
            } catch (_: Throwable) {
            }
        }, 450L)
    }

    private fun removeBottomBar() {
        val v = bottomBarView
        bottomBarView = null
        bottomBarParams = null
        if (v != null) {
            try {
                wm?.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
    }

    private fun ensureLeftEdge() {
        val manager = wm ?: return
        val screenH = resources.displayMetrics.heightPixels
        val edgeW = dp(Prefs.getDiscoverEdgeDp(this).toFloat())
        val edgeH = (screenH * 0.56f).toInt().coerceAtLeast(dp(240f))

        val lp = WindowManager.LayoutParams(
            edgeW,
            edgeH,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }

        val existing = leftEdgeView
        if (existing != null) {
            leftEdgeParams = lp
            try {
                manager.updateViewLayout(existing, lp)
                return
            } catch (_: Throwable) {
                removeLeftEdge()
            }
        }

        val view = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            visibility = if (isHomeLauncherForeground() && !systemShadeExpanded) View.VISIBLE else View.GONE
        }

        var downX = 0f
        var downY = 0f
        var launched = false
        val triggerDx = dp(38f).toFloat()

        view.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    launched = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!launched) {
                        val dx = ev.rawX - downX
                        val dy = ev.rawY - downY
                        if (dx > triggerDx && dx > abs(dy) * 1.25f) {
                            launched = true
                            vibrateTick()
                            DiscoverLauncher.launchWithLeftSlide(this@EnhanceAccessibilityService)
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }

        try {
            manager.addView(view, lp)
            leftEdgeView = view
            leftEdgeParams = lp
        } catch (_: Throwable) {
        }
    }

    private fun updateLeftEdgeVisibility() {
        val v = leftEdgeView ?: return
        val shouldShow = Prefs.getDiscoverSwipe(this) &&
            isPortrait() &&
            !isLocked() &&
            !systemShadeExpanded &&
            isHomeLauncherForeground()
        v.visibility = if (shouldShow) View.VISIBLE else View.GONE
    }

    private fun removeLeftEdge() {
        val v = leftEdgeView
        leftEdgeView = null
        leftEdgeParams = null
        if (v != null) {
            try {
                wm?.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
    }

    private fun vibrateTick() {
        try {
            val vib = getSystemService(Vibrator::class.java) ?: return
            vib.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Throwable) {
        }
    }

    companion object {
        @Volatile
        var instance: EnhanceAccessibilityService? = null

        val LAUNCHER_PACKAGES = setOf(
            "com.android.launcher",
            "com.oppo.launcher",
            "com.oneplus.launcher"
        )

        val BREENO_PACKAGES = setOf(
            "com.heytap.speechassist",
            "com.coloros.speechassist",
            "com.oplus.aiassistant",
            "com.heytap.aisubsystem"
        )
    }
}
