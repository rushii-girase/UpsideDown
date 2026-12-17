package app.upsidedown.rotation.rotation

enum class RotationMode {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
    REVERSE_PORTRAIT,
    REVERSE_LANDSCAPE;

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
