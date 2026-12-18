package app.upsidedown.rotation.rotation

import android.content.Context
import android.view.OrientationEventListener

internal class AutoRotationMonitor(
    context: Context,
    private val applyMode: (RotationMode) -> Boolean
) {
    private val policy = AutoRotationPolicy()
    private val orientationListener = object : OrientationEventListener(context.applicationContext) {
        override fun onOrientationChanged(orientation: Int) {
            val mode = policy.rotationForOrientation(orientation) ?: return
            if (applyMode(mode)) {
                policy.markApplied(mode)
            }
        }
    }
    private var enabled = false

    fun start(): Boolean {
        if (!orientationListener.canDetectOrientation()) return false
        if (!enabled) {
            orientationListener.enable()
            enabled = true
        }
        return true
    }

    fun stop() {
        if (enabled) {
            orientationListener.disable()
            enabled = false
        }
        policy.reset()
    }

    fun reset() {
        policy.reset()
    }
}
