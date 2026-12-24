package app.upsidedown.rotation.theme

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.ViewGroup
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R

enum class AppThemeMode(val label: String, val subtitle: String, val styleRes: Int) {
    CLASSIC("Classic Teal", "Red Hat · #101414 / #8DD2DC", R.style.AppTheme),
    POCKET_INSTRUMENT("Pocket Instrument", "Space Grotesk · Mono · #FF4D2D", R.style.AppTheme_PocketInstrument),
    M3_EXPRESSIVE_BENTO("M3 Expressive Bento", "Outfit · Inter · #D0BCFF / #B8F2E6", R.style.AppTheme_M3ExpressiveBento);

    companion object {
        fun fromNameOrDefault(name: String?): AppThemeMode =
            values().firstOrNull { it.name == name } ?: CLASSIC
    }
}

object AppThemeManager {
    const val PREFS_NAME = "app_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    fun load(context: Context): AppThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppThemeMode.fromNameOrDefault(prefs.getString(KEY_THEME_MODE, null))
    }

    fun save(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.name)
            .apply()
    }

    fun apply(activity: Activity): AppThemeMode {
        val mode = load(activity)
        activity.setTheme(mode.styleRes)
        return mode
    }

    fun isPocket(context: Context): Boolean = load(context) == AppThemeMode.POCKET_INSTRUMENT

    fun isExpressive(context: Context): Boolean = load(context) == AppThemeMode.M3_EXPRESSIVE_BENTO

    @ColorInt
    fun resolveColor(context: Context, @AttrRes attrRes: Int, @ColorInt fallback: Int = Color.WHITE): Int {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attrRes, tv, true)) return fallback
        return if (tv.resourceId != 0) {
            try {
                ContextCompat.getColor(context, tv.resourceId)
            } catch (_: Exception) {
                fallback
            }
        } else {
            tv.data
        }
    }

    fun resolveDimenPx(context: Context, @AttrRes attrRes: Int, fallbackDp: Float = 10f): Float {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attrRes, tv, true)) {
            return fallbackDp * context.resources.displayMetrics.density
        }
        return tv.getDimension(context.resources.displayMetrics)
    }

    fun resolveFont(context: Context, @AttrRes attrRes: Int): Typeface? {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attrRes, tv, true) || tv.resourceId == 0) return null
        return try {
            ResourcesCompat.getFont(context, tv.resourceId)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Lightweight OLED dot-grid background matching Stitch Pocket Instrument (#080808 + 14dp dots).
     */
    fun createPocketDotGridDrawable(context: Context): Drawable = PocketDotGridDrawable(
        spacingPx = 14f * context.resources.displayMetrics.density,
        radiusPx = 0.85f * context.resources.displayMetrics.density
    )

    /**
     * Applies the OLED dot-grid root background when Pocket Instrument theme is active.
     * All screen colors, radii, switches, and typography come natively from ?attr/ud* tokens.
     */
    fun applyChrome(activity: Activity) {
        if (!isPocket(activity)) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val root = content.getChildAt(0) ?: return
        root.background = createPocketDotGridDrawable(activity)
    }

    private class PocketDotGridDrawable(
        private val spacingPx: Float,
        private val radiusPx: Float
    ) : Drawable() {
        private val bgPaint = Paint().apply { color = Color.parseColor("#080808") }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#24FFFFFF") }

        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawRect(b, bgPaint)
            val step = spacingPx.coerceAtLeast(12f)
            var y = b.top + step / 2f
            while (y < b.bottom) {
                var x = b.left + step / 2f
                while (x < b.right) {
                    canvas.drawCircle(x, y, radiusPx, dotPaint)
                    x += step
                }
                y += step
            }
        }

        override fun setAlpha(alpha: Int) {
            dotPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            dotPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }
}
