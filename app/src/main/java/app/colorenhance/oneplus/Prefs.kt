package app.colorenhance.oneplus

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences

object Prefs {
    const val ACTION_PREFS_CHANGED = "app.colorenhance.oneplus.ACTION_PREFS_CHANGED"
    private const val FILE_NAME = "color_enhance_prefs"

    // ① ライブ通知（流体雲）＆ 確認コードコピー
    private const val KEY_LIVE_ENABLED = "live_enabled"
    private const val KEY_OTP_ENABLED = "otp_enabled"
    private const val KEY_SMS_DIRECT = "sms_direct_enabled"
    private const val KEY_CAPSULE_OVERLAY = "capsule_overlay_enabled"
    private const val KEY_CAPSULE_OFFSET_DP = "capsule_offset_dp"
    private const val KEY_CALL_NAV_LIVE = "call_nav_live_enabled"
    private const val KEY_LIVE_PACKAGES = "live_allowed_packages"

    // ② かこって検索（ホームバー長押し）
    private const val KEY_CIRCLE_ENABLED = "circle_enabled"
    private const val KEY_CIRCLE_HOLD_MS = "circle_hold_ms"
    private const val KEY_CIRCLE_ZONE = "circle_zone" // 0: 中央, 1: 右寄り, 2: 左寄り
    private const val KEY_CIRCLE_WIDTH_PCT = "circle_width_pct"

    // ③ 電源ボタン長押し → Gemini（Breeno自動切替）＆ 音量キーショートカット
    private const val KEY_BREENO_TO_GEMINI = "breeno_to_gemini"
    private const val KEY_VOL_DOUBLE_GEMINI = "vol_double_gemini"

    // ＋ Google Discover（純正ホーム右スワイプ起動）
    private const val KEY_DISCOVER_SWIPE = "discover_swipe_enabled"
    private const val KEY_DISCOVER_EDGE_DP = "discover_edge_dp"

    // ⑥ 通知・電力の連続設定アシスタント
    private const val KEY_WIZARD_SELECTED = "wizard_selected_packages"
    private const val KEY_WIZARD_COMPLETED = "wizard_completed_packages"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun notifyChanged(ctx: Context) {
        ctx.sendBroadcast(Intent(ACTION_PREFS_CHANGED).setPackage(ctx.packageName))
    }

    var isLiveEnabled: Boolean
        get() = true
        set(_) {}

    fun getLiveEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_LIVE_ENABLED, true)
    fun setLiveEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_LIVE_ENABLED, v).apply()
        notifyChanged(ctx)
    }

    fun getOtpEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_OTP_ENABLED, true)
    fun setOtpEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_OTP_ENABLED, v).apply()
        notifyChanged(ctx)
    }

    fun getSmsDirectEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_SMS_DIRECT, true)
    fun setSmsDirectEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_SMS_DIRECT, v).apply()
    }

    fun getCapsuleOverlayEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_CAPSULE_OVERLAY, true)
    fun setCapsuleOverlayEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_CAPSULE_OVERLAY, v).apply()
        notifyChanged(ctx)
    }

    fun getCapsuleOffsetDp(ctx: Context): Int = sp(ctx).getInt(KEY_CAPSULE_OFFSET_DP, 4).coerceIn(-20, 48)
    fun setCapsuleOffsetDp(ctx: Context, dp: Int) {
        sp(ctx).edit().putInt(KEY_CAPSULE_OFFSET_DP, dp.coerceIn(-20, 48)).apply()
    }

    fun getCallNavLiveEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_CALL_NAV_LIVE, true)
    fun setCallNavLiveEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_CALL_NAV_LIVE, v).apply()
    }

    fun getLivePackages(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_LIVE_PACKAGES, DEFAULT_LIVE_PACKAGES)?.toSet() ?: DEFAULT_LIVE_PACKAGES

    fun setLivePackages(ctx: Context, pkgs: Set<String>) {
        sp(ctx).edit().putStringSet(KEY_LIVE_PACKAGES, pkgs.toSet()).apply()
    }

    fun getCircleEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_CIRCLE_ENABLED, true)
    fun setCircleEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_CIRCLE_ENABLED, v).apply()
        notifyChanged(ctx)
    }

    fun getCircleHoldMs(ctx: Context): Int = sp(ctx).getInt(KEY_CIRCLE_HOLD_MS, 500).coerceIn(300, 1200)
    fun setCircleHoldMs(ctx: Context, ms: Int) {
        sp(ctx).edit().putInt(KEY_CIRCLE_HOLD_MS, ms.coerceIn(300, 1200)).apply()
        notifyChanged(ctx)
    }

    fun getCircleZone(ctx: Context): Int = sp(ctx).getInt(KEY_CIRCLE_ZONE, 0).coerceIn(0, 2)
    fun setCircleZone(ctx: Context, zone: Int) {
        sp(ctx).edit().putInt(KEY_CIRCLE_ZONE, zone.coerceIn(0, 2)).apply()
        notifyChanged(ctx)
    }

    fun getCircleWidthPct(ctx: Context): Int = sp(ctx).getInt(KEY_CIRCLE_WIDTH_PCT, 36).coerceIn(20, 60)
    fun setCircleWidthPct(ctx: Context, pct: Int) {
        sp(ctx).edit().putInt(KEY_CIRCLE_WIDTH_PCT, pct.coerceIn(20, 60)).apply()
        notifyChanged(ctx)
    }

    fun getBreenoToGemini(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_BREENO_TO_GEMINI, true)
    fun setBreenoToGemini(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_BREENO_TO_GEMINI, v).apply()
        notifyChanged(ctx)
    }

    fun getVolDoubleGemini(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_VOL_DOUBLE_GEMINI, false)
    fun setVolDoubleGemini(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_VOL_DOUBLE_GEMINI, v).apply()
        notifyChanged(ctx)
    }

    fun getDiscoverSwipe(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_DISCOVER_SWIPE, true)
    fun setDiscoverSwipe(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_DISCOVER_SWIPE, v).apply()
        notifyChanged(ctx)
    }

    fun getDiscoverEdgeDp(ctx: Context): Int = sp(ctx).getInt(KEY_DISCOVER_EDGE_DP, 26).coerceIn(14, 48)
    fun setDiscoverEdgeDp(ctx: Context, dp: Int) {
        sp(ctx).edit().putInt(KEY_DISCOVER_EDGE_DP, dp.coerceIn(14, 48)).apply()
        notifyChanged(ctx)
    }

    fun getWizardSelected(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_WIZARD_SELECTED, DEFAULT_KEEP_ALIVE_PACKAGES)?.toSet()
            ?: DEFAULT_KEEP_ALIVE_PACKAGES

    fun setWizardSelected(ctx: Context, pkgs: Set<String>) {
        sp(ctx).edit().putStringSet(KEY_WIZARD_SELECTED, pkgs.toSet()).apply()
    }

    fun getWizardCompleted(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_WIZARD_COMPLETED, emptySet())?.toSet() ?: emptySet()

    fun setWizardCompleted(ctx: Context, pkgs: Set<String>) {
        sp(ctx).edit().putStringSet(KEY_WIZARD_COMPLETED, pkgs.toSet()).apply()
    }

    val DEFAULT_LIVE_PACKAGES = setOf(
        "jp.naver.line.android",
        "com.google.android.apps.maps",
        "com.google.android.gm",
        "com.discord"
    )

    val DEFAULT_KEEP_ALIVE_PACKAGES = setOf(
        "jp.naver.line.android",
        "com.google.android.gm",
        "com.discord",
        "com.Slack",
        "com.twitter.android",
        "dev.imranr.obtainium"
    )
}
