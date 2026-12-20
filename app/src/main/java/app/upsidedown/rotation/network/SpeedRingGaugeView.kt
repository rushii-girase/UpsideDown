package app.upsidedown.rotation.network

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import kotlin.math.min

class SpeedRingGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val primaryColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    private val trackColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udOutline, ContextCompat.getColor(context, R.color.outline_variant))
    private val inkColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udInk, ContextCompat.getColor(context, R.color.on_surface))
    private val mutedColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udInkMuted, ContextCompat.getColor(context, R.color.on_surface_variant))

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f * density
        strokeCap = Paint.Cap.ROUND
        color = trackColor
        alpha = 120
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f * density
        strokeCap = Paint.Cap.ROUND
        color = primaryColor
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
        typeface = Typeface.DEFAULT_BOLD
        color = inkColor
        fontFeatureSettings = "tnum"
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * density
        color = mutedColor
        fontFeatureSettings = "tnum"
    }

    private val arcRect = RectF()
    private var progressFraction = 0f
    private var centerText = "0 B/s"
    private var subText = "LIVE"

    fun setState(fraction: Float, label: String, subtitle: String) {
        progressFraction = fraction.coerceIn(0f, 1f)
        centerText = label
        subText = subtitle
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        val inset = 8f * density
        val left = (width - size) / 2f + inset
        val top = (height - size) / 2f + inset
        arcRect.set(left, top, left + size - inset * 2f, top + size - inset * 2f)

        canvas.drawArc(arcRect, 135f, 270f, false, trackPaint)
        val sweep = 270f * progressFraction.coerceAtLeast(if (progressFraction > 0f) 0.03f else 0f)
        if (sweep > 0f) {
            canvas.drawArc(arcRect, 135f, sweep, false, arcPaint)
        }

        val cx = width / 2f
        val cy = height / 2f
        canvas.drawText(centerText, cx, cy + 2f * density, valuePaint)
        canvas.drawText(subText, cx, cy + 16f * density, subPaint)
    }
}
