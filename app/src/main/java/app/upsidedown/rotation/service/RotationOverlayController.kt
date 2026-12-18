package app.upsidedown.rotation.service

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.upsidedown.rotation.rotation.RotationMode

internal class RotationOverlayController(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var currentOrientation: Int? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun apply(mode: RotationMode): Boolean {
        if (!canDrawOverlays()) {
            remove()
            return false
        }
        val targetOrientation = screenOrientationFor(mode)
        val existingView = overlayView
        val existingParams = layoutParams
        if (existingView != null && existingParams != null) {
            if (currentOrientation != targetOrientation) {
                existingParams.screenOrientation = targetOrientation
                windowManager.updateViewLayout(existingView, existingParams)
                currentOrientation = targetOrientation
            }
            return true
        }

        val view = View(appContext)
        val params = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenOrientation = targetOrientation
        }
        windowManager.addView(view, params)
        overlayView = view
        layoutParams = params
        currentOrientation = targetOrientation
        return true
    }

    fun remove() {
        val view = overlayView ?: return
        overlayView = null
        layoutParams = null
        currentOrientation = null
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // Already detached by the system.
        }
    }

    companion object {
        internal fun screenOrientationFor(mode: RotationMode): Int = when (mode) {
            RotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            RotationMode.REVERSE_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            RotationMode.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
    }
}
