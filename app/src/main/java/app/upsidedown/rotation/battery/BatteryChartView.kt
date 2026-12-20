package app.upsidedown.rotation.battery

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BatteryChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface OnScrubListener {
        fun onScrub(sample: BatterySample?, formattedText: String?)
    }

    var onScrubListener: OnScrubListener? = null

    private val density = resources.displayMetrics.density
    private val primaryColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    private val tempColor = Color.parseColor("#E07A5F")
    private val gridColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udOutline, ContextCompat.getColor(context, R.color.outline_variant))
    private val labelColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udInkMuted, ContextCompat.getColor(context, R.color.on_surface_variant))

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = primaryColor
    }
    private val tempLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        strokeCap = Paint.Cap.ROUND
        color = tempColor
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = gridColor
        alpha = 110
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = labelColor
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = primaryColor
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10.5f * density
        color = labelColor
        fontFeatureSettings = "tnum"
    }

    private val linePath = Path()
    private val fillPath = Path()
    private val tempPath = Path()
    private val timeFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

    private var samples: List<BatterySample> = emptyList()
    private var metric: ChartMetric = ChartMetric.LEVEL
    private var showTempOverlay: Boolean = true
    private var zoomFactor: Float = 1f
    private var panFraction: Float = 0f
    private var scrubIndex: Int = -1
    private var lastTouchX: Float = 0f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val nextZoom = (zoomFactor * detector.scaleFactor).coerceIn(1f, 8f)
                if (nextZoom != zoomFactor) {
                    zoomFactor = nextZoom
                    panFraction = panFraction.coerceIn(0f, maxPan())
                    scrubIndex = -1
                    invalidate()
                }
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                zoomFactor = 1f
                panFraction = 0f
                scrubIndex = -1
                onScrubListener?.onScrub(null, null)
                invalidate()
                return true
            }
        }
    )

    fun setData(
        samples: List<BatterySample>,
        metric: ChartMetric,
        showTempOverlay: Boolean
    ) {
        this.samples = BatteryChartPolicy.downsample(samples, maxPoints = 240)
        this.metric = metric
        this.showTempOverlay = showTempOverlay
        this.scrubIndex = -1
        this.zoomFactor = 1f
        this.panFraction = 0f
        onScrubListener?.onScrub(null, null)
        invalidate()
    }

    private fun maxPan(): Float = (1f - 1f / zoomFactor).coerceAtLeast(0f)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (samples.isEmpty()) return false
        parent?.requestDisallowInterceptTouchEvent(true)
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        if (scaleDetector.isInProgress) return true

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                updateScrub(event.x)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 && zoomFactor > 1f) {
                    val dx = event.x - lastTouchX
                    val plotW = (width - 48f * density).coerceAtLeast(1f)
                    panFraction = (panFraction - (dx / plotW) / zoomFactor).coerceIn(0f, maxPan())
                    invalidate()
                } else if (event.pointerCount == 1) {
                    updateScrub(event.x)
                }
                lastTouchX = event.x
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun updateScrub(x: Float) {
        val visible = visibleSlice()
        if (visible.isEmpty()) return
        val left = 42f * density
        val right = width - 12f * density
        val fraction = ((x - left) / (right - left).coerceAtLeast(1f)).coerceIn(0f, 1f)
        scrubIndex = BatteryChartPolicy.nearestIndexForFraction(visible.size, fraction)
        val sample = visible.getOrNull(scrubIndex)
        if (sample != null) {
            val valStr = formatValue(BatteryChartPolicy.metricValue(sample, metric))
            val timeStr = timeFormat.format(Date(sample.timestampMs))
            onScrubListener?.onScrub(sample, "$valStr · $timeStr")
        }
        invalidate()
    }

    private fun visibleSlice(): List<BatterySample> {
        if (samples.size <= 1 || zoomFactor <= 1.01f) return samples
        val start = (panFraction * (samples.size - 1)).toInt().coerceIn(0, samples.lastIndex)
        val count = ((samples.size / zoomFactor).toInt()).coerceAtLeast(2)
        val end = (start + count).coerceAtMost(samples.size)
        return samples.subList(start, end)
    }

    private fun formatValue(value: Float): String = when (metric) {
        ChartMetric.LEVEL -> "${value.toInt()}%"
        ChartMetric.POWER -> String.format(Locale.US, "%.1f W", value)
        ChartMetric.CURRENT -> "${value.toInt()} mA"
        ChartMetric.VOLTAGE -> String.format(Locale.US, "%.2f V", value)
        ChartMetric.TEMP -> String.format(Locale.US, "%.1f°C", value)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = 42f * density
        val top = 12f * density
        val right = width - 12f * density
        val bottom = height - 18f * density
        val plotW = right - left
        val plotH = bottom - top
        if (plotW <= 0f || plotH <= 0f) return

        val visible = visibleSlice()
        if (visible.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                context.getString(R.string.battery_chart_empty),
                width / 2f,
                height / 2f,
                textPaint
            )
            return
        }

        val values = visible.map { BatteryChartPolicy.metricValue(it, metric) }
        var minV = values.minOrNull() ?: 0f
        var maxV = values.maxOrNull() ?: 100f
        if (metric == ChartMetric.LEVEL) {
            minV = 0f
            maxV = 100f
        } else if (maxV - minV < 0.01f) {
            minV -= 1f
            maxV += 1f
        }

        // Horizontal grid lines + Y labels
        textPaint.textAlign = Paint.Align.RIGHT
        for (i in 0..2) {
            val frac = i / 2f
            val y = top + plotH * frac
            canvas.drawLine(left, y, right, y, gridPaint)
            val labelV = maxV - (maxV - minV) * frac
            val label = when (metric) {
                ChartMetric.LEVEL -> "${labelV.toInt()}%"
                ChartMetric.POWER -> String.format(Locale.US, "%.1f", labelV)
                ChartMetric.CURRENT -> "${labelV.toInt()}"
                ChartMetric.VOLTAGE -> String.format(Locale.US, "%.2f", labelV)
                ChartMetric.TEMP -> String.format(Locale.US, "%.0f°", labelV)
            }
            canvas.drawText(label, left - 6f * density, y + 3.5f * density, textPaint)
        }

        linePath.reset()
        fillPath.reset()
        val count = visible.size
        for (i in 0 until count) {
            val x = if (count == 1) left + plotW / 2f else left + (i.toFloat() / (count - 1)) * plotW
            val norm = ((values[i] - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val y = bottom - norm * plotH
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, bottom)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (i == count - 1) {
                fillPath.lineTo(x, bottom)
                fillPath.close()
            }
        }

        fillPaint.shader = LinearGradient(
            0f, top, 0f, bottom,
            Color.argb(65, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Optional temperature overlay when viewing Level (%)
        if (showTempOverlay && metric == ChartMetric.LEVEL && visible.size >= 2) {
            val temps = visible.map { it.tempTenthsC / 10f }
            val tMin = (temps.minOrNull() ?: 20f) - 2f
            val tMax = (temps.maxOrNull() ?: 45f) + 2f
            val span = (tMax - tMin).coerceAtLeast(1f)
            tempPath.reset()
            for (i in temps.indices) {
                val x = left + (i.toFloat() / (temps.size - 1)) * plotW
                val y = bottom - ((temps[i] - tMin) / span).coerceIn(0f, 1f) * plotH
                if (i == 0) tempPath.moveTo(x, y) else tempPath.lineTo(x, y)
            }
            canvas.drawPath(tempPath, tempLinePaint)
        }

        // Scrub crosshair + dot
        if (scrubIndex in visible.indices) {
            val x = if (count == 1) left + plotW / 2f else left + (scrubIndex.toFloat() / (count - 1)) * plotW
            val norm = ((values[scrubIndex] - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val y = bottom - norm * plotH
            canvas.drawLine(x, top, x, bottom, crosshairPaint)
            canvas.drawCircle(x, y, 4.5f * density, dotPaint)
        }
    }
}
