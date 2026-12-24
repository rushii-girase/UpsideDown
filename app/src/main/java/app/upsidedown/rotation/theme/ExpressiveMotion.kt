package app.upsidedown.rotation.theme

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Spring physics motion helpers for the M3 Expressive Bento theme.
 * Zero-op when Classic Teal or Pocket Instrument is active, or when animations are disabled.
 */
object ExpressiveMotion {

    private const val PRESS_SCALE = 0.96f
    private const val PRESS_DURATION_MS = 60L
    private const val RELEASE_DURATION_MS = 220L
    private const val RELEASE_TENSION = 1.6f

    private const val POP_START_SCALE = 0.92f
    private const val POP_DURATION_MS = 240L
    private const val POP_TENSION = 1.4f

    @SuppressLint("ClickableViewAccessibility")
    fun attachSpringPress(view: View) {
        if (!AppThemeManager.isExpressive(view.context) || !animationsEnabled(view.context)) return
        view.setOnTouchListener { v, event ->
            if (!animationsEnabled(v.context)) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(PRESS_SCALE)
                        .scaleY(PRESS_SCALE)
                        .setDuration(PRESS_DURATION_MS)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(RELEASE_DURATION_MS)
                        .setInterpolator(OvershootInterpolator(RELEASE_TENSION))
                        .start()
                }
            }
            false
        }
    }

    fun popTransition(view: View) {
        if (!AppThemeManager.isExpressive(view.context) || !animationsEnabled(view.context)) return
        view.animate().cancel()
        view.scaleX = POP_START_SCALE
        view.scaleY = POP_START_SCALE
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(POP_DURATION_MS)
            .setInterpolator(OvershootInterpolator(POP_TENSION))
            .start()
    }

    private fun animationsEnabled(context: Context): Boolean = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    } catch (_: Exception) {
        true
    }
}
