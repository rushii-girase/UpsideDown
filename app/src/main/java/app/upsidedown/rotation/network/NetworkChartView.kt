package app.upsidedown.rotation.network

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
    private val selectedBarColor = if (isExpressive) {
        Color.parseColor("#EADDFF")
    } else {
        AppThemeManager.resolveColor(
            context, R.attr.udOnAccentContainer, ContextCompat.getColor(context, R.color.on_primary_container)
        )
    }
    private val secondaryColor = if (isExpressive) {
        AppThemeManager.resolveColor(context, R.attr.udTertiaryAccent, Color.parseColor("#FFD88A"))
    } else {
        AppThemeManager.resolveColor(
            context, R.attr.udSeriesSecondary, ContextCompat.getColor(context, R.color.secondary)
        )
    }
    private val trackColor = if (isExpressive) {
        Color.parseColor("#2B2930")
    } else {
        AppThemeManager.resolveColor(
            context, R.attr.udCardElevated, ContextCompat.getColor(context, R.color.surface_container_high)
        )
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
        color = primaryColor
    }
    private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            isPocket -> 1.2f * density
            isExpressive -> 1.6f * density
            else -> 1.4f * density
        }
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        if (isExpressive) strokeJoin = Paint.Join.ROUND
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
        color = trackColor
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
        color = primaryColor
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
    private val secondaryPath = Path()
    private val wellClipPath = Path()
    private val wellRect = RectF()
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
        val wellRadius = if (isExpressive) 20f * density else 6f * density

        if (isPocket || isExpressive) {
            wellRect.set(plotLeft, plotTop, plotRight, plotBottom)
            canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBgPaint)
        }

        // Horizontal gridlines
        for (i in 0..3) {
            if ((isPocket || isExpressive) && (i == 0 || i == 3)) continue
            val y = plotTop + plotH * (i / 3f)
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint)
        }

        val visible = visibleWindow()
        if (visible.isEmpty()) {
            if (isPocket) {
                canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBorderPaint)
            }
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                "No logged data for this range yet",
                plotLeft + plotW / 2f,
                plotTop + plotH / 2f + 3f * density,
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
            drawBars(canvas, visible, plotLeft, plotTop, plotW, plotH, plotBottom, minY, spanY, wellRadius)
        } else {
            drawLineArea(canvas, visible, plotLeft, plotTop, plotRight, plotW, plotH, plotBottom, minY, spanY)
        }

        if (isPocket) {
            canvas.drawRoundRect(wellRect, wellRadius, wellRadius, wellBorderPaint)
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
        spanY: Double,
        wellRadius: Float
    ) {
        val innerTop = if (isPocket || isExpressive) plotTop + 4f * density else plotTop
        val innerBottom = if (isPocket || isExpressive) plotBottom - 3f * density else plotBottom
        val innerH = (innerBottom - innerTop).coerceAtLeast(1f)
        val slotW = plotW / visible.size.coerceAtLeast(1)
        val barW = if (isPocket) {
            (slotW * 0.58f).coerceIn(3f * density, 22f * density).coerceAtMost(slotW * 0.85f)
        } else {
            (slotW * 0.62f).coerceIn(4f * density, 26f * density)
        }
        val radius = when {
            isPocket -> 2f * density
            isExpressive -> (barW / 2f).coerceAtMost(8f * density)
            else -> (barW / 3f).coerceAtMost(6f * density)
        }
        val gapPx = 1.5f * density
        var selectedCx = -1f

        if (isExpressive) {
            wellClipPath.reset()
            wellClipPath.addRoundRect(wellRect, wellRadius, wellRadius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(wellClipPath)
        }

        for (i in visible.indices) {
            val pt = visible[i]
            val cx = plotLeft + slotW * i + slotW / 2f
            val left = cx - barW / 2f
            val right = cx + barW / 2f

            // Background slot track
            barRect.set(left, innerTop, right, innerBottom)
            canvas.drawRoundRect(barRect, radius, radius, barTrackPaint)

            val isSelected = scrubIndex >= 0 && allPoints.getOrNull(scrubIndex) == pt
            if (isSelected) selectedCx = cx
            barPrimaryPaint.color = if (isSelected) selectedBarColor else primaryColor

            val primaryH = (((pt.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f)) * innerH
            val sec = pt.secondaryValue

            if (!isPocket && !isExpressive) {
                if (primaryH > 1f) {
                    barRect.set(left, innerBottom - primaryH, right, innerBottom)
                    canvas.drawRoundRect(barRect, radius, radius, barPrimaryPaint)
                }
                if (sec != null && sec > 0.0) {
                    val secH = (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f)) * innerH
                    if (secH > 1f) {
                        barRect.set(left, innerBottom - secH, right, innerBottom)
                        canvas.drawRoundRect(barRect, radius, radius, barSecondaryPaint)
                    }
                }
            } else if (metric == NetworkChartMetric.TOTAL && sec != null && sec >= 0.0) {
                // TOTAL stores (mobile + wifi) in primaryValue and mobile in secondaryValue.
                // Stitch Pocket Instrument geometry: Signal Orange bottom = Mobile, muted gray top = Wi-Fi.
                val mobileH = (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f)) * innerH
                val topY = (innerBottom - primaryH).coerceIn(innerTop, innerBottom)
                if (mobileH > 1f) {
                    val mobileTop = (innerBottom - mobileH).coerceIn(topY, innerBottom)
                    barRect.set(left, mobileTop, right, innerBottom)
                    canvas.drawRoundRect(barRect, radius, radius, barPrimaryPaint)
                    val wifiBottom = mobileTop - gapPx
                    if (wifiBottom - topY > 1f) {
                        barRect.set(left, topY, right, wifiBottom)
                        canvas.drawRoundRect(barRect, radius, radius, barSecondaryPaint)
                    }
                } else if (primaryH > 1f) {
                    barRect.set(left, topY, right, innerBottom)
                    canvas.drawRoundRect(barRect, radius, radius, barSecondaryPaint)
                }
            } else {
                // Non-TOTAL series: secondaryValue is a sub-slice inside [topY, innerBottom] (e.g., tx inside rx+tx).
                val topY = (innerBottom - primaryH).coerceIn(innerTop, innerBottom)
                if (sec != null && sec > 0.0) {
                    val secH = (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f)) * innerH
                    val secTop = (innerBottom - secH).coerceIn(topY, innerBottom)
                    if (innerBottom - secTop > 1f) {
                        barRect.set(left, secTop, right, innerBottom)
                        canvas.drawRoundRect(barRect, radius, radius, barSecondaryPaint)
                    }
                    val remBottom = secTop - gapPx
                    if (remBottom - topY > 1f) {
                        barRect.set(left, topY, right, remBottom)
                        canvas.drawRoundRect(barRect, radius, radius, barPrimaryPaint)
                    }
                } else if (primaryH > 1f) {
                    barRect.set(left, topY, right, innerBottom)
                    canvas.drawRoundRect(barRect, radius, radius, barPrimaryPaint)
                }
            }
        }

        if (isExpressive) {
            canvas.restore()
        }

        if (isPocket && selectedCx >= 0f) {
            canvas.drawLine(selectedCx, plotTop, selectedCx, plotBottom, crosshairPaint)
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

        var prevX = 0f
        var prevY = 0f
        var prevSx = 0f
        var prevSy = 0f
        for (i in visible.indices) {
            val p = visible[i]
            val x = if (visible.size == 1) plotLeft + plotW / 2f else plotLeft + ((p.timestampMs - minTs) / spanTs) * plotW
            val y = plotBottom - (((p.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, plotBottom)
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
            val sec = p.secondaryValue
            if (sec != null) {
                val sy = plotBottom - (((sec - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
                if (!hasSecondary) {
                    secondaryPath.moveTo(x, sy)
                    hasSecondary = true
                } else if (isExpressive) {
                    val midX = (prevSx + x) / 2f
                    secondaryPath.cubicTo(midX, prevSy, midX, sy, x, sy)
                } else {
                    secondaryPath.lineTo(x, sy)
                }
                prevSx = x
                prevSy = sy
            }
        }

        val lastX = if (visible.size == 1) plotLeft + plotW / 2f else plotRight
        fillPath.lineTo(lastX, plotBottom)
        fillPath.close()

        val topAlpha = when {
            isPocket -> 0x33
            isExpressive -> 0x44
            else -> 72
        }
        val bottomAlpha = when {
            isPocket -> 0
            isExpressive -> 0
            else -> 4
        }
        fillPaint.shader = LinearGradient(
            0f, plotTop, 0f, plotBottom,
            Color.argb(topAlpha, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Color.argb(bottomAlpha, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Shader.TileMode.CLAMP
        )

        if (isPocket || isExpressive) {
            val clipRadius = if (isExpressive) 20f * density else 6f * density
            wellClipPath.reset()
            wellClipPath.addRoundRect(wellRect, clipRadius, clipRadius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(wellClipPath)
        }

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)
        if (hasSecondary) canvas.drawPath(secondaryPath, secondaryPaint)

        if (isPocket || isExpressive) {
            canvas.restore()
        }

        if (scrubIndex in allPoints.indices) {
            val sp = allPoints[scrubIndex]
            if (sp.timestampMs in minTs..maxTs) {
                val sx = if (visible.size == 1) plotLeft + plotW / 2f else plotLeft + ((sp.timestampMs - minTs) / spanTs) * plotW
                val sy = plotBottom - (((sp.primaryValue - minY) / spanY).toFloat().coerceIn(0f, 1f) * plotH)
                canvas.drawLine(sx, plotTop, sx, plotBottom, crosshairPaint)
                when {
                    isPocket -> {
                        canvas.drawCircle(sx, sy, 4f * density, dotPaint)
                        canvas.drawCircle(sx, sy, 4f * density, dotRingPaint)
                    }
                    isExpressive -> {
                        canvas.drawCircle(sx, sy, 5f * density, dotPaint)
                        canvas.drawCircle(sx, sy, 5f * density, dotHaloPaint)
                    }
                    else -> {
                        canvas.drawCircle(sx, sy, 4.5f * density, dotPaint)
                    }
                }
            }
        }
    }
}
