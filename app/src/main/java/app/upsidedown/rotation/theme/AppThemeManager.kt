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
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

enum class AppThemeMode(val label: String, val subtitle: String, val styleRes: Int) {
    CLASSIC("Classic Teal", "Red Hat · #101414 / #8DD2DC", R.style.AppTheme),
    POCKET_INSTRUMENT("Pocket Instrument", "Space Grotesk · Mono · #FF4D2D", R.style.AppTheme_PocketInstrument);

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

    /**
     * Lightweight OLED dot-grid background matching Stitch Pocket Instrument (#080808 + 14dp dots).
     */
    fun createPocketDotGridDrawable(context: Context): Drawable = PocketDotGridDrawable(
        spacingPx = 14f * context.resources.displayMetrics.density,
        radiusPx = 0.85f * context.resources.displayMetrics.density
    )

    /**
     * Applies Pocket Instrument visual chrome (OLED dot-grid, 1dp hairline cards,
     * #FF4D2D signal accent remap, Space Grotesk / JetBrains Mono fonts) to any
     * activity layout so all 7 screens stay theme-consistent without duplicating XML.
     * Zero-op when Classic theme is active.
     */
    fun applyChrome(activity: Activity) {
        if (!isPocket(activity)) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val root = content.getChildAt(0) ?: return
        root.background = createPocketDotGridDrawable(activity)

        val density = activity.resources.displayMetrics.density
        val cardRadius = 10f * density
        val strokeColor = Color.parseColor("#26FFFFFF")
        val cardBg = Color.parseColor("#111111")
        val elevatedBg = Color.parseColor("#181818")
        val signal = Color.parseColor("#FF4D2D")
        val signalContainer = Color.parseColor("#2A1410")
        val signalText = Color.parseColor("#FF7A61")
        val ink = Color.parseColor("#FAFAFA")
        val inkMuted = Color.parseColor("#8E8E93")

        val oldPrimary = ContextCompat.getColor(activity, R.color.primary)
        val oldPrimaryContainer = ContextCompat.getColor(activity, R.color.primary_container)
        val oldOnPrimaryContainer = ContextCompat.getColor(activity, R.color.on_primary_container)
        val oldOnSurface = ContextCompat.getColor(activity, R.color.on_surface)
        val oldOnSurfaceVariant = ContextCompat.getColor(activity, R.color.on_surface_variant)
        val oldSurfaceHigh = ContextCompat.getColor(activity, R.color.surface_container_high)

        val mono = ResourcesCompat.getFont(activity, R.font.jetbrains_mono)
        val grotesk = ResourcesCompat.getFont(activity, R.font.space_grotesk)

        fun remapColor(color: Int): Int? = when (color) {
            oldPrimary -> signal
            oldPrimaryContainer -> signalContainer
            oldOnPrimaryContainer -> signalText
            oldOnSurface -> ink
            oldOnSurfaceVariant -> inkMuted
            oldSurfaceHigh -> elevatedBg
            else -> null
        }

        fun walk(v: View) {
            if (v is MaterialCardView) {
                v.setCardBackgroundColor(cardBg)
                v.strokeColor = strokeColor
                v.strokeWidth = (1f * density).toInt().coerceAtLeast(1)
                v.radius = cardRadius
                v.cardElevation = 0f
                v.rippleColor = ColorStateList.valueOf(signalContainer)
            }
            if (v is MaterialButton) {
                v.cornerRadius = (8f * density).toInt()
                v.backgroundTintList?.defaultColor?.let { c ->
                    remapColor(c)?.let { v.backgroundTintList = ColorStateList.valueOf(it) }
                }
                remapColor(v.currentTextColor)?.let { v.setTextColor(it) }
                v.iconTint?.defaultColor?.let { c ->
                    remapColor(c)?.let { v.iconTint = ColorStateList.valueOf(it) }
                }
                if (mono != null) v.typeface = mono
            } else if (v is TextView && v !is android.widget.EditText && v !is android.widget.CompoundButton) {
                remapColor(v.currentTextColor)?.let { v.setTextColor(it) }
                v.backgroundTintList?.defaultColor?.let { c ->
                    remapColor(c)?.let { v.backgroundTintList = ColorStateList.valueOf(it) }
                }
                val fontScale = activity.resources.configuration.fontScale.coerceAtLeast(0.5f)
                val sp = v.textSize / (density * fontScale)
                val style = v.typeface?.style ?: Typeface.NORMAL
                try {
                    if (sp >= 17f && grotesk != null) {
                        v.setTypeface(grotesk, style)
                    } else if (sp <= 13f && mono != null) {
                        v.setTypeface(mono, style)
                    } else if (grotesk != null) {
                        v.setTypeface(grotesk, style)
                    }
                } catch (_: Exception) {
                }
            } else if (v is android.widget.CompoundButton) {
                remapColor(v.currentTextColor)?.let { v.setTextColor(it) }
            } else if (v is ImageView) {
                v.imageTintList?.defaultColor?.let { c ->
                    remapColor(c)?.let { v.imageTintList = ColorStateList.valueOf(it) }
                }
            } else {
                v.backgroundTintList?.defaultColor?.let { c ->
                    remapColor(c)?.let { v.backgroundTintList = ColorStateList.valueOf(it) }
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    walk(v.getChildAt(i))
                }
            }
        }
        walk(root)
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
