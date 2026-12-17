package app.upsidedown.rotation.rotation

interface RotationSettings {
    fun canWrite(): Boolean

    fun readSnapshot(): RotationSnapshot

    fun applyMode(mode: RotationMode)

    fun restore(snapshot: RotationSnapshot)
}
