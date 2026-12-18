package app.upsidedown.rotation.standby

import kotlin.math.abs

object StandByTriggerPolicy {
    fun shouldLaunch(
        enabled: Boolean,
        isKeyguardLocked: Boolean,
        isLandscape: Boolean,
        isAlreadyShowing: Boolean,
        nowMs: Long = 0L,
        suppressedUntilMs: Long = 0L
    ): Boolean = enabled &&
        isKeyguardLocked &&
        isLandscape &&
        !isAlreadyShowing &&
        nowMs >= suppressedUntilMs

    fun isLandscapeAngle(degrees: Int): Boolean {
        if (degrees < 0) return false
        val normalized = degrees % 360
        return normalized in 60..120 || normalized in 240..300
    }

    fun isLandscapeGravity(ax: Float, ay: Float): Boolean {
        val absX = abs(ax)
        val absY = abs(ay)
        return absX > 6.0f && absX > absY * 1.4f
    }
}
