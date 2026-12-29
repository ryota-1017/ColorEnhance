package app.colorenhance.oneplus

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * ⑥ Standalone Notification & Battery Sequential Setup Assistant for ColorOS 17.
 * Checks real-time battery optimization exemption per app, opens ColorOS hidden Auto-Launch / Associated-Launch
 * managers directly, and steps through selected apps sequentially when returning to the wizard.
 */
class BatteryWizardActivity : AppCompatActivity() {

    data class TargetApp(
        val pkg: String,
        val label: String,
        val icon: Drawable,
        var batteryUnrestricted: Boolean
    )

    private val apps = mutableListOf<TargetApp>()
    private val selected = LinkedHashSet<String>()
    private val wizardQueue = ArrayDeque<TargetApp>()
    private var queueTotal = 0
    private var queueActive = false

    private lateinit var statusBanner: TextView
    private lateinit var adapter: WizardAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = UiComponents.palette(this)
        val dp = { v: Float -> UiComponents.dp(this, v) }

        selected.addAll(Prefs.getWizardSelected(this))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(16f), dp(44f), dp(16f), dp(24f))
        }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(16f), bars.top + dp(12f), dp(16f), bars.bottom + dp(14f))
            insets
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(this).apply {
            text = "← 戻る"
            setTextColor(p.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4f), dp(6f), dp(14f), dp(6f))
            setOnClickListener { finish() }
        })
        headerRow.addView(TextView(this).apply {
            text = "通知・電力の連続設定アシスタント"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(headerRow)

        val topCard = UiComponents.card(this, p)
        topCard.addView(TextView(this).apply {
            text = "中国版 ColorOS で通知が遅れないようにする2ステップ："
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
        })
        topCard.addView(TextView(this).apply {
            text = "① 下の「ColorOS 自動起動一覧を開く」からLINE等の自動起動をオン\n② 一覧でチェックを入れて「選択アプリを順番に設定する」を押し、バックグラウンド動作（電池制限なし）を許可"
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(4f), 0, dp(4f))
        })

        topCard.addView(
            UiComponents.actionButton(this, p, "① ColorOS「自動起動（自启动）」設定を開く", filled = false) {
                openColorOsAutoLaunchSettings()
            }
        )
        topCard.addView(
            UiComponents.actionButton(this, p, "② 選択したアプリを順番に連続設定する ▶", filled = true) {
                startSequentialWizard()
            }
        )

        statusBanner = TextView(this).apply {
            visibility = View.GONE
            setTextColor(p.okText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            background = UiComponents.roundedBg(p.okBg, 10f, this@BatteryWizardActivity)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8f)
            }
        }
        topCard.addView(statusBanner)
        root.addView(topCard)

        val listView = ListView(this).apply {
            divider = null
            dividerHeight = dp(6f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        adapter = WizardAdapter(p)
        listView.adapter = adapter
        root.addView(listView)

        setContentView(root)
        loadAppsAsync()
    }

    override fun onResume() {
        super.onResume()
        refreshOptimizationStates()
        if (queueActive) {
            proceedNextInQueue()
        }
    }

    private fun refreshOptimizationStates() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        for (a in apps) {
            a.batteryUnrestricted = pm.isIgnoringBatteryOptimizations(a.pkg)
        }
        if (::adapter.isInitialized) {
            adapter.notifyDataSetChanged()
        }
    }

    private fun startSequentialWizard() {
        val targets = apps.filter { selected.contains(it.pkg) }
        if (targets.isEmpty()) {
            Toast.makeText(this, "設定したいアプリにチェックを入れてください", Toast.LENGTH_SHORT).show()
            return
        }
        wizardQueue.clear()
        wizardQueue.addAll(targets)
        queueTotal = targets.size
        queueActive = true

        AlertDialog.Builder(this)
            .setTitle("連続設定を開始します（全${queueTotal}件）")
            .setMessage(
                "選んだアプリの設定画面を順番に開きます。\n\n" +
                    "各画面で：\n" +
                    "・【バッテリー使用量】→「バックグラウンド動作を許可」をON\n" +
                    "・【通知管理】→「通知を許可（ロック画面・バナー）」をON\n" +
                    "にしたら、戻る操作でこの画面に戻ると自動的に次のアプリが開きます。"
            )
            .setNegativeButton("キャンセル") { _, _ ->
                queueActive = false
                wizardQueue.clear()
            }
            .setPositiveButton("スタート") { _, _ ->
                proceedNextInQueue()
            }
            .show()
    }

    @SuppressLint("BatteryLife")
    private fun proceedNextInQueue() {
        if (wizardQueue.isEmpty()) {
            queueActive = false
            statusBanner.visibility = View.VISIBLE
            statusBanner.text = "✓ 選択した全${queueTotal}件のアプリ設定ステップが完了しました！"
            val done = Prefs.getWizardCompleted(this).toMutableSet()
            done.addAll(selected)
            Prefs.setWizardCompleted(this, done)
            refreshOptimizationStates()
            return
        }

        val next = wizardQueue.removeFirst()
        val index = queueTotal - wizardQueue.size
        statusBanner.visibility = View.VISIBLE
        statusBanner.text = "進行中 [$index/$queueTotal]: ${next.label} の設定を開いています..."

        Toast.makeText(
            this,
            "[$index/$queueTotal] ${next.label}：バッテリー使用量 → バックグラウンド動作を許可してください",
            Toast.LENGTH_LONG
        ).show()

        val detailIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${next.pkg}")
        }
        try {
            startActivity(detailIntent)
        } catch (_: Throwable) {
            queueActive = false
        }
    }

    private fun openColorOsAutoLaunchSettings() {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.startupapp.StartupAppListActivity"
                )
            ),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
        for (intent in candidates) {
            try {
                startActivity(intent)
                return
            } catch (_: Throwable) {
            }
        }
        Toast.makeText(
            this,
            "設定 ＞ アプリ ＞ 自動起動 から対象アプリをオンにしてください",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun loadAppsAsync() {
        Thread {
            val pm = packageManager
            val power = getSystemService(PowerManager::class.java)
            val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolves = pm.queryIntentActivities(mainIntent, 0)
            val seen = HashSet<String>()
            val list = mutableListOf<TargetApp>()

            for (ri in resolves) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!seen.add(pkg)) continue
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val icon = ri.loadIcon(pm)
                val unrestricted = power?.isIgnoringBatteryOptimizations(pkg) == true
                list.add(TargetApp(pkg, label, icon, unrestricted))
            }

            list.sortWith(
                compareByDescending<TargetApp> { selected.contains(it.pkg) }
                    .thenBy { it.batteryUnrestricted }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
            runOnUiThread {
                apps.clear()
                apps.addAll(list)
                adapter.notifyDataSetChanged()
            }
        }.start()
    }

    private inner class WizardAdapter(private val p: UiComponents.Palette) : BaseAdapter() {
        override fun getCount(): Int = apps.size
        override fun getItem(position: Int): TargetApp = apps[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val dp = { v: Float -> UiComponents.dp(this@BatteryWizardActivity, v) }
            val item = getItem(position)
            val row = LinearLayout(this@BatteryWizardActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = UiComponents.roundedBg(p.cardBg, 14f, this@BatteryWizardActivity, p.cardStroke)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            }

            row.addView(ImageView(this@BatteryWizardActivity).apply {
                setImageDrawable(item.icon)
                layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                    marginEnd = dp(12f)
                }
            })

            val col = LinearLayout(this@BatteryWizardActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this@BatteryWizardActivity).apply {
                text = item.label
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                typeface = Typeface.DEFAULT_BOLD
            })

            val statusLabel = if (item.batteryUnrestricted) "✓ 電池最適化の除外済み" else "・標準（制限あり）"
            col.addView(TextView(this@BatteryWizardActivity).apply {
                text = "$statusLabel · ${item.pkg}"
                setTextColor(if (item.batteryUnrestricted) p.okText else p.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            })
            row.addView(col)

            val cb = CheckBox(this@BatteryWizardActivity).apply {
                isChecked = selected.contains(item.pkg)
                isClickable = false
                isFocusable = false
            }
            row.addView(cb)

            row.setOnClickListener {
                if (selected.contains(item.pkg)) {
                    selected.remove(item.pkg)
                } else {
                    selected.add(item.pkg)
                }
                Prefs.setWizardSelected(this@BatteryWizardActivity, selected)
                cb.isChecked = selected.contains(item.pkg)
            }
            return row
        }
    }
}
