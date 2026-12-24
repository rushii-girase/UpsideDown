package app.upsidedown.rotation.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object BatteryArcBitmapRenderer {

    /**
     * 270° open-bottom ring gauge:
     * - M3 Expressive Bento: thick smooth Cap.ROUND continuous arc (no radial ticks), soft
     *   translucent track, Outfit ExtraBold tabular % readout, borderless capsule wattage pill.
     * - Pocket Instrument: radial tick marks on unfilled track (#2EFFFFFF), flat-capped solid
     *   accent arc, Space Grotesk bold % readout, and rectangular bordered JetBrains Mono wattage chip.
     * - Classic: rounded #272B2B track, round-cap accent arc, Red Hat Display % and pill wattage badge.
     */
    fun render(
        context: Context,
        percent: Int,
        wattText: String,
        isCharging: Boolean,
        accentColor: Int = ContextCompat.getColor(context, R.color.primary),
        sizePx: Int = 240,
        isPocket: Boolean = AppThemeManager.isPocket(context),
        isExpressive: Boolean = AppThemeManager.isExpressive(context)
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val clampedPct = percent.coerceIn(0, 100)
        val sweep = 270f * (clampedPct / 100f)

        val stroke = sizePx * (if (isExpressive) 0.082f else 0.068f)
        val inset = stroke * 0.9f
        val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)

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

        if (isExpressive) {
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(0x2E, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            }
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = accentColor
            }
            canvas.drawArc(rect, 135f, 270f, false, trackPaint)
            if (sweep > 0f) {
                canvas.drawArc(rect, 135f, sweep, false, arcPaint)
            }
        } else if (isPocket) {
            // Radial tick marks for the unfilled arc (36 ticks across 270°)
            val radius = (sizePx / 2f) - inset
            val tickHalfLen = stroke * 0.48f
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (sizePx * 0.015f).coerceAtLeast(2.2f)
                strokeCap = Paint.Cap.BUTT
                color = Color.parseColor("#2EFFFFFF")
            }
            val totalTicks = 36
            val startAngleDeg = 135f
            for (i in 0..totalTicks) {
                val frac = i.toFloat() / totalTicks.toFloat()
                val angleDeg = startAngleDeg + frac * 270f
                val rad = angleDeg * PI / 180.0
                val innerR = radius - tickHalfLen
                val outerR = radius + tickHalfLen
                canvas.drawLine(
                    (cx + innerR * cos(rad)).toFloat(),
                    (cy + innerR * sin(rad)).toFloat(),
                    (cx + outerR * cos(rad)).toFloat(),
                    (cy + outerR * sin(rad)).toFloat(),
                    tickPaint
                )
            }

            // Thick flat-capped active arc
            if (sweep > 0f) {
                val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.BUTT
                    color = accentColor
                }
                canvas.drawArc(rect, startAngleDeg, sweep, false, arcPaint)
            }
        } else {
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = Color.parseColor("#272B2B")
            }
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = accentColor
            }
            canvas.drawArc(rect, 135f, 270f, false, trackPaint)
            if (sweep > 0f) {
                canvas.drawArc(rect, 135f, sweep, false, arcPaint)
            }
        }

        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.255f
            typeface = if (isExpressive) displayFont else Typeface.create(displayFont, Typeface.BOLD)
            color = when {
                isExpressive -> Color.parseColor("#E6E0E9")
                isPocket -> Color.parseColor("#F4F4F5")
                else -> ContextCompat.getColor(context, R.color.on_surface)
            }
            fontFeatureSettings = "tnum"
        }
        canvas.drawText("$clampedPct%", cx, cy + sizePx * 0.075f, pctPaint)

        // Bottom wattage chip/pill nestled in the open bottom gap
        val label = wattText.replace(" W", "W").replace(" ", "")
        val pillTextColor = when {
            isExpressive && isCharging -> Color.parseColor("#1D192B")
            isExpressive -> Color.parseColor("#E6E0E9")
            isCharging && isPocket -> ColorUtils.blendARGB(accentColor, Color.WHITE, 0.25f)
            isCharging -> ColorUtils.blendARGB(accentColor, Color.WHITE, 0.35f)
            isPocket -> Color.parseColor("#E4E4E7")
            else -> Color.parseColor("#E0E3E3")
        }
        val pillBgColor = when {
            isExpressive && isCharging -> accentColor
            isExpressive -> Color.parseColor("#2B2930")
            isCharging && isPocket -> ColorUtils.blendARGB(Color.parseColor("#111111"), accentColor, 0.18f)
            isCharging -> ColorUtils.blendARGB(Color.parseColor("#111111"), accentColor, 0.24f)
            isPocket -> Color.parseColor("#18181A")
            else -> Color.parseColor("#272B2B")
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = sizePx * (if (isPocket && !isExpressive) 0.088f else 0.095f)
            typeface = Typeface.create(labelFont, Typeface.BOLD)
            color = pillTextColor
            fontFeatureSettings = "tnum"
        }
        val textW = pillTextPaint.measureText(label)
        val padH = sizePx * 0.08f
        val pillW = (textW + padH * 2f).coerceAtLeast(sizePx * 0.34f)
        val pillH = sizePx * 0.17f
        val pillTop = sizePx - pillH - sizePx * 0.03f
        val pillRect = RectF(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH)
        val cornerR = if (isPocket && !isExpressive) sizePx * 0.032f else pillH / 2f

        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillBgColor
        }
        canvas.drawRoundRect(pillRect, cornerR, cornerR, pillBgPaint)
        if (isPocket && !isExpressive) {
            val borderColor = if (isCharging) {
                Color.argb(102, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            } else {
                Color.parseColor("#33FFFFFF")
            }
            val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (sizePx * 0.008f).coerceAtLeast(1.5f)
                color = borderColor
            }
            canvas.drawRoundRect(pillRect, cornerR, cornerR, pillStrokePaint)
        }

        val fm = pillTextPaint.fontMetrics
        val textBaseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, cx, textBaseline, pillTextPaint)

        return bitmap
    }

    /**
     * Proportional Mobile (accent) vs. Wi-Fi split bar for RemoteViews.
     */
    fun renderSplitBar(
        mobilePercent: Int,
        accentColor: Int,
        widthPx: Int = 360,
        heightPx: Int = 16,
        isPocket: Boolean = false,
        isExpressive: Boolean = false
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = when {
            isExpressive -> heightPx / 2f
            isPocket -> (heightPx * 0.28f).coerceAtLeast(3f)
            else -> heightPx / 2f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(
                when {
                    isExpressive -> "#2B2930"
                    isPocket -> "#A1A1AA"
                    else -> "#899294"
                }
            )
        }
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, bgPaint)
        val pct = mobilePercent.coerceIn(0, 100)
        if (pct > 0) {
            val minFill = if (isPocket && !isExpressive) (heightPx * 0.6f) else heightPx.toFloat()
            val fillW = (widthPx * (pct / 100f)).coerceAtLeast(minFill)
            canvas.drawRoundRect(RectF(0f, 0f, fillW, heightPx.toFloat()), radius, radius, fgPaint)
        }
        return bitmap
    }

    /**
     * Minimal thin progress bar for Bento battery tile & charging gauge.
     */
    fun renderProgressBar(
        percent: Int,
        accentColor: Int,
        widthPx: Int = 300,
        heightPx: Int = 10,
        isPocket: Boolean = false,
        isExpressive: Boolean = false
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = when {
            isExpressive -> heightPx / 2f
            isPocket -> (heightPx * 0.25f).coerceAtLeast(2f)
            else -> heightPx / 2f
        }
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(
                when {
                    isExpressive -> "#2B2930"
                    isPocket -> "#1C1C1E"
                    else -> "#272B2B"
                }
            )
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, track)
        val pct = percent.coerceIn(0, 100)
        if (pct > 0) {
            val minFill = if (isPocket && !isExpressive) (heightPx * 0.6f) else heightPx.toFloat()
            val fillW = (widthPx * (pct / 100f)).coerceAtLeast(minFill)
            canvas.drawRoundRect(RectF(0f, 0f, fillW, heightPx.toFloat()), radius, radius, fill)
        }
        return bitmap
    }

    /**
     * Toggle switch for Bento & Smart Stack:
     * - M3 Expressive Bento: plump 999dp capsule track + circular thumb (#D0BCFF on / #1D192B thumb; #2B2930 off / #938F99 thumb).
     * - Pocket Instrument: machined rectangular track (6dp-style radius) & square-rounded thumb.
     * - Classic: oval pill switch.
     */
    fun renderToggleSwitch(
        isOn: Boolean,
        accentColor: Int,
        widthPx: Int = 88,
        heightPx: Int = 46,
        isPocket: Boolean = false,
        isExpressive: Boolean = false
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (isExpressive) {
            val radius = heightPx / 2f
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(if (isOn) "#D0BCFF" else "#2B2930")
            }
            val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(if (isOn) "#1D192B" else "#938F99")
            }
            canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, trackPaint)
            val pad = heightPx * 0.14f
            val thumbR = (heightPx - pad * 2f) / 2f
            val cx = if (isOn) widthPx - pad - thumbR else pad + thumbR
            canvas.drawCircle(cx, heightPx / 2f, thumbR, thumbPaint)
            return bitmap
        }

        if (isPocket) {
            val trackRadius = heightPx * 0.24f
            val thumbRadius = heightPx * 0.16f
            val strokeW = 2f
            val trackRect = RectF(strokeW / 2f, strokeW / 2f, widthPx - strokeW / 2f, heightPx - strokeW / 2f)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isOn) accentColor else Color.parseColor("#1C1C1E")
            }
            canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint)
            if (!isOn) {
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    color = Color.parseColor("#33FFFFFF")
                }
                canvas.drawRoundRect(trackRect, trackRadius, trackRadius, borderPaint)
            }
            val pad = heightPx * 0.14f
            val thumbSize = heightPx - pad * 2f
            val thumbLeft = if (isOn) widthPx - pad - thumbSize else pad
            val thumbRect = RectF(thumbLeft, pad, thumbLeft + thumbSize, pad + thumbSize)
            val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isOn) Color.parseColor("#080808") else Color.parseColor("#A1A1AA")
            }
            canvas.drawRoundRect(thumbRect, thumbRadius, thumbRadius, thumbPaint)
            return bitmap
        }

        val radius = heightPx / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isOn) accentColor else Color.parseColor("#3F484A")
        }
        val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isOn) Color.parseColor("#00363C") else Color.parseColor("#BEC8CA")
        }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, trackPaint)
        val pad = heightPx * 0.12f
        val thumbR = (heightPx - pad * 2f) / 2f
        val cx = if (isOn) widthPx - pad - thumbR else pad + thumbR
        canvas.drawCircle(cx, heightPx / 2f, thumbR, thumbPaint)
        return bitmap
    }
}
