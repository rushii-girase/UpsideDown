package app.upsidedown.rotation.rotation

import kotlin.math.abs

internal class AutoRotationPolicy {
    private var reversePortraitForced = false

    fun rotationForOrientation(orientationDegrees: Int): RotationMode? {
        if (orientationDegrees !in 0..359) return null

        val distanceFromUpsideDown = abs(orientationDegrees - 180)
        val circularDistance = minOf(distanceFromUpsideDown, 360 - distanceFromUpsideDown)
        return when {
            !reversePortraitForced && circularDistance <= ENTER_REVERSE_PORTRAIT_DEGREES ->
                RotationMode.REVERSE_PORTRAIT
            reversePortraitForced && circularDistance >= EXIT_REVERSE_PORTRAIT_DEGREES ->
                RotationMode.AUTO
            else -> null
        }
    }

    fun markApplied(mode: RotationMode) {
        reversePortraitForced = mode == RotationMode.REVERSE_PORTRAIT
    }

    fun reset() {
        reversePortraitForced = false
    }

    private companion object {
        const val ENTER_REVERSE_PORTRAIT_DEGREES = 45
        const val EXIT_REVERSE_PORTRAIT_DEGREES = 60
    }
}
