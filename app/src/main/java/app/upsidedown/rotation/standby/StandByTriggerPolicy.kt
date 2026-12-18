package app.upsidedown.rotation.standby

object StandByTriggerPolicy {
    fun shouldLaunch(
        enabled: Boolean,
        isKeyguardLocked: Boolean,
        isLandscape: Boolean,
        isScreenInteractive: Boolean,
        isAlreadyShowing: Boolean
    ): Boolean = enabled && isKeyguardLocked && isLandscape && isScreenInteractive && !isAlreadyShowing

    fun isLandscapeAngle(degrees: Int): Boolean {
        if (degrees < 0) return false
        val normalized = degrees % 360
        return normalized in 60..120 || normalized in 240..300
    }
}
