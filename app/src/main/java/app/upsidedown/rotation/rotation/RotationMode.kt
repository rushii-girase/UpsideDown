package app.upsidedown.rotation.rotation

enum class RotationMode {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
    REVERSE_PORTRAIT,
    REVERSE_LANDSCAPE;

    fun isAppliedTo(snapshot: RotationSnapshot): Boolean = when (this) {
        AUTO -> snapshot.autoRotateEnabled || snapshot.userRotation == 2
        PORTRAIT -> !snapshot.autoRotateEnabled && snapshot.userRotation == 0
        LANDSCAPE -> !snapshot.autoRotateEnabled && snapshot.userRotation == 1
        REVERSE_PORTRAIT -> !snapshot.autoRotateEnabled && snapshot.userRotation == 2
        REVERSE_LANDSCAPE -> !snapshot.autoRotateEnabled && snapshot.userRotation == 3
    }

    companion object {
        fun fromDisplayRotation(rotation: Int): RotationMode = when (rotation) {
            0 -> PORTRAIT
            1 -> LANDSCAPE
            2 -> REVERSE_PORTRAIT
            3 -> REVERSE_LANDSCAPE
            else -> throw IllegalArgumentException("Unknown display rotation: $rotation")
        }
    }
}
