package app.upsidedown.rotation.network

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class SpeedRingGaugeView @JvmOverloads constructor(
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

    private val primaryColor = AppThemeManager.resolveColor(
        context, R.attr.udAccent, ContextCompat.getColor(context, R.color.primary)
    )
    private val trackColor = AppThemeManager.resolveColor(
        context, R.attr.udOutline, ContextCompat.getColor(context, R.color.outline_variant)
    )
    private val inkColor = AppThemeManager.resolveColor(
        context, R.attr.udInk, ContextCompat.getColor(context, R.color.on_surface)
    )
    private val mutedColor = AppThemeManager.resolveColor(
        context, R.attr.udInkMuted, ContextCompat.getColor(context, R.color.on_surface_variant)
    )

    private val valueTypeface: Typeface? = when {
        isPocket -> runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono_bold) }.getOrNull()
        isExpressive -> runCatching { ResourcesCompat.getFont(context, R.font.outfit_extrabold) }.getOrNull()
            ?: runCatching { ResourcesCompat.getFont(context, R.font.outfit) }.getOrNull()
        else -> {
            val base = resolveThemeFont(context, R.attr.udFontBody)
            if (base != null) Typeface.create(base, Typeface.BOLD) else Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    private val subTypeface: Typeface? = when {
        isPocket -> runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
        isExpressive -> runCatching { ResourcesCompat.getFont(context, R.font.inter) }.getOrNull()
        else -> resolveThemeFont(context, R.attr.udFontBody)
    }

    private val classicStrokePx = 7f * density
    private val pocketStrokePx = 6.5f * density
    private val expressiveStrokePx = 11f * density
    private val tickCount = 40

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isExpressive) expressiveStrokePx else classicStrokePx
        strokeCap = Paint.Cap.ROUND
        if (isExpressive) {
            color = Color.argb(
                0x26,
                Color.red(primaryColor),
                Color.green(primaryColor),
                Color.blue(primaryColor)
            )
        } else {
            color = trackColor
            alpha = 120
        }
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.BUTT
        color = Color.argb(0x2E, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            isPocket -> pocketStrokePx
            isExpressive -> expressiveStrokePx
            else -> classicStrokePx
        }
        strokeCap = if (isPocket) Paint.Cap.BUTT else Paint.Cap.ROUND
        color = primaryColor
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = (if (isPocket) 12.5f else 13f) * density
        if (valueTypeface != null) typeface = valueTypeface
        color = inkColor
        fontFeatureSettings = "tnum"
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = (if (isPocket) 9f else 9.5f) * density
        if (subTypeface != null) typeface = subTypeface
        color = mutedColor
        fontFeatureSettings = "tnum"
        if (isPocket) letterSpacing = 0.08f
    }

    private val arcRect = RectF()
    private var progressFraction = 0f
    private var centerText = "0 B/s"
    private var subText = "LIVE"

    fun setState(fraction: Float, label: String, subtitle: String) {
        progressFraction = fraction.coerceIn(0f, 1f)
        centerText = label
        subText = subtitle
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        val inset = if (isExpressive) expressiveStrokePx / 2f + 2f * density else 8f * density
        val left = (width - size) / 2f + inset
        val top = (height - size) / 2f + inset
        arcRect.set(left, top, left + size - inset * 2f, top + size - inset * 2f)

        val sweep = 270f * progressFraction.coerceAtLeast(if (progressFraction > 0f) 0.03f else 0f)

        if (!isPocket) {
            canvas.drawArc(arcRect, 135f, 270f, false, trackPaint)
            if (sweep > 0f) {
                canvas.drawArc(arcRect, 135f, sweep, false, arcPaint)
            }
        } else {
            val rCx = arcRect.centerX()
            val rCy = arcRect.centerY()
            val radius = (arcRect.width() / 2f).coerceAtLeast(0f)
            val innerR = radius - pocketStrokePx / 2f
            val outerR = radius + pocketStrokePx / 2f
            val stepDeg = 270f / (tickCount - 1)
            for (i in 0 until tickCount) {
                val offsetDeg = i * stepDeg
                if (sweep >= 269.5f || (sweep > 0f && offsetDeg < sweep - 0.5f)) continue
                val rad = Math.toRadians((135f + offsetDeg).toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                canvas.drawLine(
                    rCx + cosA * innerR,
                    rCy + sinA * innerR,
                    rCx + cosA * outerR,
                    rCy + sinA * outerR,
                    tickPaint
                )
            }
            if (sweep > 0f) {
                canvas.drawArc(arcRect, 135f, sweep, false, arcPaint)
            }
        }

        val cx = width / 2f
        val cy = height / 2f
        canvas.drawText(centerText, cx, cy + 2f * density, valuePaint)
        canvas.drawText(subText, cx, cy + 16f * density, subPaint)
    }

    private fun resolveThemeFont(context: Context, attrRes: Int): Typeface? {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attrRes, tv, true) || tv.resourceId == 0) return null
        return runCatching { ResourcesCompat.getFont(context, tv.resourceId) }.getOrNull()
    }
}
