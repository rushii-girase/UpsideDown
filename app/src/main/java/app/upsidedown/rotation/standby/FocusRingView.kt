package app.upsidedown.rotation.standby

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class FocusRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val isPocket = AppThemeManager.isPocket(context)
    private val isExpressive = AppThemeManager.isExpressive(context)
    private val strokePx = (if (isExpressive) 11f else 6f) * density
    private val rect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isPocket) 2f * density else strokePx
        color = if (isExpressive) Color.parseColor("#33CAC4D0") else ContextCompat.getColor(context, R.color.oled_border)
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isPocket) 2.5f * density else strokePx
        color = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
    }

    private var displayedProgress = 0f
    private var animator: ValueAnimator? = null

    var progress: Float = 0f
        set(value) {
            val target = value.coerceIn(0f, 1f)
            if (target == field) return
            field = target
            animator?.cancel()
            if (target == 0f || kotlin.math.abs(target - displayedProgress) > 0.25f) {
                displayedProgress = target
                invalidate()
            } else {
                animator = ValueAnimator.ofFloat(displayedProgress, target).apply {
                    duration = 250L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener {
                        displayedProgress = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }

    fun setColors(accentColor: Int, trackColor: Int) {
        progressPaint.color = accentColor
        trackPaint.color = trackColor
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isPocket) {
            val cx = width / 2f
            val cy = height / 2f
            val outer = min(cx, cy) - 2f * density
            if (outer <= 0f) return
            val totalTicks = 48
            val activeTicks = (displayedProgress * totalTicks).toInt().coerceIn(0, totalTicks)
            val baseLen = 9f * density
            val cardinalLen = 13f * density
            for (i in 0 until totalTicks) {
                val angle = Math.toRadians((i * (360.0 / totalTicks) - 90.0))
                val isCardinal = i % 12 == 0
                val inner = outer - if (isCardinal) cardinalLen else baseLen
                val paint = if (i < activeTicks) progressPaint else trackPaint
                canvas.drawLine(
                    cx + (cos(angle) * inner).toFloat(),
                    cy + (sin(angle) * inner).toFloat(),
                    cx + (cos(angle) * outer).toFloat(),
                    cy + (sin(angle) * outer).toFloat(),
                    paint
                )
            }
            return
        }

        val pad = strokePx / 2f + 2f
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, trackPaint)
        if (displayedProgress > 0f) {
            canvas.drawArc(rect, -90f, 360f * displayedProgress, false, progressPaint)
        }
    }
}
