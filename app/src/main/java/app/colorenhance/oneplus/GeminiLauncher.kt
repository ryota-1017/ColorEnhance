package app.colorenhance.oneplus

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast

/**
 * Launches Google Gemini (or Google Assistant voice mode) cleanly on OnePlus 13T.
 */
object GeminiLauncher {
    private const val PKG_GEMINI = "com.google.android.apps.bard"
    private const val PKG_GOOGLE = "com.google.android.googlequicksearchbox"

    fun launch(ctx: Context): Boolean {
        val pm = ctx.packageManager

        // 1. Prefer dedicated Gemini app / assistant activity if installed
        val candidates = mutableListOf<Intent>()
        candidates.add(Intent(Intent.ACTION_ASSIST).setPackage(PKG_GEMINI))
        candidates.add(Intent("android.intent.action.VOICE_ASSIST").setPackage(PKG_GEMINI))
        pm.getLaunchIntentForPackage(PKG_GEMINI)?.let { candidates.add(it) }

        // 2. Fallback to Google App Assistant / Voice Search (which hosts Gemini overlay)
        candidates.add(Intent("android.intent.action.VOICE_ASSIST").setPackage(PKG_GOOGLE))
        candidates.add(Intent(Intent.ACTION_VOICE_COMMAND).setPackage(PKG_GOOGLE))
        candidates.add(Intent(Intent.ACTION_ASSIST).setPackage(PKG_GOOGLE))

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            try {
                ctx.startActivity(intent)
                return true
            } catch (_: Throwable) {
            }
        }

        Toast.makeText(
            ctx,
            "GeminiアプリまたはGoogleアプリをインストールしてください",
            Toast.LENGTH_SHORT
        ).show()
        return false
    }
}

class GeminiShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        GeminiLauncher.launch(this)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
