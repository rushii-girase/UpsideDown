package app.upsidedown.rotation.standby

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import java.util.Calendar

class MiniCalendarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val isPocket = AppThemeManager.isPocket(context)
    private val isExpressive = AppThemeManager.isExpressive(context)
    private val bodyTypeface: Typeface? = when {
        isPocket -> AppThemeManager.resolveFont(context, R.attr.udFontMono)
            ?: ResourcesCompat.getFont(context, R.font.jetbrains_mono)
        isExpressive -> AppThemeManager.resolveFont(context, R.attr.udFontBody)
            ?: ResourcesCompat.getFont(context, R.font.inter)
        else -> ResourcesCompat.getFont(context, R.font.commissioner)
    }
    private val weekDays = listOf("S", "M", "T", "W", "T", "F", "S")
    private val todayRect = RectF()
    private val todayCornerRadius = 4f * density

    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(bodyTypeface ?: Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = (if (isPocket) 10.5f else 11f) * density
        letterSpacing = 0.12f
        color = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    }
    private val weekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(bodyTypeface ?: Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = 10f * density
        letterSpacing = 0.10f
        color = ContextCompat.getColor(context, R.color.oled_muted)
    }
    private val dayHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(bodyTypeface ?: Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = 10f * density
        color = ContextCompat.getColor(context, R.color.oled_muted)
    }
    private val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(bodyTypeface ?: Typeface.SANS_SERIF, Typeface.NORMAL)
        textSize = (if (isPocket) 11f else 11.5f) * density
        fontFeatureSettings = "tnum"
        color = ContextCompat.getColor(context, R.color.oled_ink)
    }
    private val todayBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AppThemeManager.resolveColor(context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary))
    }
    private val todayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(bodyTypeface ?: Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = (if (isPocket) 11f else 11.5f) * density
        fontFeatureSettings = "tnum"
        color = when {
            isPocket -> Color.parseColor("#080808")
            isExpressive -> Color.parseColor("#1D192B")
            else -> Color.BLACK
        }
    }

    private var grid: MonthGrid = Calendar.getInstance().let {
        StandByCalendarPolicy.buildMonthGrid(
            year = it.get(Calendar.YEAR),
            monthOneBased = it.get(Calendar.MONTH) + 1,
            dayOfMonth = it.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun setDate(calendar: Calendar) {
        grid = StandByCalendarPolicy.buildMonthGrid(
            year = calendar.get(Calendar.YEAR),
            monthOneBased = calendar.get(Calendar.MONTH) + 1,
            dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        )
        invalidate()
    }

    fun setColors(accentColor: Int, inkColor: Int, mutedColor: Int) {
        headerPaint.color = accentColor
        todayBgPaint.color = accentColor
        dayPaint.color = inkColor
        weekPaint.color = mutedColor
        dayHeaderPaint.color = mutedColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val headerY = 14f * density
        canvas.drawText(grid.headerLabel, 0f, headerY, headerPaint)
        canvas.drawText(grid.weekLabel, width.toFloat(), headerY, weekPaint)

        val colW = width / 7f
        val dayHeaderY = headerY + 18f * density
        for (i in 0 until 7) {
            canvas.drawText(weekDays[i], colW * i + colW / 2f, dayHeaderY, dayHeaderPaint)
        }

        val startY = dayHeaderY + 10f * density
        val rows = ((grid.cells.size + 6) / 7).coerceAtLeast(5)
        val rowH = (height - startY) / rows
        val circleRadius = (minOf(colW, rowH) * 0.44f).coerceAtMost(12f * density)
        val fm = dayPaint.fontMetrics

        grid.cells.forEachIndexed { index, cell ->
            val day = cell.day ?: return@forEachIndexed
            val row = index / 7
            val col = index % 7
            val cx = colW * col + colW / 2f
            val cy = startY + rowH * row + rowH / 2f
            val textY = cy - (fm.ascent + fm.descent) / 2f
            if (cell.isToday) {
                if (isPocket) {
                    val half = circleRadius
                    todayRect.set(cx - half, cy - half, cx + half, cy + half)
                    canvas.drawRoundRect(todayRect, todayCornerRadius, todayCornerRadius, todayBgPaint)
                } else {
                    canvas.drawCircle(cx, cy, circleRadius, todayBgPaint)
                }
                canvas.drawText(day.toString(), cx, textY, todayTextPaint)
            } else {
                canvas.drawText(day.toString(), cx, textY, dayPaint)
            }
        }
    }
}
