package app.upsidedown.rotation.battery

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class BatteryRingGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val isPocket: Boolean = run {
        val tv = TypedValue()
        if (context.theme.resolveAttribute(R.attr.udIsPocketTheme, tv, true)) {
            tv.data != 0
        } else {
            AppThemeManager.isPocket(context)
        }
    }
    private val isExpressive: Boolean = !isPocket && run {
        val tv = TypedValue()
        if (context.theme.resolveAttribute(R.attr.udIsExpressiveTheme, tv, true)) {
            tv.data != 0
        } else {
            AppThemeManager.isExpressive(context)
        }
    }

    private val accentColor = AppThemeManager.resolveColor(
        context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary)
    )
    private val secondaryAccentColor = AppThemeManager.resolveColor(
        context, R.attr.udSecondaryAccent, Color.parseColor("#B8F2E6")
    )
    private val elevatedColor = AppThemeManager.resolveColor(
        context, R.attr.udCardElevated, ContextCompat.getColor(context, R.color.surface_container_high)
    )
    private val inkColor = AppThemeManager.resolveColor(
        context, R.attr.udInk, ContextCompat.getColor(context, R.color.on_surface)
    )

    private val classicStrokePx = 7f * density
    private val pocketStrokePx = 6.5f * density
    private val expressiveStrokePx = 11f * density
    private val tickCount = 40
    private val rect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isExpressive) expressiveStrokePx else classicStrokePx
        color = if (isExpressive) {
            Color.argb(
                0x26,
                Color.red(secondaryAccentColor),
                Color.green(secondaryAccentColor),
                Color.blue(secondaryAccentColor)
            )
        } else {
            elevatedColor
        }
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            isPocket -> pocketStrokePx
            isExpressive -> expressiveStrokePx
            else -> classicStrokePx
        }
        color = if (isExpressive) secondaryAccentColor else accentColor
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.BUTT
        color = Color.argb(0x2E, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
    }

    var percent: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isExpressive) {
            val size = min(width, height).toFloat()
            val pad = expressiveStrokePx / 2f + 2f * density
            val cx = width / 2f
            val cy = height / 2f
            val radius = (size / 2f - pad).coerceAtLeast(0f)
            if (radius <= 0f) return
            rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawOval(rect, trackPaint)
            if (percent > 0) {
                canvas.drawArc(rect, -90f, 360f * (percent / 100f), false, progressPaint)
            }
            return
        }
        if (!isPocket) {
            val pad = classicStrokePx / 2f + 2f
            rect.set(pad, pad, width - pad, height - pad)
            canvas.drawOval(rect, trackPaint)
            if (percent > 0) {
                canvas.drawArc(rect, -90f, 360f * (percent / 100f), false, progressPaint)
            }
            return
        }

        val size = min(width, height).toFloat()
        val pad = pocketStrokePx / 2f + 3f * density
        val cx = width / 2f
        val cy = height / 2f
        val radius = (size / 2f - pad).coerceAtLeast(0f)
        if (radius <= 0f) return

        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val sweep = 360f * (percent / 100f)

        // Draw unfilled radial tick marks seated on the exact same radius as the solid arc.
        val innerR = radius - pocketStrokePx / 2f
        val outerR = radius + pocketStrokePx / 2f
        val stepDeg = 360f / tickCount
        for (i in 0 until tickCount) {
            val offsetDeg = i * stepDeg
            if (sweep > 0f && offsetDeg < sweep - 0.5f) continue
            val rad = Math.toRadians((-90f + offsetDeg).toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            canvas.drawLine(
                cx + cosA * innerR,
                cy + sinA * innerR,
                cx + cosA * outerR,
                cy + sinA * outerR,
                tickPaint
            )
        }

        if (sweep > 0f) {
            canvas.drawArc(rect, -90f, sweep, false, progressPaint)
        }
    }
}
