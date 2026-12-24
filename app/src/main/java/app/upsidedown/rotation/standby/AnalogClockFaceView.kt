package app.upsidedown.rotation.standby

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class AnalogClockFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val isPocket = AppThemeManager.isPocket(context)
    private val isExpressive = AppThemeManager.isExpressive(context)
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.oled_surface)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (isPocket) 1f else 1.25f) * density
        color = ContextCompat.getColor(context, R.color.oled_border)
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.oled_muted)
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.oled_ink)
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        strokeWidth = (if (isPocket) 1.5f else 2f) * density
        color = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    }
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    }

    private var hours = 10
    private var minutes = 42
    private var seconds = 0

    fun setTime(calendar: Calendar) {
        hours = calendar.get(Calendar.HOUR)
        minutes = calendar.get(Calendar.MINUTE)
        seconds = calendar.get(Calendar.SECOND)
        invalidate()
    }

    fun setColors(accentColor: Int, inkColor: Int, mutedColor: Int, surfaceColor: Int, borderColor: Int) {
        facePaint.color = surfaceColor
        ringPaint.color = borderColor
        tickPaint.color = mutedColor
        handPaint.color = inkColor
        secondPaint.color = accentColor
        capPaint.color = accentColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(cx, cy) - 4f * density
        if (radius <= 0f) return

        canvas.drawCircle(cx, cy, radius, facePaint)
        canvas.drawCircle(cx, cy, radius, ringPaint)

        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val cardinal = i % 3 == 0
            val outer = radius - (if (isPocket) 8f else 10f) * density
            val inner = outer - (if (isPocket) {
                if (cardinal) 14f else 7f
            } else {
                if (cardinal) 12f else 6f
            }) * density
            tickPaint.strokeWidth = (when {
                isPocket -> if (cardinal) 3.2f else 1.4f
                isExpressive -> if (cardinal) 4f else 2.2f
                else -> if (cardinal) 3f else 1.5f
            }) * density
            canvas.drawLine(
                cx + (cos(angle) * inner).toFloat(),
                cy + (sin(angle) * inner).toFloat(),
                cx + (cos(angle) * outer).toFloat(),
                cy + (sin(angle) * outer).toFloat(),
                tickPaint
            )
        }

        val hourAngle = Math.toRadians((((hours % 12) + minutes / 60f) * 30f - 90f).toDouble())
        val minuteAngle = Math.toRadians(((minutes + seconds / 60f) * 6f - 90f).toDouble())
        val secondAngle = Math.toRadians((seconds * 6f - 90f).toDouble())

        if (isPocket) {
            // Braun / Teenage Engineering crisp rectangular hands + counterbalance tail
            handPaint.strokeWidth = 3.5f * density
            drawHand(canvas, cx, cy, hourAngle, radius * 0.50f, handPaint)

            handPaint.strokeWidth = 2.2f * density
            drawHand(canvas, cx, cy, minuteAngle, radius * 0.74f, handPaint)

            val tailLen = radius * 0.20f
            canvas.drawLine(
                cx - (cos(secondAngle) * tailLen).toFloat(),
                cy - (sin(secondAngle) * tailLen).toFloat(),
                cx + (cos(secondAngle) * radius * 0.82f).toFloat(),
                cy + (sin(secondAngle) * radius * 0.82f).toFloat(),
                secondPaint
            )
            canvas.drawCircle(cx, cy, 3.5f * density, capPaint)
        } else if (isExpressive) {
            handPaint.strokeWidth = 6.5f * density
            drawHand(canvas, cx, cy, hourAngle, radius * 0.48f, handPaint)

            handPaint.strokeWidth = 4.5f * density
            drawHand(canvas, cx, cy, minuteAngle, radius * 0.72f, handPaint)

            secondPaint.strokeWidth = 2.2f * density
            drawHand(canvas, cx, cy, secondAngle, radius * 0.80f, secondPaint)
            canvas.drawCircle(cx, cy, 5f * density, capPaint)
        } else {
            handPaint.strokeWidth = 6f * density
            drawHand(canvas, cx, cy, hourAngle, radius * 0.48f, handPaint)

            handPaint.strokeWidth = 4f * density
            drawHand(canvas, cx, cy, minuteAngle, radius * 0.72f, handPaint)

            drawHand(canvas, cx, cy, secondAngle, radius * 0.80f, secondPaint)
            canvas.drawCircle(cx, cy, 4.5f * density, capPaint)
        }
    }

    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, angleRad: Double, length: Float, paint: Paint) {
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(angleRad) * length).toFloat(),
            cy + (sin(angleRad) * length).toFloat(),
            paint
        )
    }
}
