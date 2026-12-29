package app.colorenhance.oneplus

import android.app.Application
import android.os.Build
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

class ColorEnhanceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                HiddenApiBypass.addHiddenApiExemptions("")
            } catch (t: Throwable) {
                Log.w(TAG, "HiddenApiBypass init skipped", t)
            }
        }
        FluidLiveNotifier.ensureChannels(this)
    }

    companion object {
        const val TAG = "ColorEnhance"
    }
}
