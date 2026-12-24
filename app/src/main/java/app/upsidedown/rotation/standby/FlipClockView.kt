package app.upsidedown.rotation.standby

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager

class FlipClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val isPocket = AppThemeManager.isPocket(context)
    private val isExpressive = AppThemeManager.isExpressive(context)
    private val tileRect = RectF()
    private val displayTypeface: Typeface? = AppThemeManager.resolveFont(context, R.attr.udFontDisplay)
        ?: ResourcesCompat.getFont(
            context,
            when {
                isPocket -> R.font.space_grotesk
                isExpressive -> R.font.outfit
                else -> R.font.red_hat_display
            }
        )

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = if (isExpressive) Color.parseColor("#1D1B22") else ContextCompat.getColor(context, R.color.oled_surface)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (isPocket) 1f else 1.25f) * density
        color = ContextCompat.getColor(context, R.color.oled_border)
    }
    private val splitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (isExpressive) 1.5f else 2f) * density
        color = Color.BLACK
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = if (isExpressive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(displayTypeface ?: Typeface.SANS_SERIF, 800, false)
        } else {
            Typeface.create(displayTypeface ?: Typeface.SANS_SERIF, Typeface.BOLD)
        }
        fontFeatureSettings = "tnum"
        color = ContextCompat.getColor(context, R.color.oled_ink)
    }

    private var hourText = "10"
    private var minuteText = "42"
    private var accentColor = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    private var inkColor = ContextCompat.getColor(context, R.color.oled_ink)

    fun setTimeText(hour: String, minute: String) {
        hourText = hour
        minuteText = minute
        invalidate()
    }

    fun setColors(accent: Int, ink: Int, surface: Int, border: Int) {
        accentColor = accent
        inkColor = ink
        tilePaint.color = surface
        borderPaint.color = border
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val gap = (if (isPocket) 12f else 14f) * density
        val tileW = (width - gap) / 2f
        val tileH = height.toFloat()
        if (tileW <= 0f || tileH <= 0f) return
        val radius = (if (isPocket) 10f else 24f) * density

        textPaint.textSize = (tileH * 0.56f).coerceAtMost(tileW * 0.62f)
        val metrics = textPaint.fontMetrics
        val baselineY = tileH / 2f - (metrics.ascent + metrics.descent) / 2f

        // Hour tile
        tileRect.set(0f, 0f, tileW, tileH)
        canvas.drawRoundRect(tileRect, radius, radius, tilePaint)
        if (!isExpressive) canvas.drawRoundRect(tileRect, radius, radius, borderPaint)
        textPaint.color = inkColor
        canvas.drawText(hourText, tileW / 2f, baselineY, textPaint)
        canvas.drawLine(0f, tileH / 2f, tileW, tileH / 2f, splitPaint)

        // Minute tile
        val rightLeft = tileW + gap
        tileRect.set(rightLeft, 0f, width.toFloat(), tileH)
        canvas.drawRoundRect(tileRect, radius, radius, tilePaint)
        if (!isExpressive) canvas.drawRoundRect(tileRect, radius, radius, borderPaint)
        textPaint.color = accentColor
        canvas.drawText(minuteText, rightLeft + tileW / 2f, baselineY, textPaint)
        canvas.drawLine(rightLeft, tileH / 2f, width.toFloat(), tileH / 2f, splitPaint)
    }
}
