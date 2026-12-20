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

object BatteryArcBitmapRenderer {

    /**
     * Matches Stitch 270° open-bottom ring gauge: #272B2B track, accent progress,
     * centered tabular % in Red Hat Display, and #004F57 wattage pill in the bottom gap.
     */
    fun render(
        context: Context,
        percent: Int,
        wattText: String,
        isCharging: Boolean,
        accentColor: Int = ContextCompat.getColor(context, R.color.primary),
        sizePx: Int = 240
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = sizePx * 0.068f
        val inset = stroke * 0.9f
        val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)

        val displayFont = ResourcesCompat.getFont(context, R.font.red_hat_display) ?: Typeface.DEFAULT_BOLD
        val bodyFont = ResourcesCompat.getFont(context, R.font.commissioner) ?: Typeface.DEFAULT_BOLD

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
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.255f
            typeface = Typeface.create(displayFont, Typeface.BOLD)
            color = ContextCompat.getColor(context, R.color.on_surface)
            fontFeatureSettings = "tnum"
        }

        canvas.drawArc(rect, 135f, 270f, false, trackPaint)
        val sweep = 270f * (percent.coerceIn(0, 100) / 100f)
        if (sweep > 0f) {
            canvas.drawArc(rect, 135f, sweep, false, arcPaint)
        }

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        canvas.drawText("$percent%", cx, cy + sizePx * 0.075f, pctPaint)

        // Draw wattage pill nestled in the open bottom gap — tinted dynamically to match accentColor
        val label = wattText.replace(" W", "W").replace(" ", "")
        val pillTextColor = if (isCharging) {
            ColorUtils.blendARGB(accentColor, Color.WHITE, 0.35f)
        } else {
            Color.parseColor("#E0E3E3")
        }
        val pillBgColor = if (isCharging) {
            ColorUtils.blendARGB(Color.parseColor("#111111"), accentColor, 0.24f)
        } else {
            Color.parseColor("#272B2B")
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.095f
            typeface = Typeface.create(bodyFont, Typeface.BOLD)
            color = pillTextColor
            fontFeatureSettings = "tnum"
        }
        val textW = pillTextPaint.measureText(label)
        val padH = sizePx * 0.08f
        val pillW = (textW + padH * 2f).coerceAtLeast(sizePx * 0.34f)
        val pillH = sizePx * 0.17f
        val pillTop = sizePx - pillH - sizePx * 0.03f
        val pillRect = RectF(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH)
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillBgColor
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBgPaint)
        val fm = pillTextPaint.fontMetrics
        val textBaseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, cx, textBaseline, pillTextPaint)

        return bitmap
    }

    /**
     * Proportional Mobile (accent) vs. Wi-Fi (#899294) rounded split bar for RemoteViews.
     */
    fun renderSplitBar(
        mobilePercent: Int,
        accentColor: Int,
        widthPx: Int = 360,
        heightPx: Int = 16
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#899294") }
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, bgPaint)
        val pct = mobilePercent.coerceIn(0, 100)
        if (pct > 0) {
            val fillW = (widthPx * (pct / 100f)).coerceAtLeast(heightPx.toFloat())
            canvas.drawRoundRect(RectF(0f, 0f, fillW, heightPx.toFloat()), radius, radius, fgPaint)
        }
        return bitmap
    }

    /**
     * Minimal thin progress bar for Bento battery tile (#272B2B track, accent fill).
     */
    fun renderProgressBar(
        percent: Int,
        accentColor: Int,
        widthPx: Int = 300,
        heightPx: Int = 10
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#272B2B") }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, track)
        val pct = percent.coerceIn(0, 100)
        if (pct > 0) {
            val fillW = (widthPx * (pct / 100f)).coerceAtLeast(heightPx.toFloat())
            canvas.drawRoundRect(RectF(0f, 0f, fillW, heightPx.toFloat()), radius, radius, fill)
        }
        return bitmap
    }

    /**
     * Crisp iOS-style toggle switch matching Stitch StandBy switch in Bento & Smart Stack.
     */
    fun renderToggleSwitch(
        isOn: Boolean,
        accentColor: Int,
        widthPx: Int = 88,
        heightPx: Int = 46
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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
