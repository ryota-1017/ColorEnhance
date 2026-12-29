package app.colorenhance.oneplus

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast

class CodeCopyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, FluidLiveNotifier.OTP_NOTIFICATION_ID)
        when (intent.action) {
            ACTION_COPY_CODE -> {
                val code = intent.getStringExtra(EXTRA_CODE) ?: return
                val clip = ClipData.newPlainText("確認コード", code)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                    clip.description.extras = extras
                }
                val copied = try {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
                    true
                } catch (_: Throwable) {
                    false
                }
                Toast.makeText(
                    context,
                    if (copied) "確認コード「$code」をコピーしました" else "コピーに失敗しました",
                    Toast.LENGTH_SHORT
                ).show()
                FluidLiveNotifier.cancel(context, notifId)
            }

            ACTION_DISMISS_ONLY -> {
                FluidLiveNotifier.cancel(context, notifId)
            }
        }
    }

    companion object {
        const val ACTION_COPY_CODE = "app.colorenhance.oneplus.ACTION_COPY_CODE"
        const val ACTION_DISMISS_ONLY = "app.colorenhance.oneplus.ACTION_DISMISS_ONLY"
        const val EXTRA_CODE = "extra_code"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
