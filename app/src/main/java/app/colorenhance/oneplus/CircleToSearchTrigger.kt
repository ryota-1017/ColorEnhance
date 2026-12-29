package app.colorenhance.oneplus

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast

/**
 * Invokes Google's native Circle to Search (Omni overlay) without root or Shizuku,
 * informed by MiCTS / OriginEnhance (GPL-3.0) and compatible with Android 14-17 (ColorOS 17).
 */
object CircleToSearchTrigger {
    private const val DESCRIPTOR = "com.android.internal.app.IVoiceInteractionManagerService"
    const val EXTRA_DELAY_MS = "extra_delay_ms"

    fun launchRelay(ctx: Context, delayMs: Long = 200L) {
        val i = Intent(ctx, CircleRelayActivity::class.java).apply {
            putExtra(EXTRA_DELAY_MS, delayMs)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        try {
            ctx.startActivity(i)
        } catch (t: Throwable) {
            Log.e(ColorEnhanceApp.TAG, "Failed to launch CircleRelayActivity", t)
        }
    }

    fun invokeOmniSession(ctx: Context): Boolean {
        val args = Bundle().apply {
            putInt("omni.entry_point", 1)
            putLong("invocation_time_ms", SystemClock.elapsedRealtime())
        }

        // Strategy 1: Stub reflection via HiddenApiBypass (adapts automatically across Android 14-17+)
        try {
            val sm = Class.forName("android.os.ServiceManager")
            val binder = sm.getMethod("getService", String::class.java)
                .invoke(null, "voiceinteraction") as? IBinder
            if (binder != null) {
                try {
                    val stubClass = Class.forName("$DESCRIPTOR\$Stub")
                    val service = stubClass.getMethod("asInterface", IBinder::class.java)
                        .invoke(null, binder)
                    if (service != null) {
                        val fourArg = service.javaClass.methods.firstOrNull {
                            it.name == "showSessionFromSession" && it.parameterTypes.size == 4
                        }
                        if (fourArg != null) {
                            val ok = fourArg.invoke(service, null, args, 7, ctx.packageName) as? Boolean
                            if (ok == true) return true
                        }
                        val threeArg = service.javaClass.methods.firstOrNull {
                            it.name == "showSessionFromSession" && it.parameterTypes.size == 3
                        }
                        if (threeArg != null) {
                            val ok = threeArg.invoke(service, null, args, 7) as? Boolean
                            if (ok == true) return true
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(ColorEnhanceApp.TAG, "Stub invoke fallback to transact", e)
                }

                // Strategy 2: Direct Binder transaction (Android 16 / 17 transaction code 3)
                if (DESCRIPTOR == binder.interfaceDescriptor) {
                    val data = Parcel.obtain()
                    val reply = Parcel.obtain()
                    try {
                        data.writeInterfaceToken(DESCRIPTOR)
                        data.writeStrongBinder(null)
                        data.writeTypedObject(args, 0)
                        data.writeInt(7)
                        if (Build.VERSION.SDK_INT >= 36) {
                            data.writeString(ctx.packageName)
                        }
                        if (binder.transact(3, data, reply, 0)) {
                            reply.readException()
                            if (reply.readBoolean()) return true
                        }
                    } finally {
                        reply.recycle()
                        data.recycle()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(ColorEnhanceApp.TAG, "Omni invocation error", t)
        }

        return launchGoogleSearchFallback(ctx)
    }

    private fun launchGoogleSearchFallback(ctx: Context): Boolean {
        val candidates = listOf(
            Intent("android.intent.action.VOICE_ASSIST").setPackage("com.google.android.googlequicksearchbox"),
            Intent(Intent.ACTION_ASSIST).setPackage("com.google.android.googlequicksearchbox")
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(intent)
                Toast.makeText(
                    ctx,
                    "※かこって検索を使うには「デフォルトのデジタルアシスタント」をGoogleに設定してください",
                    Toast.LENGTH_LONG
                ).show()
                return true
            } catch (_: Throwable) {
            }
        }
        Toast.makeText(
            ctx,
            "Googleアプリが見つからないか、デジタルアシスタントが未設定です",
            Toast.LENGTH_LONG
        ).show()
        return false
    }
}

class CircleRelayActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        val delayMs = intent?.getLongExtra(CircleToSearchTrigger.EXTRA_DELAY_MS, 200L)
            ?.coerceIn(120L, 600L) ?: 200L
        val appCtx = applicationContext
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        Handler(Looper.getMainLooper()).postDelayed({
            CircleToSearchTrigger.invokeOmniSession(appCtx)
        }, delayMs)
    }
}

class CircleShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == Intent.ACTION_CREATE_SHORTCUT) {
            val launch = Intent(this, CircleShortcutActivity::class.java)
            @Suppress("DEPRECATION")
            val res = Intent().apply {
                putExtra(Intent.EXTRA_SHORTCUT_INTENT, launch)
                putExtra(Intent.EXTRA_SHORTCUT_NAME, "かこって検索")
                putExtra(
                    Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(
                        this@CircleShortcutActivity,
                        R.drawable.ic_search_circle
                    )
                )
            }
            setResult(RESULT_OK, res)
            finish()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        val appCtx = applicationContext
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        Handler(Looper.getMainLooper()).postDelayed({
            CircleToSearchTrigger.invokeOmniSession(appCtx)
        }, 200L)
    }
}

class CircleQuickTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val relayIntent = Intent(this, CircleRelayActivity::class.java).apply {
            putExtra(CircleToSearchTrigger.EXTRA_DELAY_MS, 340L)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                7701,
                relayIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(relayIntent)
        }
    }
}
