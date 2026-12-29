package app.colorenhance.oneplus

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusContainer: LinearLayout
    private lateinit var liveAppCountBtnTextUpdater: () -> Unit

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissionStatusCard()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStatusCard()
        if (::liveAppCountBtnTextUpdater.isInitialized) {
            liveAppCountBtnTextUpdater()
        }
    }

    @SuppressLint("BatteryLife")
    private fun buildUi() {
        val p = UiComponents.palette(this)
        val dp = { v: Float -> UiComponents.dp(this, v) }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(p.bg)
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(48f), dp(16f), dp(36f))
        }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(container) { v, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(16f), bars.top + dp(16f), dp(16f), bars.bottom + dp(28f))
            insets
        }

        // Hero Title Card
        val hero = UiComponents.card(this, p)
        hero.addView(TextView(this).apply {
            text = "Color Enhance"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.DEFAULT_BOLD
        })
        hero.addView(TextView(this).apply {
            text = "OnePlus 13T (PKX110 / ColorOS 17) 専用 · 単体完結版"
            setTextColor(p.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(3f), 0, dp(6f))
        })
        hero.addView(TextView(this).apply {
            text = "🔒 インターネット権限ゼロ（完全オフライン動作） · Shizuku / root 不要"
            setTextColor(p.okText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = UiComponents.roundedBg(p.okBg, 8f, this@MainActivity)
            setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
        })
        container.addView(hero)

        // Setup & Permission Status Card
        val setupCard = UiComponents.card(this, p)
        setupCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "初期設定",
                "権限と常駐ステータス",
                "最初に「制限付き設定を許可」をオンにすると、通知アクセスとユーザー補助が有効化できるようになります。"
            )
        )
        statusContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        setupCard.addView(statusContainer)
        container.addView(setupCard)

        // ① Live Notifications & OTP Copy Card
        val liveCard = UiComponents.card(this, p)
        liveCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "機能 ①",
                "ライブ通知（流体雲）＆ 確認コードコピー",
                "届いた認証コードを大きく表示してワンタップでコピー。選んだアプリや通話・ナビも流体雲＆パンチホールカプセルに表示します。"
            )
        )
        liveCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "ライブ通知を有効にする",
                "ColorOS 17 流体雲（Live Updates）＋ カプセル表示",
                Prefs.getLiveEnabled(this)
            ) { Prefs.setLiveEnabled(this, it) }
        )
        liveCard.addView(UiComponents.divider(this, p))
        liveCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "確認コード（OTP）の自動抽出＆コピー",
                "ログイン時の数字・英数字コードを検出して「コピー」ボタンを表示",
                Prefs.getOtpEnabled(this)
            ) { Prefs.setOtpEnabled(this, it) }
        )
        liveCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "SMS確認コードの直接読み取り（伏せ字回避）",
                "Android 15〜17 の機密通知保護でSMS本文が隠されるのを回避します",
                Prefs.getSmsDirectEnabled(this)
            ) { enabled ->
                Prefs.setSmsDirectEnabled(this, enabled)
                if (enabled) requestRuntimePermissions()
            }
        )
        liveCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "パンチホール周辺カプセル表示（確実表示）",
                "インカメラ穴を避けた直下の位置にカプセルを表示します",
                Prefs.getCapsuleOverlayEnabled(this)
            ) { Prefs.setCapsuleOverlayEnabled(this, it) }
        )
        liveCard.addView(
            UiComponents.sliderRow(
                this,
                p,
                "カプセル縦位置の微調整（インカメラ下端基準）",
                "dp",
                -20,
                48,
                Prefs.getCapsuleOffsetDp(this),
                step = 2
            ) { Prefs.setCapsuleOffsetDp(this, it) }
        )
        liveCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "通話・ナビ・進行中バーの自動表示",
                "Googleマップの案内や進行中の通話を自動でカプセル化します",
                Prefs.getCallNavLiveEnabled(this)
            ) { Prefs.setCallNavLiveEnabled(this, it) }
        )

        val pickAppsBtn = UiComponents.actionButton(this, p, "ライブ通知の対象アプリを選ぶ", filled = false) {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }
        liveAppCountBtnTextUpdater = {
            val count = Prefs.getLivePackages(this).size
            pickAppsBtn.text = "ライブ通知の対象アプリを選ぶ（現在 ${count} 個）"
        }
        liveAppCountBtnTextUpdater()
        liveCard.addView(pickAppsBtn)

        liveCard.addView(
            UiComponents.actionButton(this, p, "▶ 確認コード＆カプセルのテスト通知を送る", filled = true) {
                FluidLiveNotifier.postOtp(
                    ctx = this,
                    code = "482910",
                    sourceAppName = "Color Enhance テスト",
                    sourcePkg = packageName
                )
            }
        )
        container.addView(liveCard)

        // ② Circle to Search Card
        val circleCard = UiComponents.card(this, p)
        circleCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "機能 ②",
                "かこって検索（Circle to Search）",
                "縦画面でホームバーを長押しするだけでGoogleの「かこって検索」を起動します（素早い上スワイプのホーム操作もそのまま通ります）。"
            )
        )
        circleCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "ホームバー長押しで「かこって検索」",
                "OnePlus 13T のショートカットキーやクイック設定タイルからも起動可能",
                Prefs.getCircleEnabled(this)
            ) { Prefs.setCircleEnabled(this, it) }
        )
        circleCard.addView(UiComponents.divider(this, p))
        circleCard.addView(
            UiComponents.sliderRow(
                this,
                p,
                "長押し判定時間",
                "ms",
                320,
                1000,
                Prefs.getCircleHoldMs(this),
                step = 20
            ) { Prefs.setCircleHoldMs(this, it) }
        )
        circleCard.addView(
            UiComponents.sliderRow(
                this,
                p,
                "反応エリアの横幅",
                "%",
                20,
                60,
                Prefs.getCircleWidthPct(this),
                step = 2
            ) { Prefs.setCircleWidthPct(this, it) }
        )

        val zoneLabels = arrayOf("中央（おすすめ）", "右寄り（中央スワイプ完全非干渉）", "左寄り（中央スワイプ完全非干渉）")
        val zoneBtn = UiComponents.actionButton(
            this,
            p,
            "反応エリアの位置: ${zoneLabels[Prefs.getCircleZone(this)]}",
            filled = false
        ) {}
        zoneBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("ホームバー反応エリアの位置")
                .setSingleChoiceItems(zoneLabels, Prefs.getCircleZone(this)) { dialog, which ->
                    Prefs.setCircleZone(this, which)
                    zoneBtn.text = "反応エリアの位置: ${zoneLabels[which]}"
                    dialog.dismiss()
                }
                .show()
        }
        circleCard.addView(zoneBtn)
        circleCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "ショートカットキー割当用アイコンをアプリ一覧に表示",
                "OnePlus 13T の物理ショートカットキー（アプリ起動）に「かこって検索」「Gemini起動」を割り当てたいときにON",
                isShortcutAliasesEnabled()
            ) { setShortcutAliasesEnabled(it) }
        )
        circleCard.addView(
            UiComponents.actionButton(this, p, "▶ かこって検索を今すぐテスト", filled = true) {
                CircleToSearchTrigger.launchRelay(this)
            }
        )
        container.addView(circleCard)

        // ③ Power Long-Press Gemini Card
        val geminiCard = UiComponents.card(this, p)
        geminiCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "機能 ③",
                "電源ボタン長押しで Gemini",
                "電源長押しで中国の「小布助手（Breeno）」が立ち上がった瞬間に自動で閉じて Gemini へ切り替えます。"
            )
        )
        geminiCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "小布助手（Breeno）→ Gemini 自動切替",
                "ColorOS設定で「電源ボタン0.5秒長押し＝音声アシスタント」にしておくと電源長押しでGeminiが開きます",
                Prefs.getBreenoToGemini(this)
            ) { Prefs.setBreenoToGemini(this, it) }
        )
        geminiCard.addView(UiComponents.divider(this, p))
        geminiCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "音量「上」ボタン2回押しで Gemini 即起動",
                "Breenoを経由せずチラつきゼロで即座にGeminiを開き、変化した音量も元に戻します",
                Prefs.getVolDoubleGemini(this)
            ) { Prefs.setVolDoubleGemini(this, it) }
        )
        geminiCard.addView(
            UiComponents.actionButton(this, p, "▶ Gemini 起動を今すぐテスト", filled = false) {
                GeminiLauncher.launch(this)
            }
        )
        container.addView(geminiCard)

        // + Google Discover Card
        val discoverCard = UiComponents.card(this, p)
        discoverCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "機能 ＋",
                "Google Discover（純正ホーム右スワイプ）",
                "純正ホーム画面を表示しているときだけ、左端から右へスワイプすると Google Discover が左からスライドインします（他アプリ内の戻るジェスチャーには干渉しません）。"
            )
        )
        discoverCard.addView(
            UiComponents.switchRow(
                this,
                p,
                "純正ホーム左端からの右スワイプで Discover 表示",
                "ColorOS 設定 ＞ ホーム画面とロック画面 ＞「速覧（Breeno）」をオフにしておくと快適です",
                Prefs.getDiscoverSwipe(this)
            ) { Prefs.setDiscoverSwipe(this, it) }
        )
        discoverCard.addView(
            UiComponents.sliderRow(
                this,
                p,
                "左端スワイプ検知幅",
                "dp",
                16,
                44,
                Prefs.getDiscoverEdgeDp(this),
                step = 2
            ) { Prefs.setDiscoverEdgeDp(this, it) }
        )
        discoverCard.addView(
            UiComponents.actionButton(this, p, "▶ Google Discover スライド表示をテスト", filled = false) {
                DiscoverLauncher.launchWithLeftSlide(this)
            }
        )
        container.addView(discoverCard)

        // ⑥ Notification & Battery Setup Assistant Card
        val batteryCard = UiComponents.card(this, p)
        batteryCard.addView(
            UiComponents.sectionHeader(
                this,
                p,
                "機能 ⑥",
                "通知・電力の連続設定アシスタント",
                "LINEやGmailなど通知が遅れやすいアプリを選び、ColorOSの「自動起動」と「バックグラウンド動作許可」を連続で素早く設定できます。"
            )
        )
        batteryCard.addView(
            UiComponents.actionButton(this, p, "対象アプリを選んで連続設定アシスタントを開く ▶", filled = true) {
                startActivity(Intent(this, BatteryWizardActivity::class.java))
            }
        )
        container.addView(batteryCard)

        scroll.addView(container)
        setContentView(scroll)
    }

    @SuppressLint("BatteryLife")
    private fun refreshPermissionStatusCard() {
        if (!::statusContainer.isInitialized) return
        statusContainer.removeAllViews()
        val p = UiComponents.palette(this)
        val dp = { v: Float -> UiComponents.dp(this, v) }

        val notifListenerOk = isNotificationListenerEnabled()
        val accessibilityOk = isAccessibilityEnabled()
        val postNotifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val smsOk = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
        val batteryOk = getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(packageName) == true

        // Step 0: Restricted Settings helper (needed once for sideloaded APKs on Android 15-17)
        if (!notifListenerOk || !accessibilityOk) {
            statusContainer.addView(
                buildStepRow(
                    p = p,
                    done = false,
                    title = "手順0：制限付き設定を許可（最初だけ）",
                    detail = "タップしてアプリ情報を開き、右上の「︙」→「制限付き設定を許可」を押してください",
                    buttonText = "開く"
                ) {
                    startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:$packageName")
                        }
                    )
                }
            )
        }

        statusContainer.addView(
            buildStepRow(
                p = p,
                done = notifListenerOk,
                title = "1. 通知へのアクセス（ライブ通知・OTP用）",
                detail = if (notifListenerOk) "有効です" else "一覧から「Color Enhance」をオンにしてください",
                buttonText = if (notifListenerOk) "設定" else "許可する"
            ) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        )

        statusContainer.addView(
            buildStepRow(
                p = p,
                done = accessibilityOk,
                title = "2. ユーザー補助（かこって検索・Gemini・Discover用）",
                detail = if (accessibilityOk) "有効です（常駐動作中）" else "ダウンロード済みアプリ →「Color Enhance」をオン",
                buttonText = if (accessibilityOk) "設定" else "許可する"
            ) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        )

        statusContainer.addView(
            buildStepRow(
                p = p,
                done = postNotifOk && smsOk,
                title = "3. 通知送信 ＆ SMS確認コード読み取り権限",
                detail = when {
                    postNotifOk && smsOk -> "通知・SMSともに許可済みです"
                    postNotifOk -> "通知は許可済み（SMS直接読み取りは未許可）"
                    else -> "流体雲カプセルとSMSコード抽出のために許可してください"
                },
                buttonText = if (postNotifOk && smsOk) "確認" else "許可する"
            ) {
                requestRuntimePermissions()
            }
        )

        statusContainer.addView(
            buildStepRow(
                p = p,
                done = batteryOk,
                title = "4. Color Enhance 自身のバッテリー制限解除",
                detail = if (batteryOk) "バックグラウンド常駐が保護されています" else "OSに強制終了されないよう除外してください",
                buttonText = if (batteryOk) "設定済み" else "除外する"
            ) {
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:$packageName")
                        }
                    )
                } catch (_: Throwable) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        )

        statusContainer.addView(
            UiComponents.actionButton(
                this,
                p,
                "デフォルトのデジタルアシスタント設定を開く（Googleを選択）",
                filled = false
            ) {
                try {
                    startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                } catch (_: Throwable) {
                    startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
            }.apply {
                layoutParams = (layoutParams as LinearLayout.LayoutParams).apply {
                    topMargin = dp(10f)
                }
            }
        )
    }

    private fun buildStepRow(
        p: UiComponents.Palette,
        done: Boolean,
        title: String,
        detail: String,
        buttonText: String,
        onClick: () -> Unit
    ): LinearLayout {
        val dp = { v: Float -> UiComponents.dp(this, v) }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = UiComponents.roundedBg(
                if (done) p.okBg else p.warnBg,
                12f,
                this@MainActivity
            )
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(7f)
            }

            val col = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10f)
                }
            }
            col.addView(TextView(this@MainActivity).apply {
                text = (if (done) "✓ " else "● ") + title
                setTextColor(if (done) p.okText else p.warnText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this@MainActivity).apply {
                text = detail
                setTextColor(p.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, dp(2f), 0, 0)
            })
            addView(col)

            addView(TextView(this@MainActivity).apply {
                text = buttonText
                setTextColor(p.accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                background = UiComponents.roundedBg(p.cardBg, 10f, this@MainActivity, p.cardStroke)
                setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
                setOnClickListener { onClick() }
            })
        }
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
        Toast.makeText(
            this,
            "※もしSMS権限がブロックされた場合は、手順0「制限付き設定を許可」を先にオンにしてください",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        val cn = ComponentName(this, LiveNotificationService::class.java).flattenToString()
        return flat.split(':').any { it.equals(cn, ignoreCase = true) }
    }

    private fun isAccessibilityEnabled(): Boolean {
        if (EnhanceAccessibilityService.instance != null) return true
        val flat = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val cn = ComponentName(this, EnhanceAccessibilityService::class.java)
        return TextUtils.SimpleStringSplitter(':').apply { setString(flat) }.any {
            ComponentName.unflattenFromString(it) == cn
        }
    }

    private fun isShortcutAliasesEnabled(): Boolean {
        val state = packageManager.getComponentEnabledSetting(
            ComponentName(this, "$packageName.CircleLauncherAlias")
        )
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    private fun setShortcutAliasesEnabled(enabled: Boolean) {
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        for (alias in listOf("$packageName.CircleLauncherAlias", "$packageName.GeminiLauncherAlias")) {
            packageManager.setComponentEnabledSetting(
                ComponentName(this, alias),
                newState,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
