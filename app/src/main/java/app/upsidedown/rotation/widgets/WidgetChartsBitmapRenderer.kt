package app.upsidedown.rotation.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatterySample
import app.upsidedown.rotation.theme.AppThemeManager
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object WidgetChartsBitmapRenderer {

    private val CLASSIC_DISCHARGE_COLOR = Color.parseColor("#E07A5F")
    private val POCKET_DISCHARGE_COLOR = Color.parseColor("#A1A1AA")
    private val EXPRESSIVE_DISCHARGE_COLOR = Color.parseColor("#FFD88A")

    /**
     * 6h battery level sparkline with vertical gradient fill and active endpoint dot.
     * Text hints are rendered as real XML TextViews so they are never stretched by launchers.
     */
    fun renderSparkline(
        context: Context,
        samples: List<BatterySample>,
        fallbackPercent: Int,
        isCharging: Boolean,
        accentColor: Int,
        dischargeColor: Int = when {
            AppThemeManager.isExpressive(context) -> EXPRESSIVE_DISCHARGE_COLOR
            AppThemeManager.isPocket(context) -> POCKET_DISCHARGE_COLOR
            else -> CLASSIC_DISCHARGE_COLOR
        },
        widthPx: Int = 640,
        heightPx: Int = 200,
        isPocket: Boolean = AppThemeManager.isPocket(context),
        isExpressive: Boolean = AppThemeManager.isExpressive(context)
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val padX = 20f
        val padTop = 20f
        val padBottom = 20f
        val plotW = (widthPx - padX * 2f).coerceAtLeast(1f)
        val plotH = (heightPx - padTop - padBottom).coerceAtLeast(1f)

        // Subtle dashed horizontal baseline grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isExpressive -> Color.parseColor("#1FE6E0E9")
                isPocket -> Color.parseColor("#22FFFFFF")
                else -> Color.parseColor("#663F484A")
            }
            strokeWidth = if (isPocket && !isExpressive) 1.5f else 1.6f
            pathEffect = DashPathEffect(if (isPocket && !isExpressive) floatArrayOf(6f, 6f) else floatArrayOf(8f, 8f), 0f)
        }
        canvas.drawLine(padX, padTop, widthPx - padX, padTop, gridPaint)
        canvas.drawLine(padX, padTop + plotH / 2f, widthPx - padX, padTop + plotH / 2f, gridPaint)
        canvas.drawLine(padX, padTop + plotH, widthPx - padX, padTop + plotH, gridPaint)

        val points: List<Triple<Float, Float, Boolean>> = if (samples.size >= 2) {
            val minP = (samples.minOf { it.levelPercent } - 5).coerceAtLeast(0).toFloat()
            val maxP = (samples.maxOf { it.levelPercent } + 5).coerceAtMost(100).toFloat()
            val span = (maxP - minP).coerceAtLeast(10f)
            samples.mapIndexed { idx, s ->
                val x = padX + (idx.toFloat() / samples.lastIndex.toFloat()) * plotW
                val norm = ((s.levelPercent - minP) / span).coerceIn(0f, 1f)
                val y = padTop + plotH - (norm * plotH)
                Triple(x, y, s.isCharging)
            }
        } else {
            val norm = (fallbackPercent.coerceIn(0, 100) / 100f)
            val y = padTop + plotH - (norm * plotH)
            listOf(Triple(padX, y, isCharging), Triple(widthPx - padX, y, isCharging))
        }

        val fillBottom = padTop + plotH
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val segColor = if (cur.third) accentColor else dischargeColor
            val segLine = Path().apply {
                moveTo(prev.first, prev.second)
                if (isPocket && !isExpressive) {
                    // Crisp oscilloscope polyline
                    lineTo(cur.first, cur.second)
                } else {
                    val cx = (prev.first + cur.first) / 2f
                    cubicTo(cx, prev.second, cx, cur.second, cur.first, cur.second)
                }
            }
            val segFill = Path(segLine).apply {
                lineTo(cur.first, fillBottom)
                lineTo(prev.first, fillBottom)
                close()
            }
            val topAlpha = when {
                isExpressive -> 85
                isPocket -> 54
                else -> 74
            }
            val alphaTop = Color.argb(topAlpha, Color.red(segColor), Color.green(segColor), Color.blue(segColor))
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, padTop, 0f, fillBottom, alphaTop, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = when {
                    isExpressive -> 6f
                    isPocket -> 4f
                    else -> 5f
                }
                strokeCap = if (isPocket && !isExpressive) Paint.Cap.SQUARE else Paint.Cap.ROUND
                strokeJoin = if (isPocket && !isExpressive) Paint.Join.MITER else Paint.Join.ROUND
                color = segColor
            }
            canvas.drawPath(segFill, fillPaint)
            canvas.drawPath(segLine, strokePaint)
        }

        // Endpoint LED dot
        val last = points.last()
        val endColor = if (last.third) accentColor else dischargeColor
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                if (isPocket && !isExpressive) 72 else 90,
                Color.red(endColor),
                Color.green(endColor),
                Color.blue(endColor)
            )
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = endColor }
        canvas.drawCircle(last.first, last.second, if (isPocket && !isExpressive) 11f else 13f, haloPaint)
        canvas.drawCircle(last.first, last.second, if (isPocket && !isExpressive) 5.5f else 6.5f, dotPaint)

        return bitmap
    }

    /**
     * 7-day stacked vertical bars:
     * - M3 Expressive Bento: plump capsule-rounded (barW/2f) stacked vertical bars over #2B2930 tracks.
     * - Pocket Instrument: narrow flat-topped bars (2dp radius) seated on #181818 tracks,
     *   Mobile = accent, Wi-Fi = #A1A1AA (today) / #52525B (other days).
     * - Classic: rounded bars with #3F484A / #004F57 Wi-Fi stacks.
     */
    fun renderSevenDayBars(
        context: Context,
        days: List<DailyDataPoint>,
        accentColor: Int,
        widthPx: Int = 640,
        heightPx: Int = 200,
        isPocket: Boolean = AppThemeManager.isPocket(context),
        isExpressive: Boolean = AppThemeManager.isExpressive(context)
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val padX = 18f
        val padTop = 10f
        val padBottom = 10f
        val plotH = (heightPx - padTop - padBottom).coerceAtLeast(1f)

        val count = if (days.isEmpty()) 7 else days.size
        val slotW = (widthPx - padX * 2f) / count
        val barW = when {
            isExpressive -> (slotW * 0.50f).coerceIn(22f, 52f)
            isPocket -> (slotW * 0.34f).coerceIn(14f, 38f)
            else -> (slotW * 0.44f).coerceIn(18f, 48f)
        }
        val maxTotal = days.maxOfOrNull { (it.mobileBytes + it.wifiBytes).toFloat() }?.coerceAtLeast(1f) ?: 1f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(
                when {
                    isExpressive -> "#2B2930"
                    isPocket -> "#181818"
                    else -> "#232829"
                }
            )
        }
        val wifiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(
                when {
                    isExpressive -> "#3B3842"
                    isPocket -> "#52525B"
                    else -> "#3F484A"
                }
            )
        }
        val wifiTodayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(
                when {
                    isExpressive -> "#4F378B"
                    isPocket -> "#A1A1AA"
                    else -> "#004F57"
                }
            )
        }
        val mobilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }

        for (i in 0 until count) {
            val cx = padX + slotW * i + slotW / 2f
            val left = cx - barW / 2f
            val right = cx + barW / 2f
            val bottom = padTop + plotH
            val radius = when {
                isExpressive -> barW / 2f
                isPocket -> 4f
                else -> barW / 3f
            }

            canvas.drawRoundRect(RectF(left, padTop, right, bottom), radius, radius, trackPaint)

            val point = days.getOrNull(i)
            val isToday = point?.isToday == true
            if (point != null) {
                val total = (point.mobileBytes + point.wifiBytes).toFloat()
                if (total > 0f) {
                    val totalH = (total / maxTotal * plotH).coerceAtLeast(10f)
                    val top = bottom - totalH
                    canvas.drawRoundRect(
                        RectF(left, top, right, bottom),
                        radius,
                        radius,
                        if (isToday) wifiTodayPaint else wifiPaint
                    )
                    val mobileH = (point.mobileBytes.toFloat() / total * totalH).coerceAtLeast(0f)
                    if (mobileH > 2f) {
                        canvas.drawRoundRect(
                            RectF(left, bottom - mobileH, right, bottom),
                            radius,
                            radius,
                            mobilePaint
                        )
                    }
                }
            }
        }
        return bitmap
    }

    /**
     * Circular countdown ring for the Focus / Pomodoro widget:
     * - M3 Expressive Bento: thick smooth Cap.ROUND continuous Focus Ring + Outfit ExtraBold time.
     * - Pocket Instrument: 48-tick radial segmented circular dial + Space Grotesk bold time.
     * - Classic: solid circular arc + Red Hat Display bold time.
     */
    fun renderFocusRing(
        context: Context,
        remainingSeconds: Int,
        totalSeconds: Int,
        isRunning: Boolean,
        accentColor: Int,
        sizePx: Int = 200,
        isPocket: Boolean = AppThemeManager.isPocket(context),
        isExpressive: Boolean = AppThemeManager.isExpressive(context)
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val progress = if (totalSeconds > 0) {
            (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f

        if (isExpressive) {
            val stroke = sizePx * 0.082f
            val inset = stroke * 0.9f
            val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = Color.argb(0x2E, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            }
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = if (isRunning) accentColor else Color.parseColor("#938F99")
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)
            if (progress > 0f) {
                canvas.drawArc(rect, -90f, progress * 360f, false, ringPaint)
            }
        } else if (isPocket) {
            val tickCount = 48
            val activeTicks = (progress * tickCount).toInt().coerceIn(0, tickCount)
            val outerR = sizePx * 0.455f
            val innerR = sizePx * 0.375f
            val tickW = (sizePx * 0.017f).coerceAtLeast(2.2f)
            val inactivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = tickW
                strokeCap = Paint.Cap.BUTT
                color = Color.parseColor("#2EFFFFFF")
            }
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = tickW
                strokeCap = Paint.Cap.BUTT
                color = if (isRunning) accentColor else Color.parseColor("#71717A")
            }
            for (i in 0 until tickCount) {
                val angleDeg = -90f + (i.toFloat() / tickCount.toFloat()) * 360f
                val rad = angleDeg * PI / 180.0
                val paint = if (i < activeTicks) activePaint else inactivePaint
                canvas.drawLine(
                    (cx + innerR * cos(rad)).toFloat(),
                    (cy + innerR * sin(rad)).toFloat(),
                    (cx + outerR * cos(rad)).toFloat(),
                    (cy + outerR * sin(rad)).toFloat(),
                    paint
                )
            }
        } else {
            val stroke = sizePx * 0.068f
            val inset = stroke * 0.9f
            val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = Color.parseColor("#272B2B")
            }
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = if (isRunning) accentColor else Color.parseColor("#6B7678")
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)
            if (progress > 0f) {
                canvas.drawArc(rect, -90f, progress * 360f, false, ringPaint)
            }
        }

        val displayFont = when {
            isExpressive -> ResourcesCompat.getFont(context, R.font.outfit_extrabold) ?: Typeface.DEFAULT_BOLD
            isPocket -> ResourcesCompat.getFont(context, R.font.space_grotesk) ?: Typeface.DEFAULT_BOLD
            else -> ResourcesCompat.getFont(context, R.font.red_hat_display) ?: Typeface.DEFAULT_BOLD
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.225f
            typeface = if (isExpressive) displayFont else Typeface.create(displayFont, Typeface.BOLD)
            color = Color.parseColor(
                when {
                    isExpressive -> "#E6E0E9"
                    isPocket -> "#F4F4F5"
                    else -> "#E0E3E3"
                }
            )
            fontFeatureSettings = "tnum"
        }
        val fm = timePaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(WidgetPolicy.formatTimerMmSs(remainingSeconds), cx, baseline, timePaint)
        return bitmap
    }

    /**
     * Crisp tabular clock bitmap for StandBy Clock Strip & Smart Stack Clock card.
     */
    fun renderClockText(
        context: Context,
        timeText: String,
        amPmText: String,
        accentColor: Int,
        widthPx: Int = 340,
        heightPx: Int = 92,
        isPocket: Boolean = AppThemeManager.isPocket(context),
        isExpressive: Boolean = AppThemeManager.isExpressive(context)
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val displayFont = when {
            isExpressive -> ResourcesCompat.getFont(context, R.font.outfit_extrabold) ?: Typeface.DEFAULT_BOLD
            isPocket -> ResourcesCompat.getFont(context, R.font.space_grotesk) ?: Typeface.DEFAULT_BOLD
            else -> ResourcesCompat.getFont(context, R.font.red_hat_display) ?: Typeface.DEFAULT_BOLD
        }
        val labelFont = when {
            isExpressive -> ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT_BOLD
            isPocket -> ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
            else -> ResourcesCompat.getFont(context, R.font.commissioner) ?: Typeface.DEFAULT_BOLD
        }

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = heightPx * 0.78f
            typeface = if (isExpressive) displayFont else Typeface.create(displayFont, Typeface.BOLD)
            color = Color.parseColor(
                when {
                    isExpressive -> "#E6E0E9"
                    isPocket -> "#F4F4F5"
                    else -> "#E0E3E3"
                }
            )
            fontFeatureSettings = "tnum"
        }
        val fm = timePaint.fontMetrics
        val baseline = (heightPx / 2f) - (fm.ascent + fm.descent) / 2f
        canvas.drawText(timeText, 2f, baseline, timePaint)

        if (amPmText.isNotBlank()) {
            val timeW = timePaint.measureText(timeText)
            val amPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = heightPx * (if (isPocket) 0.25f else 0.28f)
                typeface = Typeface.create(labelFont, Typeface.BOLD)
                color = accentColor
            }
            canvas.drawText(amPmText, timeW + 10f, baseline - 2f, amPaint)
        }
        return bitmap
    }
}
