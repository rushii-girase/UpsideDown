package app.upsidedown.rotation.battery

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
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

    private val primaryColor = AppThemeManager.resolveColor(
        context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary)
    )
    private val expressivePrimaryColor = AppThemeManager.resolveColor(
        context, R.attr.udSecondaryAccent, Color.parseColor("#B8F2E6")
    )
    private val seriesColor = if (isExpressive) expressivePrimaryColor else primaryColor
    private val tempColor = if (isExpressive) {
        AppThemeManager.resolveColor(context, R.attr.udTertiaryAccent, Color.parseColor("#FFD88A"))
    } else {
        AppThemeManager.resolveColor(context, R.attr.udSeriesSecondary, ContextCompat.getColor(context, R.color.secondary))
    }
    private val gridColor = AppThemeManager.resolveColor(
        context, R.attr.udOutline, ContextCompat.getColor(context, R.color.outline_variant)
    )
    private val labelColor = AppThemeManager.resolveColor(
        context, R.attr.udInkMuted, ContextCompat.getColor(context, R.color.on_surface_variant)
    )
    private val inkColor = AppThemeManager.resolveColor(
        context, R.attr.udInk, ContextCompat.getColor(context, R.color.on_surface)
    )
    private val wellBorderColor = ContextCompat.getColor(context, R.color.oled_border)
    private val wellFillColor = if (isExpressive) Color.parseColor("#1B1920") else Color.parseColor("#0A0A0B")
    private val chartTypeface = when {
        isPocket -> runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
        isExpressive -> runCatching { ResourcesCompat.getFont(context, R.font.inter) }.getOrNull()
        else -> null
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            isPocket -> 2f * density
            isExpressive -> 3f * density
            else -> 2.2f * density
        }
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = seriesColor
    }
    private val tempLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            isPocket -> 1.2f * density
            isExpressive -> 1.6f * density
            else -> 1.4f * density
        }
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        if (isExpressive) strokeJoin = Paint.Join.ROUND
        color = tempColor
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val wellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = wellFillColor
    }
    private val wellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = wellBorderColor
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        if (isPocket) {
            color = Color.argb(0x22, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
            pathEffect = DashPathEffect(floatArrayOf(3f * density, 3f * density), 0f)
        } else {
            color = gridColor
            alpha = 110
        }
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isPocket) 1f * density else 1.2f * density
        color = if (isPocket) {
            Color.argb(0x66, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        } else {
            labelColor
        }
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = seriesColor
    }
    private val dotRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = inkColor
    }
    private val dotHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#141218")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            when {
                isPocket -> 9.5f
                isExpressive -> 10f
                else -> 10.5f
            },
            resources.displayMetrics
        )
        color = labelColor
        fontFeatureSettings = "tnum"
        if (chartTypeface != null) typeface = chartTypeface
    }

    private val linePath = Path()
    private val fillPath = Path()
    private val tempPath = Path()
    private val wellClipPath = Path()
    private val wellRect = RectF()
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

        val wellRadius = if (isExpressive) 20f * density else 6f * density
        if (isPocket || isExpressive) {
            wellRect.set(left, top, right, bottom)
            canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBgPaint)
        }

        val visible = visibleSlice()
        if (visible.isEmpty()) {
            if (isPocket) {
                canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBorderPaint)
            }
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                context.getString(R.string.battery_chart_empty),
                if (isPocket || isExpressive) left + plotW / 2f else width / 2f,
                if (isPocket || isExpressive) top + plotH / 2f + 3f * density else height / 2f,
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
            if (!(isPocket || isExpressive) || i == 1) {
                canvas.drawLine(left, y, right, y, gridPaint)
            }
            val labelV = maxV - (maxV - minV) * frac
            val label = when (metric) {
                ChartMetric.LEVEL -> "${labelV.toInt()}%"
                ChartMetric.POWER -> String.format(Locale.US, "%.1f", labelV)
                ChartMetric.CURRENT -> "${labelV.toInt()}"
                ChartMetric.VOLTAGE -> String.format(Locale.US, "%.2f", labelV)
                ChartMetric.TEMP -> String.format(Locale.US, "%.0f°", labelV)
            }
            val labelY = when {
                isPocket && i == 0 -> y + 8f * density
                isPocket && i == 2 -> y
                else -> y + 3.5f * density
            }
            canvas.drawText(label, left - 6f * density, labelY, textPaint)
        }

        linePath.reset()
        fillPath.reset()
        val count = visible.size
        var prevX = 0f
        var prevY = 0f
        for (i in 0 until count) {
            val x = if (count == 1) left + plotW / 2f else left + (i.toFloat() / (count - 1)) * plotW
            val norm = ((values[i] - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val y = bottom - norm * plotH
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, bottom)
                fillPath.lineTo(x, y)
            } else if (isExpressive) {
                val midX = (prevX + x) / 2f
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            prevX = x
            prevY = y
            if (i == count - 1) {
                fillPath.lineTo(x, bottom)
                fillPath.close()
            }
        }

        val topAlpha = when {
            isPocket -> 0x33
            isExpressive -> 0x44
            else -> 65
        }
        fillPaint.shader = LinearGradient(
            0f, top, 0f, bottom,
            Color.argb(topAlpha, Color.red(seriesColor), Color.green(seriesColor), Color.blue(seriesColor)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )

        if (isPocket || isExpressive) {
            wellClipPath.reset()
            wellClipPath.addRoundRect(wellRect, wellRadius, wellRadius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(wellClipPath)
        }

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Optional temperature overlay when viewing Level (%)
        if (showTempOverlay && metric == ChartMetric.LEVEL && visible.size >= 2) {
            val temps = visible.map { it.tempTenthsC / 10f }
            val tMin = (temps.minOrNull() ?: 20f) - 2f
            val tMax = (temps.maxOrNull() ?: 45f) + 2f
            val span = (tMax - tMin).coerceAtLeast(1f)
            tempPath.reset()
            var prevTx = 0f
            var prevTy = 0f
            for (i in temps.indices) {
                val x = left + (i.toFloat() / (temps.size - 1)) * plotW
                val y = bottom - ((temps[i] - tMin) / span).coerceIn(0f, 1f) * plotH
                if (i == 0) {
                    tempPath.moveTo(x, y)
                } else if (isExpressive) {
                    val midX = (prevTx + x) / 2f
                    tempPath.cubicTo(midX, prevTy, midX, y, x, y)
                } else {
                    tempPath.lineTo(x, y)
                }
                prevTx = x
                prevTy = y
            }
            canvas.drawPath(tempPath, tempLinePaint)
        }

        if (isPocket || isExpressive) {
            canvas.restore()
            if (isPocket) {
                canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBorderPaint)
            }
        }

        // Scrub crosshair + dot
        if (scrubIndex in visible.indices) {
            val x = if (count == 1) left + plotW / 2f else left + (scrubIndex.toFloat() / (count - 1)) * plotW
            val norm = ((values[scrubIndex] - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val y = bottom - norm * plotH
            canvas.drawLine(x, top, x, bottom, crosshairPaint)
            when {
                isPocket -> {
                    canvas.drawCircle(x, y, 4f * density, dotPaint)
                    canvas.drawCircle(x, y, 4f * density, dotRingPaint)
                }
                isExpressive -> {
                    canvas.drawCircle(x, y, 5f * density, dotPaint)
                    canvas.drawCircle(x, y, 5f * density, dotHaloPaint)
                }
                else -> {
                    canvas.drawCircle(x, y, 4.5f * density, dotPaint)
                }
            }
        }
    }
}
