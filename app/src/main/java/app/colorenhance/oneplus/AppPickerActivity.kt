package app.colorenhance.oneplus

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class AppPickerActivity : AppCompatActivity() {

    data class AppEntry(
        val pkg: String,
        val label: String,
        val icon: Drawable
    )

    private val allApps = mutableListOf<AppEntry>()
    private val filteredApps = mutableListOf<AppEntry>()
    private val selectedPkgs = LinkedHashSet<String>()
    private lateinit var adapter: AppListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = UiComponents.palette(this)
        val dp = { v: Float -> UiComponents.dp(this, v) }

        selectedPkgs.addAll(Prefs.getLivePackages(this))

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
            text = "ライブ通知の対象アプリ"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(headerRow)

        root.addView(TextView(this).apply {
            text = "チェックしたアプリの通知を流体雲＆カプセルに表示します（確認コードは全アプリから自動検出されます）。"
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(0, dp(6f), 0, dp(10f))
        })

        val searchBox = EditText(this).apply {
            hint = "アプリ名・パッケージ名で検索..."
            setTextColor(p.textPrimary)
            setHintTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = UiComponents.roundedBg(p.cardBg, 12f, this@AppPickerActivity, p.cardStroke)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
        }
        root.addView(searchBox)

        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8f), 0, dp(8f))
        }
        quickRow.addView(TextView(this).apply {
            text = "おすすめを選択"
            setTextColor(p.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            background = UiComponents.roundedBg(p.accentSoft, 10f, this@AppPickerActivity)
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            setOnClickListener {
                selectedPkgs.addAll(Prefs.DEFAULT_LIVE_PACKAGES)
                Prefs.setLivePackages(this@AppPickerActivity, selectedPkgs)
                adapter.notifyDataSetChanged()
            }
        })
        quickRow.addView(TextView(this).apply {
            text = "すべて解除"
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            background = UiComponents.roundedBg(p.cardBg, 10f, this@AppPickerActivity, p.cardStroke)
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8f)
            }
            setOnClickListener {
                selectedPkgs.clear()
                Prefs.setLivePackages(this@AppPickerActivity, selectedPkgs)
                adapter.notifyDataSetChanged()
            }
        })
        root.addView(quickRow)

        val listView = ListView(this).apply {
            divider = null
            dividerHeight = dp(6f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        adapter = AppListAdapter(p)
        listView.adapter = adapter
        root.addView(listView)

        setContentView(root)

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterList(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        loadAppsAsync()
    }

    private fun loadAppsAsync() {
        Thread {
            val pm = packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolves = pm.queryIntentActivities(mainIntent, 0)
            val seen = HashSet<String>()
            val list = mutableListOf<AppEntry>()
            for (ri in resolves) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == packageName || !seen.add(pkg)) continue
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val icon = ri.loadIcon(pm)
                list.add(AppEntry(pkg, label, icon))
            }
            list.sortWith(
                compareByDescending<AppEntry> { selectedPkgs.contains(it.pkg) }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
            runOnUiThread {
                allApps.clear()
                allApps.addAll(list)
                filterList("")
            }
        }.start()
    }

    private fun filterList(query: String) {
        val q = query.trim().lowercase()
        filteredApps.clear()
        for (item in allApps) {
            if (q.isEmpty() || item.label.lowercase().contains(q) || item.pkg.lowercase().contains(q)) {
                filteredApps.add(item)
            }
        }
        adapter.notifyDataSetChanged()
    }

    private inner class AppListAdapter(private val p: UiComponents.Palette) : BaseAdapter() {
        override fun getCount(): Int = filteredApps.size
        override fun getItem(position: Int): AppEntry = filteredApps[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val dp = { v: Float -> UiComponents.dp(this@AppPickerActivity, v) }
            val item = getItem(position)
            val row = LinearLayout(this@AppPickerActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = UiComponents.roundedBg(p.cardBg, 14f, this@AppPickerActivity, p.cardStroke)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            }

            row.addView(ImageView(this@AppPickerActivity).apply {
                setImageDrawable(item.icon)
                layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                    marginEnd = dp(12f)
                }
            })

            val col = LinearLayout(this@AppPickerActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this@AppPickerActivity).apply {
                text = item.label
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this@AppPickerActivity).apply {
                text = item.pkg
                setTextColor(p.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            })
            row.addView(col)

            val cb = CheckBox(this@AppPickerActivity).apply {
                isChecked = selectedPkgs.contains(item.pkg)
                isClickable = false
                isFocusable = false
            }
            row.addView(cb)

            row.setOnClickListener {
                if (selectedPkgs.contains(item.pkg)) {
                    selectedPkgs.remove(item.pkg)
                } else {
                    selectedPkgs.add(item.pkg)
                }
                Prefs.setLivePackages(this@AppPickerActivity, selectedPkgs)
                cb.isChecked = selectedPkgs.contains(item.pkg)
            }
            return row
        }
    }
}
