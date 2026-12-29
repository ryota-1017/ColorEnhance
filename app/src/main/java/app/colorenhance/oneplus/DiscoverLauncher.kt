package app.colorenhance.oneplus

import android.app.Activity
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast

/**
 * Opens the Google App Discover feed with a left-to-right slide-in animation
 * when swiping right from the left edge of the ColorOS stock home screen.
 */
object DiscoverLauncher {
    private const val PKG_GOOGLE = "com.google.android.googlequicksearchbox"

    fun launchWithLeftSlide(ctx: Context) {
        val relay = Intent(ctx, DiscoverRelayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        try {
            ctx.startActivity(relay)
        } catch (_: Throwable) {
            openGoogleDiscoverDirect(ctx)
        }
    }

    fun openGoogleDiscoverDirect(ctx: Context): Boolean {
        val pm = ctx.packageManager
        val explicitMain = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(
                PKG_GOOGLE,
                "com.google.android.googlequicksearchbox.SearchActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fallbackLaunch = pm.getLaunchIntentForPackage(PKG_GOOGLE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val opts = ActivityOptions.makeCustomAnimation(
            ctx,
            R.anim.slide_in_left,
            R.anim.slide_out_right
        ).toBundle()

        for (candidate in listOfNotNull(explicitMain, fallbackLaunch)) {
            try {
                ctx.startActivity(candidate, opts)
                return true
            } catch (_: Throwable) {
            }
        }

        Toast.makeText(
            ctx,
            "Googleアプリ（Discover）が見つかりません。Google Playからインストールしてください",
            Toast.LENGTH_SHORT
        ).show()
        return false
    }
}

class DiscoverRelayActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        DiscoverLauncher.openGoogleDiscoverDirect(this)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }
}
