package app.upsidedown.rotation.network

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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

class NetworkChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface OnScrubListener {
        fun onScrub(point: NetworkChartPoint?, formattedText: String?)
    }

    var onScrubListener: OnScrubListener? = null

    private val density = resources.displayMetrics.density
    private val primaryColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    private val selectedBarColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udOnAccentContainer, Color.parseColor("#A8EEF8"))
    private val secondaryColor = Color.parseColor("#E07A5F")
    private val gridColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udOutline, ContextCompat.getColor(context, R.color.outline_variant))
    private val labelColor = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(context, R.attr.udInkMuted, ContextCompat.getColor(context, R.color.on_surface_variant))

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = primaryColor
    }
    private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        strokeCap = Paint.Cap.ROUND
        color = secondaryColor
    }
    private val barPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = primaryColor
    }
    private val barSecondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = secondaryColor
    }
    private val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#272B2B")
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
    private val secondaryPath = Path()
    private val barRect = RectF()
    private val timeFormatShort = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val timeFormatDate = SimpleDateFormat("MMM d", Locale.getDefault())
    private val timeFormatFull = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

    private var allPoints: List<NetworkChartPoint> = emptyList()
    private var metric: NetworkChartMetric = NetworkChartMetric.TOTAL
    private var hourlyMode = true
    private var barMode = false
    private var zoomFactor = 1f
    private var panOffset = 0f
    private var scrubIndex = -1

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoomFactor = (zoomFactor * detector.scaleFactor).coerceIn(1f, 8f)
                invalidate()
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                zoomFactor = 1f
                panOffset = 0f
                scrubIndex = -1
                onScrubListener?.onScrub(null, null)
                invalidate()
                return true
            }

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (zoomFactor > 1.01f && width > 0) {
                    panOffset = (panOffset - distanceX / width).coerceIn(0f, 1f - 1f / zoomFactor)
                    invalidate()
                    return true
                }
                return false
            }
        }
    )

    fun setData(
        points: List<NetworkChartPoint>,
        metric: NetworkChartMetric,
        hourly: Boolean,
        useBars: Boolean = false
    ) {
        this.allPoints = points
        this.metric = metric
        this.hourlyMode = hourly
        this.barMode = useBars
        this.scrubIndex = -1
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && allPoints.isNotEmpty()) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val plotLeft = 44f * density
                    val plotRight = width - 12f * density
                    val ratio = ((event.x - plotLeft) / (plotRight - plotLeft).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val visible = visibleWindow()
                    if (visible.isNotEmpty()) {
                        val idx = if (barMode) {
                            (ratio * visible.size).toInt().coerceIn(0, visible.lastIndex)
                        } else {
                            val minTs = visible.first().timestampMs
                            val maxTs = visible.last().timestampMs
                            val targetTs = minTs + ((maxTs - minTs) * ratio).toLong()
                            NetworkChartPolicy.findNearestIndex(visible, targetTs)
                        }
                        if (idx >= 0) {
                            val pt = visible[idx]
                            scrubIndex = allPoints.indexOf(pt)
                            val dateFmt = if (barMode && !hourlyMode) timeFormatDate else timeFormatFull
                            val formatted = String.format(
                                Locale.US,
                                "%s · %.1f %s",
                                dateFmt.format(Date(pt.timestampMs)),
                                pt.primaryValue,
                                metric.unit
                            )
                            onScrubListener?.onScrub(pt, formatted)
                        }
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun visibleWindow(): List<NetworkChartPoint> {
        if (allPoints.size < 2 || zoomFactor <= 1.01f) return allPoints
        val count = (allPoints.size / zoomFactor).toInt().coerceAtLeast(2)
        val startIdx = (panOffset * allPoints.size).toInt().coerceIn(0, (allPoints.size - count).coerceAtLeast(0))
        return allPoints.subList(startIdx, (startIdx + count).coerceAtMost(allPoints.size))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val plotLeft = 44f * density
        val plotTop = 12f * density
        val plotRight = width - 12f * density
        val plotBottom = height - 24f * density
        val plotW = (plotRight - plotLeft).coerceAtLeast(1f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(1f)

        // Horizontal gridlines
        for (i in 0..3) {
            val y = plotTop + plotH * (i / 3f)
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint)
        }

        val visible = visibleWindow()
        if (visible.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                "No logged data for this range yet",
                plotLeft + plotW / 2f,
                plotTop + plotH / 2f,
                textPaint
            )
            return
        }

        val (minY, maxY) = NetworkChartPolicy.yBounds(visible)
        val spanY = (maxY - minY).coerceAtLeast(0.01)

        // Y-axis labels
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(String.format(Locale.US, "%.0f", maxY), plotLeft - 6f * density, plotTop + 8f * density, textPaint)
        canvas.drawText(String.format(Locale.US, "%.0f", (maxY + minY) / 2.0), plotLeft - 6f * density, plotTop + plotH / 2f + 3f * density, textPaint)
        canvas.drawText("0", plotLeft - 6f * density, plotBottom, textPaint)

        if (barMode) {
            drawBars(canvas, visible, plotLeft, plotTop, plotW, plotH, plotBottom, minY, spanY)
        } else {
            drawLineArea(canvas, visible, plotLeft, plotTop, plotRight, plotW, plotH, plotBottom, minY, spanY)
        }

        val minTs = visible.first().timestampMs
        val maxTs = visible.last().timestampMs
        val fmt = if (hourlyMode) timeFormatShort else timeFormatDate
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(fmt.format(Date(minTs)), plotLeft, height - 6f * density, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(fmt.format(Date(maxTs)), plotRight, height - 6f * density, textPaint)
    }

    private fun drawBars(
        canvas: Canvas,
        visible: List<NetworkChartPoint>,
        plotLeft: Float,
        plotTop: Float,
        plotW: Float,
        plotH: Float,
        plotBottom: Float,
        minY: Double,
        spanY: Double
    ) {
        val slotW = plotW / visible.size.coerceAtLeast(1)
        val barW = (slotW * 0.62f).coerceIn(4f * density, 26f * density)
        val radius = (barW / 3f).coerceAtMost(6f * density)

        for (i in visible.indices) {
            val pt = visible[i]
            val cx = plotLeft + slotW * i + slotW / 2f
            val left = cx - barW / 2f
            val right = cx + barW / 2f

            // Background slot track
            barRect.set(left, plotTop, right, plotBottom)
            canvas.drawRoundRect(barRect, radius, radius, barTrackPaint)

            val isSelected = scrubIndex >= 0 && allPoints.getOrNull(scrubIndex) == pt
            barPrimaryPaint.color = if (isSelected) selectedBarColor else primaryColor

            val primaryH = (((pt.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f)) * plotH
            if (primaryH > 1f) {
                barRect.set(left, plotBottom - primaryH, right, plotBottom)
                canvas.drawRoundRect(barRect, radius, radius, barPrimaryPaint)
            }

            // Optional secondary bar portion (e.g., Mobile share inside Total)
            val sec = pt.secondaryValue
            if (sec != null && sec > 0.0) {
                val secH = (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f)) * plotH
                if (secH > 1f) {
                    barRect.set(left, plotBottom - secH, right, plotBottom)
                    canvas.drawRoundRect(barRect, radius, radius, barSecondaryPaint)
                }
            }
        }
    }

    private fun drawLineArea(
        canvas: Canvas,
        visible: List<NetworkChartPoint>,
        plotLeft: Float,
        plotTop: Float,
        plotRight: Float,
        plotW: Float,
        plotH: Float,
        plotBottom: Float,
        minY: Double,
        spanY: Double
    ) {
        linePath.reset()
        fillPath.reset()
        secondaryPath.reset()
        var hasSecondary = false

        val minTs = visible.first().timestampMs
        val maxTs = visible.last().timestampMs
        val spanTs = (maxTs - minTs).coerceAtLeast(1L).toFloat()

        for (i in visible.indices) {
            val p = visible[i]
            val x = if (visible.size == 1) plotLeft + plotW / 2f else plotLeft + ((p.timestampMs - minTs) / spanTs) * plotW
            val y = plotBottom - (((p.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, plotBottom)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            val sec = p.secondaryValue
            if (sec != null) {
                val sy = plotBottom - (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
                if (!hasSecondary) {
                    secondaryPath.moveTo(x, sy)
                    hasSecondary = true
                } else {
                    secondaryPath.lineTo(x, sy)
                }
            }
        }

        val lastX = if (visible.size == 1) plotLeft + plotW / 2f else plotRight
        fillPath.lineTo(lastX, plotBottom)
        fillPath.close()

        fillPaint.shader = LinearGradient(
            0f, plotTop, 0f, plotBottom,
            Color.argb(72, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Color.argb(4, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)
        if (hasSecondary) canvas.drawPath(secondaryPath, secondaryPaint)

        if (scrubIndex in allPoints.indices) {
            val sp = allPoints[scrubIndex]
            if (sp.timestampMs in minTs..maxTs) {
                val sx = if (visible.size == 1) plotLeft + plotW / 2f else plotLeft + ((sp.timestampMs - minTs) / spanTs) * plotW
                val sy = plotBottom - (((sp.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
                canvas.drawLine(sx, plotTop, sx, plotBottom, crosshairPaint)
                canvas.drawCircle(sx, sy, 4.5f * density, dotPaint)
            }
        }
    }
}
