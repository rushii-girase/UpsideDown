package app.upsidedown.rotation.standby

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R

class FocusRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val strokePx = 6f * resources.displayMetrics.density
    private val rect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        color = ContextCompat.getColor(context, R.color.oled_border)
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        color = ContextCompat.getColor(context, R.color.primary)
        strokeCap = Paint.Cap.ROUND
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
        val pad = strokePx / 2f + 2f
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, trackPaint)
        if (displayedProgress > 0f) {
            canvas.drawArc(rect, -90f, 360f * displayedProgress, false, progressPaint)
        }
    }
}
