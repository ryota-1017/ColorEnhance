package app.colorenhance.oneplus

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.materialswitch.MaterialSwitch

object UiComponents {

    data class Palette(
        val bg: Int,
        val cardBg: Int,
        val cardStroke: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val accent: Int,
        val accentSoft: Int,
        val okBg: Int,
        val okText: Int,
        val warnBg: Int,
        val warnText: Int,
        val divider: Int
    )

    fun palette(ctx: Context): Palette {
        val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) {
            Palette(
                bg = Color.parseColor("#0D0F14"),
                cardBg = Color.parseColor("#171A22"),
                cardStroke = Color.parseColor("#262B38"),
                textPrimary = Color.parseColor("#F3F5F8"),
                textSecondary = Color.parseColor("#9BA3B2"),
                accent = Color.parseColor("#3B82F6"),
                accentSoft = Color.parseColor("#1E2C48"),
                okBg = Color.parseColor("#133329"),
                okText = Color.parseColor("#34D399"),
                warnBg = Color.parseColor("#382814"),
                warnText = Color.parseColor("#FBBF24"),
                divider = Color.parseColor("#232834")
            )
        } else {
            Palette(
                bg = Color.parseColor("#F4F6FA"),
                cardBg = Color.parseColor("#FFFFFF"),
                cardStroke = Color.parseColor("#E3E8F0"),
                textPrimary = Color.parseColor("#141821"),
                textSecondary = Color.parseColor("#5E6675"),
                accent = Color.parseColor("#0A66FF"),
                accentSoft = Color.parseColor("#E8F0FF"),
                okBg = Color.parseColor("#E6F7F0"),
                okText = Color.parseColor("#057A55"),
                warnBg = Color.parseColor("#FEF3C7"),
                warnText = Color.parseColor("#B45309"),
                divider = Color.parseColor("#EEF1F6")
            )
        }
    }

    fun dp(ctx: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics).toInt()

    fun roundedBg(fill: Int, radiusDp: Float, ctx: Context, strokeColor: Int = 0, strokeDp: Float = 1f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(fill)
            if (strokeColor != 0) {
                setStroke(dp(ctx, strokeDp), strokeColor)
            }
        }
    }

    fun card(ctx: Context, p: Palette): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(p.cardBg, 20f, ctx, p.cardStroke, 1f)
            setPadding(dp(ctx, 18f), dp(ctx, 16f), dp(ctx, 18f), dp(ctx, 16f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(ctx, 14f)
            }
        }
    }

    fun sectionHeader(ctx: Context, p: Palette, badge: String, title: String, subtitle: String): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(ctx, 10f)
            }

            val topRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val badgeView = TextView(ctx).apply {
                text = badge
                setTextColor(p.accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                background = roundedBg(p.accentSoft, 8f, ctx)
                setPadding(dp(ctx, 8f), dp(ctx, 3f), dp(ctx, 8f), dp(ctx, 3f))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(ctx, 8f)
                }
            }
            topRow.addView(badgeView)

            val titleView = TextView(ctx).apply {
                text = title
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                typeface = Typeface.DEFAULT_BOLD
            }
            topRow.addView(titleView)
            addView(topRow)

            if (subtitle.isNotBlank()) {
                val subView = TextView(ctx).apply {
                    text = subtitle
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(0, dp(ctx, 5f), 0, 0)
                }
                addView(subView)
            }
        }
    }

    fun divider(ctx: Context, p: Palette): View {
        return View(ctx).apply {
            setBackgroundColor(p.divider)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 1f)
            ).apply {
                topMargin = dp(ctx, 8f)
                bottomMargin = dp(ctx, 8f)
            }
        }
    }

    fun switchRow(
        ctx: Context,
        p: Palette,
        title: String,
        summary: String,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 6f), 0, dp(ctx, 6f))

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(ctx, 12f)
                }
            }
            textCol.addView(TextView(ctx).apply {
                text = title
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            if (summary.isNotBlank()) {
                textCol.addView(TextView(ctx).apply {
                    text = summary
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(0, dp(ctx, 2f), 0, 0)
                })
            }
            addView(textCol)

            val sw = MaterialSwitch(ctx).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
            }
            addView(sw)

            setOnClickListener { sw.isChecked = !sw.isChecked }
        }
    }

    fun sliderRow(
        ctx: Context,
        p: Palette,
        labelPrefix: String,
        unit: String,
        minVal: Int,
        maxVal: Int,
        currentVal: Int,
        step: Int = 1,
        onChanged: (Int) -> Unit
    ): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(ctx, 6f), 0, dp(ctx, 6f))

            val valueText = TextView(ctx).apply {
                text = "$labelPrefix: $currentVal $unit"
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            }
            addView(valueText)

            val stepsCount = ((maxVal - minVal) / step).coerceAtLeast(1)
            val seek = SeekBar(ctx).apply {
                max = stepsCount
                progress = ((currentVal - minVal) / step).coerceIn(0, stepsCount)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val v = (minVal + progress * step).coerceIn(minVal, maxVal)
                        valueText.text = "$labelPrefix: $v $unit"
                        if (fromUser) onChanged(v)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            addView(seek)
        }
    }

    fun actionButton(
        ctx: Context,
        p: Palette,
        label: String,
        filled: Boolean = false,
        onClick: () -> Unit
    ): Button {
        return Button(ctx).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (filled) Color.WHITE else p.accent)
            background = roundedBg(if (filled) p.accent else p.accentSoft, 12f, ctx)
            stateListAnimator = null
            setPadding(dp(ctx, 14f), dp(ctx, 10f), dp(ctx, 14f), dp(ctx, 10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(ctx, 8f)
            }
            setOnClickListener { onClick() }
        }
    }
}
