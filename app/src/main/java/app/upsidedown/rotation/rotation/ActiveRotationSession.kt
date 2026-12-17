package app.upsidedown.rotation.rotation

data class ActiveRotationSession(
    val original: RotationSnapshot,
    val mode: RotationMode
)
