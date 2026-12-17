package app.upsidedown.rotation.rotation

interface RotationSessionStore {
    fun load(): ActiveRotationSession?

    fun save(session: ActiveRotationSession)

    fun clear()
}
