package app.upsidedown.rotation.theme

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import app.upsidedown.rotation.MainActivity
import app.upsidedown.rotation.R
import app.upsidedown.rotation.widgets.WidgetUpdater

/**
 * Custom card-based theme chooser matching the active design language
 * (M3 Expressive Bento or Pocket Instrument) with mini palette swatch previews.
 */
object ThemePickerDialog {

    fun show(activity: Activity) {
        val modes = AppThemeMode.values()
        val current = AppThemeManager.load(activity)
        val density = activity.resources.displayMetrics.density
        val isPocket = current == AppThemeMode.POCKET_INSTRUMENT
        val contentView = activity.layoutInflater.inflate(R.layout.dialog_theme_picker, null)
        val optionsContainer = contentView.findViewById<LinearLayout>(R.id.theme_picker_options)
        val cancelBtn = contentView.findViewById<TextView>(R.id.theme_picker_cancel)

        val dialogBg = Color.parseColor(if (isPocket) "#111111" else "#211F26")
        val cardIdleBg = Color.parseColor(if (isPocket) "#181818" else "#2B2930")
        val cardActiveBg = Color.parseColor(if (isPocket) "#201412" else "#4F378B")
        val strokeIdle = if (isPocket) Color.parseColor("#26FFFFFF") else Color.TRANSPARENT
        val strokeActive = Color.parseColor(if (isPocket) "#FF4D2D" else "#D0BCFF")
        val ink = Color.parseColor(if (isPocket) "#FAFAFA" else "#E6E0E9")
        val inkMuted = Color.parseColor(if (isPocket) "#8E8E93" else "#CAC4D0")
        val activeBadgeBg = Color.parseColor(if (isPocket) "#FF4D2D" else "#D0BCFF")
        val activeBadgeInk = Color.parseColor(if (isPocket) "#080808" else "#1D192B")
        val cardRadius = (if (isPocket) 10f else 20f) * density
        val dialogRadius = (if (isPocket) 12f else 28f) * density

        contentView.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dialogRadius
            setColor(dialogBg)
            if (isPocket) {
                setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#2EFFFFFF"))
            }
        }

        val dialog = InstrumentDialogHelper.builder(activity)
            .setView(contentView)
            .create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val displayFont = AppThemeManager.resolveFont(activity, R.attr.udFontDisplay)
        val monoFont = AppThemeManager.resolveFont(activity, R.attr.udFontMono)

        modes.forEachIndexed { index, mode ->
            val selected = mode == current
            val card = buildOptionCard(
                activity = activity,
                mode = mode,
                selected = selected,
                isPocket = isPocket,
                density = density,
                cardIdleBg = cardIdleBg,
                cardActiveBg = cardActiveBg,
                strokeIdle = strokeIdle,
                strokeActive = strokeActive,
                ink = ink,
                inkMuted = inkMuted,
                activeBadgeBg = activeBadgeBg,
                activeBadgeInk = activeBadgeInk,
                cardRadius = cardRadius,
                displayFont = displayFont,
                monoFont = monoFont,
                topMarginPx = if (index > 0) (10 * density).toInt() else 0
            ) {
                dialog.dismiss()
                if (mode != current) {
                    val appCtx = activity.applicationContext
                    AppThemeManager.save(appCtx, mode)
                    WidgetUpdater.refreshAll(appCtx)
                    val restart = Intent(activity, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    activity.startActivity(restart)
                    @Suppress("DEPRECATION")
                    activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                    activity.finish()
                }
            }
            optionsContainer.addView(card)
        }

        cancelBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (if (isPocket) 8f else 999f) * density
            setColor(cardIdleBg)
            if (isPocket) setStroke((1f * density).toInt().coerceAtLeast(1), strokeIdle)
        }
        cancelBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun buildOptionCard(
        activity: Activity,
        mode: AppThemeMode,
        selected: Boolean,
        isPocket: Boolean,
        density: Float,
        cardIdleBg: Int,
        cardActiveBg: Int,
        strokeIdle: Int,
        strokeActive: Int,
        ink: Int,
        inkMuted: Int,
        activeBadgeBg: Int,
        activeBadgeInk: Int,
        cardRadius: Float,
        displayFont: Typeface?,
        monoFont: Typeface?,
        topMarginPx: Int,
        onClick: () -> Unit
    ): View {
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = (14 * density).toInt()
            setPadding(pad, pad, pad, pad)
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = cardRadius
                setColor(if (selected) cardActiveBg else cardIdleBg)
                val sw = when {
                    selected -> (1.5f * density).toInt().coerceAtLeast(1)
                    isPocket -> (1f * density).toInt().coerceAtLeast(1)
                    else -> 0
                }
                if (sw > 0) setStroke(sw, if (selected) strokeActive else strokeIdle)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = topMarginPx }
            setOnClickListener { onClick() }
        }

        val swatchStrip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = (12 * density).toInt() }
        }
        val hexes = if (mode == AppThemeMode.M3_EXPRESSIVE_BENTO) {
            listOf("#D0BCFF", "#B8F2E6", "#FFD88A")
        } else {
            listOf("#080808", "#2A1410", "#FF4D2D")
        }
        hexes.forEachIndexed { idx, hex ->
            val sz = (14 * density).toInt()
            swatchStrip.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    if (idx > 0) marginStart = (-4 * density).toInt()
                }
                background = GradientDrawable().apply {
                    shape = if (mode == AppThemeMode.POCKET_INSTRUMENT) {
                        GradientDrawable.RECTANGLE
                    } else {
                        GradientDrawable.OVAL
                    }
                    if (mode == AppThemeMode.POCKET_INSTRUMENT) cornerRadius = 3f * density
                    setColor(Color.parseColor(hex))
                    setStroke(
                        (1.5f * density).toInt().coerceAtLeast(1),
                        if (selected) cardActiveBg else cardIdleBg
                    )
                }
            })
        }
        card.addView(swatchStrip)

        val textCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(activity).apply {
            text = mode.label
            setTextColor(ink)
            textSize = 15f
            typeface = displayFont ?: Typeface.DEFAULT_BOLD
        })
        textCol.addView(TextView(activity).apply {
            text = mode.subtitle
            setTextColor(inkMuted)
            textSize = 11.5f
            setPadding(0, (2 * density).toInt(), 0, 0)
            if (monoFont != null) typeface = monoFont
        })
        card.addView(textCol)

        if (selected) {
            card.addView(TextView(activity).apply {
                text = "ACTIVE"
                setTextColor(activeBadgeInk)
                textSize = 9.5f
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD)
                else typeface = Typeface.DEFAULT_BOLD
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = (if (isPocket) 4f else 999f) * density
                    setColor(activeBadgeBg)
                }
            })
        }

        return card
    }
}
